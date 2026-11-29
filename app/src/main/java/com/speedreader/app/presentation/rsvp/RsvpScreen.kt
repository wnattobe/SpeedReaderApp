package com.speedreader.app.presentation.rsvp

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import com.speedreader.app.domain.rsvp.ORPCalculator
import com.speedreader.app.domain.rsvp.ReadingTimeEstimator
import com.speedreader.app.domain.rsvp.RsvpAccentColors
import com.speedreader.app.domain.rsvp.RsvpAnchor
import com.speedreader.app.domain.rsvp.RsvpChunk
import com.speedreader.app.domain.rsvp.RsvpChunkManager
import com.speedreader.app.domain.rsvp.RsvpDisplay
import com.speedreader.app.domain.rsvp.RsvpDisplayState
import com.speedreader.app.domain.rsvp.RsvpFocalGlyph
import com.speedreader.app.domain.rsvp.RsvpGroupMeasurement
import com.speedreader.app.domain.rsvp.RsvpPageRange
import com.speedreader.app.domain.rsvp.RsvpPageTypographyPlan
import com.speedreader.app.domain.rsvp.RsvpTypographyCalculator
import com.speedreader.app.domain.text.graphemeRanges
import com.speedreader.app.domain.text.isWhitespaceAt
import com.speedreader.app.presentation.utils.BionicLevel
import com.speedreader.app.presentation.utils.BionicTextBuilder
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RsvpScreen(
    navController: NavController,
    viewModel: RsvpViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val orpCalculator = remember { ORPCalculator() }
    // Plan effects can overlap briefly on cancellation. Their per-group measurements are cached locally.
    val planTextMeasurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val engine = viewModel.engine

    LaunchedEffect(Unit) {
        viewModel.loadDocument(context)
    }

    val isLoading by viewModel.isLoading.collectAsState()
    val isPlaying by engine.isPlaying.collectAsState()
    val display by engine.display.collectAsState()
    val planFallbackNotice by engine.planFallbackNotice.collectAsState()

    LaunchedEffect(planFallbackNotice) {
        if (planFallbackNotice) {
            delay(4000)
            engine.consumePlanFallbackNotice()
        }
    }
    val currentIndex = display.index
    val currentPdfPage by engine.currentPdfPage.collectAsState()
    val currentSectionTitle by engine.currentSectionTitle.collectAsState()

    val totalWords by viewModel.totalWords.collectAsState()
    val isPdf by viewModel.isPdf.collectAsState()
    val totalSourcePages by viewModel.totalSourcePages.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val document = display.revision.document

    val dynamicPages by viewModel.dynamicPages.collectAsState()

    // Settings
    val wpm by viewModel.settingsRepository.rsvpWpmFlow.collectAsState(initial = 300)
    val skipAmount by viewModel.settingsRepository.rsvpSkipAmountFlow.collectAsState(initial = 10)
    val rsvpFontSizeSp by viewModel.settingsRepository.rsvpFontSizeFlow.collectAsState(initial = 44f)
    val rsvpFontSizeMode by viewModel.settingsRepository.rsvpFontSizeModeFlow.collectAsState(initial = "Manuel")
    val fontFamilyName by viewModel.settingsRepository.fontFamilyFlow.collectAsState(initial = "System")
    val chunkMode by viewModel.settingsRepository.rsvpChunkModeFlow.collectAsState(initial = "Tek Kelime")
    val alignmentMode by viewModel.settingsRepository.rsvpAlignmentModeFlow.collectAsState(initial = "Öbek merkezi")
    val rsvpLetterColorName by viewModel.settingsRepository.rsvpLetterColorFlow.collectAsState(initial = RsvpAccentColors.DEFAULT)
    val rsvpLetterColor = remember(rsvpLetterColorName) { RsvpAccentColors.resolve(rsvpLetterColorName) }

    val bionicLevelStr by viewModel.settingsRepository.bionicLevelFlow.collectAsState(initial = "Hiçbiri")
    val bionicLevel = remember(bionicLevelStr) {
        when (bionicLevelStr) {
            "%30 (Hafif)" -> BionicLevel.LIGHT
            "%50 (Orta)" -> BionicLevel.MEDIUM
            "%70 (Güçlü)" -> BionicLevel.STRONG
            else -> BionicLevel.NONE
        }
    }

    var showSettings by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    // Measured bar heights so the reading stage can never be covered by them.
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    var controlsHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeight = with(density) { topBarHeightPx.toDp() }
    val controlsHeight = with(density) { controlsHeightPx.toDp() }
    var lastAutoFitSize by remember(display.revision.documentGeneration) {
        mutableFloatStateOf(RsvpTypographyCalculator.MIN_READABLE_FONT_SIZE_SP)
    }
    val autoFitFontSize = display.fontSizeSp ?: lastAutoFitSize
    LaunchedEffect(display.fontSizeSp) {
        display.fontSizeSp?.let { lastAutoFitSize = it }
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, engine) {
        engine.attachRenderer()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                engine.pause()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            engine.detachRenderer()
            viewModel.finishReadingSession()
            viewModel.saveProgress()
        }
    }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            delay(3000)
            controlsVisible = false
        } else {
            controlsVisible = true
        }
    }

    var pageChangeIndicator by remember { mutableStateOf("") }
    var isFirstLoad by remember { mutableStateOf(true) }

    val currentPageDisplay = if (isPdf && currentPdfPage > 0) {
        currentPdfPage
    } else if (dynamicPages.isNotEmpty()) {
        dynamicPages.indexOfLast { it.startGlobalIndex <= currentIndex }.coerceAtLeast(0) + 1
    } else {
        (currentIndex / 250) + 1
    }

    val totalPagesDisplay = if (isPdf && totalSourcePages > 0) {
        totalSourcePages
    } else if (dynamicPages.isNotEmpty()) {
        dynamicPages.size
    } else {
        (totalWords / 250) + 1
    }

    LaunchedEffect(currentPageDisplay, currentSectionTitle) {
        if (isFirstLoad) {
            isFirstLoad = false
            return@LaunchedEffect
        }
        val indicatorText = if (isPdf) "Sayfa: $currentPageDisplay" else "$currentSectionTitle - Sayfa $currentPageDisplay"
        if (indicatorText.isNotEmpty()) {
            pageChangeIndicator = indicatorText
            delay(1500)
            if (pageChangeIndicator == indicatorText) {
                pageChangeIndicator = ""
            }
        }
    }

    val progress = if (totalWords > 0) currentIndex.toFloat() / totalWords else 0f
    val readingTimeCosts by viewModel.readingTimeCosts.collectAsState()
    val readingEstimate = remember(readingTimeCosts, document, currentIndex, controlsVisible, wpm) {
        if (controlsVisible) readingTimeCosts?.takeIf { it.document === document }?.estimate(currentIndex, wpm) else null
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121212))
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        controlsVisible = !controlsVisible
                        if (controlsVisible) {
                            viewModel.engine.pause()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Color.White)
                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = errorMessage ?: "",
                        color = Color.LightGray,
                        fontSize = 14.sp
                    )
                }
            }
        } else if (errorMessage != null) {
            SelectionContainer {
                Text(
                    text = "Hata:\n${errorMessage}",
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                        .verticalScroll(rememberScrollState())
                )
            }
        } else {
            // The reading stage must stay clear of the top bar and the control panel. In
            // landscape the panel is tall enough to cover a window-centred stage, so the stage
            // is placed between the two measured bars instead.
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topBarHeight, bottom = controlsHeight),
                contentAlignment = Alignment.Center
            ) {
                val stageHeight = minOf(200.dp, (maxHeight - 8.dp).coerceAtLeast(72.dp))

                // Main RSVP Text Area (Fixed Stationary Focus Point & Adaptive Fit)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(stageHeight),
                    contentAlignment = Alignment.Center
                ) {
                // 1. Text Layer inside BoxWithConstraints
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    val boxWidthPx = constraints.maxWidth.toFloat()
                    val boxHeightPx = constraints.maxHeight.toFloat()
                    val markerXPx = boxWidthPx / 2f
                    val resolvedFontFamily = remember(fontFamilyName) {
                        when (fontFamilyName) {
                            "Serif" -> FontFamily.Serif
                            "Sans-Serif" -> FontFamily.SansSerif
                            else -> FontFamily.Default
                        }
                    }
                    val baseStyle = remember(resolvedFontFamily) {
                        TextStyle(
                            fontWeight = FontWeight.Medium,
                            fontFamily = resolvedFontFamily,
                            fontSynthesis = FontSynthesis.None
                        )
                    }
                    val pageRanges = remember(document, dynamicPages, isPdf) {
                        document?.let { rsvpPageRanges(it, dynamicPages, isPdf) }.orEmpty()
                    }
                    val pagePlans = remember(
                        document, dynamicPages, isPdf, chunkMode, alignmentMode,
                        fontFamilyName, boxWidthPx, boxHeightPx, density.density, density.fontScale,
                        bionicLevel, rsvpFontSizeMode
                    ) { mutableMapOf<RsvpPageRange, RsvpPageTypographyPlan>() }
                    val planTargetIndex = display.waitingForIndex ?: currentIndex
                    val currentPageRange = pageRanges.lastOrNull { it.startIndex <= planTargetIndex }
                        ?: pageRanges.firstOrNull()
                    val nextPageRange = currentPageRange?.let { page ->
                        pageRanges.firstOrNull { it.startIndex > page.startIndex }
                    }
                    val revision = display.revision

                    LaunchedEffect(
                        revision, pageRanges, currentPageRange, nextPageRange, chunkMode, alignmentMode,
                        baseStyle, boxWidthPx, boxHeightPx, density, bionicLevel, rsvpFontSizeMode
                    ) {
                        val autoFit = rsvpFontSizeMode == "Otomatik Sığdır"
                        engine.setPagePlanRequirement(revision, autoFit, pageRanges)
                        if (!autoFit) {
                            engine.setTypographyPlans(revision, emptyList())
                            return@LaunchedEffect
                        }
                        val doc = revision.document ?: return@LaunchedEffect
                        val rangesToPlan = listOfNotNull(currentPageRange, nextPageRange)
                        pagePlans.keys.retainAll(rangesToPlan.toSet())
                        if (!engine.setTypographyPlans(revision, pagePlans.values.toList())) return@LaunchedEffect
                        if (boxWidthPx <= 0f || boxHeightPx <= 0f) return@LaunchedEffect

                        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                            for (range in rangesToPlan) {
                                if (range in pagePlans) continue
                                val plan = withContext(Dispatchers.Default) {
                                    try {
                                        measureRsvpPagePlan(
                                            document = doc,
                                            pageRange = range,
                                            chunkMode = chunkMode,
                                            alignmentMode = alignmentMode,
                                            bionicLevel = bionicLevel,
                                            textMeasurer = planTextMeasurer,
                                            baseStyle = baseStyle,
                                            orpCalculator = orpCalculator,
                                            viewportWidthPx = boxWidthPx,
                                            markerXPx = markerXPx,
                                            horizontalPaddingPx = with(density) { 12.dp.toPx() },
                                            availableHeightPx = minOf(
                                                boxHeightPx,
                                                with(density) {
                                                    maxOf(
                                                        68.dp,
                                                        (RsvpTypographyCalculator.MAX_FONT_SIZE_SP.sp * 1.55f).toDp()
                                                    ).toPx()
                                                }
                                            )
                                        )
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        android.util.Log.e(
                                            "RsvpScreen",
                                            "RSVP sayfa tipografisi hazırlanamadı (page ${range.startIndex})",
                                            e
                                        )
                                        null
                                    }
                                }
                                currentCoroutineContext().ensureActive()
                                if (plan != null) {
                                    if (!engine.setTypographyPlans(revision, pagePlans.values.toList() + plan)) {
                                        return@repeatOnLifecycle
                                    }
                                    pagePlans[range] = plan
                                }
                            }
                        }
                    }
                    RsvpReadingStage(
                        display = display,
                        onDisplayRendered = engine::onDisplayRendered,
                        chunkMode = chunkMode,
                        alignmentMode = alignmentMode,
                        baseStyle = baseStyle,
                        bionicLevel = bionicLevel,
                        letterColor = rsvpLetterColor,
                        fallbackFontSizeSp = if (rsvpFontSizeMode == "Otomatik Sığdır") autoFitFontSize else rsvpFontSizeSp,
                        showOverflowTip = rsvpFontSizeMode == "Manuel",
                        planFallbackNotice = planFallbackNotice
                    )
                }

                // 2. Stationary Crimson Focus Marker (Dedicated Foreground Layer, zIndex = 10f)
                // Guaranteed to draw on top of all text layers, invariant to word changes,
                // and dynamically scales the gap so large fonts never collide with ticks.
                val markerFontSizeSp = if (rsvpFontSizeMode == "Otomatik Sığdır") autoFitFontSize else rsvpFontSizeSp
                val dynamicMarkerGap = maxOf(68.dp, with(density) { (markerFontSizeSp.sp * 1.55f).toDp() }).coerceAtMost(160.dp)
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .zIndex(10f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(16.dp)
                            .background(Color(0xFFFF5252), RoundedCornerShape(1.dp))
                    )
                    Spacer(modifier = Modifier.height(dynamicMarkerGap))
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(16.dp)
                            .background(Color(0xFFFF5252), RoundedCornerShape(1.dp))
                    )
                }
            }
            }

            // Page Change Indicator Overlay (Flashes on change)
            AnimatedVisibility(
                visible = pageChangeIndicator.isNotEmpty(),
                enter = fadeIn(tween(300)) + slideInVertically(initialOffsetY = { -it }),
                exit = fadeOut(tween(500)) + slideOutVertically(targetOffsetY = { -it }),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
            ) {
                Box(
                    modifier = Modifier
                        .background(Color(0xFFFF5252).copy(alpha = 0.9f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text(pageChangeIndicator, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Persistent Faint Page/Progress Info while reading
            AnimatedVisibility(
                visible = !controlsVisible,
                enter = fadeIn(tween(1000)),
                exit = fadeOut(tween(300)),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 32.dp, end = 24.dp)
            ) {
                Text(
                    text = "Sayfa $currentPageDisplay / $totalPagesDisplay",
                    color = Color.White.copy(alpha = 0.3f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Light
                )
            }
        }

        // Top Bar (Animated)
        AnimatedVisibility(
            visible = controlsVisible,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onGloballyPositioned { if (it.size.height > 0) topBarHeightPx = it.size.height }
        ) {
            TopAppBar(
                title = {
                    Column {
                        Text(currentSectionTitle.takeIf { it.isNotBlank() } ?: "Hızlı Okuma", color = Color.White, fontSize = 16.sp)
                        if (isPdf && currentPdfPage > 0) {
                            Text("Sayfa: $currentPdfPage / $totalSourcePages", color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Filled.Settings, "Ayarlar", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Black.copy(alpha = 0.8f))
            )
        }

        // Bottom Controls (Animated)
        AnimatedVisibility(
            visible = controlsVisible,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onGloballyPositioned {
                    if (controlsVisible && it.size.height > 0) controlsHeightPx = it.size.height
                }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight * 0.55f)
                    .background(Color.Black.copy(alpha = 0.9f))
                    .padding(vertical = 16.dp, horizontal = 24.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                var showWpmMenu by remember { mutableStateOf(false) }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("$wpm WPM", color = Color.White, fontSize = 14.sp, modifier = Modifier.clickable { showWpmMenu = true }.padding(4.dp))

                    val pageInfo = "Sayfa: $currentPageDisplay / $totalPagesDisplay"
                    Text(pageInfo, color = Color.LightGray, fontSize = 14.sp, modifier = Modifier.padding(4.dp))

                    Text("%${(progress * 100).toInt()}", color = Color.LightGray, fontSize = 14.sp, modifier = Modifier.padding(4.dp))
                }

                if (readingEstimate != null) {
                    Text(
                        text = "Toplam: ${readingEstimate.totalWords} kelime • Kalan: ${readingEstimate.remainingWords} • " +
                            if (readingEstimate.remainingWords == 0) "Tamamlandı" else
                                "Kalan süre: ${ReadingTimeEstimator.formatDuration(readingEstimate.remainingMinutes)} • Tahmini bitiş: ${readingEstimate.completionTime}",
                        color = Color.LightGray,
                        fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                } else if (document != null) {
                    Text("Okuma süresi hesaplanamıyor", color = Color.LightGray, fontSize = 12.sp)
                }

                if (showWpmMenu) {
                    ModalBottomSheet(
                        onDismissRequest = { showWpmMenu = false },
                        containerColor = Color(0xFF1E1E1E)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("Okuma Hızı (WPM)", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 16.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { coroutineScope.launch { viewModel.settingsRepository.setRsvpWpm(maxOf(100, wpm - 10)) } }) {
                                    Icon(Icons.Filled.Remove, "Azalt", tint = Color.White)
                                }
                                Slider(
                                    value = wpm.toFloat(),
                                    onValueChange = { newVal -> coroutineScope.launch { viewModel.settingsRepository.setRsvpWpm(newVal.toInt()) } },
                                    valueRange = 100f..1000f,
                                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                    colors = SliderDefaults.colors(thumbColor = Color(0xFFFF5252), activeTrackColor = Color(0xFFFF5252))
                                )
                                IconButton(onClick = { coroutineScope.launch { viewModel.settingsRepository.setRsvpWpm(minOf(1000, wpm + 10)) } }) {
                                    Icon(Icons.Filled.Add, "Artir", tint = Color.White)
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf(200, 250, 300, 350, 400, 450, 500, 600, 700, 800)) { preset ->
                                    Button(
                                        onClick = { coroutineScope.launch { viewModel.settingsRepository.setRsvpWpm(preset) } },
                                        colors = ButtonDefaults.buttonColors(containerColor = if (wpm == preset) Color(0xFFFF5252) else Color.DarkGray)
                                    ) {
                                        Text("$preset", color = Color.White)
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(32.dp))
                        }
                    }
                }

                // WPM Slider
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text("Hız:", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.width(50.dp))
                    Slider(
                        value = wpm.toFloat(),
                        onValueChange = { newVal -> coroutineScope.launch { viewModel.settingsRepository.setRsvpWpm(newVal.toInt()) } },
                        valueRange = 100f..1000f,
                        colors = SliderDefaults.colors(
                            thumbColor = Color(0xFFFF5252),
                            activeTrackColor = Color(0xFFFF5252),
                            inactiveTrackColor = Color.DarkGray
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Progress Slider (Book Reading Position)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text("Konum:", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.width(50.dp))
                    Slider(
                        value = progress,
                        onValueChange = { newVal ->
                            viewModel.engine.seekTo((newVal * totalWords).toInt())
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color.White,
                            inactiveTrackColor = Color.DarkGray
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                // Seek & Play Controls
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.engine.seekToPreviousSentence() }) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = "Önceki Cümle", tint = Color.White, modifier = Modifier.size(32.dp))
                    }

                    IconButton(onClick = { viewModel.engine.skipWords(-skipAmount) }) {
                        Icon(Icons.Filled.FastRewind, contentDescription = "Geri $skipAmount", tint = Color.White, modifier = Modifier.size(32.dp))
                    }

                    FloatingActionButton(
                        onClick = { viewModel.engine.togglePlayPause() },
                        containerColor = Color(0xFFFF5252),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = "Oynat/Duraklat",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    IconButton(onClick = { viewModel.engine.skipWords(skipAmount) }) {
                        Icon(Icons.Filled.FastForward, contentDescription = "İleri $skipAmount", tint = Color.White, modifier = Modifier.size(32.dp))
                    }

                    IconButton(onClick = { viewModel.engine.seekToNextSentence() }) {
                        Icon(Icons.Filled.SkipNext, contentDescription = "Sonraki Cümle", tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                }
            }
        }
    }

    // Settings Bottom Sheet
    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            containerColor = Color(0xFF1E1E1E)
        ) {
            val smartPauseLevel by viewModel.settingsRepository.rsvpSmartPauseLevelFlow.collectAsState(initial = "Normal")
            val longWordDelay by viewModel.settingsRepository.rsvpLongWordDelayFlow.collectAsState(initial = true)
            val paragraphDelay by viewModel.settingsRepository.rsvpParagraphDelayFlow.collectAsState(initial = "Normal")
            val chunkMode by viewModel.settingsRepository.rsvpChunkModeFlow.collectAsState(initial = "Tek Kelime")
            val alignmentMode by viewModel.settingsRepository.rsvpAlignmentModeFlow.collectAsState(initial = "Öbek merkezi")
            val quickLetterColorName by viewModel.settingsRepository.rsvpLetterColorFlow.collectAsState(initial = RsvpAccentColors.DEFAULT)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .navigationBarsPadding()
            ) {
                item {
                    Text("Hızlı Okuma Ayarları", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(bottom = 16.dp))

                    // WPM Adjuster
                    Text("Hız (WPM): $wpm", color = Color.White)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                        IconButton(onClick = { coroutineScope.launch { viewModel.settingsRepository.setRsvpWpm(maxOf(50, wpm - 10)) } }) {
                            Icon(Icons.Filled.RemoveCircleOutline, "Azalt", tint = Color.White)
                        }
                        var localWpm by remember(wpm) { mutableStateOf(wpm.toFloat()) }
                        Slider(
                            value = localWpm,
                            onValueChange = { localWpm = it },
                            onValueChangeFinished = { coroutineScope.launch { viewModel.settingsRepository.setRsvpWpm(localWpm.toInt()) } },
                            valueRange = 100f..1000f,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            colors = SliderDefaults.colors(thumbColor = Color(0xFFFF5252), activeTrackColor = Color(0xFFFF5252))
                        )
                        IconButton(onClick = { coroutineScope.launch { viewModel.settingsRepository.setRsvpWpm(minOf(1000, wpm + 10)) } }) {
                            Icon(Icons.Filled.AddCircleOutline, "Artir", tint = Color.White)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Font Size Mode and Adjuster. Manual preference is retained when Auto Fit is selected.
                    Text(
                        "Yazı Boyutu: ${if (rsvpFontSizeMode == "Manuel") rsvpFontSizeSp.toInt() else autoFitFontSize.toInt()}sp",
                        color = Color.White
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Manuel", "Otomatik Sığdır").forEach { mode ->
                            Button(
                                onClick = { coroutineScope.launch { viewModel.settingsRepository.setRsvpFontSizeMode(mode) } },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (rsvpFontSizeMode == mode) Color(0xFFFF5252) else Color(0xFF2C2C2C)
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(mode, color = Color.White, fontSize = 13.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                        Text("A-", color = Color.White, fontWeight = FontWeight.Bold)
                        var localFontSize by remember(rsvpFontSizeSp) { mutableStateOf(rsvpFontSizeSp) }
                        Slider(
                            value = localFontSize,
                            onValueChange = { localFontSize = it },
                            onValueChangeFinished = { coroutineScope.launch { viewModel.settingsRepository.setRsvpFontSize(localFontSize) } },
                            enabled = rsvpFontSizeMode == "Manuel",
                            valueRange = 16f..80f,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            colors = SliderDefaults.colors(thumbColor = Color(0xFFFF5252), activeTrackColor = Color(0xFFFF5252))
                        )
                        Text("A+", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }
                    if (rsvpFontSizeMode == "Otomatik Sığdır" && autoFitFontSize < RsvpTypographyCalculator.MIN_READABLE_FONT_SIZE_SP) {
                        Text(
                            "Çok uzun kelimeler için boyut okunabilirlik önerisinin altına indi.",
                            color = Color(0xFFFFD180),
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Chunk Mode (Responsive FlowRow - No vertical character squishing)
                    Text("Görünüm", color = Color.White)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        listOf("Tek Kelime", "İkili", "Üçlü", "Akıllı Grup").forEach { mode ->
                            val isSelected = chunkMode == mode
                            Button(
                                onClick = { coroutineScope.launch { viewModel.settingsRepository.setRsvpChunkMode(mode) } },
                                colors = ButtonDefaults.buttonColors(containerColor = if (isSelected) Color(0xFFFF5252) else Color(0xFF2C2C2C)),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(mode, color = Color.White, fontSize = 13.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Hizalama", color = Color.White)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        listOf("Öbek merkezi", "Odak harfi").forEach { mode ->
                            Button(
                                onClick = { coroutineScope.launch { viewModel.settingsRepository.setRsvpAlignmentMode(mode) } },
                                colors = ButtonDefaults.buttonColors(containerColor = if (alignmentMode == mode) Color(0xFFFF5252) else Color(0xFF2C2C2C)),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(mode, color = Color.White, fontSize = 13.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Odak Harfi Rengi", color = Color.White)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        RsvpAccentColors.names.forEach { name ->
                            val selected = quickLetterColorName == name
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(RsvpAccentColors.resolve(name), CircleShape)
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                        shape = CircleShape
                                    )
                                    .semantics { contentDescription = "$name odak harfi rengi" }
                                    .clickable {
                                        coroutineScope.launch {
                                            viewModel.settingsRepository.setRsvpLetterColor(name)
                                        }
                                    }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Smart Pauses (Responsive FlowRow - No vertical character squishing)
                    Text("Noktalama Beklemesi", color = Color.White)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        listOf("Kapalı", "Hafif", "Normal", "Belirgin").forEach { level ->
                            val isSelected = smartPauseLevel == level
                            Button(
                                onClick = { coroutineScope.launch { viewModel.settingsRepository.setRsvpSmartPauseLevel(level) } },
                                colors = ButtonDefaults.buttonColors(containerColor = if (isSelected) Color(0xFFFF5252) else Color(0xFF2C2C2C)),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(level, color = Color.White, fontSize = 13.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Paragraph Delay (Responsive FlowRow - No vertical character squishing)
                    Text("Paragraf Sonu Beklemesi", color = Color.White)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        listOf("Kapalı", "Kısa", "Normal", "Uzun").forEach { level ->
                            val isSelected = paragraphDelay == level
                            Button(
                                onClick = { coroutineScope.launch { viewModel.settingsRepository.setRsvpParagraphDelay(level) } },
                                colors = ButtonDefaults.buttonColors(containerColor = if (isSelected) Color(0xFFFF5252) else Color(0xFF2C2C2C)),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(level, color = Color.White, fontSize = 13.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { coroutineScope.launch { viewModel.settingsRepository.setRsvpLongWordDelay(!longWordDelay) } },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Uzun Kelimelerde Ekstra Bekle", color = Color.White)
                        Switch(
                            checked = longWordDelay,
                            onCheckedChange = { coroutineScope.launch { viewModel.settingsRepository.setRsvpLongWordDelay(it) } },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFFF5252), checkedTrackColor = Color(0xFFFF5252).copy(alpha = 0.5f))
                        )
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}

/** Renders the engine's exact display, including its fallback when Auto Fit has no plan. */
@Composable
internal fun RsvpReadingStage(
    display: RsvpDisplay,
    onDisplayRendered: (RsvpDisplay) -> Unit,
    fallbackFontSizeSp: Float,
    chunkMode: String,
    alignmentMode: String,
    baseStyle: TextStyle,
    bionicLevel: BionicLevel,
    letterColor: Color,
    showOverflowTip: Boolean,
    planFallbackNotice: Boolean
) {
    val textMeasurer = rememberTextMeasurer(cacheSize = 64)
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val words = display.chunk?.words
        if (!words.isNullOrEmpty()) {
            val style = baseStyle.copy(fontSize = (display.fontSizeSp ?: fallbackFontSizeSp).sp)
            val baseAnchor = remember(words, chunkMode) { RsvpChunkManager.determineAnchor(words, chunkMode) }
            val anchor = remember(words, baseAnchor, bionicLevel, alignmentMode, style, textMeasurer) {
                if (alignmentMode == "Öbek merkezi") {
                    val text = buildRsvpAnnotatedString(words, baseAnchor, bionicLevel)
                    textMeasurer.measure(text, style, softWrap = false, maxLines = 1)
                        .nearestVisibleGlyphToCenter(text.text)
                } else baseAnchor
            }
            val text = remember(words, anchor, bionicLevel, letterColor) {
                buildRsvpAnnotatedString(words, anchor, bionicLevel, orpColor = letterColor)
            }
            val textLayout = remember(text, style, textMeasurer) {
                textMeasurer.measure(text, style, softWrap = false, maxLines = 1, overflow = TextOverflow.Clip)
            }
            val focalCenter = textLayout.anchorCenterX(anchor)
            val widthPx = constraints.maxWidth.toFloat()
            val markerXPx = widthPx / 2f
            val startX = RsvpTypographyCalculator.textStartX(markerXPx, focalCenter).toInt()
            Layout(
                content = {
                    Text(
                        text = text,
                        style = style,
                        softWrap = false,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        modifier = Modifier.drawWithContent {
                            drawContent()
                            if (display.state != RsvpDisplayState.Waiting && size.width > 0f && size.height > 0f) {
                                onDisplayRendered(display)
                            }
                        }
                    )
                },
                modifier = Modifier.fillMaxSize()
            ) { measurables, childConstraints ->
                val placeable = measurables.first().measure(Constraints(maxHeight = childConstraints.maxHeight))
                val opticalCenterOffset = textLayout.firstBaseline * 0.55f
                val startY = (childConstraints.maxHeight / 2f - opticalCenterOffset).toInt()
                layout(childConstraints.maxWidth, childConstraints.maxHeight) {
                    placeable.place(startX, startY)
                }
            }

            if (showOverflowTip && RsvpTypographyCalculator.overflows(
                    group = RsvpGroupMeasurement(textLayout.size.width.toFloat(), focalCenter, textLayout.size.height.toFloat()),
                    viewportWidthPx = widthPx,
                    markerXPx = markerXPx,
                    horizontalPaddingPx = with(density) { 12.dp.toPx() }
                )
            ) {
                Text(
                    text = "Öneri: tam görünüm için Otomatik Sığdır'ı seçin",
                    color = Color(0xFFFFD180),
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
                )
            }
        }

        if (display.state == RsvpDisplayState.Waiting) {
            Text(
                text = "Sayfa hazırlanıyor…",
                color = Color(0xFFB0BEC5),
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
            )
        } else if (planFallbackNotice && display.state == RsvpDisplayState.Fallback) {
            Text(
                text = "Sayfa planı hazırlanamadı — standart görünüm kullanılıyor",
                color = Color(0xFFFFD180),
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
            )
        }
    }
}

private fun rsvpPageRanges(
    document: com.speedreader.app.domain.model.ParsedDocument,
    dynamicPages: List<com.speedreader.app.presentation.reader.ReaderPage>,
    isPdf: Boolean
): List<RsvpPageRange> {
    if (document.totalWords <= 0) return emptyList()
    if (isPdf) {
        return document.sections.mapNotNull { section ->
            val start = section.words.firstOrNull()?.globalIndex ?: return@mapNotNull null
            val end = (section.words.last().globalIndex + 1).coerceAtMost(document.totalWords)
            if (end > start) RsvpPageRange(start, end) else null
        }
    }
    val starts = dynamicPages.map { it.startGlobalIndex.coerceIn(0, document.totalWords) }
        .distinct().sorted().ifEmpty { listOf(0) }
    return starts.mapIndexedNotNull { index, start ->
        val end = starts.getOrNull(index + 1) ?: document.totalWords
        if (end > start) RsvpPageRange(start, end) else null
    }
}

private suspend fun measureRsvpPagePlan(
    document: com.speedreader.app.domain.model.ParsedDocument,
    pageRange: RsvpPageRange,
    chunkMode: String,
    alignmentMode: String,
    bionicLevel: BionicLevel,
    textMeasurer: androidx.compose.ui.text.TextMeasurer,
    baseStyle: TextStyle,
    orpCalculator: ORPCalculator,
    viewportWidthPx: Float,
    markerXPx: Float,
    horizontalPaddingPx: Float,
    availableHeightPx: Float
): RsvpPageTypographyPlan {
    val referenceSp = RsvpTypographyCalculator.MAX_FONT_SIZE_SP
    val measuredGroups = mutableListOf<com.speedreader.app.domain.rsvp.RsvpMeasuredChunk>()
    var index = pageRange.startIndex
    while (index < pageRange.endExclusiveIndex) {
        currentCoroutineContext().ensureActive()
        val original = RsvpChunkManager.computeChunk(document, index, chunkMode)
        val end = original.endExclusiveIndex.coerceAtMost(pageRange.endExclusiveIndex)
        val words = (index until end).mapNotNull { document.getWordAt(it)?.text }
        if (words.isEmpty()) {
            index++
            continue
        }
        val chunk = RsvpChunk(index, words, end)
        // One measurement per distinct layout: the full-group layout is produced by the contiguous
        // range enumeration and reused as the group's own measurement instead of being measured twice.
        val measuredByRange = HashMap<com.speedreader.app.domain.rsvp.RsvpWordRange, RsvpGroupMeasurement>()
        fun measure(range: com.speedreader.app.domain.rsvp.RsvpWordRange): RsvpGroupMeasurement =
            measuredByRange.getOrPut(range) {
                val wordsToMeasure = words.subList(range.startOffset, range.endExclusiveOffset)
                val joined = wordsToMeasure.joinToString(" ")
                val anchor = RsvpChunkManager.determineAnchor(wordsToMeasure, chunkMode, orpCalculator)
                val styled = buildRsvpAnnotatedString(wordsToMeasure, anchor, bionicLevel)
                val layout = textMeasurer.measure(
                    text = styled,
                    style = baseStyle.copy(fontSize = referenceSp.sp),
                    softWrap = false,
                    maxLines = 1,
                    constraints = Constraints()
                )
                val focal = if (alignmentMode == "Öbek merkezi") {
                    layout.nearestVisibleGlyphToCenter(joined)
                } else anchor
                RsvpGroupMeasurement(
                    textWidthPx = layout.size.width.toFloat(),
                    focalGlyphCenterPx = layout.anchorCenterX(focal),
                    textHeightPx = layout.size.height.toFloat()
                )
            }
        val subgroupRanges = com.speedreader.app.domain.rsvp.RsvpSubgroupPlanner.contiguousRanges(words.size)
        val candidates = if (words.size > 1) {
            subgroupRanges.map { range ->
                val candidateWords = words.subList(range.startOffset, range.endExclusiveOffset)
                val candidateChunk = RsvpChunk(index + range.startOffset, candidateWords, index + range.endExclusiveOffset)
                com.speedreader.app.domain.rsvp.RsvpMeasuredChunk(candidateChunk, measure(range))
            }
        } else emptyList()
        measuredGroups += com.speedreader.app.domain.rsvp.RsvpMeasuredChunk(
            chunk = chunk,
            measurement = measure(com.speedreader.app.domain.rsvp.RsvpWordRange(0, words.size)),
            splitCandidates = candidates
        )
        index = end
        yield()
    }
    return RsvpTypographyCalculator.calculatePagePlan(
        pageRange = pageRange,
        measuredGroups = measuredGroups,
        viewportWidthPx = viewportWidthPx,
        markerXPx = markerXPx,
        horizontalPaddingPx = horizontalPaddingPx,
        availableHeightPx = availableHeightPx,
        referenceFontSizeSp = referenceSp
    )
}

internal fun TextLayoutResult.nearestVisibleGlyphToCenter(text: String): RsvpAnchor {
    var visualLeft = Float.POSITIVE_INFINITY
    var visualRight = Float.NEGATIVE_INFINITY
    val glyphs = mutableListOf<Pair<IntRange, Float>>()
    for (range in text.graphemeRanges()) {
        if (text.isWhitespaceAt(range.first)) continue
        val bounds = glyphBounds(range)
        if (bounds.width > 0f) {
            glyphs += range to bounds.center.x
            visualLeft = minOf(visualLeft, bounds.left)
            visualRight = maxOf(visualRight, bounds.right)
        }
    }
    if (glyphs.isEmpty()) return RsvpAnchor.GroupCenter
    val phraseCenter = (visualLeft + visualRight) / 2f
    val chosen = glyphs.minBy { kotlin.math.abs(it.second - phraseCenter) }.first
    val glyphText = text.substring(chosen.first, chosen.last + 1)
    return RsvpAnchor.OrpChar(
        charIndex = chosen.first,
        focalGlyph = RsvpFocalGlyph(chosen.first, chosen.last + 1, glyphText)
    )
}

private fun TextLayoutResult.anchorCenterX(anchor: RsvpAnchor): Float {
    val fullText = layoutInput.text.text
    if (fullText.isEmpty() || anchor == RsvpAnchor.GroupCenter) return size.width / 2f

    val glyph = anchor.focalGlyph
    val start = glyph.startIndex.coerceIn(0, fullText.length - 1)
    val end = (glyph.endExclusive - 1).coerceIn(start, fullText.length - 1)
    val bounds = glyphBounds(start..end)
    return if (bounds.width > 0f) bounds.center.x else getHorizontalPosition(start, usePrimaryDirection = true)
}

private fun TextLayoutResult.glyphBounds(range: IntRange): Rect {
    var bounds = getBoundingBox(range.first)
    for (offset in range.first + 1..range.last) {
        val next = getBoundingBox(offset)
        bounds = Rect(
            minOf(bounds.left, next.left), minOf(bounds.top, next.top),
            maxOf(bounds.right, next.right), maxOf(bounds.bottom, next.bottom)
        )
    }
    return bounds
}

private fun buildRsvpAnnotatedString(
    words: List<String>,
    anchor: RsvpAnchor,
    bionicLevel: BionicLevel,
    defaultColor: Color = Color.White,
    orpColor: Color = Color(0xFFFF5252)
): AnnotatedString {
    val joinedText = words.joinToString(" ")
    val base = BionicTextBuilder.build(joinedText, bionicLevel)
    return buildAnnotatedString {
        withStyle(SpanStyle(color = defaultColor)) {
            append(base)
        }
        if (joinedText.isNotEmpty() && anchor != RsvpAnchor.GroupCenter) {
            val glyph = anchor.focalGlyph
            val start = glyph.startIndex.coerceIn(0, joinedText.length)
            val end = glyph.endExclusive.coerceIn(start, joinedText.length)
            if (end > start && !joinedText.isWhitespaceAt(start)) {
                addStyle(SpanStyle(color = orpColor), start, end)
            }
        }
    }
}
