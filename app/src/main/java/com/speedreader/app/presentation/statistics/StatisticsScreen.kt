package com.speedreader.app.presentation.statistics

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.speedreader.app.presentation.components.EmptyStateView
import com.speedreader.app.presentation.components.FilterChipRow
import com.speedreader.app.presentation.components.SectionHeader
import com.speedreader.app.presentation.theme.AppElevation
import com.speedreader.app.presentation.theme.AppSpacing

private data class ModeStats(val mode: String, val totalTimeMs: Long, val effectiveWpm: Int)

private val timeFilterLabels = mapOf(
    TimeFilter.TODAY to "Bugün",
    TimeFilter.LAST_7_DAYS to "Son 7 Gün",
    TimeFilter.LAST_30_DAYS to "Son 30 Gün",
    TimeFilter.ALL_TIME to "Tüm Zamanlar"
)

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return when {
        hours > 0 -> "$hours sa $minutes dk"
        minutes > 0 -> "$minutes dk $seconds sn"
        else -> "$seconds sn"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    navController: NavController,
    viewModel: StatisticsViewModel = hiltViewModel()
) {
    val timeFilter by viewModel.timeFilter.collectAsState()
    val sessions by viewModel.filteredSessions.collectAsState()
    val totalTimeMs by viewModel.totalTimeMs.collectAsState()
    val totalWords by viewModel.totalWords.collectAsState()
    val streakData by viewModel.streakData.collectAsState()
    var showResetMenu by remember { mutableStateOf(false) }
    var resetTarget by remember { mutableStateOf<TimeFilter?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Okuma istatistikleri",
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    IconButton(onClick = { showResetMenu = true }) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Seçenekler")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            FilterChipRow(
                categories = timeFilterLabels.values.toList(),
                selectedCategory = timeFilterLabels.getValue(timeFilter),
                onCategorySelected = { label ->
                    viewModel.setTimeFilter(timeFilterLabels.entries.first { it.value == label }.key)
                }
            )
            if (sessions.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.Timeline,
                    title = "Okuma kaydı yok",
                    message = "Bu zaman aralığında kaydedilmiş bir okuma oturumu yok."
                )
            } else {
                val modes = remember(sessions) {
                    sessions.groupBy { it.readingMode }.map { (mode, entries) ->
                        val duration = entries.sumOf { it.activeDurationMs }
                        val words = entries.sumOf { it.wordsRead }
                        val wpm = if (duration > 0) (words / (duration / 60_000.0)).toInt() else 0
                        ModeStats(mode, duration, wpm)
                    }.sortedByDescending { it.totalTimeMs }
                }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = AppSpacing.lg)
                        .padding(bottom = AppSpacing.xxl),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
                ) {
                    Column {
                        SectionHeader(title = "Okuma özeti")
                        Row(
                            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)
                        ) {
                            StatisticsCard(Modifier.weight(1f).fillMaxHeight(), highlighted = true) {
                                StatisticValue("Aktif okuma süresi", formatDuration(totalTimeMs))
                            }
                            StatisticsCard(Modifier.weight(1f).fillMaxHeight()) {
                                StatisticValue("Okunan kelime", "%,d".format(totalWords))
                            }
                        }
                    }
                    Column {
                        SectionHeader(title = "Okuma serisi", subtitle = "Tüm zamanlar")
                        StatisticsCard {
                            Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)) {
                                StatisticValue("Mevcut seri", "${streakData.currentStreak} gün", Modifier.weight(1f))
                                StatisticValue("En uzun seri", "${streakData.longestStreak} gün", Modifier.weight(1f))
                            }
                        }
                    }
                    Column {
                        SectionHeader(title = "Okuma modları", subtitle = "Ortalama hız ve toplam süreden pay")
                        ModeBreakdown(modes)
                    }
                }
            }
        }
    }

    if (showResetMenu) {
        ModalBottomSheet(
            onDismissRequest = { showResetMenu = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(AppSpacing.xl)) {
                Text("İstatistikleri sıfırla", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(AppSpacing.sm))
                Text("Sıfırlamak istediğiniz zaman aralığını seçin.", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(AppSpacing.lg))
                for ((filter, label) in timeFilterLabels) {
                    ListItem(
                        headlineContent = { Text(label) },
                        leadingContent = {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(role = Role.Button) {
                            showResetMenu = false
                            resetTarget = filter
                        }
                    )
                }
            }
        }
    }

    resetTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { resetTarget = null },
            icon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("İstatistikleri sıfırla") },
            text = { Text("“${timeFilterLabels.getValue(target)}” aralığındaki okuma verileri kalıcı olarak silinecek.") },
            confirmButton = {
                Button(
                    onClick = {
                        when (target) {
                            TimeFilter.TODAY -> viewModel.resetToday()
                            TimeFilter.LAST_7_DAYS -> viewModel.resetLast7Days()
                            TimeFilter.LAST_30_DAYS -> viewModel.resetLast30Days()
                            TimeFilter.ALL_TIME -> viewModel.resetAll()
                        }
                        resetTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Sıfırla") }
            },
            dismissButton = { TextButton(onClick = { resetTarget = null }) { Text("İptal") } }
        )
    }
}

@Composable
private fun ModeBreakdown(modes: List<ModeStats>) {
    val maxWpm = modes.maxOf { it.effectiveWpm }.coerceAtLeast(1)
    val totalTimeMs = modes.sumOf { it.totalTimeMs }
    StatisticsCard {
        modes.forEachIndexed { index, stats ->
            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(modeLabel(stats.mode), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (stats.effectiveWpm > 0) "${stats.effectiveWpm} WPM" else "Hız kaydı yok",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LinearProgressIndicator(
                    progress = { stats.effectiveWpm.toFloat() / maxWpm },
                    modifier = Modifier.fillMaxWidth().height(AppSpacing.xs).clip(MaterialTheme.shapes.extraSmall),
                    trackColor = MaterialTheme.colorScheme.outlineVariant
                )
                val share = if (totalTimeMs > 0) 100.0 * stats.totalTimeMs / totalTimeMs else 0.0
                Text(
                    "${formatDuration(stats.totalTimeMs)} · %${share.toInt()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun modeLabel(mode: String) = when (mode) {
    "RSVP" -> "Hızlı okuma (RSVP)"
    "Line" -> "Satır okuma"
    "EyeGuide" -> "Göz rehberi"
    "Guide" -> "Hareketli rehber"
    "Normal" -> "Normal okuma"
    "Original" -> "Orijinal PDF"
    "OriginalEpub" -> "Orijinal EPUB"
    else -> mode
}

@Composable
private fun StatisticsCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (highlighted) colors.primaryContainer else colors.surfaceContainerLow,
            contentColor = if (highlighted) colors.onPrimaryContainer else colors.onSurface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = AppElevation.card)
    ) {
        Column(Modifier.fillMaxWidth().padding(AppSpacing.lg), verticalArrangement = Arrangement.spacedBy(AppSpacing.md), content = content)
    }
}

@Composable
private fun StatisticValue(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"))
    }
}
