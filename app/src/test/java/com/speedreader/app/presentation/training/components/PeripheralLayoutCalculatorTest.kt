package com.speedreader.app.presentation.training.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PeripheralLayoutCalculatorTest {

    // A mock text measurer that returns a deterministic size:
    // width: (length of text) * (font size / 2)
    // height: font size
    private val mockMeasurer: (String, Float) -> Pair<Float, Float> = { text, sizeSp ->
        Pair(text.length * (sizeSp / 2f), sizeSp)
    }

    @Test
    fun `calculate - perfectly fits 9 words on normal screen`() {
        val availableWidth = 480f
        val availableHeight = 400f
        val contentLeft = 0f
        val contentTop = 0f
        
        val result = PeripheralLayoutCalculator.calculate(
            availableWidth = availableWidth,
            availableHeight = availableHeight,
            contentLeft = contentLeft,
            contentTop = contentTop,
            leftWords = listOf("a", "b", "c", "d"),
            centerWord = "merkez", // length 6
            rightWords = listOf("e", "f", "g", "h"),
            initialFontSizeSp = 32f,
            density = 1f,
            measureTextSize = mockMeasurer
        )

        // All 9 words should fit
        assertEquals(9, result.effectiveWordCount)
        assertEquals(4, result.leftWords.size)
        assertEquals(4, result.rightWords.size)
        
        // Exact center should be availableWidth / 2 and availableHeight / 2
        assertEquals(240f, result.centerX)
        assertEquals(200f, result.centerY)
        
        // Center word bounding box check
        val centerWidth = 6 * (32f / 2f) // 96
        assertEquals(240f - (96f / 2f), result.centerWord.rect.left)
        assertEquals(240f + (96f / 2f), result.centerWord.rect.right)
        assertEquals(200f - 16f, result.centerWord.rect.top) 
        
        // Ensure everything is strictly single-line
        val allYPositions = (result.leftWords + result.centerWord + result.rightWords).map { it.rect.top }.distinct()
        assertEquals("All words must be on the same Y axis", 1, allYPositions.size)
        assertEquals(200f - 16f, allYPositions.first())
    }

    @Test
    fun `calculate - drops words symmetrically when width is constrained`() {
        val availableWidth = 360f // Narrower screen
        val availableHeight = 400f
        
        // "gerceklestirilebilecek" is 22 chars! Very wide!
        // 22 * (20/2) = 220px just for one word.
        val result = PeripheralLayoutCalculator.calculate(
            availableWidth = availableWidth,
            availableHeight = availableHeight,
            contentLeft = 0f,
            contentTop = 0f,
            leftWords = listOf("kisa", "uzuuuun", "gerceklestirilebilecek", "daha"),
            centerWord = "merkez", // 6 chars -> width 60px min
            rightWords = listOf("diger", "uzuuuun", "karsilastirildiginda", "son"), // 20 chars
            initialFontSizeSp = 32f,
            density = 1f,
            measureTextSize = mockMeasurer
        )
        
        // Definitely cannot fit 9 words. Should drop to 7, 5, or 3.
        assertTrue("Must drop words", result.effectiveWordCount < 9)
        assertEquals("Must be odd number of words (symmetric)", 1, result.effectiveWordCount % 2)
        
        // Center anchor must be strictly preserved
        assertEquals(180f, result.centerX)
        assertEquals(200f, result.centerY)
        
        // Check bounds
        val leftmost = result.leftWords.firstOrNull()?.rect?.left ?: result.centerWord.rect.left
        val rightmost = result.rightWords.lastOrNull()?.rect?.right ?: result.centerWord.rect.right
        
        assertTrue("Leftmost must be >= 0", leftmost >= 0f)
        assertTrue("Rightmost must be <= availableWidth", rightmost <= availableWidth)
    }

    @Test
    fun `calculate - center uses bold measurements even when side word has same text`() {
        val result = PeripheralLayoutCalculator.calculate(
            availableWidth = 400f,
            availableHeight = 240f,
            contentLeft = 0f,
            contentTop = 0f,
            leftWords = listOf("referans", "aynı"),
            centerWord = "aynı",
            rightWords = listOf("değişkenuzunluk", "aynı"),
            initialFontSizeSp = 32f,
            density = 1f,
            measureTextSize = { text, size -> Pair(text.length * size / 2f, size) },
            measureCenterTextSize = { text, size -> Pair(text.length * size / 2f + 8f, size + 2f) }
        )

        assertEquals(200f, result.centerX)
        assertEquals(120f, result.centerY)
        val expectedCenterWidth = 4 * (result.fontSizeSp / 2f) + 8f
        assertEquals(200f - expectedCenterWidth / 2f, result.centerWord.rect.left)
        assertEquals(200f + expectedCenterWidth / 2f, result.centerWord.rect.right)
        assertEquals(120f - (result.fontSizeSp + 2f) / 2f, result.centerWord.rect.top)
        assertTrue(result.leftWords.all { it.word == "aynı" || it.word == "referans" })
        assertTrue(result.rightWords.all { it.word == "aynı" || it.word == "değişkenuzunluk" })
    }

    @Test
    fun `calculate - extreme stress test drops everything except center word`() {
        val availableWidth = 50f // extremely narrow
        val availableHeight = 100f
        
        val result = PeripheralLayoutCalculator.calculate(
            availableWidth = availableWidth,
            availableHeight = availableHeight,
            contentLeft = 0f,
            contentTop = 0f,
            leftWords = listOf("impossible", "to", "fit"),
            centerWord = "center",
            rightWords = listOf("impossible", "to", "fit"),
            initialFontSizeSp = 32f,
            density = 1f,
            measureTextSize = mockMeasurer
        )
        
        // Should drop all left and right words
        assertEquals(0, result.leftWords.size)
        assertEquals(0, result.rightWords.size)
        assertEquals(1, result.effectiveWordCount)
        
        // Should cap at minimum font size (20f)
        assertEquals(20f, result.fontSizeSp)
        
        // Center anchor must be strictly preserved even on overflow
        assertEquals(25f, result.centerX)
        assertEquals(50f, result.centerY)
    }
}
