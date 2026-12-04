package com.doidoi.reptilelog.backup

import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.domain.leftoverCount
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object CsvExporter {
    val HEADER = listOf(
        "date", "time", "feeder", "offered", "eaten", "leftover", "calcium", "vitamin",
        "shed", "poop", "temperature_c", "humidity_pct", "tags", "note",
    )
    private val dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")

    fun toCsv(entries: List<LogEntry>, feederNames: Map<Long, String>, zone: ZoneId): String {
        val sb = StringBuilder("﻿")
        sb.append(HEADER.joinToString(",")).append("\r\n")
        for (e in entries.sortedBy { it.timestamp }) {
            val t = Instant.ofEpochMilli(e.timestamp).atZone(zone)
            val row = listOf(
                dateFmt.format(t),
                timeFmt.format(t),
                e.feederTypeId?.let { feederNames[it] } ?: "",
                e.offeredCount?.toString() ?: "",
                e.eatenCount?.toString() ?: "",
                e.leftoverCount()?.toString() ?: "",
                if (e.offeredCount != null) e.calcium.toString() else "",
                if (e.offeredCount != null) e.vitamin.toString() else "",
                e.shed.name,
                e.poop.name,
                e.temperatureC?.toString() ?: "",
                e.humidityPct?.toString() ?: "",
                e.tags.sortedBy { it.ordinal }.joinToString("|") { it.name },
                e.note,
            )
            sb.append(row.joinToString(",") { field(it) }).append("\r\n")
        }
        return sb.toString()
    }

    /** RFC 4180 quoting, plus neutralising spreadsheet formula injection (=, +, -, @, tab, CR). */
    fun field(raw: String): String {
        val s = if (raw.isNotEmpty() && raw[0] in "=+-@\t\r" && raw.toDoubleOrNull() == null) "'$raw" else raw
        return if (s.any { it == ',' || it == '"' || it == '\r' || it == '\n' }) {
            "\"" + s.replace("\"", "\"\"") + "\""
        } else s
    }
}
