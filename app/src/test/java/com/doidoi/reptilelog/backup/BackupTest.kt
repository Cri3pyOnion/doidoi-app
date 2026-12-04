package com.doidoi.reptilelog.backup

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import com.doidoi.reptilelog.ZONE
import com.doidoi.reptilelog.data.db.FeederType
import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.NoteTag
import com.doidoi.reptilelog.data.db.Pet
import com.doidoi.reptilelog.data.db.PoopStatus
import com.doidoi.reptilelog.data.db.ShedStatus
import com.doidoi.reptilelog.data.db.SupplyItem
import com.doidoi.reptilelog.memoryDb
import com.doidoi.reptilelog.repo
import com.doidoi.reptilelog.ts
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

@RunWith(RobolectricTestRunner::class)
class BackupTest {
    private val filesDir: File = ApplicationProvider.getApplicationContext<Context>().filesDir
    private val db = memoryDb()
    private val r = repo(db)
    private val backup = BackupRepository(db, filesDir) { 42L }

    @After fun close() = db.close()

    private fun sample() = BackupFile(
        schemaVersion = 1, exportedAt = 1, pet = Pet(name = "doidoi", species = "豹纹守宫"),
        feederTypes = listOf(FeederType(1, "蟋蟀"), FeederType(2, "旧", archived = true)),
        supplies = listOf(SupplyItem(1, "钙粉", 1, "瓶", 1, "", 5)),
        entries = listOf(
            LogEntry(1, ts(2026, 9, 6), 1, 5, 3, true, false, ShedStatus.COMPLETE, PoopStatus.NORMAL, 28.5, 40,
                setOf(NoteTag.PUSHED_HIDE), "他说\"好\", 然后\n睡了"),
        ),
    )

    private suspend fun seed(n: Int) = repeat(n) { r.entries.upsert(LogEntry(timestamp = it.toLong() + 1, note = "n$it")) }

    @Test fun encodeDecodeRoundTrip() = assertEquals(sample(), BackupCodec.decode(BackupCodec.encode(sample())).getOrThrow())

    private fun err(text: String) = (BackupCodec.decode(text).exceptionOrNull() as BackupDecodeException).error

    @Test fun decode_truncatedJson_corrupt() = assertEquals(ImportError.CORRUPT, err(BackupCodec.encode(sample()).dropLast(20)))
    @Test fun decode_otherApp_notABackup() =
        assertEquals(ImportError.NOT_A_BACKUP, err(BackupCodec.encode(sample().copy(app = "evil"))))
    @Test fun decode_version2_newerVersion() =
        assertEquals(ImportError.NEWER_VERSION, err(BackupCodec.encode(sample().copy(schemaVersion = 2))))
    @Test fun decode_impossibleValues_corrupt() {
        val bad = sample().copy(entries = listOf(LogEntry(timestamp = 1, offeredCount = 2, eatenCount = 9)))
        assertEquals(ImportError.CORRUPT, err(BackupCodec.encode(bad)))
        val badPet = sample().copy(pet = Pet(id = 5))
        assertEquals(ImportError.CORRUPT, err(BackupCodec.encode(badPet)))
        val danglingFeeder = sample().copy(entries = listOf(LogEntry(timestamp = 1, feederTypeId = 99, offeredCount = 1)))
        assertEquals(ImportError.CORRUPT, err(BackupCodec.encode(danglingFeeder)))
    }

    @Test fun import_corruptFile_leavesExistingDataUntouched() = runTest {
        seed(3)
        val res = backup.import(ByteArrayInputStream("{garbage".toByteArray()))
        assertEquals(ImportResult.Failure(ImportError.CORRUPT), res)
        assertEquals(3, r.entries.getAll().size)
    }

