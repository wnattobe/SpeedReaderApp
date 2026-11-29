package com.speedreader.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reading_sessions")
data class ReadingSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val bookUri: String,
    val bookTitle: String,
    val documentType: String, // PDF, EPUB
    val readingMode: String, // RSVP, Line, EyeGuide
    val startTimestamp: Long,
    val endTimestamp: Long,
    val activeDurationMs: Long,
    val wordsRead: Int,
    val startWordIndex: Int,
    val endWordIndex: Int,
    val effectiveWpm: Int,
    val completed: Boolean
)
