package com.speedreader.app.presentation.reader

import android.graphics.Rect
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReaderChromeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun startingPlaybackHidesChromeAndOneCanvasTapRestoresItWithoutMovingTheStage() {
        var isPlaying by mutableStateOf(false)
        compose.setContent {
            var controlsVisible by rememberPlaybackChrome(isPlaying)
            ReaderChrome(
                controlsVisible = controlsVisible,
                onCanvasTap = { controlsVisible = !controlsVisible },
                keepStagePosition = true,
                topBar = { Text("Chapter") },
                dock = { Button(onClick = { isPlaying = true }) { Text("Play") } }
            ) {
                Box(Modifier.fillMaxSize().testTag("stage"))
            }
        }

        val stage = compose.onNodeWithTag("stage")
        val originalBounds = stage.fetchSemanticsNode().boundsInRoot
        compose.onNodeWithText("Play").performClick()
        compose.onNodeWithText("Chapter").assertDoesNotExist()
        compose.onNodeWithText("Play").assertDoesNotExist()
        assertEquals(originalBounds, stage.fetchSemanticsNode().boundsInRoot)

        stage.performTouchInput { click() }
        compose.onNodeWithText("Chapter").assertIsDisplayed()
        compose.onNodeWithText("Play").assertIsDisplayed()
        assertEquals(originalBounds, stage.fetchSemanticsNode().boundsInRoot)
        compose.runOnIdle { assertTrue(isPlaying) }
    }

    @Test
    fun firstTapOnTheSeekSliderMovesThePositionWithoutHidingChrome() {
        var progress by mutableFloatStateOf(0f)
        var controlsVisible by mutableStateOf(true)
        compose.setContent {
            ReaderChrome(
                controlsVisible = controlsVisible,
                onCanvasTap = { controlsVisible = !controlsVisible },
                topBar = { Text("Chapter") },
                dock = {
                    Slider(
                        value = progress,
                        onValueChange = { progress = it },
                        modifier = Modifier.fillMaxWidth().testTag("seek")
                    )
                }
            ) {}
        }

        compose.onNodeWithTag("seek").performTouchInput { click(center) }
        compose.runOnIdle {
            assertEquals(0.5f, progress, 0.05f)
            assertTrue(controlsVisible)
        }
    }

    @Test
    fun lastReadingModeCanBeReachedAndSelectedWithLargeText() {
        var selectedMode: String? = null
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                ReaderModeSheet(onDismiss = {}, onModeSelected = { selectedMode = it })
            }
        }

        compose.onNodeWithText("Hareketli Okuma Rehberi")
            .performScrollTo().assertIsDisplayed().performTouchInput { click() }
        compose.runOnIdle { assertEquals("Guide", selectedMode) }
    }

    @Test
    fun lastSettingsControlStaysAboveSystemNavigation() {
        compose.setContent {
            ReaderSettingsSheet("Okuma ayarları", onDismiss = {}) {
                Spacer(Modifier.height(1000.dp))
                Button(onClick = {}) { Text("Son seçenek") }
            }
        }

        val control = compose.onNodeWithText("Son seçenek").performScrollTo().assertIsDisplayed()
        val controlBottom = control.fetchSemanticsNode().boundsInWindow.bottom
        val visibleFrame = Rect()
        compose.runOnIdle { compose.activity.window.decorView.getWindowVisibleDisplayFrame(visibleFrame) }
        assertTrue(
            "The last control ends at $controlBottom; system navigation starts at ${visibleFrame.bottom}",
            controlBottom <= visibleFrame.bottom
        )
    }
}
