package com.speedreader.app.domain.model

data class Book(
    val uriString: String,
    val title: String,
    val format: String,
    val lastReadPosition: Int = 0,
    val totalWords: Int = 0,
    val progressPercent: Int = 0,
    val lastPdfPage: Int = 0
) {
    val hasSavedPosition: Boolean
        get() = progressPercent > 0 || lastReadPosition > 0 || lastPdfPage > 1
}
