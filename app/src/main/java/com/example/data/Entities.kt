package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val colorHex: Long = 0xFFFFFFFFL,
    val isPinned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "saved_clips")
data class SavedClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val filePath: String,
    val mimeType: String = "image/png",
    val width: Int = 0,
    val height: Int = 0,
    val isPinnedOnHome: Boolean = false,
    val pinOffsetX: Float = 0.08f,
    val pinOffsetY: Float = 0.25f,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "panel_shortcuts")
data class PanelShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val itemKey: String,
    val label: String,
    val category: String, // "TOOL", "BUILTIN", "APP"
    val packageName: String? = null,
    val isEnabled: Boolean = true,
    val sortOrder: Int = 0,
)

@Entity(tableName = "calendar_events")
data class CalendarEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dateIso: String, // yyyy-MM-dd
    val timeLabel: String = "All day",
    val details: String = "",
    val colorHex: Long = 0xFF00B5C8L,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "phrases")
data class PhraseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val english: String,
    val gujarati: String,
    val transliteration: String,
    val category: String,
    val isFavorite: Boolean = false,
)
