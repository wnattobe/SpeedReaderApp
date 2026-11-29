package com.speedreader.app.presentation.reader

import android.net.Uri

import androidx.compose.animation.*

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background

import androidx.compose.foundation.clickable

import androidx.compose.foundation.gestures.detectTapGestures

import androidx.compose.foundation.layout.*

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.verticalScroll

import androidx.compose.foundation.shape.CircleShape

import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.automirrored.filled.ArrowBack

import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft

import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight

import androidx.compose.material.icons.filled.KeyboardArrowDown

import androidx.compose.material.icons.filled.KeyboardArrowUp

import androidx.compose.material.icons.filled.Pause

import androidx.compose.material.icons.filled.PlayArrow

import androidx.compose.material.icons.filled.Settings

import androidx.compose.material3.*

import androidx.compose.runtime.*

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap

import androidx.compose.ui.input.pointer.pointerInput

import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.platform.LocalDensity

import androidx.compose.ui.text.TextLayoutResult

import androidx.compose.ui.text.font.FontFamily

import androidx.compose.ui.text.style.TextAlign

import androidx.compose.ui.unit.dp

import androidx.compose.ui.unit.sp

import androidx.hilt.navigation.compose.hiltViewModel

import androidx.navigation.NavController

import com.speedreader.app.presentation.utils.BionicLevel

import com.speedreader.app.presentation.utils.BionicTextBuilder

import com.speedreader.app.domain.rsvp.ReadingTimeEstimator

import com.speedreader.app.domain.reader.EyeGuideMotion
import com.speedreader.app.domain.reader.ReadingGuide
import com.speedreader.app.domain.reader.ReadingGuideCursor
import com.speedreader.app.domain.reader.ReadingGuidePlan

import com.speedreader.app.domain.reader.eyeGuideProgress

import com.speedreader.app.domain.reader.EyeGuidePath

import com.speedreader.app.domain.reader.EyeGuidePoint

import com.speedreader.app.domain.reader.eyeGuidePathPoints

import com.speedreader.app.domain.reader.eyeGuidePosition

import com.speedreader.app.domain.reader.eyeGuideActiveRow

import com.speedreader.app.domain.reader.eyeGuideActiveLine

import com.speedreader.app.domain.reader.eyeGuideProgressAtLineStart

import com.speedreader.app.domain.reader.eyeGuideLineWordCounts

import kotlinx.coroutines.delay

import kotlinx.coroutines.launch

import androidx.lifecycle.Lifecycle

import androidx.lifecycle.LifecycleEventObserver

import androidx.compose.ui.platform.LocalLifecycleOwner

private fun TextLayoutResult.lineWordCounts(text: String): List<Int> {

    val lineRanges = (0 until lineCount).map { line ->

        val start = getLineStart(line).coerceIn(0, text.length)

        val end = getLineEnd(line, visibleEnd = false).coerceIn(start, text.length)

        start until end

    }

    return eyeGuideLineWordCounts(text, lineRanges)

}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

@Composable

