package com.speedreader.app.presentation.training.components

import androidx.compose.ui.geometry.Rect

data class PositionedWord(
    val word: String,
    val rect: Rect
)

data class PeripheralLayoutResult(
    val leftWords: List<PositionedWord>,
    val centerWord: PositionedWord,
    val rightWords: List<PositionedWord>,
    val fontSizeSp: Float,
    val spacingPx: Float,
    val centerGapPx: Float,
    val effectiveWordCount: Int,
    val centerX: Float,
    val centerY: Float
)

object PeripheralLayoutCalculator {

    /**
     * strict single-line algorithm
     *
     * 1. Check if it fits at current settings
     * 2. Reduce spacing (12 -> 8 -> 6)
     * 3. Reduce center gap (12 -> 8)
     * 4. Reduce font (32 -> 28 -> 24 -> 20)
     * 5. Reduce word count symmetrically (9 -> 7 -> 5 -> 3 -> 1)
     */
    fun calculate(
        availableWidth: Float,
        availableHeight: Float,
        contentLeft: Float,
        contentTop: Float,
        leftWords: List<String>,
        centerWord: String,
        rightWords: List<String>,
        initialFontSizeSp: Float = 32f,
        density: Float, // Required to convert Dp to Px properly
        measureTextSize: (String, Float) -> Pair<Float, Float>, // width, height
        measureCenterTextSize: ((String, Float) -> Pair<Float, Float>)? = null
    ): PeripheralLayoutResult {
        val contentCenterX = contentLeft + (availableWidth / 2f)
        val contentCenterY = contentTop + (availableHeight / 2f)

        val fontSizes = listOf(initialFontSizeSp, 28f, 24f, 20f).filter { it >= 20f }.distinct()
        
        // Settings: Pair(spacingDp, centerGapDp)
        // 12dp spacing / 16dp gap -> 10dp spacing / 14dp gap
        val spacingSettings = listOf(
            Pair(12f, 16f),
            Pair(10f, 14f)
        )
        
        val totalWordsCount = leftWords.size + 1 + rightWords.size
        
        // We can only drop symmetrically. If left and right sizes don't match exactly, 
        // we take the min side to determine how many symmetric pairs we have.
        val maxPairs = minOf(leftWords.size, rightWords.size)
        val possibleWordCounts = mutableListOf<Int>()
        for (i in maxPairs downTo 0) {
            possibleWordCounts.add(i * 2 + 1)
        }

        // Search for the best fit
        for (wordCount in possibleWordCounts) {
            val pairsToKeep = (wordCount - 1) / 2
            // Slice from the inner-most outwards
            // e.g. if leftWords is [L1, L2, L3, L4] and we need 2 pairs, we keep [L3, L4]
            val currentLeft = leftWords.takeLast(pairsToKeep)
            // e.g. rightWords is [R1, R2, R3, R4], we keep [R1, R2]
            val currentRight = rightWords.take(pairsToKeep)
            
            for (fontSize in fontSizes) {
                for (setting in spacingSettings) {
                    val spacingPx = setting.first * density
                    val centerGapPx = setting.second * density
                    
                    val result = tryLayoutSingleLine(
                        contentCenterX = contentCenterX,
                        contentCenterY = contentCenterY,
                        leftWords = currentLeft,
                        centerWord = centerWord,
                        rightWords = currentRight,
                        fontSizeSp = fontSize,
                        spacingPx = spacingPx,
                        centerGapPx = centerGapPx,
                        availableWidth = availableWidth,
                        measureTextSize = measureTextSize,
                        measureCenterTextSize = measureCenterTextSize ?: measureTextSize
                    )
                    
                    if (result != null) {
                        return result
                    }
                }
            }
        }
        
        // If absolutely nothing fits (e.g. availableWidth is 10px), return the minimum possible fallback (1 word, min settings)
        val minFont = 20f
        val minGapPx = 14f * density
        val minSpacingPx = 10f * density
        
        // Just return the center word forced to fit as best as it can
        return tryLayoutSingleLine(
            contentCenterX = contentCenterX,
            contentCenterY = contentCenterY,
            leftWords = emptyList(),
            centerWord = centerWord,
            rightWords = emptyList(),
            fontSizeSp = minFont,
            spacingPx = minSpacingPx,
            centerGapPx = minGapPx,
            availableWidth = availableWidth,
            measureTextSize = measureTextSize,
            measureCenterTextSize = measureCenterTextSize ?: measureTextSize,
            ignoreBounds = true
        )!!
    }

    private fun tryLayoutSingleLine(
        contentCenterX: Float,
        contentCenterY: Float,
        leftWords: List<String>,
        centerWord: String,
        rightWords: List<String>,
        fontSizeSp: Float,
        spacingPx: Float,
        centerGapPx: Float,
        availableWidth: Float,
        measureTextSize: (String, Float) -> Pair<Float, Float>,
        measureCenterTextSize: (String, Float) -> Pair<Float, Float>,
        ignoreBounds: Boolean = false
    ): PeripheralLayoutResult? {
        val centerSize = measureCenterTextSize(centerWord, fontSizeSp)
        val centerRect = Rect(
            left = contentCenterX - (centerSize.first / 2f),
            top = contentCenterY - (centerSize.second / 2f),
            right = contentCenterX + (centerSize.first / 2f),
            bottom = contentCenterY + (centerSize.second / 2f)
        )
        
        val positionedLeft = mutableListOf<PositionedWord>()
        var currentRightEdge = centerRect.left - centerGapPx
        
        // Left words are placed from right-to-left
        for (i in leftWords.indices.reversed()) {
            val word = leftWords[i]
            val size = measureTextSize(word, fontSizeSp)
            val leftEdge = currentRightEdge - size.first
            positionedLeft.add(0, PositionedWord(
                word = word,
                rect = Rect(
                    left = leftEdge,
                    top = contentCenterY - (size.second / 2f),
                    right = currentRightEdge,
                    bottom = contentCenterY + (size.second / 2f)
                )
            ))
            currentRightEdge = leftEdge - spacingPx
        }
        
        val positionedRight = mutableListOf<PositionedWord>()
        var currentLeftEdge = centerRect.right + centerGapPx
        
        // Right words are placed from left-to-right
        for (word in rightWords) {
            val size = measureTextSize(word, fontSizeSp)
            val rightEdge = currentLeftEdge + size.first
            positionedRight.add(PositionedWord(
                word = word,
                rect = Rect(
                    left = currentLeftEdge,
                    top = contentCenterY - (size.second / 2f),
                    right = rightEdge,
                    bottom = contentCenterY + (size.second / 2f)
                )
            ))
            currentLeftEdge = rightEdge + spacingPx
        }
        
        // Check bounds
        val leftmost = positionedLeft.firstOrNull()?.rect?.left ?: centerRect.left
        val rightmost = positionedRight.lastOrNull()?.rect?.right ?: centerRect.right
        
        if (!ignoreBounds && (leftmost < 0 || rightmost > availableWidth)) {
            return null // Does not fit
        }
        
        return PeripheralLayoutResult(
            leftWords = positionedLeft,
            centerWord = PositionedWord(centerWord, centerRect),
            rightWords = positionedRight,
            fontSizeSp = fontSizeSp,
            spacingPx = spacingPx,
            centerGapPx = centerGapPx,
            effectiveWordCount = positionedLeft.size + 1 + positionedRight.size,
            centerX = contentCenterX,
            centerY = contentCenterY
        )
    }
}
