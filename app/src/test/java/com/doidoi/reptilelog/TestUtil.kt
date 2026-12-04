package com.doidoi.reptilelog

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.doidoi.reptilelog.data.ReptileRepository
import com.doidoi.reptilelog.data.db.LogEntry
import com.doidoi.reptilelog.data.db.Pet
import com.doidoi.reptilelog.data.db.ReptileDatabase
import java.time.LocalDateTime
import java.time.ZoneId

val ZONE: ZoneId = ZoneId.of("Asia/Shanghai")

fun ts(y: Int, mo: Int, d: Int, h: Int = 12, mi: Int = 0, zone: ZoneId = ZONE): Long =
    LocalDateTime.of(y, mo, d, h, mi).atZone(zone).toInstant().toEpochMilli()

fun entry(timestamp: Long, id: Long = 0, offered: Int? = null, eaten: Int? = null) =
    LogEntry(id = id, timestamp = timestamp, offeredCount = offered, eatenCount = eaten)

fun memoryDb(): ReptileDatabase =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), ReptileDatabase::class.java)
        .allowMainThreadQueries()
        .build()

fun repo(db: ReptileDatabase) =
    ReptileRepository(db, listOf("蟋蟀", "杜比亚", "面包虫", "大麦虫"), Pet(name = "doidoi", species = "豹纹守宫"))
