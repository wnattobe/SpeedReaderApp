package com.speedreader.app.presentation.theme

import com.speedreader.app.domain.rsvp.RsvpAccentColors
import org.junit.Assert.assertTrue
import org.junit.Test

class ReaderContrastTest {
    private val schemes = AppTheme.entries.map { it.name to appColorScheme(it) } +
        ("SYSTEM dark" to appColorScheme(AppTheme.SYSTEM, darkTheme = true))

    @Test
    fun orpAndFixationMarkerKeepAtLeastSevenToOneContrastOnTheStageAndCanvas() {
        for ((theme, colors) in schemes) {
            for (name in RsvpAccentColors.names) {
                val accent = rsvpFocusColor(name, colors)
                assertTrue("$theme / $name against the stage", accent.contrastAgainst(colors.surface) >= 7f)
                assertTrue("$theme / $name against the canvas", accent.contrastAgainst(colors.background) >= 7f)
            }
        }
    }

    @Test
    fun stageInkStaysLegibleInEveryTheme() {
        for ((theme, colors) in schemes) {
            assertTrue("$theme stage ink", colors.onSurface.contrastAgainst(colors.surface) >= 7f)
            assertTrue("$theme canvas ink", colors.onSurface.contrastAgainst(colors.background) >= 7f)
        }
    }
}
