package com.doidoi.reptilelog.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [LogEntry::class, FeederType::class, SupplyItem::class, Pet::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ReptileDatabase : RoomDatabase() {
    abstract fun logEntryDao(): LogEntryDao
    abstract fun feederTypeDao(): FeederTypeDao
    abstract fun supplyDao(): SupplyDao
    abstract fun petDao(): PetDao

    companion object {
        const val FILE_NAME = "reptile_log.db"
        fun build(context: Context): ReptileDatabase =
            Room.databaseBuilder(context.applicationContext, ReptileDatabase::class.java, FILE_NAME).build()
    }
}
