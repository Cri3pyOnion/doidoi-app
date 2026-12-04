package com.doidoi.reptilelog.data.db

import kotlinx.serialization.Serializable

@Serializable
enum class ShedStatus { NONE, PRE_SHED, COMPLETE, STUCK }

@Serializable
enum class PoopStatus { NONE, NORMAL, ABNORMAL }

@Serializable
enum class NoteTag { APPETITE_GOOD, APPETITE_POOR, PUSHED_HIDE, ACTIVE, HIDING }

@Serializable
enum class Sex { UNKNOWN, MALE, FEMALE }
