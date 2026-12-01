package com.speedreader.app.presentation.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.speedreader.app.domain.rsvp.ReadingTimeEstimate
import com.speedreader.app.domain.rsvp.ReadingTimeEstimator
import com.speedreader.app.presentation.theme.AppElevation
import com.speedreader.app.presentation.theme.AppSpacing

@Composable
internal fun rememberPlaybackChrome(isPlaying: Boolean): MutableState<Boolean> =
    remember(isPlaying) { mutableStateOf(!isPlaying) }

@Composable
internal fun ReaderChrome(
    controlsVisible: Boolean,
    onCanvasTap: () -> Unit,
    topBar: @Composable () -> Unit,
    dock: @Composable () -> Unit,
    keepStagePosition: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val latestCanvasTap by rememberUpdatedState(onCanvasTap)
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .pointerInput(Unit) { detectTapGestures(onTap = { latestCanvasTap() }) }
    ) {
        val maxDockHeight = maxHeight * 0.52f
        Column(Modifier.fillMaxSize()) {
            ReaderChromeBar(controlsVisible, keepStagePosition, topBar)
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).clipToBounds().semantics {
                    onClick(if (controlsVisible) "Denetimleri gizle" else "Denetimleri göster") {
                        latestCanvasTap()
                        true
                    }
                },
                content = content
            )
            ReaderChromeBar(controlsVisible, keepStagePosition) {
                Box(Modifier.heightIn(max = maxDockHeight)) { dock() }
            }
        }
    }
}

@Composable
private fun ReaderChromeBar(
    visible: Boolean,
    keepStagePosition: Boolean,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    var lastVisibleHeight by remember { mutableIntStateOf(0) }
    val reservation = if (keepStagePosition) {
        Modifier.heightIn(min = with(density) { lastVisibleHeight.toDp() })
    } else Modifier
    Box(Modifier.fillMaxWidth().then(reservation), contentAlignment = Alignment.Center) {
        AnimatedVisibility(visible, enter = fadeIn(tween(160)), exit = fadeOut(tween(220))) {
            val measurement = if (keepStagePosition) {
                Modifier.onSizeChanged { lastVisibleHeight = it.height }
            } else Modifier
            Box(measurement) { content() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderTopBar(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            ReaderIconButton(Icons.AutoMirrored.Filled.ArrowBack, "Geri", onBack)
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        windowInsets = WindowInsets(0)
    )
}

@Composable
internal fun ReaderDock(
    actions: @Composable () -> Unit,
    details: @Composable ColumnScope.() -> Unit
) {
    Box(
        Modifier.fillMaxWidth().padding(horizontal = AppSpacing.md).padding(bottom = AppSpacing.sm),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = AppElevation.dock
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs)) {
                // Allow the readouts to scroll in short windows; keep the transport within reach.
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), content = details)
                actions()
            }
        }
    }
}

@Composable
internal fun ReaderDockMetrics(
    wpm: Int,
    estimate: ReadingTimeEstimate?,
    progress: Float,
    pageLabel: String,
    onSpeedClick: (() -> Unit)? = null
) {
    val remaining = when {
        estimate == null -> "—"
        estimate.remainingWords == 0 -> "Tamamlandı"
        else -> ReadingTimeEstimator.formatDuration(estimate.remainingMinutes)
    }
    val remainingLabel = estimate?.completionTime?.let { "Bitiş ~$it" } ?: "Kalan süre"

    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = AppSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onSpeedClick == null) {
            DockMetric("$wpm", "WPM", Modifier.weight(1f))
        } else {
            Surface(
                onClick = onSpeedClick,
                modifier = Modifier.weight(1f).heightIn(min = AppSpacing.touchTarget)
                    .semantics { contentDescription = "Okuma hızı" },
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                DockMetric("$wpm", "WPM")
            }
        }
        DockMetric(remaining, remainingLabel, Modifier.weight(1.35f))
        DockMetric("%${(progress.coerceIn(0f, 1f) * 100).toInt()}", pageLabel, Modifier.weight(1.15f))
    }
}

@Composable
private fun DockMetric(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(vertical = AppSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun ReaderPositionControls(
    previousIcon: ImageVector,
    previousLabel: String,
    onPrevious: () -> Unit,
    nextIcon: ImageVector,
    nextLabel: String,
    onNext: () -> Unit,
    enabled: Boolean = true,
    progress: @Composable () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ReaderIconButton(previousIcon, previousLabel, onPrevious, enabled)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { progress() }
        ReaderIconButton(nextIcon, nextLabel, onNext, enabled)
    }
}

@Composable
internal fun ReaderPlaybackControls(
    isPlaying: Boolean,
    onPlayPause: () -> Unit,
    onSpeedChange: (Int) -> Unit,
    previousIcon: ImageVector,
    previousLabel: String,
    onPrevious: () -> Unit,
    nextIcon: ImageVector,
    nextLabel: String,
    onNext: () -> Unit,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        ReaderIconButton(Icons.Filled.Remove, "Hızı azalt", { onSpeedChange(-10) })
        ReaderIconButton(previousIcon, previousLabel, onPrevious, enabled)
        FilledIconButton(onClick = onPlayPause, enabled = enabled, modifier = Modifier.size(56.dp)) {
            Icon(
                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                modifier = Modifier.size(30.dp)
            )
        }
        ReaderIconButton(nextIcon, nextLabel, onNext, enabled)
        ReaderIconButton(Icons.Filled.Add, "Hızı artır", { onSpeedChange(10) })
    }
}

@Composable
internal fun ReaderIconButton(icon: ImageVector, label: String, onClick: () -> Unit, enabled: Boolean = true) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(AppSpacing.touchTarget)) {
        Icon(icon, contentDescription = label)
    }
}
