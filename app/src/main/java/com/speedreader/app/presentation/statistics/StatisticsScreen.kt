package com.speedreader.app.presentation.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.speedreader.app.presentation.components.EmptyStateView
import com.speedreader.app.presentation.components.FilterChipRow
import com.speedreader.app.presentation.components.SectionHeader

data class ModeStats(
    val mode: String,
    val totalWords: Int,
    val totalTimeMs: Long,
    val effectiveWpm: Int,
    val sessionCount: Int
)

fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "${hours} sa ${minutes} dk"
    } else if (minutes > 0) {
        "${minutes} dk ${seconds} sn"
    } else {
        "${seconds} sn"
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
    var resetConfirmationDialog by remember { mutableStateOf<String?>(null) }

    // Calculate Mode specific data
    val modeData = sessions.groupBy { it.readingMode }.mapValues { entry ->
        val modeSessions = entry.value
        val sumWords = modeSessions.sumOf { it.wordsRead }
        val sumDurationMs = modeSessions.sumOf { it.activeDurationMs }
        val effectiveWpm = if (sumDurationMs > 0) {
            (sumWords / (sumDurationMs / 60000.0)).toInt()
        } else 0
        
        ModeStats(
            mode = entry.key,
            totalWords = sumWords,
            totalTimeMs = sumDurationMs,
            effectiveWpm = effectiveWpm,
            sessionCount = modeSessions.size
        )
    }
    
    val totalDurationAllModes = modeData.values.sumOf { it.totalTimeMs }

    // Reset Confirmation Dialog
    if (resetConfirmationDialog != null) {
        val target = resetConfirmationDialog!!
        AlertDialog(
            onDismissRequest = { resetConfirmationDialog = null },
            icon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("İstatistikleri Sıfırla", fontWeight = FontWeight.Bold) },
            text = { Text("Seçili zaman aralığına ($target) ait tüm okuma verileri kalıcı olarak silinecektir. Devam etmek istiyor musunuz?") },
            confirmButton = {
                Button(
                    onClick = {
                        when (target) {
                            "Bugün" -> viewModel.resetToday()
                            "Son 7 Gün" -> viewModel.resetLast7Days()
                            "Son 30 Gün" -> viewModel.resetLast30Days()
                            "Tüm Zamanlar" -> viewModel.resetAll()
                        }
                        resetConfirmationDialog = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Sıfırla")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { resetConfirmationDialog = null }) {
                    Text("İptal")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Okuma Analitiği",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
        ) {
            // Zaman Filtresi Çipleri
            val filterOptions = listOf(
                TimeFilter.TODAY to "Bugün",
                TimeFilter.LAST_7_DAYS to "Son 7 Gün",
                TimeFilter.LAST_30_DAYS to "Son 30 Gün",
                TimeFilter.ALL_TIME to "Tüm Zamanlar"
            )
            val currentSelectedLabel = filterOptions.find { it.first == timeFilter }?.second ?: "Son 7 Gün"

            FilterChipRow(
                categories = filterOptions.map { it.second },
                selectedCategory = currentSelectedLabel,
                onCategorySelected = { label ->
                    val selected = filterOptions.find { it.second == label }?.first ?: TimeFilter.LAST_7_DAYS
                    viewModel.setTimeFilter(selected)
                }
            )

            if (sessions.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Filled.Timeline,
                    title = "Henüz Okuma Kaydı Yok",
                    message = "Seçili zaman aralığında kaydedilmiş okuma oturumu bulunamadı. Kitap okudukça istatistikleriniz burada belirecektir.",
                    modifier = Modifier.padding(top = 40.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(8.dp))

                // KPI Dashboard (2x2 Grid Kartları)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ModernKpiCard(
                            title = "Toplam Süre",
                            value = formatDuration(totalTimeMs),
                            icon = Icons.Filled.Timer,
                            modifier = Modifier.weight(1f)
                        )
                        ModernKpiCard(
                            title = "Okunan Kelime",
                            value = "%,d".format(totalWords),
                            icon = Icons.Filled.MenuBook,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ModernKpiCard(
                            title = "Mevcut Seri",
                            value = "${streakData.currentStreak} Gün",
                            icon = Icons.Filled.LocalFireDepartment,
                            modifier = Modifier.weight(1f)
                        )
                        ModernKpiCard(
                            title = "En Uzun Seri",
                            value = "${streakData.longestStreak} Gün",
                            icon = Icons.Filled.EmojiEvents,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Mod Karşılaştırması (Ortalama WPM)
                SectionHeader(
                    title = "Modlara Göre Ortalama Hız",
                    subtitle = "Her okuma modundaki gerçek okuma hızınız",
                    icon = Icons.Filled.Speed,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                val modes = listOf("RSVP", "Line", "EyeGuide")
                val displayNames = mapOf("RSVP" to "RSVP Hızlı Oku", "Line" to "Satır Okuma", "EyeGuide" to "Göz Rehberi")

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        val maxWpm = modeData.values.maxOfOrNull { it.effectiveWpm } ?: 1
                        val graphMax = maxOf(maxWpm, 1).toFloat()

                        modes.forEach { modeKey ->
                            val stats = modeData[modeKey]
                            val wpm = stats?.effectiveWpm ?: 0
                            val name = displayNames[modeKey] ?: modeKey

                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (wpm > 0) "$wpm WPM" else "Veri Yok",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (wpm > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    if (wpm > 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth(fraction = (wpm / graphMax).coerceIn(0.05f, 1f))
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Süre Bazlı Mod Kullanım Dağılımı
                SectionHeader(
                    title = "Mod Kullanım Oranları",
                    subtitle = "Toplam aktif okuma süresinin modlara dağılımı",
                    icon = Icons.Filled.PieChart,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        modes.forEach { modeKey ->
                            val stats = modeData[modeKey]
                            val duration = stats?.totalTimeMs ?: 0
                            val name = displayNames[modeKey] ?: modeKey
                            val percentage = if (totalDurationAllModes > 0) {
                                (duration.toFloat() / totalDurationAllModes) * 100
                            } else 0f

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = formatDuration(duration),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.padding(start = 4.dp)
                                    ) {
                                        Text(
                                            text = "%${percentage.toInt()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (showResetMenu) {
        ModalBottomSheet(
            onDismissRequest = { showResetMenu = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Text(
                    text = "İstatistikleri Sıfırla",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Sıfırlamak istediğiniz zaman aralığını seçin:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))

                listOf("Bugün", "Son 7 Gün", "Son 30 Gün", "Tüm Zamanlar").forEach { option ->
                    ListItem(
                        headlineContent = { Text(option, fontWeight = FontWeight.SemiBold) },
                        leadingContent = {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showResetMenu = false
                                resetConfirmationDialog = option
                            }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun ModernKpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
