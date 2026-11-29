package com.speedreader.app.domain.model

data class PdfWordGeometry(
    val text: String,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val lineIndex: Int,
    val wordIndex: Int
)

data class PdfLineGeometry(
    val words: List<PdfWordGeometry>,
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val lineIndex: Int
)

data class PdfPageGeometry(
    val lines: List<PdfLineGeometry>,
    val pageWidth: Float,
    val pageHeight: Float,
    val rotation: Int
)
