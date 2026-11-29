package com.speedreader.app.presentation.training

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.speedreader.app.domain.training.ExercisePresentation
import com.speedreader.app.domain.training.TachistoscopePhase
import com.speedreader.app.presentation.training.components.ResponsivePeripheralText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveExerciseScreen(
    navController: NavController,
    exerciseType: String,
    difficulty: String,
    wpm: Int,
    durationMs: Long,
    sourceUri: String,
    locationType: String = "NONE",
    locationIndex: Int = -1,
    viewModel: EyeTrainingViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    var showWpmSheet by remember { mutableStateOf(false) }
    var sheetWpm by remember { mutableIntStateOf(wpm) }
    
    LaunchedEffect(state.currentWpm) {
        if (state.currentWpm > 0) {
            sheetWpm = state.currentWpm
        }
    }

    LaunchedEffect(Unit) {
        viewModel.startExercise(exerciseType, difficulty, wpm, durationMs, sourceUri, locationType, locationIndex)
    }

    // Modern Finished Result Dialog
    if (state.presentation == ExercisePresentation.Finished) {
        val result = viewModel.getResult()
        AlertDialog(
            onDismissRequest = { },
            icon = {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.EmojiEvents,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            },
            title = {
                Text(
                    text = "Tebrikler! Egzersiz Tamamlandı",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val actualSeconds = (result?.actualDurationMs ?: state.elapsedTimeMs) / 1000
                    val minutes = actualSeconds / 60
                    val seconds = actualSeconds % 60
                    val timeFormatted = if (minutes > 0) "$minutes dk $seconds sn" else "$seconds sn"

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Toplam Süre:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(timeFormatted, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Tamamlanan Tur:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${result?.completedSteps ?: state.currentStep}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                            }
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Seçili Hız:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${result?.finalWpm ?: state.currentWpm} WPM", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                            if (result?.exerciseType == com.speedreader.app.domain.training.ExerciseType.VISUAL_SEARCH) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Doğruluk:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Doğru: ${result.correctAnswers} / Yanlış: ${result.wrongAnswers}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { navController.popBackStack() },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Tamamla")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { viewModel.restart() },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Tekrar Yap")
                }
            }
        )
    }

    if (showWpmSheet) {
        ModalBottomSheet(
            onDismissRequest = { 
                showWpmSheet = false
                viewModel.changeWpm(sheetWpm)
                viewModel.resume()
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Okuma Hızı Ayarı", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(16.dp))
                
                Text("$sheetWpm WPM", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                
                Slider(
                    value = sheetWpm.toFloat(),
                    onValueChange = { sheetWpm = it.toInt() },
                    valueRange = 50f..1000f,
                    steps = 94,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
                
                Button(
                    onClick = {
                        showWpmSheet = false
                        viewModel.changeWpm(sheetWpm)
                        viewModel.resume()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Uygula ve Devam Et", fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = exerciseType.replace("_", " "),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val elapsedSeconds = state.elapsedTimeMs / 1000
                        val mins = elapsedSeconds / 60
                        val secs = elapsedSeconds % 60
                        val timeStr = String.format("%02d:%02d", mins, secs)
                        Text(
                            text = "Geçen Süre: $timeStr • Tur: ${state.currentStep}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { 
                            viewModel.pause()
                            showWpmSheet = true 
                        },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("${state.currentWpm} WPM", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.exit()
                            navController.popBackStack()
                        },
                        modifier = Modifier.weight(1f).padding(horizontal = 3.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        Text("Çıkış", maxLines = 1, softWrap = false)
                    }

                    OutlinedButton(
                        onClick = { viewModel.restart() },
                        modifier = Modifier.weight(1f).padding(horizontal = 3.dp),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Baştan", maxLines = 1, softWrap = false)
                    }

                    if (state.isPaused) {
                        Button(
                            onClick = { viewModel.resume() },
                            modifier = Modifier.weight(1f).padding(horizontal = 3.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Devam", maxLines = 1, softWrap = false)
                        }
                    } else {
                        Button(
                            onClick = { viewModel.pause() },
                            modifier = Modifier.weight(1f).padding(horizontal = 3.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Duraklat", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Smooth Progress Bar
            if (durationMs > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
            
            Spacer(modifier = Modifier.weight(1f))

            // Exercise Content Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(3f),
                contentAlignment = Alignment.Center
            ) {
                when (val p = state.presentation) {
                    is ExercisePresentation.Loading -> {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                    is ExercisePresentation.Peripheral -> {
                        ResponsivePeripheralText(
                            leftWords = p.leftWords,
                            centerWord = p.centerWord,
                            rightWords = p.rightWords
                        )
                    }
                    is ExercisePresentation.Width -> {
                        Text(
                            text = p.text,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    is ExercisePresentation.Tachistoscope -> {
                        if (p.phase == TachistoscopePhase.SHOW) {
                            Text(
                                text = p.text,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        } else if (p.showFixationPoint) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                            )
                        }
                    }
                    is ExercisePresentation.Text -> {
                        Text(
                            text = p.content,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    is ExercisePresentation.Phrase -> {
                        Text(
                            text = p.content,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.alpha(if (p.isVisible) 1f else 0f)
                        )
                    }
                    is ExercisePresentation.MultiPosition -> {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (p.showFixationPoint) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), CircleShape)
                                        .align(Alignment.Center)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), CircleShape)
                                        .align(Alignment.Center)
                                )
                            }
                            val alignments = listOf(
                                Alignment.CenterStart, Alignment.Center, Alignment.CenterEnd,
                                Alignment.TopStart, Alignment.TopCenter, Alignment.TopEnd,
                                Alignment.BottomStart, Alignment.BottomCenter, Alignment.BottomEnd
                            )
                            val align = alignments.getOrElse(p.positionIndex) { Alignment.Center }
                            
                            Text(
                                text = p.text,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.align(align).padding(32.dp)
                            )
                        }
                    }
                    is ExercisePresentation.ChoiceGrid -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val columns = if (p.choices.size > 4) 3 else 2
                            val rows = (p.choices.size + columns - 1) / columns
                            val rowSpacing = (maxHeight * 0.04f).coerceIn(8.dp, 24.dp)
                            val estimatedGridHeight = 40.dp * rows + rowSpacing * (rows - 1)
                            val feedbackHeight = if (p.showFeedback) 48.dp else 0.dp
                            val targetOffset = -((estimatedGridHeight + 24.dp + feedbackHeight) / 2)
                            Text(
                                text = p.targetWord,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.align(Alignment.Center).offset(y = targetOffset)
                            )

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(bottom = (maxHeight * 0.04f).coerceIn(8.dp, 24.dp)),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(rowSpacing)
                            ) {
                                for (r in 0 until rows) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        for (c in 0 until columns) {
                                            val idx = r * columns + c
                                            if (idx < p.choices.size) {
                                                val choice = p.choices[idx]
                                                OutlinedButton(
                                                    onClick = { viewModel.answerVisualSearch(choice) },
                                                    enabled = !p.answered,
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                        contentColor = when {
                                                            p.showFeedback && choice == p.targetWord -> MaterialTheme.colorScheme.primary
                                                            p.showFeedback && choice == p.selectedChoice && !p.isCorrect -> MaterialTheme.colorScheme.error
                                                            else -> MaterialTheme.colorScheme.onSurface
                                                        }
                                                    )
                                                ) {
                                                    Text(choice)
                                                }
                                            }
                                        }
                                    }
                                }
                                if (p.showFeedback) {
                                    Text(
                                        text = when {
                                            p.timedOut -> "Süre doldu. Doğru cevap: ${p.targetWord}"
                                            p.isCorrect -> "Doğru!"
                                            else -> "Yanlış. Doğru cevap: ${p.targetWord}"
                                        },
                                        color = if (p.isCorrect) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                    is ExercisePresentation.Error -> {
                        Text(p.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    is ExercisePresentation.Finished -> {
                        // Handled in dialog
                    }
                }
            }
            
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}
