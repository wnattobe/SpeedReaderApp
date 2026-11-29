package com.speedreader.app.presentation.training

import android.net.Uri
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.speedreader.app.domain.training.ExerciseDifficulty
import com.speedreader.app.presentation.components.SectionHeader
import com.speedreader.app.presentation.navigation.Screen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExerciseSetupScreen(
    navController: NavController,
    exerciseType: String,
    viewModel: ExerciseSetupViewModel = androidx.hilt.navigation.compose.hiltViewModel()
) {
    var sourceIsBook by remember { mutableStateOf(false) }
    var selectedBookUri by remember { mutableStateOf<String?>(null) }
    var selectedBookTitle by remember { mutableStateOf<String?>(null) }
    
    val setupState by viewModel.state.collectAsState()
    
    // Read from saved state handle
    navController.currentBackStackEntry?.savedStateHandle?.let { handle ->
        handle.get<String>("selected_book_uri")?.let { uri ->
            selectedBookUri = uri
            sourceIsBook = true
            viewModel.loadBookInfo(uri)
            handle.remove<String>("selected_book_uri")
        }
        handle.get<String>("selected_book_title")?.let { title ->
            selectedBookTitle = title
            handle.remove<String>("selected_book_title")
        }
    }

    var difficulty by remember { mutableStateOf(ExerciseDifficulty.BEGINNER) }
    var wpm by remember { mutableIntStateOf(250) }
    var isCustomWpm by remember { mutableStateOf(false) }
    var durationMs by remember { mutableLongStateOf(120_000L) }

    val formattedExerciseName = exerciseType.replace("_", " ")

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "$formattedExerciseName Ayarları",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri")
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            
            // --- 1. KAYNAK SEÇİMİ ---
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Metin Kaynağı",
                        subtitle = "Egzersizde kullanılacak kelimelerin kaynağını belirleyin",
                        icon = Icons.Filled.MenuBook
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = !sourceIsBook,
                            onClick = { sourceIsBook = false },
                            label = { Text("Dahili Metin Havuzu", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = { Icon(Icons.Filled.TextFields, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = sourceIsBook,
                            onClick = { 
                                if (!sourceIsBook) sourceIsBook = true
                                navController.navigate("book_picker") 
                            },
                            label = { Text("Kitaplarımdan", style = MaterialTheme.typography.labelMedium) },
                            leadingIcon = { Icon(Icons.Filled.Book, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (sourceIsBook) {
                        Spacer(modifier = Modifier.height(14.dp))
                        if (selectedBookTitle != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Seçilen Kitap",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = selectedBookTitle ?: "",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        TextButton(onClick = { navController.navigate("book_picker") }) {
                                            Text("Değiştir")
                                        }
                                    }

                                    if (setupState.isBookLoaded) {
                                        setupState.sourceError?.let { message ->
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = if (setupState.locationDisplayText != null)
                                                    "Konum: ${setupState.locationDisplayText}"
                                                else
                                                    "Konum: Baştan",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            FilledTonalButton(
                                                onClick = { viewModel.generateRandomLocation() },
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text("🎲 Rastgele Bölüm", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = { navController.navigate("book_picker") },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kitap Seçin")
                            }
                        }
                    }
                }
            }

            // --- 2. ZORLUK DÜZEYİ ---
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Zorluk Seviyesi",
                        subtitle = "Kelimelerin uzunluğu ve içeriğin karmaşıklığı",
                        icon = Icons.Filled.BarChart
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    val difficulties = listOf(
                        ExerciseDifficulty.BEGINNER to "Başlangıç",
                        ExerciseDifficulty.INTERMEDIATE to "Orta",
                        ExerciseDifficulty.ADVANCED to "İleri",
                        ExerciseDifficulty.EXPERT to "Uzman"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        difficulties.forEach { (diff, label) ->
                            val isSelected = difficulty == diff
                            FilterChip(
                                selected = isSelected,
                                onClick = { difficulty = diff },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // --- 3. OKUMA HIZI (WPM) ---
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        SectionHeader(
                            title = "Okuma Hızı (WPM)",
                            subtitle = "Egzersizin akış hızı",
                            icon = Icons.Filled.Speed,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "$wpm WPM",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    val presets = listOf(150, 200, 250, 300, 400, 500, 600)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(presets) { preset ->
                            FilterChip(
                                selected = (!isCustomWpm && wpm == preset),
                                onClick = {
                                    isCustomWpm = false
                                    wpm = preset
                                },
                                label = { Text("$preset", style = MaterialTheme.typography.labelMedium) },
                                shape = RoundedCornerShape(8.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Slider(
                        value = wpm.toFloat(),
                        onValueChange = {
                            wpm = it.toInt()
                            isCustomWpm = true
                        },
                        valueRange = 50f..1000f,
                        steps = 94,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }

            // --- 4. SÜRE SEÇİMİ ---
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = "Egzersiz Süresi",
                        subtitle = "Antrenmanın otomatik tamamlanma süresi",
                        icon = Icons.Filled.Timer
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val durations = listOf(
                        30_000L to "30 sn",
                        60_000L to "1 dk",
                        120_000L to "2 dk",
                        300_000L to "5 dk",
                        0L to "Sınırsız"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        durations.forEach { (ms, label) ->
                            val isSelected = durationMs == ms
                            FilterChip(
                                selected = isSelected,
                                onClick = { durationMs = ms },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // BAŞLAT BUTONU
            Button(
                onClick = {
                    val encodedUri = if (sourceIsBook && selectedBookUri != null) {
                        Uri.encode(selectedBookUri)
                    } else {
                        "BUILT_IN"
                    }
                    
                    navController.navigate(
                        Screen.ActiveExercise.createRoute(
                            type = exerciseType,
                            difficulty = difficulty.name,
                            wpm = wpm,
                            durationMs = durationMs,
                            sourceUri = encodedUri,
                            locationType = if (sourceIsBook) setupState.selectedLocationType else "NONE",
                            locationIndex = if (sourceIsBook) setupState.selectedLocationIndex else -1
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                enabled = !sourceIsBook || (selectedBookUri != null && setupState.sourceError == null),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                )
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Egzersizi Başlat", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