fun LineReaderScreen(

    navController: NavController,

    mode: String, // "Line" or "EyeGuide"

    viewModel: NormalReaderViewModel = hiltViewModel()

) {

    val context = LocalContext.current

    val coroutineScope = rememberCoroutineScope()

    val density = LocalDensity.current

    LaunchedEffect(Unit) {

        viewModel.loadDocument(context)

    }

    val isLoading by viewModel.isLoading.collectAsState()

    val document by viewModel.document.collectAsState()

    val savedGlobalIndex by viewModel.savedGlobalIndex.collectAsState()

    // Settings

    val fontSizeSp by viewModel.settingsRepository.fontSizeFlow.collectAsState(initial = 18f)

    val lineSpacing by viewModel.settingsRepository.lineSpacingFlow.collectAsState(initial = 1.5f)

    val fontFamilyName by viewModel.settingsRepository.fontFamilyFlow.collectAsState(initial = "System")

    val themeName by viewModel.settingsRepository.themeFlow.collectAsState(initial = "Açık")

    val wpm by viewModel.settingsRepository.rsvpWpmFlow.collectAsState(initial = 300)

    val highlightColorName by viewModel.settingsRepository.readingHighlightColorFlow.collectAsState(initial = "Otomatik")

    

    val bionicLevelStr by viewModel.settingsRepository.bionicLevelFlow.collectAsState(initial = "Hiçbiri")

    val bionicLevel = remember(bionicLevelStr) {

        when (bionicLevelStr) {

            "%30 (Hafif)" -> BionicLevel.LIGHT

            "%50 (Orta)" -> BionicLevel.MEDIUM

            "%70 (Güçlü)" -> BionicLevel.STRONG

            else -> BionicLevel.NONE

        }

    }

    

    

    val isDark = themeName == "Koyu"

    val resolvedColor = resolveHighlightColor(highlightColorName, isDark)

    val highlightAlpha = 0.35f

    val currentFontFamily = when (fontFamilyName) {

        "Serif" -> FontFamily.Serif

        "Sans-Serif" -> FontFamily.SansSerif

        else -> FontFamily.Default

    }

    var isPlaying by remember { mutableStateOf(false) }

    var totalLines by remember { mutableStateOf(0) }

    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }

    

    var showControls by remember { mutableStateOf(true) }

    var eyeGuidePath by remember { mutableStateOf("Satır boyunca") }

    val eyeGuideMotionName by viewModel.settingsRepository.eyeGuideMotionModeFlow.collectAsState(initial = "Akıcı")

    val eyeGuideMotion = remember(eyeGuideMotionName) { EyeGuideMotion.fromDisplayName(eyeGuideMotionName) }

    val latestWpm by rememberUpdatedState(wpm)

    val latestMotion by rememberUpdatedState(eyeGuideMotion)

    

    var pageProgress by remember { mutableFloatStateOf(0f) }

    val textScrollState = rememberScrollState()
    var textViewportHeight by remember { mutableIntStateOf(0) }

    var playbackResetKey by remember { mutableIntStateOf(0) }

    var pages by remember { mutableStateOf<List<ReaderPage>>(emptyList()) }

    var currentPageIndex by remember { mutableStateOf(0) }

    val smartPauseLevel by viewModel.settingsRepository.rsvpSmartPauseLevelFlow.collectAsState(initial = "Normal")

    val longWordDelay by viewModel.settingsRepository.rsvpLongWordDelayFlow.collectAsState(initial = true)

    val paragraphDelay by viewModel.settingsRepository.rsvpParagraphDelayFlow.collectAsState(initial = "Normal")

    val currentPage = pages.getOrNull(currentPageIndex)

    // ---- Animated reading guide (Guide mode) ----
    val guideColorName by viewModel.settingsRepository.readingGuideColorFlow.collectAsState(initial = ReadingGuideColor.DEFAULT)
    val guideColor = remember(guideColorName) { ReadingGuideColor.resolve(guideColorName).color }
    val guideThickness by viewModel.settingsRepository.readingGuideThicknessFlow.collectAsState(initial = 3f)
    val guideGlow by viewModel.settingsRepository.readingGuideGlowFlow.collectAsState(initial = 0.6f)

    var guidePlan by remember { mutableStateOf<ReadingGuidePlan?>(null) }
    var guideCursor by remember { mutableStateOf<ReadingGuideCursor?>(null) }

    val guidePageText = remember(currentPageIndex, pages) {
        pages.getOrNull(currentPageIndex)?.paragraphs?.joinToString("\n\n").orEmpty()
    }

    // The plan is rebuilt from the real laid-out text geometry whenever the layout changes.
    LaunchedEffect(textLayoutResult, guidePageText, fontSizeSp, lineSpacing, fontFamilyName, mode) {
        if (mode != "Guide") {
            guidePlan = null
            guideCursor = null
            return@LaunchedEffect
        }
        val layout = textLayoutResult
        guidePlan = if (layout != null && guidePageText.isNotEmpty()) {
            ReadingGuidePlanBuilder.build(layout, guidePageText)
        } else null
    }

    // While paused, seeking / page changes must move the guide without any playback running.
    LaunchedEffect(pageProgress, currentPageIndex, mode, guidePlan, isPlaying) {
        if (mode != "Guide" || isPlaying) return@LaunchedEffect
        val plan = guidePlan ?: return@LaunchedEffect
        guideCursor = ReadingGuide.cursorAt(plan, ReadingGuide.consumedWeightAt(plan, pageProgress * plan.totalWords))
    }

    val currentPageWords = currentPage?.wordCount() ?: 0

    val currentWordIndex = currentPage?.let { it.startGlobalIndex + (pageProgress * currentPageWords).toInt() }

    val sampledWordIndex = if (showControls && currentWordIndex != null) (currentWordIndex / 50) * 50 else null

    val readingEstimate = remember(document, sampledWordIndex, showControls, wpm, smartPauseLevel, longWordDelay, paragraphDelay) {

        if (showControls && document != null && currentWordIndex != null && document!!.totalWords > 0) {

            ReadingTimeEstimator().estimate(document!!, currentWordIndex, wpm, smartPauseLevel, longWordDelay, paragraphDelay)

        } else null

    }

    LaunchedEffect(document, fontSizeSp, isLoading) {

        if (isLoading) return@LaunchedEffect
        val doc = document ?: return@LaunchedEffect
        val resumeIndex = currentWordIndex ?: savedGlobalIndex
        val newPages = PaginationEngine.paginate(doc, fontSizeSp)

        pages = newPages

        val targetIndex = newPages.indexOfFirst { page ->

            resumeIndex >= page.startGlobalIndex && resumeIndex < page.startGlobalIndex + page.wordCount()

        }.coerceAtLeast(0)

        currentPageIndex = targetIndex

        val targetPage = newPages.getOrNull(targetIndex)

        val wordsOnTargetPage = targetPage?.wordCount() ?: 0

        pageProgress = if (targetPage != null && wordsOnTargetPage > 0) {

            (resumeIndex - targetPage.startGlobalIndex).coerceIn(0, wordsOnTargetPage).toFloat() / wordsOnTargetPage

        } else 0f

        textScrollState.scrollTo(0)

    }

    // In Guide mode the control panel would cover the line being read, so it steps aside while
    // playback runs and comes back as soon as the reader pauses.
    LaunchedEffect(isPlaying, mode) {
        if (mode != "Guide") return@LaunchedEffect
        if (isPlaying) {
            delay(3000)
            showControls = false
        } else {
            showControls = true
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, mode) {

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

    LaunchedEffect(isPlaying, mode) {

        if (isPlaying) {

            val bookUri = viewModel.bookUriString

            val bookTitle = document?.title ?: "Bilinmeyen Kitap"

            // The session must record the real document type: this screen reads both EPUB and PDF.
            val docType = if (document?.isPdf == true) "PDF" else "EPUB"

            

            val page = pages.getOrNull(currentPageIndex)

            val currentWordGlobal = (page?.startGlobalIndex ?: 0) + ((pageProgress * (page?.paragraphs?.sumOf { p -> p.split(Regex("\\s+")).size } ?: 1)).toInt())

            

            viewModel.sessionTracker.startOrUpdateSession(

                bookUri = bookUri,

                bookTitle = bookTitle,

                documentType = docType,

                readingMode = mode,

                startWord = currentWordGlobal

            )

            viewModel.sessionTracker.resume()

        } else {

            viewModel.sessionTracker.pause()

        }

    }

    

    LaunchedEffect(currentPageIndex, pages) {

        if (pages.isNotEmpty() && currentPageIndex in pages.indices) {

            val page = pages[currentPageIndex]

            viewModel.saveProgress(page.startGlobalIndex, page.sourcePdfPage, document?.totalSourcePages ?: -1)

        }

    }

    LaunchedEffect(currentWordIndex, currentPageIndex, pages) {

        val page = pages.getOrNull(currentPageIndex) ?: return@LaunchedEffect

        val wordIndex = currentWordIndex ?: return@LaunchedEffect

        delay(500)

        viewModel.saveProgress(wordIndex, page.sourcePdfPage, document?.totalSourcePages ?: -1)

    }

    val activeLineForScroll = remember(textLayoutResult, currentPage, pageProgress, mode, guideCursor) {
        val layout = textLayoutResult
        val page = currentPage
        if (mode == "Guide") {
            guideCursor?.lineIndex
        } else if (mode == "Line" && layout != null && page != null) {
            eyeGuideActiveLine(layout.lineWordCounts(page.paragraphs.joinToString("\n\n")), pageProgress)
        } else null
    }

    LaunchedEffect(activeLineForScroll, currentPageIndex, mode, textViewportHeight) {
        if ((mode != "Line" && mode != "Guide") || textViewportHeight <= 0) return@LaunchedEffect
        val layout = textLayoutResult ?: return@LaunchedEffect
        val activeLine = activeLineForScroll ?: return@LaunchedEffect
        val top = layout.getLineTop(activeLine).toInt()
        val bottom = layout.getLineBottom(activeLine).toInt()
        val viewportBottom = textScrollState.value + textViewportHeight
        if (top < textScrollState.value || bottom > viewportBottom) {
            textScrollState.animateScrollTo((top - textViewportHeight / 3).coerceAtLeast(0))
        }
    }

    LaunchedEffect(isPlaying, currentPageIndex, playbackResetKey, mode, guidePlan) {

        if (mode == "Guide") {
            val playbackPageIndex = currentPageIndex
            val plan = guidePlan
            if (!isPlaying || plan == null || plan.totalWeight <= 0f) return@LaunchedEffect
            val wordsInPage = plan.totalWords.coerceAtLeast(1)
            var anchorWeight = ReadingGuide.consumedWeightAt(plan, pageProgress * wordsInPage)
            var anchorElapsed = android.os.SystemClock.elapsedRealtime()
            var lastWpm = latestWpm
            var finished = anchorWeight >= plan.totalWeight - 0.001f
            // `finished` also ends the loop: otherwise the page would freeze at its last word
            // with playback still reported as running.
            while (isPlaying && currentPageIndex == playbackPageIndex && !finished) {
                androidx.compose.runtime.withFrameMillis {
                    if (currentPageIndex != playbackPageIndex) return@withFrameMillis
                    val now = android.os.SystemClock.elapsedRealtime()
                    val currentWpm = latestWpm.coerceAtLeast(1)
                    // A WPM change re-anchors on the current position: the speed changes
                    // instantly and the guide never jumps.
                    if (lastWpm != currentWpm) {
                        anchorWeight = guideCursor?.consumedWeight ?: anchorWeight
                        anchorElapsed = now
                        lastWpm = currentWpm
                    }
                    val consumed = anchorWeight + (now - anchorElapsed) * currentWpm / 60_000f
                    if (consumed >= plan.totalWeight - 0.001f) finished = true
                    val cursor = ReadingGuide.cursorAt(plan, consumed)
                    if (cursor != null) {
                        guideCursor = cursor
                        pageProgress = ((cursor.wordIndex + cursor.wordFraction) / wordsInPage).coerceIn(0f, 1f)
                        viewModel.sessionTracker.updateProgress(
                            (pages.getOrNull(playbackPageIndex)?.startGlobalIndex ?: 0) + (pageProgress * wordsInPage).toInt()
                        )
                    }
                }
            }
            if (currentPageIndex == playbackPageIndex && isPlaying && finished) {
                if (playbackPageIndex < pages.lastIndex) {
                    pageProgress = 0f
                    currentPageIndex = playbackPageIndex + 1
                    guideCursor = null
                    textScrollState.scrollTo(0)
                } else isPlaying = false
            }
            return@LaunchedEffect
        }
        if (isPlaying && pages.isNotEmpty()) {

            val playbackPageIndex = currentPageIndex
            val playbackPage = pages.getOrNull(playbackPageIndex) ?: return@LaunchedEffect
            val totalWordsInPage = playbackPage.wordCount().coerceAtLeast(1)

            var segmentStart = pageProgress

            var segmentStartedAt = android.os.SystemClock.elapsedRealtime()

            var lastWpm = latestWpm

            while (pageProgress < 1f && isPlaying && currentPageIndex == playbackPageIndex) {

                androidx.compose.runtime.withFrameMillis {

                    if (currentPageIndex != playbackPageIndex) return@withFrameMillis
                    val now = android.os.SystemClock.elapsedRealtime()

                    val currentWpm = latestWpm.coerceAtLeast(1)

                    if (lastWpm != currentWpm) {

                        segmentStart = pageProgress

                        segmentStartedAt = now

                        lastWpm = currentWpm

                    }

                    val duration = ((1f - segmentStart) * totalWordsInPage * 60_000.0 / currentWpm).toLong()

                    pageProgress = eyeGuideProgress(segmentStart, now - segmentStartedAt, duration, latestMotion)

                    viewModel.sessionTracker.updateProgress(playbackPage.startGlobalIndex + (pageProgress * totalWordsInPage).toInt())

                }

            }

            if (currentPageIndex == playbackPageIndex && pageProgress >= 0.99f && isPlaying) {

                if (playbackPageIndex < pages.lastIndex) {

                    pageProgress = 0f
                    currentPageIndex = playbackPageIndex + 1
                    textScrollState.scrollTo(0)

                } else isPlaying = false

            }

        }

    }

    fun changeLineOrPage(lineDelta: Int, pageDelta: Int) {

        coroutineScope.launch {

            val layout = textLayoutResult ?: return@launch

            val text = currentPage?.paragraphs?.joinToString("\n\n").orEmpty()

            val lineWordCounts = layout.lineWordCounts(text)

            val activeLine = eyeGuideActiveLine(lineWordCounts, pageProgress) ?: 0

            if (pageDelta != 0) {

                val newPage = (currentPageIndex + pageDelta).coerceIn(0, pages.lastIndex.coerceAtLeast(0))

                if (newPage != currentPageIndex) {

                    pageProgress = 0f
                    currentPageIndex = newPage

                    textScrollState.scrollTo(0)

                }

            } else if (lineDelta != 0) {

                var targetLine = activeLine + lineDelta

                while (targetLine in lineWordCounts.indices && lineWordCounts[targetLine] == 0) {

                    targetLine += if (lineDelta < 0) -1 else 1

                }

                if (targetLine in lineWordCounts.indices) {

                    pageProgress = eyeGuideProgressAtLineStart(lineWordCounts, targetLine)

                } else if (targetLine < 0 && currentPageIndex > 0) {

                    pageProgress = 0f
                    currentPageIndex--

                    textScrollState.scrollTo(0)

                } else if (targetLine >= lineWordCounts.size && currentPageIndex < pages.lastIndex) {

                    pageProgress = 0f
                    currentPageIndex++

                    textScrollState.scrollTo(0)

                }

                playbackResetKey++

            }

        }

    }

    Box(

        modifier = Modifier

            .fillMaxSize()

            .background(MaterialTheme.colorScheme.background)

            .windowInsetsPadding(WindowInsets.safeDrawing)

    ) {

        if (isLoading || pages.isEmpty()) {

            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.onBackground)

        } else {

            val page = pages[currentPageIndex]

            val fullText = page.paragraphs.joinToString("\n\n")

            val annotatedString = remember(fullText, bionicLevel) {

                BionicTextBuilder.build(fullText, bionicLevel)

            }

            Box(

                modifier = Modifier

                    .fillMaxSize()

                    .pointerInput(Unit) {

                        detectTapGestures(onTap = { showControls = !showControls })

                    }

                    .padding(start = 16.dp, end = 16.dp, top = 72.dp, bottom = 120.dp)
                    .onSizeChanged { textViewportHeight = it.height },

                contentAlignment = Alignment.TopStart

            ) {

                Column(modifier = Modifier.fillMaxSize().verticalScroll(textScrollState)) {

                    Box {

                        Text(

                            text = annotatedString,

                            color = MaterialTheme.colorScheme.onBackground,

                            fontSize = fontSizeSp.sp,

                            fontFamily = currentFontFamily,

                            lineHeight = (fontSizeSp * lineSpacing).sp,

                            modifier = Modifier.fillMaxWidth(),

                            onTextLayout = { result ->

                                textLayoutResult = result

                                totalLines = result.lineCount

                            }

                        )

                // Render line highlighting and the geometry based eye guide.

                Box(modifier = Modifier.matchParentSize()) {

                    textLayoutResult?.let { layoutResult ->

                        if (layoutResult.lineCount > 0) {

                            if (mode == "Guide") {
                                val cursor = guideCursor
                                val plan = guidePlan
                                val line = cursor?.let { plan?.lines?.getOrNull(it.lineIndex) }
                                if (cursor != null && line != null) {
                                    val gapPx = with(density) { 3.dp.toPx() }
                                    val strokePx = with(density) { guideThickness.dp.toPx() }
                                    val baselineY = cursor.yPx + gapPx
                                    val startX = line.leftPx
                                    // While paused the guide stays clearly visible at the exact stop point so
                                    // the reader can see where they are; during playback it fades in/out
                                    // at line boundaries for a natural hand-off.
                                    val alpha = if (isPlaying) cursor.alpha else maxOf(cursor.alpha, 0.85f)
                                    val endX = if (isPlaying) {
                                        cursor.xPx
                                    } else {
                                        maxOf(cursor.xPx, startX + with(density) { 14.dp.toPx() })
                                    }
                                    if (endX > startX + 1f && alpha > 0.01f) {
                                        Canvas(modifier = Modifier.fillMaxSize()) {
                                            if (guideGlow > 0.01f) {
                                                drawLine(
                                                    color = guideColor.copy(alpha = 0.13f * guideGlow * alpha),
                                                    start = Offset(startX, baselineY),
                                                    end = Offset(endX, baselineY),
                                                    strokeWidth = strokePx * 5f,
                                                    cap = StrokeCap.Round
                                                )
                                                drawLine(
                                                    color = guideColor.copy(alpha = 0.26f * guideGlow * alpha),
                                                    start = Offset(startX, baselineY),
                                                    end = Offset(endX, baselineY),
                                                    strokeWidth = strokePx * 2.4f,
                                                    cap = StrokeCap.Round
                                                )
                                            }
                                            drawLine(
                                                color = guideColor.copy(alpha = 0.95f * alpha),
                                                start = Offset(startX, baselineY),
                                                end = Offset(endX, baselineY),
                                                strokeWidth = strokePx,
                                                cap = StrokeCap.Round
                                            )
                                            drawCircle(
                                                color = guideColor.copy(alpha = 0.9f * alpha),
                                                radius = strokePx * 1.5f,
                                                center = Offset(endX, baselineY)
                                            )
                                        }
                                    }
                                }
                            } else if (mode == "Line") {

                                val lineWordCounts = layoutResult.lineWordCounts(fullText)

                                val activeLine = eyeGuideActiveLine(lineWordCounts, pageProgress) ?: return@let

                                val top = layoutResult.getLineTop(activeLine)

                                val bottom = layoutResult.getLineBottom(activeLine)

                                Box(Modifier.absoluteOffset(y = with(density) { top.toDp() }).fillMaxWidth().height(with(density) { (bottom - top).toDp() }).background(resolvedColor.copy(alpha = highlightAlpha)))

                            } else if (mode == "EyeGuide") {

                                val linePoints = (0 until layoutResult.lineCount).map { line ->

                                    val start = layoutResult.getLineStart(line)

                                    val end = layoutResult.getLineEnd(line, visibleEnd = true).coerceAtMost(fullText.length)

                                    val wordStarts = (start until end).filter { offset ->

                                        fullText[offset].isLetterOrDigit() && (offset == start || !fullText[offset - 1].isLetterOrDigit())

                                    }

                                    val belowLineY = layoutResult.getLineBottom(line) + with(density) { 3.dp.toPx() }

                                    if (wordStarts.isEmpty()) listOf(EyeGuidePoint(layoutResult.getLineLeft(line), belowLineY))

                                    else wordStarts.map { offset -> EyeGuidePoint(layoutResult.getBoundingBox(offset).left, belowLineY) }

                                }

                                val path = if (eyeGuidePath == "Sütun şeklinde") EyeGuidePath.COLUMN else EyeGuidePath.LINE

                                val points = eyeGuidePathPoints(linePoints, path)

                                val point = eyeGuidePosition(points, pageProgress, eyeGuideMotion) ?: return@let

                                val rowIndex = if (path == EyeGuidePath.LINE) {

                                    eyeGuideActiveRow(linePoints, pageProgress) ?: return@let

                                } else {

                                    (0 until layoutResult.lineCount).minByOrNull { line ->

                                        kotlin.math.abs(layoutResult.getLineBottom(line) + with(density) { 3.dp.toPx() } - point.y)

                                    } ?: return@let

                                }

                                val rowPoints = linePoints[rowIndex].sortedBy { it.x }

                                val rawGuideX = point.x.coerceIn(layoutResult.getLineLeft(rowIndex), layoutResult.getLineRight(rowIndex))

                                val nextX = rowPoints.firstOrNull { it.x > rawGuideX }?.x ?: layoutResult.getLineRight(rowIndex)

                                val guideWidth = (nextX - rawGuideX).coerceIn(with(density) { 10.dp.toPx() }, with(density) { 48.dp.toPx() })

                                val maxGuideX = maxOf(0f, layoutResult.size.width.toFloat() - guideWidth)

                                val guideX = rawGuideX.coerceIn(0f, maxGuideX)

                                val guideY = layoutResult.getLineBottom(rowIndex) + with(density) { 3.dp.toPx() }

                                val guideHeight = with(density) { 3.dp.toPx() }

                                if (guideY + guideHeight <= layoutResult.size.height) {

                                    Box(

                                        Modifier

                                            .absoluteOffset(x = with(density) { guideX.toDp() }, y = with(density) { guideY.toDp() })

                                            .width(with(density) { guideWidth.toDp() })

                                            .height(3.dp)

                                            .background(resolvedColor, shape = CircleShape)

                                    )

                                }

                            }

                        }

                    }

                        }

                    }

                }

            }

        }

        AnimatedVisibility(

            visible = showControls,

            enter = slideInVertically(initialOffsetY = { -it }),

            exit = slideOutVertically(targetOffsetY = { -it }),

            modifier = Modifier.align(Alignment.TopCenter)

        ) {

            TopAppBar(

                title = {
                    Text(
                        when (mode) {
                            "Line" -> "Satır Bazlı Okuma"
                            "Guide" -> "Hareketli Okuma Rehberi"
                            else -> "Göz Rehberi"
                        },
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },

                navigationIcon = {

                    IconButton(onClick = { navController.popBackStack() }) {

                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = MaterialTheme.colorScheme.onBackground)

                    }

                },

                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.95f))

            )

        }

        AnimatedVisibility(

            visible = showControls,

            enter = slideInVertically(initialOffsetY = { it }),

            exit = slideOutVertically(targetOffsetY = { it }),

            modifier = Modifier.align(Alignment.BottomCenter)

        ) {

            Surface(

                color = MaterialTheme.colorScheme.background.copy(alpha = 0.95f),

                modifier = Modifier.fillMaxWidth()

            ) {

                Column(modifier = Modifier.padding(16.dp)) {

                    Row(

                        modifier = Modifier.fillMaxWidth(),

                        horizontalArrangement = Arrangement.SpaceEvenly,

                        verticalAlignment = Alignment.CenterVertically

                    ) {

                        IconButton(onClick = { changeLineOrPage(0, -1) }) {

                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Önceki Sayfa", tint = MaterialTheme.colorScheme.onBackground)

                        }

                        

                        IconButton(onClick = { changeLineOrPage(-1, 0) }) {

                            Icon(Icons.Filled.KeyboardArrowUp, "Önceki Satır", tint = MaterialTheme.colorScheme.onBackground)

                        }

                        IconButton(onClick = { isPlaying = !isPlaying }) {

                            Icon(

                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,

                                contentDescription = "Play/Pause",

                                tint = MaterialTheme.colorScheme.onBackground,

                                modifier = Modifier.size(48.dp)

                            )

                        }

                        IconButton(onClick = { changeLineOrPage(1, 0) }) {

                            Icon(Icons.Filled.KeyboardArrowDown, "Sonraki Satır", tint = MaterialTheme.colorScheme.onBackground)

                        }

                        

                        IconButton(onClick = { changeLineOrPage(0, 1) }) {

                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Sonraki Sayfa", tint = MaterialTheme.colorScheme.onBackground)

                        }

                    }

                    

                    Spacer(modifier = Modifier.height(16.dp))

                    

                    Text("Hız (WPM): $wpm", color = MaterialTheme.colorScheme.onBackground)

                    if (readingEstimate != null) {

                        Text(

                            text = if (readingEstimate.remainingWords == 0) "Kitap tamamlandı" else

                                "Kalan ${readingEstimate.remainingWords} kelime • ${ReadingTimeEstimator.formatDuration(readingEstimate.remainingMinutes)} • Bitiş ~${readingEstimate.completionTime}",

                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),

                            fontSize = 12.sp

                        )

                    } else if (document != null) {

                        Text("Okuma süresi hesaplanamıyor", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f), fontSize = 12.sp)

                    }

                    Slider(

                        value = wpm.toFloat(),

                        onValueChange = { coroutineScope.launch { viewModel.settingsRepository.setRsvpWpm(it.toInt()) } },

                        valueRange = 100f..1000f,

                        steps = 90

                    )

                    if (mode == "Guide") {

                        Spacer(modifier = Modifier.height(16.dp))

                        Text("Çizgi Rengi", color = MaterialTheme.colorScheme.onBackground)

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        ) {
                            ReadingGuideColor.entries.forEach { entry ->
                                val isSelected = entry.displayName == guideColorName
                                Button(
                                    onClick = { coroutineScope.launch { viewModel.settingsRepository.setReadingGuideColor(entry.displayName) } },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                                ) {
                                    Box(modifier = Modifier.size(10.dp).background(entry.color, CircleShape))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        entry.displayName,
                                        color = MaterialTheme.colorScheme.background,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text("Kalınlık: ${(guideThickness * 10).toInt() / 10f} dp", color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp)

                        Slider(
                            value = guideThickness,
                            onValueChange = { value -> coroutineScope.launch { viewModel.settingsRepository.setReadingGuideThickness(value) } },
                            valueRange = 1f..8f,
                            steps = 13
                        )

                        Text("Parlaklık: %${(guideGlow * 100).toInt()}", color = MaterialTheme.colorScheme.onBackground, fontSize = 13.sp)

                        Slider(
                            value = guideGlow,
                            onValueChange = { value -> coroutineScope.launch { viewModel.settingsRepository.setReadingGuideGlow(value) } },
                            valueRange = 0f..1f,
                            steps = 9
                        )

                    } else if (mode == "EyeGuide") {

                        Spacer(modifier = Modifier.height(16.dp))

                        Text("Rehber Modu", color = MaterialTheme.colorScheme.onBackground)

                        FlowRow(

                            horizontalArrangement = Arrangement.spacedBy(8.dp),

                            verticalArrangement = Arrangement.spacedBy(8.dp),

                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)

                        ) {

                            listOf("Satır boyunca", "Sütun şeklinde").forEach { path ->

                                Button(

                                    onClick = { eyeGuidePath = path },

                                    colors = ButtonDefaults.buttonColors(

                                        containerColor = if (eyeGuidePath == path) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f)

                                    ),

                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),

                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)

                                ) {

                                    Text(path, color = MaterialTheme.colorScheme.background, fontSize = 12.sp, maxLines = 1, softWrap = false)

                                }

                            }

                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text("Hareket Biçimi", color = MaterialTheme.colorScheme.onBackground)

                        FlowRow(

                            horizontalArrangement = Arrangement.spacedBy(8.dp),

                            verticalArrangement = Arrangement.spacedBy(8.dp),

                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)

                        ) {

                            EyeGuideMotion.entries.forEach { motion ->

                                Button(

                                    onClick = { coroutineScope.launch { viewModel.settingsRepository.setEyeGuideMotionMode(motion.displayName) } },

                                    colors = ButtonDefaults.buttonColors(containerColor = if (eyeGuideMotion == motion) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f)),

                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),

                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)

                                ) { Text(motion.displayName, color = MaterialTheme.colorScheme.background, fontSize = 11.sp, maxLines = 1, softWrap = false) }

                            }

                        }

                        if (eyeGuideMotion == EyeGuideMotion.WORD_STEP) {

                            Text("Kelime adımı, metin düzeninden ölçülen karakter kutularıyla yaklaşık hizalanır.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f), fontSize = 11.sp)

                        }

                    } else if (mode == "Line") {

                        Spacer(modifier = Modifier.height(16.dp))

                        Text("Biyonik Okuma Vurgusu", color = MaterialTheme.colorScheme.onBackground)

                        FlowRow(

                            horizontalArrangement = Arrangement.spacedBy(8.dp),

                            verticalArrangement = Arrangement.spacedBy(8.dp),

                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)

                        ) {

                            listOf("Hiçbiri", "%30 (Hafif)", "%50 (Orta)", "%70 (Güçlü)").forEach { level ->

                                Button(

                                    onClick = { coroutineScope.launch { viewModel.settingsRepository.setBionicLevel(level) } },

                                    colors = ButtonDefaults.buttonColors(

                                        containerColor = if (bionicLevelStr == level) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f)

                                    ),

                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),

                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)

                                ) {

                                    Text(level.split(" ").first(), color = MaterialTheme.colorScheme.background, fontSize = 12.sp, maxLines = 1, softWrap = false)

                                }

                            }

                        }

                    }

                }

            }

        }

    }

}

