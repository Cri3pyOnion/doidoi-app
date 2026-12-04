package com.doidoi.reptilelog.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "log_entry", indices = [Index("timestamp")])
data class LogEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val feederTypeId: Long? = null,
    val offeredCount: Int? = null,
    val eatenCount: Int? = null,
    val calcium: Boolean = false,
    val vitamin: Boolean = false,
    val shed: ShedStatus = ShedStatus.NONE,
    val poop: PoopStatus = PoopStatus.NONE,
    val temperatureC: Double? = null,
    val humidityPct: Int? = null,
    val tags: Set<NoteTag> = emptySet(),
    val note: String = "",
)

@Serializable
@Entity(tableName = "feeder_type")
data class FeederType(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val archived: Boolean = false,
)

@Serializable
@Entity(tableName = "supply_item")
data class SupplyItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val quantity: Int,
    val unit: String,
    val lowThreshold: Int? = null,
    val note: String = "",
    val updatedAt: Long,
)

@Serializable
@Entity(tableName = "pet")
data class Pet(
    @PrimaryKey val id: Long = 1,
    val name: String = "",
    val species: String = "",
    val sex: Sex = Sex.UNKNOWN,
    val hatchEpochDay: Long? = null,
    val acquiredEpochDay: Long? = null,
    val photoPath: String? = null,
    val note: String = "",
)
