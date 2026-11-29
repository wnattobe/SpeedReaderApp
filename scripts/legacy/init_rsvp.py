import os

base_dir = r"C:\Users\Administrator\Documents\Projeler\kolay_izleme\SpeedReaderApp"

def create_file(path, content):
    full_path = os.path.join(base_dir, path)
    os.makedirs(os.path.dirname(full_path), exist_ok=True)
    with open(full_path, "w", encoding="utf-8") as f:
        f.write(content.strip() + "\n")

# ORP Calculator
create_file("app/src/main/java/com/speedreader/app/domain/rsvp/ORPCalculator.kt", """
package com.speedreader.app.domain.rsvp

import javax.inject.Inject

class ORPCalculator @Inject constructor() {
    fun calculateORPIndex(word: String): Int {
        val cleanWord = word.replace(Regex("[^\\\\p{L}\\\\p{Nd}]"), "")
        if (cleanWord.isEmpty()) return word.length / 2

        val length = cleanWord.length
        val orpIndexInClean = when {
            length <= 1 -> 0
            length == 2 -> 0
            length == 3 -> 1
            length == 4 -> 1
            length == 5 -> 2
            length <= 9 -> 3
            length <= 13 -> 4
            else -> 5
        }

        // Map back to original word considering punctuation
        var letterCount = 0
        for (i in word.indices) {
            if (word[i].isLetterOrDigit()) {
                if (letterCount == orpIndexInClean) {
                    return i
                }
                letterCount++
            }
        }
        return word.length / 2
    }
}
""")

# Smart Pause Calculator
create_file("app/src/main/java/com/speedreader/app/domain/rsvp/SmartPauseCalculator.kt", """
package com.speedreader.app.domain.rsvp

import javax.inject.Inject

class SmartPauseCalculator @Inject constructor() {
    fun getDelayMultiplier(word: String, isSmartPausesEnabled: Boolean): Float {
        if (!isSmartPausesEnabled) return 1.0f

        return when {
            word.endsWith(".") || word.endsWith("!") || word.endsWith("?") -> 2.5f
            word.endsWith(",") || word.endsWith(";") || word.endsWith(":") -> 1.5f
            word.length > 8 -> 1.2f
            else -> 1.0f
        }
    }
}
""")

# SpeedReadingEngine
create_file("app/src/main/java/com/speedreader/app/domain/rsvp/SpeedReadingEngine.kt", """
package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedWord
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

class SpeedReadingEngine @Inject constructor(
    private val smartPauseCalculator: SmartPauseCalculator
) {
    private var document: ParsedDocument? = null
    
    private val _currentWordIndex = MutableStateFlow(0)
    val currentWordIndex: StateFlow<Int> = _currentWordIndex.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentWord = MutableStateFlow<ParsedWord?>(null)
    val currentWord: StateFlow<ParsedWord?> = _currentWord.asStateFlow()

    private var wpm: Int = 300
    private var isSmartPausesEnabled: Boolean = true
    
    private var readingJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    fun setDocument(doc: ParsedDocument, startIndex: Int = 0) {
        document = doc
        _currentWordIndex.value = startIndex
        updateCurrentWord()
    }

    fun setWpm(newWpm: Int) {
        wpm = newWpm
    }

    fun setSmartPauses(enabled: Boolean) {
        isSmartPausesEnabled = enabled
    }

    fun togglePlayPause() {
        if (_isPlaying.value) pause() else play()
    }

    fun play() {
        if (document == null || _currentWordIndex.value >= (document?.totalWords ?: 0)) return
        _isPlaying.value = true
        readingJob = scope.launch {
            while (isActive && _isPlaying.value) {
                val word = updateCurrentWord()
                if (word == null) {
                    pause()
                    break
                }
                
                val baseDelayMs = (60000L / wpm)
                val multiplier = smartPauseCalculator.getDelayMultiplier(word.text, isSmartPausesEnabled)
                val finalDelay = (baseDelayMs * multiplier).toLong()

                delay(finalDelay)
                
                val nextIndex = _currentWordIndex.value + 1
                if (nextIndex < (document?.totalWords ?: 0)) {
                    _currentWordIndex.value = nextIndex
                } else {
                    pause()
                    break
                }
            }
        }
    }

    fun pause() {
        _isPlaying.value = false
        readingJob?.cancel()
    }

    fun seekTo(index: Int) {
        val maxIndex = (document?.totalWords ?: 1) - 1
        _currentWordIndex.value = index.coerceIn(0, maxIndex)
        updateCurrentWord()
    }

    fun skipWords(count: Int) {
        seekTo(_currentWordIndex.value + count)
    }

    private fun updateCurrentWord(): ParsedWord? {
        val word = document?.getWordAt(_currentWordIndex.value)
        _currentWord.value = word
        return word
    }
}
""")

