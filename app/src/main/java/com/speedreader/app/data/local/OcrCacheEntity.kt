package com.speedreader.app.data.local

import androidx.room.Entity

@Entity(
    tableName = "ocr_cache",
    primaryKeys = ["bookUri", "pageNumber", "sourceFingerprint"]
)
data class OcrCacheEntity(
    val bookUri: String,
    val pageNumber: Int,
    val sourceFingerprint: String,
    val extractedText: String
)
