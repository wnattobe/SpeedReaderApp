package com.speedreader.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey
    val uriString: String,
    val title: String,
    val format: String,
    val lastReadPosition: Int,
    val totalWords: Int,
    val progressPercent: Int,
    val lastPdfPage: Int = 0,
    val totalPdfPages: Int = 0
)
