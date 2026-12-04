package com.doidoi.reptilelog.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface LogEntryDao {
    @Upsert suspend fun upsert(e: LogEntry): Long
    @Delete suspend fun delete(e: LogEntry)
    @Query("SELECT * FROM log_entry WHERE id = :id") suspend fun byId(id: Long): LogEntry?

    @Query("SELECT * FROM log_entry WHERE timestamp >= :startMillis AND timestamp < :endMillisExclusive ORDER BY timestamp DESC")
    fun observeBetween(startMillis: Long, endMillisExclusive: Long): Flow<List<LogEntry>>

    @Query("SELECT * FROM log_entry ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<LogEntry>>

    @Query("SELECT * FROM log_entry ORDER BY timestamp DESC") fun observeAll(): Flow<List<LogEntry>>
    @Query("SELECT * FROM log_entry ORDER BY timestamp DESC") suspend fun getAll(): List<LogEntry>
    @Query("SELECT COUNT(*) FROM log_entry WHERE feederTypeId = :feederId") suspend fun countForFeeder(feederId: Long): Int
    @Insert suspend fun insertAll(list: List<LogEntry>)
    @Query("DELETE FROM log_entry") suspend fun deleteAll()
}

@Dao
interface FeederTypeDao {
    @Query("SELECT * FROM feeder_type WHERE archived = 0 ORDER BY id") fun observeActive(): Flow<List<FeederType>>
    @Query("SELECT * FROM feeder_type ORDER BY id") fun observeAll(): Flow<List<FeederType>>
    @Query("SELECT * FROM feeder_type ORDER BY id") suspend fun getAll(): List<FeederType>
    @Upsert suspend fun upsert(f: FeederType): Long
    @Query("SELECT COUNT(*) FROM feeder_type") suspend fun count(): Int
    @Delete suspend fun delete(f: FeederType)
    @Insert suspend fun insertAll(list: List<FeederType>)
    @Query("DELETE FROM feeder_type") suspend fun deleteAll()
}

@Dao
interface SupplyDao {
    @Query("SELECT * FROM supply_item ORDER BY name") fun observeAll(): Flow<List<SupplyItem>>
    @Query("SELECT * FROM supply_item ORDER BY name") suspend fun getAll(): List<SupplyItem>
    @Upsert suspend fun upsert(s: SupplyItem): Long
    @Delete suspend fun delete(s: SupplyItem)
    @Insert suspend fun insertAll(list: List<SupplyItem>)
    @Query("DELETE FROM supply_item") suspend fun deleteAll()
}

@Dao
interface PetDao {
    @Query("SELECT * FROM pet WHERE id = 1") fun observe(): Flow<Pet?>
    @Query("SELECT * FROM pet WHERE id = 1") suspend fun get(): Pet?
    @Upsert suspend fun upsert(p: Pet)
    @Query("DELETE FROM pet") suspend fun deleteAll()
}
