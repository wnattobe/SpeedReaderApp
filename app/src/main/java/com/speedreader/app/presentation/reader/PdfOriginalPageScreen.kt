package com.speedreader.app.presentation.reader

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import com.speedreader.app.domain.model.PdfPageGeometry
import com.speedreader.app.domain.reader.EyeGuideMotion
import com.speedreader.app.domain.reader.eyeGuideCompletedWords
import com.speedreader.app.domain.reader.eyeGuideProgress
import com.speedreader.app.domain.reader.EyeGuidePoint
import com.speedreader.app.domain.reader.eyeGuideRowDurationMs
import com.speedreader.app.domain.reader.eyeGuideRowPosition
import com.speedreader.app.presentation.navigation.Screen
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.material.icons.filled.Pause
import androidx.compose.foundation.isSystemInDarkTheme

@Composable
fun resolveHighlightColor(colorName: String, isDark: Boolean): Color {
    return when (colorName) {
        "Sarı" -> Color(0xFFFFEB3B)
        "Mavi" -> Color(0xFF2196F3)
        "Mor" -> Color(0xFF9C27B0)
        "Yeşil" -> Color(0xFF4CAF50)
        "Turuncu" -> Color(0xFFFF9800)
        "Kırmızı" -> Color(0xFFF44336)
        "Pembe" -> Color(0xFFE91E63)
        else -> androidx.compose.material3.MaterialTheme.colorScheme.primary // Otomatik (Tema'nın ana rengi)
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PdfOriginalPageScreen(
    navController: NavController,
    bookUriString: String,
    viewModel: PdfOriginalPageViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(bookUriString) {
        viewModel.loadPdf(context, bookUriString)
    }

    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val pageCount by viewModel.pageCount.collectAsState()
    val savedPdfPage by viewModel.savedPdfPage.collectAsState()

    var isFullScreen by remember { mutableStateOf(true) }
    var showReadingModeMenu by remember { mutableStateOf(false) }
    var activeMode by remember { mutableStateOf("Original") } // "Original", "Line", "EyeGuide"
    var isPlaying by remember { mutableStateOf(false) }
    var pageProgress by remember { mutableFloatStateOf(0f) }
    var documentWordOffset by remember(bookUriString) { mutableIntStateOf(0) }
    var geometryDebug by remember { mutableStateOf(false) }
    val wpm by viewModel.settingsRepository.rsvpWpmFlow.collectAsState(initial = 300)
    val eyeGuideMotionName by viewModel.settingsRepository.eyeGuideMotionModeFlow.collectAsState(initial = "Akıcı")
    val eyeGuideMotion = remember(eyeGuideMotionName) { EyeGuideMotion.fromDisplayName(eyeGuideMotionName) }
    val highlightColorName by viewModel.settingsRepository.readingHighlightColorFlow.collectAsState(initial = "Otomatik")
    
    val isDark = isSystemInDarkTheme()
    val resolvedColor = resolveHighlightColor(highlightColorName, isDark)
    val highlightAlpha = 0.35f

    val pagerState = rememberPagerState(pageCount = { pageCount })

    // Restore saved page
    var hasRestored by remember { mutableStateOf(false) }
    LaunchedEffect(pageCount, savedPdfPage) {
        if (!hasRestored && pageCount > 0 && savedPdfPage > 0) {
            pagerState.scrollToPage(savedPdfPage - 1)
            hasRestored = true
        }
    }

    // Save progress automatically
    LaunchedEffect(pagerState.currentPage) {
        if (pageCount > 0) {
            viewModel.saveProgress(bookUriString, pagerState.currentPage)
        }
    }

    var currentPageGeometry by remember { mutableStateOf<PdfPageGeometry?>(null) }
    
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, activeMode) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                viewModel.sessionTracker.pause()
            } else if (event == Lifecycle.Event.ON_RESUME && isPlaying) {
                viewModel.sessionTracker.resume()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.sessionTracker.finishSession()
        }
    }

    LaunchedEffect(isPlaying, activeMode) {
        if (isPlaying) {
            val bookTitle = "PDF Belgesi"
            val docType = "PDF"
            
            val currentWordGlobal = documentWordOffset
            
            viewModel.sessionTracker.startOrUpdateSession(
                bookUri = bookUriString,
                bookTitle = bookTitle,
                documentType = docType,
                readingMode = activeMode,
                startWord = currentWordGlobal
            )
            viewModel.sessionTracker.resume()
        } else {
            viewModel.sessionTracker.pause()
        }
    }
    
    // YENİ PROGRESS TABANLI AUTO READER LOOP (Kesin Süre Garantili)
    LaunchedEffect(isPlaying, pagerState.currentPage) {
        val geometry = currentPageGeometry
        if (isPlaying && geometry != null) {
            val totalWordsInPage = geometry.lines.sumOf { it.words.size }
            var countedWords = eyeGuideCompletedWords(pageProgress, totalWordsInPage)
            var lastWpm = wpm
            var segmentStart = pageProgress
            var segmentStartedAt = android.os.SystemClock.elapsedRealtime()
            while (pageProgress < 1f && isPlaying) {
                androidx.compose.runtime.withFrameMillis {
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (lastWpm != wpm) {
                        segmentStart = pageProgress
                        segmentStartedAt = now
                        lastWpm = wpm
                    }
                    val durationMs = ((1f - segmentStart) * totalWordsInPage.coerceAtLeast(1) * 60_000.0 / wpm.coerceAtLeast(1)).toLong()
                    val progress = eyeGuideProgress(segmentStart, now - segmentStartedAt, durationMs, EyeGuideMotion.SMOOTH)
                    pageProgress = progress
                    val completedWords = eyeGuideCompletedWords(progress, totalWordsInPage)
                    if (completedWords > countedWords) {
                        viewModel.sessionTracker.recordReadingProgress(documentWordOffset + countedWords, documentWordOffset + completedWords)
                        countedWords = completedWords
                    }
                }
            }
            if (pageProgress >= 0.99f && isPlaying) {
                if (pagerState.currentPage < pageCount - 1) {
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                    }
                } else {
                    isPlaying = false
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1E1E)) // Dark grey background for PDF viewer
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White
            )
        } else if (errorMessage != null) {
            Text(
                text = "Hata: $errorMessage",
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.align(Alignment.Center).padding(16.dp)
            )
        } else if (pageCount > 0) {
            var containerSize by remember { mutableStateOf(IntSize.Zero) }

            LaunchedEffect(pagerState.currentPage, containerSize) {
                if (containerSize.width > 0) {
                    documentWordOffset = viewModel.getDocumentWordOffset(
                        pagerState.currentPage,
                        width = (containerSize.width * 1.5f).toInt(),
                        height = 0
                    )
                    viewModel.updatePrefetchTarget(
                        pagerState.currentPage,
                        width = (containerSize.width * 1.5f).toInt(),
                        height = 0
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { containerSize = it },
                beyondBoundsPageCount = 1 // Keeps 1 page preloaded on each side
            ) { pageIndex ->
                
                var bitmap by remember { mutableStateOf<Bitmap?>(null) }
                var pageGeometry by remember { mutableStateOf<PdfPageGeometry?>(null) }
                
                LaunchedEffect(pageIndex, containerSize) {
                    if (containerSize.width > 0) {
                        val result = viewModel.getPageData(
                            pageIndex,
                            width = (containerSize.width * 1.5f).toInt(),
                            height = 0
                        )
                        bitmap = result?.bitmap
                        pageGeometry = result?.geometry
                        
                        if (pageIndex == pagerState.currentPage) {
                            currentPageGeometry = result?.geometry
                            pageProgress = 0f
                        }
                    }
                }

                // Zoom State
                var scale by remember { mutableFloatStateOf(1f) }
                var offsetX by remember { mutableFloatStateOf(0f) }
                var offsetY by remember { mutableFloatStateOf(0f) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(onTap = { isFullScreen = !isFullScreen })
                        }
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 4f)
                                if (scale > 1f) {
                                    offsetX += pan.x
                                    offsetY += pan.y
                                } else {
                                    offsetX = 0f
                                    offsetY = 0f
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = "PDF Page ${pageIndex + 1}",
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offsetX,
                                    translationY = offsetY
                                ),
                            contentScale = ContentScale.Fit
                        )
                        
                        // OVERLAY LAYER
                        if (activeMode != "Original" && pageGeometry != null && bitmap != null) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cWidth = containerSize.width
                                val cHeight = containerSize.height
                                
                                val lines = pageGeometry!!.lines
                                if (lines.isEmpty()) return@Canvas
                                
                                if (geometryDebug) {
                                    for (line in lines) {
                                        val lineRect = PdfCoordinateTransformer.transform(
                                            pdfX = line.x, pdfY = line.y, pdfWidth = line.width, pdfHeight = line.height,
                                            pdfPageWidth = pageGeometry!!.pageWidth, pdfPageHeight = pageGeometry!!.pageHeight,
                                            bitmapWidth = bitmap!!.width, bitmapHeight = bitmap!!.height,
                                            containerWidth = cWidth, containerHeight = cHeight,
                                            zoomScale = scale, panOffsetX = offsetX, panOffsetY = offsetY, rotation = pageGeometry!!.rotation
                                        )
                                        drawRect(
                                            color = Color(0x440000FF),
                                            topLeft = Offset(lineRect.left, lineRect.top),
                                            size = Size(lineRect.width, lineRect.height)
                                        )
                                        for (word in line.words) {
                                            val wordRect = PdfCoordinateTransformer.transform(
                                                pdfX = word.x, pdfY = word.y, pdfWidth = word.width, pdfHeight = word.height,
                                                pdfPageWidth = pageGeometry!!.pageWidth, pdfPageHeight = pageGeometry!!.pageHeight,
                                                bitmapWidth = bitmap!!.width, bitmapHeight = bitmap!!.height,
                                                containerWidth = cWidth, containerHeight = cHeight,
                                                zoomScale = scale, panOffsetX = offsetX, panOffsetY = offsetY, rotation = pageGeometry!!.rotation
                                            )
                                            drawRect(
                                                color = Color(0x44FF0000),
                                                topLeft = Offset(wordRect.left, wordRect.top),
                                                size = Size(wordRect.width, wordRect.height)
                                            )
                                        }
                                    }
                                }
                                
                                    if (activeMode == "Line" || activeMode == "EyeGuide") {
                                    var totalWords = 0f
                                    val lengths = FloatArray(lines.size)
                                    for (i in lines.indices) {
                                        lengths[i] = lines[i].words.size.toFloat()
                                        totalWords += lengths[i]
                                    }
                                    if (totalWords <= 0f) totalWords = 1f

                                    val currentDist = if (activeMode == "EyeGuide" && eyeGuideMotion == EyeGuideMotion.SMOOTH) {
                                        val targetElapsed = (pageProgress * totalWords * 60_000.0 / wpm.coerceAtLeast(1)).toLong()
                                        var elapsed = targetElapsed
                                        var currentRow = 0f
                                        for (line in lines) {
                                            val duration = eyeGuideRowDurationMs(line.words.size, wpm)
                                            if (elapsed < duration) {
                                                currentRow += (elapsed.toFloat() / duration) * line.words.size.coerceAtLeast(1)
                                                break
                                            }
                                            elapsed -= duration
                                            currentRow += line.words.size
                                        }
                                        currentRow
                                    } else pageProgress * totalWords
                                    var accum = 0f
                                    var activeLineIdx = lines.size - 1
                                    var lineProgress = 1f
                                    
                                    for (i in lines.indices) {
                                        if (lengths[i] > 0f && currentDist <= accum + lengths[i]) {
                                            activeLineIdx = i
                                            val overflow = currentDist - accum
                                            lineProgress = overflow / lengths[i]
                                            break
                                        }
                                        accum += lengths[i]
                                    }
                                    
                                    val activeLine = lines[activeLineIdx]
                                    
                                    val lineRect = PdfCoordinateTransformer.transform(
                                        pdfX = activeLine.x, pdfY = activeLine.y, pdfWidth = activeLine.width, pdfHeight = activeLine.height,
                                        pdfPageWidth = pageGeometry!!.pageWidth, pdfPageHeight = pageGeometry!!.pageHeight,
                                        bitmapWidth = bitmap!!.width, bitmapHeight = bitmap!!.height,
                                        containerWidth = cWidth, containerHeight = cHeight,
                                        zoomScale = scale, panOffsetX = offsetX, panOffsetY = offsetY, rotation = pageGeometry!!.rotation
                                    )
                                    
                                    if (activeMode == "Line") {
                                        drawRect(
                                            color = resolvedColor.copy(alpha = highlightAlpha),
                                            topLeft = Offset(lineRect.left, lineRect.top),
                                            size = Size(lineRect.width, lineRect.height)
                                        )
                                    } else if (activeMode == "EyeGuide") {
                                        if (eyeGuideMotion == EyeGuideMotion.SMOOTH) {
                                            val rowWordCount = activeLine.words.size.coerceAtLeast(1)
                                            val rowStart = accum
                                            val rowFraction = ((currentDist - rowStart) / rowWordCount).coerceIn(0f, 1f)
                                            val rowStartPoint = PdfCoordinateTransformer.transform(
                                                pdfX = activeLine.x,
                                                pdfY = activeLine.y + activeLine.height,
                                                pdfWidth = 0f,
                                                pdfHeight = 0f,
                                                pdfPageWidth = pageGeometry!!.pageWidth,
                                                pdfPageHeight = pageGeometry!!.pageHeight,
                                                bitmapWidth = bitmap!!.width,
                                                bitmapHeight = bitmap!!.height,
                                                containerWidth = cWidth,
                                                containerHeight = cHeight,
                                                zoomScale = scale,
                                                panOffsetX = offsetX,
                                                panOffsetY = offsetY,
                                                rotation = pageGeometry!!.rotation
                                            )
                                            val rowEndPoint = PdfCoordinateTransformer.transform(
                                                pdfX = activeLine.x + activeLine.width,
                                                pdfY = activeLine.y + activeLine.height,
                                                pdfWidth = 0f,
                                                pdfHeight = 0f,
                                                pdfPageWidth = pageGeometry!!.pageWidth,
                                                pdfPageHeight = pageGeometry!!.pageHeight,
                                                bitmapWidth = bitmap!!.width,
                                                bitmapHeight = bitmap!!.height,
                                                containerWidth = cWidth,
                                                containerHeight = cHeight,
                                                zoomScale = scale,
                                                panOffsetX = offsetX,
                                                panOffsetY = offsetY,
                                                rotation = pageGeometry!!.rotation
                                            )
                                            val rowDuration = eyeGuideRowDurationMs(rowWordCount, wpm)
                                            val rowPosition = eyeGuideRowPosition(
                                                start = EyeGuidePoint(rowEndPoint.left, rowStartPoint.top + 3.dp.toPx()),
                                                end = EyeGuidePoint(rowStartPoint.left, rowStartPoint.top + 3.dp.toPx()),
                                                elapsedMs = (rowFraction * rowDuration).toLong(),
                                                rowDurationMs = rowDuration
                                            )
                                            drawLine(
                                                color = resolvedColor.copy(alpha = 0.28f),
                                                start = Offset(rowEndPoint.left, rowPosition.y),
                                                end = Offset(rowStartPoint.left, rowPosition.y),
                                                strokeWidth = 2.dp.toPx(),
                                                cap = StrokeCap.Round
                                            )
                                            drawCircle(
                                                color = resolvedColor,
                                                radius = 4.dp.toPx(),
                                                center = Offset(rowPosition.x, rowPosition.y)
                                            )
                                        } else {
                                        val guideX = if (eyeGuideMotion == EyeGuideMotion.WORD_STEP || eyeGuideMotion == EyeGuideMotion.JUMP) {
                                            val displayProgress = if (eyeGuideMotion == EyeGuideMotion.JUMP) (pageProgress * 20f).toInt() / 20f else pageProgress
                                            val activeWordIndex = (displayProgress * totalWords).toInt().coerceIn(0, (totalWords.toInt() - 1).coerceAtLeast(0))
                                            val activeWord = lines.asSequence().flatMap { it.words.asSequence() }.elementAtOrNull(activeWordIndex)
                                            if (activeWord == null) lineRect.left else PdfCoordinateTransformer.transform(
                                                pdfX = activeWord.x, pdfY = activeWord.y, pdfWidth = activeWord.width, pdfHeight = activeWord.height,
                                                pdfPageWidth = pageGeometry!!.pageWidth, pdfPageHeight = pageGeometry!!.pageHeight,
                                                bitmapWidth = bitmap!!.width, bitmapHeight = bitmap!!.height,
                                                containerWidth = cWidth, containerHeight = cHeight,
                                                zoomScale = scale, panOffsetX = offsetX, panOffsetY = offsetY, rotation = pageGeometry!!.rotation
                                            ).left
                                        } else lineRect.left + (lineRect.width * lineProgress)
                                        val guideY = lineRect.bottom - 4.dp.toPx()
                                        drawCircle(
                                            color = resolvedColor,
                                            radius = 4.dp.toPx(),
                                            center = Offset(guideX, guideY)
                                        )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        CircularProgressIndicator(color = Color.White)
                    }
                }
            }
        }

        // Top Menu
        AnimatedVisibility(
            visible = !isFullScreen,
            enter = slideInVertically(initialOffsetY = { -it }),
            exit = slideOutVertically(targetOffsetY = { -it }),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            TopAppBar(
                title = { Text(text = if (activeMode == "Original") "Orijinal Sayfa" else if (activeMode == "Line") "Satır Bazlı Okuma" else "Göz Rehberi", color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
                    }
                },
                actions = {
                    if (activeMode != "Original") {
                        IconButton(onClick = { geometryDebug = !geometryDebug }) {
                            Text("DEBUG", color = if (geometryDebug) Color.Red else Color.White, fontSize = 10.sp)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xDD000000))
            )
        }

        // Bottom Menu
        AnimatedVisibility(
            visible = !isFullScreen,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .background(Color(0xDD000000))
                    .fillMaxWidth()
            ) {
                // Progress Area
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    IconButton(onClick = {
                        coroutineScope.launch { pagerState.animateScrollToPage(maxOf(0, pagerState.currentPage - 1)) }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Önceki", tint = Color.White)
                    }

                    Slider(
                        value = pagerState.currentPage.toFloat(),
                        onValueChange = { newValue ->
                            coroutineScope.launch { pagerState.scrollToPage(newValue.toInt()) }
                        },
                        valueRange = 0f..maxOf(0f, (pageCount - 1).toFloat()),
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White.copy(alpha = 0.5f)
                        )
                    )

                    Text(
                        text = "${pagerState.currentPage + 1} / $pageCount",
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    IconButton(onClick = {
                        coroutineScope.launch { pagerState.animateScrollToPage(minOf(pageCount - 1, pagerState.currentPage + 1)) }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Sonraki", tint = Color.White)
                    }
                }

                // Toolbar
                if (activeMode != "Original") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp, top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { 
                            val currentLineIdx = ((pageProgress * (currentPageGeometry?.lines?.size ?: 1)) - 1).toInt()
                            if (currentLineIdx > 0) pageProgress = (currentLineIdx - 1f) / (currentPageGeometry?.lines?.size ?: 1)
                        }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Geri", tint = Color.White)
                        }
                        
                        IconButton(onClick = { isPlaying = !isPlaying }) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = "Play/Pause",
                                tint = Color.White,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                        
                        IconButton(onClick = { 
                            val currentLineIdx = ((pageProgress * (currentPageGeometry?.lines?.size ?: 1)) + 1).toInt()
                            pageProgress = currentLineIdx.toFloat() / (currentPageGeometry?.lines?.size ?: 1)
                        }) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "İleri", tint = Color.White)
                        }
                    }

                    if (activeMode == "EyeGuide") {
                        Text("Hareket Biçimi", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp))
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                            EyeGuideMotion.entries.forEach { motion ->
                                TextButton(onClick = { coroutineScope.launch { viewModel.settingsRepository.setEyeGuideMotionMode(motion.displayName) } }) {
                                    Text(motion.displayName, color = if (eyeGuideMotion == motion) Color.Yellow else Color.White, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                    
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hız (WPM): $wpm", color = Color.White, fontSize = 12.sp)
                        Slider(
                            value = wpm.toFloat(),
                            onValueChange = { coroutineScope.launch { viewModel.settingsRepository.setRsvpWpm(it.toInt()) } },
                            valueRange = 100f..1000f,
                            steps = 90,
                            modifier = Modifier.padding(start = 16.dp)
                        )
                    }
                    
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp, top = 4.dp)
                    ) {
                        IconButton(onClick = { navController.navigate(Screen.Main.route) { popUpTo(Screen.Main.route) { inclusive = false }; launchSingleTop = true } }) {
                            Icon(Icons.AutoMirrored.Filled.List, "Kütüphane", tint = Color.White)
                        }
                        IconButton(onClick = { showReadingModeMenu = true }) {
                            Icon(Icons.Filled.PlayArrow, "Okuma Modları", tint = Color.White)
                        }
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp, top = 4.dp)
                    ) {
                        IconButton(onClick = { navController.navigate(Screen.Main.route) { popUpTo(Screen.Main.route) { inclusive = false }; launchSingleTop = true } }) {
                            Icon(Icons.AutoMirrored.Filled.List, "Kütüphane", tint = Color.White)
                        }
                        IconButton(onClick = { showReadingModeMenu = true }) {
                            Icon(Icons.Filled.PlayArrow, "Okuma Modları", tint = Color.White)
                        }
                    }
                }
            }
        }
        
        // Modal Bottom Sheet for Reading Mode Selection
        if (showReadingModeMenu) {
            ModalBottomSheet(
                onDismissRequest = { showReadingModeMenu = false },
                containerColor = Color(0xFF1E1E1E)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Okuma Modu Seçimi", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(bottom = 16.dp))
                    
                    ListItem(
                        headlineContent = { Text("Orijinal Sayfa (Sadece Görüntü)", color = Color.White) },
                        modifier = Modifier.clickable {
                            activeMode = "Original"
                            isPlaying = false
                            showReadingModeMenu = false
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                    
                    ListItem(
                        headlineContent = { Text("Kelime Grubu (RSVP)", color = Color.White) },
                        supportingContent = { Text("Bu sayfada RSVP kullanımı normal ekrana geçiş yapar.", color = Color.Gray.copy(alpha = 0.7f)) },
                        modifier = Modifier.clickable {
                            // Can transition to normal RSVP screen, keeping simple for now
                            Toast.makeText(context, "RSVP için ayarlardan Metin moduna geçin.", Toast.LENGTH_SHORT).show()
                            showReadingModeMenu = false
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                    
                    ListItem(
                        headlineContent = { Text("Satır Bazlı Okuma", color = Color.White) },
                        supportingContent = { Text("Sayfa üzerinde satır satır ilerleyerek okumayı yönlendirir.", color = Color.Gray.copy(alpha = 0.7f)) },
                        modifier = Modifier.clickable {
                            activeMode = "Line"
                            showReadingModeMenu = false
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                    
                    ListItem(
                        headlineContent = { Text("Göz Rehberi (Odak Noktası)", color = Color.White) },
                        supportingContent = { Text("Gözünüzün takip etmesi için hareketli bir rehber sunar.", color = Color.Gray.copy(alpha = 0.7f)) },
                        modifier = Modifier.clickable {
                            activeMode = "EyeGuide"
                            showReadingModeMenu = false
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
