package com.speedreader.app.domain.rsvp

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards the persisted RSVP focus-letter palette (names are stored in DataStore). */
class RsvpAccentColorsTest {

    @Test
    fun everyNameResolvesToADistinctColor() {
        val colors = RsvpAccentColors.names.map { RsvpAccentColors.resolve(it) }
        assertEquals(RsvpAccentColors.names.size, colors.size)
        assertEquals(colors.size, colors.toSet().size)
    }

    @Test
    fun defaultKeepsTheClassicFocusLetterRed() {
        assertEquals("Kırmızı", RsvpAccentColors.DEFAULT)
        assertEquals(Color(0xFFFF5252), RsvpAccentColors.resolve(RsvpAccentColors.DEFAULT))
    }

    @Test
    fun unknownStoredValuesFallBackToTheDefault() {
        assertEquals("Kırmızı", RsvpAccentColors.normalize("Bilinmeyen"))
        assertEquals("Kırmızı", RsvpAccentColors.normalize(""))
        assertEquals("Yeşil", RsvpAccentColors.normalize("Yeşil"))
        assertEquals(RsvpAccentColors.resolve("Kırmızı"), RsvpAccentColors.resolve("Bilinmeyen"))
    }

    @Test
    fun namesAreNonBlankAndUnique() {
        assertTrue(RsvpAccentColors.names.all { it.isNotBlank() })
        assertEquals(RsvpAccentColors.names.size, RsvpAccentColors.names.toSet().size)
    }
}