# RSVP ViewModel
create_file("app/src/main/java/com/speedreader/app/presentation/rsvp/RsvpViewModel.kt", """
package com.speedreader.app.presentation.rsvp

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.data.parser.EpubParser
import com.speedreader.app.data.parser.PdfParser
import com.speedreader.app.domain.rsvp.SpeedReadingEngine
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RsvpViewModel @Inject constructor(
    val engine: SpeedReadingEngine,
    private val pdfParser: PdfParser,
    private val epubParser: EpubParser,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val bookUriString: String = savedStateHandle.get<String>("bookUri") ?: ""

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _totalWords = MutableStateFlow(0)
    val totalWords: StateFlow<Int> = _totalWords.asStateFlow()

    fun loadDocument(context: Context) {
        if (bookUriString.isEmpty()) {
            _isLoading.value = false
            return
        }

        viewModelScope.launch {
            _isLoading.value = true
            try {
                val uri = Uri.parse(Uri.decode(bookUriString))
                
                val isEpub = bookUriString.contains(".epub", ignoreCase = true)
                
                val parsedDoc = if (isEpub) {
                    epubParser.parse(context, uri)
                } else {
                    pdfParser.parse(context, uri)
                }
                
                _totalWords.value = parsedDoc.totalWords
                engine.setDocument(parsedDoc, 0)
                
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                _isLoading.value = false
            }
        }
    }
}
""")

# RSVP Screen
create_file("app/src/main/java/com/speedreader/app/presentation/rsvp/RsvpScreen.kt", """
package com.speedreader.app.presentation.rsvp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.speedreader.app.domain.rsvp.ORPCalculator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RsvpScreen(
    navController: NavController,
    viewModel: RsvpViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val orpCalculator = remember { ORPCalculator() }
    
    LaunchedEffect(Unit) {
        viewModel.loadDocument(context)
    }

    val isLoading by viewModel.isLoading.collectAsState()
    val isPlaying by viewModel.engine.isPlaying.collectAsState()
    val currentWord by viewModel.engine.currentWord.collectAsState()
    val currentIndex by viewModel.engine.currentWordIndex.collectAsState()
    val totalWords by viewModel.totalWords.collectAsState()

    var wpm by remember { mutableStateOf(300f) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Speed Reader") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = Color.White)
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        val wordText = currentWord?.text ?: ""
                        val orpIndex = orpCalculator.calculateORPIndex(wordText)

                        val annotatedString = buildAnnotatedString {
                            if (wordText.isNotEmpty()) {
                                append(wordText.substring(0, orpIndex))
                                withStyle(style = SpanStyle(color = Color.Red)) {
                                    append(wordText[orpIndex])
                                }
                                if (orpIndex + 1 < wordText.length) {
                                    append(wordText.substring(orpIndex + 1))
                                }
                            }
                        }

                        Text(
                            text = annotatedString,
                            fontSize = 48.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        
                        Divider(
                            color = Color.DarkGray,
                            modifier = Modifier
                                .width(2.dp)
                                .height(60.dp)
                                .offset(y = (-40).dp)
                        )
                        Divider(
                            color = Color.DarkGray,
                            modifier = Modifier
                                .width(2.dp)
                                .height(60.dp)
                                .offset(y = 40.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF1E1E1E))
                            .padding(16.dp)
                    ) {
                        val progress = if (totalWords > 0) currentIndex.toFloat() / totalWords else 0f
                        Text(
                            text = "${currentIndex} / ${totalWords} (%${(progress * 100).toInt()})",
                            color = Color.LightGray,
                            fontSize = 12.sp,
                            modifier = Modifier.align(Alignment.End)
                        )
                        Slider(
                            value = progress,
                            onValueChange = { newVal ->
                                viewModel.engine.seekTo((newVal * totalWords).toInt())
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color.Red,
                                activeTrackColor = Color.Red
                            )
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Hız: ${wpm.toInt()} WPM", color = Color.White, modifier = Modifier.width(120.dp))
                            Slider(
                                value = wpm,
                                onValueChange = { 
                                    wpm = it
                                    viewModel.engine.setWpm(it.toInt())
                                },
                                valueRange = 50f..1200f,
                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.Gray)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { viewModel.engine.skipWords(-10) }) {
                                Icon(Icons.Filled.FastRewind, contentDescription = "Geri", tint = Color.White, modifier = Modifier.size(36.dp))
                            }

                            FloatingActionButton(
                                onClick = { viewModel.engine.togglePlayPause() },
                                containerColor = Color.Red,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Icon(
                                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = "Oynat/Duraklat",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }

                            IconButton(onClick = { viewModel.engine.skipWords(10) }) {
                                Icon(Icons.Filled.FastForward, contentDescription = "İleri", tint = Color.White, modifier = Modifier.size(36.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
""")

print("RSVP generated.")
