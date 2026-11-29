package com.speedreader.app.presentation.training

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExerciseSetupLocationTest {
    @Test
    fun `readable section ordinals map to original spine indices`() {
        val sections = listOf(2, 5, 11)

        assertEquals(2, readableEpubSectionAt(sections, 0))
        assertEquals(5, readableEpubSectionAt(sections, 1))
        assertEquals(11, readableEpubSectionAt(sections, 2))
        assertNull(readableEpubSectionAt(sections, 3))
    }
}
