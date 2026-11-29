package com.speedreader.app.presentation.reader

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NormalPageExposureTest {
    @Test
    fun pageMustBeReadLongEnoughAndFullyTraversed() = runTest {
        val atBottom = MutableStateFlow(false)
        val exposure = async { awaitNormalPageExposure(30, 300, atBottom) }
        advanceTimeBy(6_000)
        runCurrent()
        assertFalse(exposure.isCompleted)

        atBottom.value = true
        runCurrent()
        assertTrue(exposure.isCompleted)
    }

    @Test
    fun quicklyLeavingAShortPageDoesNotCompleteAnExposure() = runTest {
        val exposure = async { awaitNormalPageExposure(30, 300, MutableStateFlow(true)) }
        advanceTimeBy(200)
        assertFalse(exposure.isCompleted)
        exposure.cancel()
        advanceTimeBy(6_000)
        assertTrue(exposure.isCancelled)
    }
}
