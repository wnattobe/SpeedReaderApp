package com.speedreader.app.presentation.reader

import androidx.compose.ui.geometry.Rect

object PdfCoordinateTransformer {

    fun transform(
        pdfX: Float,
        pdfY: Float,
        pdfWidth: Float,
        pdfHeight: Float,
        pdfPageWidth: Float,
        pdfPageHeight: Float,
        bitmapWidth: Int,
        bitmapHeight: Int,
        containerWidth: Int,
        containerHeight: Int,
        zoomScale: Float,
        panOffsetX: Float,
        panOffsetY: Float,
        rotation: Int
    ): Rect {
        if (pdfPageWidth <= 0 || pdfPageHeight <= 0 || containerWidth <= 0 || containerHeight <= 0) {
            return Rect(0f, 0f, 0f, 0f)
        }

        // 1. Convert PDF coords to Bitmap coords (0..bitmapWidth, 0..bitmapHeight)
        // Note: PDFBox Y is from top to bottom (because we use yDirAdj and PDFTextStripper normalizes it)
        val bitmapScaleX = bitmapWidth.toFloat() / pdfPageWidth
        val bitmapScaleY = bitmapHeight.toFloat() / pdfPageHeight
        
        val bx = pdfX * bitmapScaleX
        val by = pdfY * bitmapScaleY
        val bw = pdfWidth * bitmapScaleX
        val bh = pdfHeight * bitmapScaleY

        // 2. Calculate ContentScale.Fit logic to find image boundaries inside the container
        val scaleX = containerWidth.toFloat() / bitmapWidth.toFloat()
        val scaleY = containerHeight.toFloat() / bitmapHeight.toFloat()
        val fitScale = minOf(scaleX, scaleY)
        
        val displayedWidth = bitmapWidth * fitScale
        val displayedHeight = bitmapHeight * fitScale
        
        // Image is centered in the container
        val imageLeftInContainer = (containerWidth - displayedWidth) / 2f
        val imageTopInContainer = (containerHeight - displayedHeight) / 2f
        
        // 3. Convert to container space
        val cx = imageLeftInContainer + (bx * fitScale)
        val cy = imageTopInContainer + (by * fitScale)
        val cw = bw * fitScale
        val ch = bh * fitScale

        // 4. Apply user Zoom and Pan
        // GraphicsLayer scales around the center of the container
        val pivotX = containerWidth / 2f
        val pivotY = containerHeight / 2f
        
        val zx = pivotX + (cx - pivotX) * zoomScale + panOffsetX
        val zy = pivotY + (cy - pivotY) * zoomScale + panOffsetY
        val zw = cw * zoomScale
        val zh = ch * zoomScale

        return Rect(zx, zy, zx + zw, zy + zh)
    }
}
