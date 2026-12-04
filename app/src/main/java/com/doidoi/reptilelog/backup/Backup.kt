package com.doidoi.reptilelog.backup

import android.util.Base64
import androidx.room.withTransaction
import com.doidoi.reptilelog.data.db.FeederType
import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.Pet
import com.doidoi.reptilelog.data.db.ReptileDatabase
import com.doidoi.reptilelog.data.db.SupplyItem
import com.doidoi.reptilelog.domain.MAX_COUNT
import com.doidoi.reptilelog.domain.MAX_NOTE_LENGTH
import com.doidoi.reptilelog.domain.TEMP_MAX
import com.doidoi.reptilelog.domain.TEMP_MIN
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream

const val BACKUP_APP_ID = "com.doidoi.reptilelog"
const val BACKUP_SCHEMA_VERSION = 1

/** Hard cap on how much of an import file is read, so a huge/malicious file can't exhaust memory. */
const val MAX_BACKUP_BYTES = 50L * 1024 * 1024
const val PET_PHOTO_FILE = "pet_photo.jpg"

@Serializable
data class BackupFile(
    val app: String = BACKUP_APP_ID,
    val schemaVersion: Int,
    val exportedAt: Long,
    val pet: Pet?,
    val petPhotoBase64: String? = null,
    val feederTypes: List<FeederType>,
    val supplies: List<SupplyItem>,
    val entries: List<LogEntry>,
)

enum class ImportError { NOT_A_BACKUP, NEWER_VERSION, CORRUPT, TOO_LARGE }

class BackupDecodeException(val error: ImportError) : Exception(error.name)

object BackupCodec {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(b: BackupFile): String = json.encodeToString(BackupFile.serializer(), b)

    fun decode(text: String): Result<BackupFile> {
        val b = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: Exception) {
            return Result.failure(BackupDecodeException(ImportError.CORRUPT))
        }
        if (b.app != BACKUP_APP_ID) return Result.failure(BackupDecodeException(ImportError.NOT_A_BACKUP))
        if (b.schemaVersion > BACKUP_SCHEMA_VERSION) return Result.failure(BackupDecodeException(ImportError.NEWER_VERSION))
        if (!b.isSane()) return Result.failure(BackupDecodeException(ImportError.CORRUPT))
        return Result.success(b)
    }

    /** Reject values the app itself could never have written. */
    private fun BackupFile.isSane(): Boolean {
        if (schemaVersion < 1) return false
        if (entries.map { it.id }.toSet().size != entries.size) return false
        if (feederTypes.map { it.id }.toSet().size != feederTypes.size) return false
        if (supplies.map { it.id }.toSet().size != supplies.size) return false
        if (pet != null && pet.id != 1L) return false
        val feederIds = feederTypes.map { it.id }.toSet()
        return entries.all { e ->
            (e.offeredCount == null || e.offeredCount in 0..MAX_COUNT) &&
                (e.eatenCount == null || (e.eatenCount in 0..MAX_COUNT && e.offeredCount != null && e.eatenCount <= e.offeredCount)) &&
                (e.temperatureC == null || (e.temperatureC in TEMP_MIN..TEMP_MAX)) &&
                (e.humidityPct == null || e.humidityPct in 0..100) &&
                (e.feederTypeId == null || e.feederTypeId in feederIds) &&
                e.note.length <= MAX_NOTE_LENGTH
        }
    }
}

sealed interface ImportResult {
    data class Success(val entries: Int) : ImportResult
    data class Failure(val reason: ImportError) : ImportResult
}

class BackupRepository(
    private val db: ReptileDatabase,
    private val filesDir: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend fun buildBackup(): BackupFile {
        val pet = db.petDao().get()
        val photo = pet?.photoPath?.let { File(it) }?.takeIf { it.isFile && it.parentFile == filesDir }
        return BackupFile(
            schemaVersion = BACKUP_SCHEMA_VERSION,
            exportedAt = clock(),
            pet = pet,
            petPhotoBase64 = photo?.readBytes()?.let { Base64.encodeToString(it, Base64.NO_WRAP) },
            feederTypes = db.feederTypeDao().getAll(),
            supplies = db.supplyDao().getAll(),
            entries = db.logEntryDao().getAll(),
        )
    }

    suspend fun export(out: OutputStream) {
        val text = BackupCodec.encode(buildBackup())
        out.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
    }

    suspend fun import(input: InputStream): ImportResult {
        val bytes = input.use { readCapped(it) } ?: return ImportResult.Failure(ImportError.TOO_LARGE)
        val text = bytes.toString(Charsets.UTF_8)
        val backup = BackupCodec.decode(text).getOrElse {
            return ImportResult.Failure((it as? BackupDecodeException)?.error ?: ImportError.CORRUPT)
        }
        val photoBytes = try {
            backup.petPhotoBase64?.let { Base64.decode(it, Base64.DEFAULT) }
        } catch (e: IllegalArgumentException) {
            return ImportResult.Failure(ImportError.CORRUPT)
        }
        // Never trust a path from the file: the photo always lives at our own fixed location.
        val photoFile = File(filesDir, PET_PHOTO_FILE)
        val pet = backup.pet?.copy(photoPath = if (photoBytes != null) photoFile.absolutePath else null)

        db.withTransaction {
            db.logEntryDao().deleteAll()
            db.feederTypeDao().deleteAll()
            db.supplyDao().deleteAll()
            db.petDao().deleteAll()
            db.feederTypeDao().insertAll(backup.feederTypes)
            db.supplyDao().insertAll(backup.supplies)
            db.logEntryDao().insertAll(backup.entries)
            if (pet != null) db.petDao().upsert(pet)
        }
        if (photoBytes != null) photoFile.writeBytes(photoBytes) else photoFile.delete()
        return ImportResult.Success(backup.entries.size)
    }

    private fun readCapped(input: InputStream): ByteArray? {
        val buf = java.io.ByteArrayOutputStream()
        val chunk = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(chunk)
            if (n < 0) break
            total += n
            if (total > MAX_BACKUP_BYTES) return null
            buf.write(chunk, 0, n)
        }
        return buf.toByteArray()
    }
}