    @Test fun import_tooLarge_rejectedWithoutReadingAll() = runTest {
        seed(1)
        val huge = object : InputStream() {
            var left = MAX_BACKUP_BYTES + 10
            override fun read(): Int = if (left-- > 0) 'a'.code else -1
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (left <= 0) return -1
                val n = minOf(len.toLong(), left).toInt(); left -= n; b.fill('a'.code.toByte(), off, off + n); return n
            }
        }
        assertEquals(ImportResult.Failure(ImportError.TOO_LARGE), backup.import(huge))
        assertEquals(1, r.entries.getAll().size)
    }

    @Test fun import_ignoresPhotoPathFromFile() = runTest {
        val evil = sample().copy(pet = Pet(name = "x", photoPath = "/data/data/other.app/secret"))
        backup.import(ByteArrayInputStream(BackupCodec.encode(evil).toByteArray()))
        assertEquals(null, r.pet.get()!!.photoPath)
    }

    @Test fun exportThenImportIntoEmptyDb_restoresEverything() = runTest {
        backup.import(ByteArrayInputStream(BackupCodec.encode(sample()).toByteArray()))
        File(filesDir, PET_PHOTO_FILE).writeBytes(byteArrayOf(1, 2, 3))
        db.petDao().upsert(r.pet.get()!!.copy(photoPath = File(filesDir, PET_PHOTO_FILE).absolutePath))
        val out = ByteArrayOutputStream(); backup.export(out)

        val db2 = memoryDb()
        val res = BackupRepository(db2, filesDir).import(ByteArrayInputStream(out.toByteArray()))
        assertEquals(ImportResult.Success(1), res)
        assertEquals(sample().entries, db2.logEntryDao().getAll())
        assertEquals(sample().feederTypes, db2.feederTypeDao().getAll())
        assertEquals(sample().supplies, db2.supplyDao().getAll())
        assertEquals("doidoi", db2.petDao().get()!!.name)
        assertTrue(File(filesDir, PET_PHOTO_FILE).readBytes().contentEquals(byteArrayOf(1, 2, 3)))
        db2.close()
    }

    @Test fun csv_quotesCommasQuotesNewlines() {
        val csv = CsvExporter.toCsv(sample().entries, mapOf(1L to "蟋蟀"), ZONE)
        assertTrue(csv.contains("\"他说\"\"好\"\", 然后\n睡了\""))
        val rows = parseCsv(csv.removePrefix("﻿"))
        assertEquals(2, rows.size)
        rows.forEach { assertEquals(14, it.size) }
        assertEquals("他说\"好\", 然后\n睡了", rows[1][13])
        assertEquals("2", rows[1][5])
    }

    @Test fun csv_startsWithBom_usesCrlf() {
        val csv = CsvExporter.toCsv(emptyList(), emptyMap(), ZONE)
        assertTrue(csv.startsWith("﻿date,"))
        assertTrue(csv.endsWith("\r\n"))
    }

    @Test fun csv_neutralisesFormulaInjection() {
        assertEquals("'=HYPERLINK(1)", CsvExporter.field("=HYPERLINK(1)"))
        assertEquals("'@SUM(A1)", CsvExporter.field("@SUM(A1)"))
        assertEquals("-5", CsvExporter.field("-5"))
        assertFalse(CsvExporter.field("+cmd").startsWith("+"))
    }

    /** Minimal RFC 4180 parser for the test. */
    private fun parseCsv(s: String): List<List<String>> {
        val rows = mutableListOf<List<String>>(); var row = mutableListOf<String>(); val f = StringBuilder()
        var i = 0; var q = false
        while (i < s.length) {
            val c = s[i]
            if (q) {
                if (c == '"') { if (i + 1 < s.length && s[i + 1] == '"') { f.append('"'); i++ } else q = false } else f.append(c)
            } else when (c) {
                '"' -> q = true
                ',' -> { row.add(f.toString()); f.clear() }
                '\r' -> {}
                '\n' -> { row.add(f.toString()); f.clear(); rows.add(row); row = mutableListOf() }
                else -> f.append(c)
            }
            i++
        }
        return rows
    }
}
