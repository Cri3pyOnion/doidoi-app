package com.doidoi.reptilelog.data.db

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun tagsToString(tags: Set<NoteTag>): String = tags.sortedBy { it.ordinal }.joinToString(",") { it.name }

    @TypeConverter
    fun stringToTags(s: String): Set<NoteTag> =
        if (s.isBlank()) emptySet()
        else s.split(",").mapNotNull { n -> NoteTag.entries.firstOrNull { it.name == n.trim() } }.toSet()
}
