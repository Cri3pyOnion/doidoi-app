package com.doidoi.reptilelog.domain

import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.NoteTag
import com.doidoi.reptilelog.data.db.PoopStatus
import com.doidoi.reptilelog.data.db.ShedStatus

data class EntryForm(
    val id: Long = 0,
    val timestamp: Long,
    val feederTypeId: Long? = null,
    val offered: String = "",
    val eaten: String = "",
    val calcium: Boolean = false,
    val vitamin: Boolean = false,
    val shed: ShedStatus = ShedStatus.NONE,
    val poop: PoopStatus = PoopStatus.NONE,
    val temperature: String = "",
    val humidity: String = "",
    val tags: Set<NoteTag> = emptySet(),
    val note: String = "",
) {
    companion object
}

enum class FormError {
    EMPTY_ENTRY, OFFERED_INVALID, EATEN_INVALID, EATEN_WITHOUT_OFFERED, EATEN_EXCEEDS_OFFERED,
    TEMP_INVALID, TEMP_OUT_OF_RANGE, HUMIDITY_INVALID, HUMIDITY_OUT_OF_RANGE, FUTURE_TIME, NOTE_TOO_LONG,
}

sealed interface Validation {
    data class Ok(val entry: LogEntry) : Validation
    data class Errors(val errors: Set<FormError>) : Validation
}

const val MAX_COUNT = 999
const val MAX_NOTE_LENGTH = 2000
const val TEMP_MIN = -10.0
const val TEMP_MAX = 60.0
private const val FUTURE_TOLERANCE_MS = 5 * 60 * 1000L

/** Trims, accepts ',' or '.' as decimal separator; null if blank or not a number. */
fun parseDecimal(s: String): Double? {
    val t = s.trim().replace(" ", "").replace(',', '.')
    if (t.isEmpty()) return null
    if (!Regex("""^-?\d+(\.\d+)?$""").matches(t)) return null
    return t.toDoubleOrNull()
}

private fun parseCount(s: String): Result<Int?> {
    val t = s.trim()
    if (t.isEmpty()) return Result.success(null)
    if (!Regex("""^\d{1,3}$""").matches(t)) return Result.failure(IllegalArgumentException())
    val v = t.toInt()
    return if (v in 0..MAX_COUNT) Result.success(v) else Result.failure(IllegalArgumentException())
}

fun EntryForm.validate(now: Long): Validation {
    val errors = mutableSetOf<FormError>()

    val offeredR = parseCount(offered)
    val eatenR = parseCount(eaten)
    if (offeredR.isFailure) errors += FormError.OFFERED_INVALID
    if (eatenR.isFailure) errors += FormError.EATEN_INVALID
    val o = offeredR.getOrNull()
    val e = eatenR.getOrNull()
    if (e != null && o == null && offeredR.isSuccess) errors += FormError.EATEN_WITHOUT_OFFERED
    if (o != null && e != null && e > o) errors += FormError.EATEN_EXCEEDS_OFFERED

    var temp: Double? = null
    if (temperature.isNotBlank()) {
        temp = parseDecimal(temperature)
        if (temp == null) errors += FormError.TEMP_INVALID
        else if (temp < TEMP_MIN || temp > TEMP_MAX) errors += FormError.TEMP_OUT_OF_RANGE
    }

    var hum: Int? = null
    if (humidity.isNotBlank()) {
        val h = parseDecimal(humidity)
        if (h == null) errors += FormError.HUMIDITY_INVALID
        else if (h < 0 || h > 100) errors += FormError.HUMIDITY_OUT_OF_RANGE
        else hum = Math.round(h).toInt()
    }

    if (timestamp > now + FUTURE_TOLERANCE_MS) errors += FormError.FUTURE_TIME
    val trimmedNote = note.trim()
    if (trimmedNote.length > MAX_NOTE_LENGTH) errors += FormError.NOTE_TOO_LONG

    if (errors.isNotEmpty()) return Validation.Errors(errors)

    val entry = LogEntry(
        id = id,
        timestamp = timestamp,
        feederTypeId = if (o != null) feederTypeId else null,
        offeredCount = o,
        eatenCount = if (o != null) e else null,
        calcium = o != null && calcium,
        vitamin = o != null && vitamin,
        shed = shed,
        poop = poop,
        temperatureC = temp,
        humidityPct = hum,
        tags = tags,
        note = trimmedNote,
    )
    if (entry.kinds().isEmpty()) return Validation.Errors(setOf(FormError.EMPTY_ENTRY))
    return Validation.Ok(entry)
}

private fun formatNumber(d: Double): String =
    if (d == Math.floor(d) && !d.isInfinite()) d.toLong().toString() else d.toString()

fun EntryForm.Companion.from(entry: LogEntry): EntryForm = EntryForm(
    id = entry.id,
    timestamp = entry.timestamp,
    feederTypeId = entry.feederTypeId,
    offered = entry.offeredCount?.toString() ?: "",
    eaten = entry.eatenCount?.toString() ?: "",
    calcium = entry.calcium,
    vitamin = entry.vitamin,
    shed = entry.shed,
    poop = entry.poop,
    temperature = entry.temperatureC?.let(::formatNumber) ?: "",
    humidity = entry.humidityPct?.toString() ?: "",
    tags = entry.tags,
    note = entry.note,
)
