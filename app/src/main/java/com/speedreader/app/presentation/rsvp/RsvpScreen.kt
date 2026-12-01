package com.speedreader.app.presentation.rsvp

import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import com.speedreader.app.domain.rsvp.ORPCalculator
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
import com.speedreader.app.presentation.reader.*
import com.speedreader.app.presentation.settings.SettingsSwitchRow
import com.speedreader.app.presentation.theme.AppSpacing
import com.speedreader.app.presentation.theme.rsvpFocusColor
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
    val themeName by viewModel.settingsRepository.themeFlow.collectAsState(initial = "Açık")
    val chunkMode by viewModel.settingsRepository.rsvpChunkModeFlow.collectAsState(initial = "Tek Kelime")
    val alignmentMode by viewModel.settingsRepository.rsvpAlignmentModeFlow.collectAsState(initial = "Öbek merkezi")
    val rsvpLetterColorName by viewModel.settingsRepository.rsvpLetterColorFlow.collectAsState(initial = RsvpAccentColors.DEFAULT)
    val colors = MaterialTheme.colorScheme
    val rsvpLetterColor = remember(rsvpLetterColorName, colors) { rsvpFocusColor(rsvpLetterColorName, colors) }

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
    var showSpeed by remember { mutableStateOf(false) }
    var controlsVisible by rememberPlaybackChrome(isPlaying)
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

    var pageChangeIndicator by remember { mutableStateOf("") }
    var previousPageLabel by remember { mutableStateOf<String?>(null) }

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

    val pageLabel = "Sayfa $currentPageDisplay / $totalPagesDisplay"
    LaunchedEffect(pageLabel, currentSectionTitle, isLoading, controlsVisible) {
        val indicator = if (isPdf || currentSectionTitle.isBlank()) pageLabel else "$currentSectionTitle · $pageLabel"
        val pageChanged = previousPageLabel != null && previousPageLabel != indicator
        previousPageLabel = indicator
        pageChangeIndicator = ""
        if (!isLoading && !controlsVisible && pageChanged) {
            pageChangeIndicator = indicator
            delay(1500)
            pageChangeIndicator = ""
        }
    }

    val progress = if (totalWords > 0) currentIndex.toFloat() / totalWords else 0f
    val readingTimeCosts by viewModel.readingTimeCosts.collectAsState()
    val readingEstimate = remember(readingTimeCosts, document, currentIndex, controlsVisible, wpm) {
        if (controlsVisible) readingTimeCosts?.takeIf { it.document === document }?.estimate(currentIndex, wpm) else null
    }

    ReaderChrome(
        controlsVisible = controlsVisible,
        onCanvasTap = {
            controlsVisible = !controlsVisible
            if (controlsVisible && isPlaying) engine.pause()
        },
        keepStagePosition = true,
        topBar = {
            ReaderTopBar(
                title = currentSectionTitle.ifBlank { "Hızlı Okuma" },
                subtitle = "Kelime grubu · RSVP",
                onBack = { navController.popBackStack() }
            ) {
                ReaderIconButton(Icons.Filled.Settings, "Okuma ayarları", { showSettings = true })
            }
        },
        dock = {
            val ready = !isLoading && errorMessage == null && totalWords > 0
            ReaderDock(actions = {
                ReaderPlaybackControls(
                    isPlaying = isPlaying,
                    onPlayPause = engine::togglePlayPause,
                    onSpeedChange = { delta -> coroutineScope.launch { viewModel.settingsRepository.adjustRsvpWpm(delta) } },
                    previousIcon = Icons.Filled.FastRewind,
                    previousLabel = "$skipAmount kelime geri",
                    onPrevious = { engine.skipWords(-skipAmount) },
                    nextIcon = Icons.Filled.FastForward,
                    nextLabel = "$skipAmount kelime ileri",
                    onNext = { engine.skipWords(skipAmount) },
                    enabled = ready
                )
            }) {
                ReaderDockMetrics(wpm, readingEstimate, progress, pageLabel, onSpeedClick = { showSpeed = true })
                ReaderPositionControls(
                    previousIcon = Icons.Filled.SkipPrevious,
                    previousLabel = "Önceki cümle",
                    onPrevious = engine::seekToPreviousSentence,
                    nextIcon = Icons.Filled.SkipNext,
                    nextLabel = "Sonraki cümle",
                    onNext = engine::seekToNextSentence,
                    enabled = ready
                ) {
                    Slider(
                        value = progress.coerceIn(0f, 1f),
                        onValueChange = { engine.seekTo((it * totalWords).toInt()) },
                        enabled = ready,
                        modifier = Modifier.fillMaxWidth().heightIn(min = AppSpacing.touchTarget)
                            .semantics { contentDescription = "Kitap konumu" }
                    )
                }
            }
        }
    ) {
        if (isLoading) {
            Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                if (errorMessage != null) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = errorMessage ?: "",
                        color = colors.onBackground,
                        style = MaterialTheme.typography.bodyMedium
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
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                val stageHeight = minOf(200.dp, (maxHeight - AppSpacing.sm).coerceAtLeast(0.dp))

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(stageHeight),
                    contentAlignment = Alignment.Center
                ) {
                    // Inset the frame only; the measuring and rendering viewport remain full width.
                    Box(
                        Modifier.matchParentSize().padding(horizontal = AppSpacing.md)
                            .background(colors.surface, MaterialTheme.shapes.extraLarge)
                            .border(1.dp, colors.outlineVariant, MaterialTheme.shapes.extraLarge)
                    )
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

                    val markerFontSize = display.fontSizeSp
                        ?: if (rsvpFontSizeMode == "Otomatik Sığdır") autoFitFontSize else rsvpFontSizeSp
                    Canvas(Modifier.matchParentSize()) {
                        val gap = maxOf(68.dp.toPx(), markerFontSize.sp.toPx() * 1.55f)
                        val tickLength = minOf(14.dp.toPx(), (size.height - gap) / 2f - AppSpacing.xs.toPx())
                        if (tickLength > 0f) {
                            val top = center.y - gap / 2f
                            val bottom = center.y + gap / 2f
                            drawLine(rsvpLetterColor, Offset(center.x, top - tickLength), Offset(center.x, top), 2.dp.toPx(), StrokeCap.Round)
                            drawLine(rsvpLetterColor, Offset(center.x, bottom), Offset(center.x, bottom + tickLength), 2.dp.toPx(), StrokeCap.Round)
                        }
                    }
                }
                if (maxHeight - stageHeight >= AppSpacing.touchTarget * 2) {
                    AnimatedVisibility(
                        visible = pageChangeIndicator.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(Alignment.TopCenter).padding(AppSpacing.sm)
                    ) {
                        Surface(shape = MaterialTheme.shapes.medium, color = colors.secondaryContainer) {
                            Text(
                                pageChangeIndicator,
                                modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    val settings = viewModel.settingsRepository
    if (showSpeed) {
        ReaderSpeedSheet(wpm, { coroutineScope.launch { settings.setRsvpWpm(it) } }, { showSpeed = false })
    }
    if (showSettings) {
        val smartPauseLevel by settings.rsvpSmartPauseLevelFlow.collectAsState(initial = "Normal")
        val longWordDelay by settings.rsvpLongWordDelayFlow.collectAsState(initial = true)
        val paragraphDelay by settings.rsvpParagraphDelayFlow.collectAsState(initial = "Normal")

        ReaderSettingsSheet("RSVP ayarları", onDismiss = { showSettings = false }) {
            ReaderSettingsSection("Kelimeler ve duraklamalar") {
                ReaderChoices("Kelime grubu", chunkMode, listOf("Tek Kelime", "İkili", "Üçlü", "Akıllı Grup"), {
                    coroutineScope.launch { settings.setRsvpChunkMode(it) }
                })
                ReaderChoices("Noktalama beklemesi", smartPauseLevel, listOf("Kapalı", "Hafif", "Normal", "Belirgin"), {
                    coroutineScope.launch { settings.setRsvpSmartPauseLevel(it) }
                })
                ReaderChoices("Paragraf sonu beklemesi", paragraphDelay, listOf("Kapalı", "Kısa", "Normal", "Uzun"), {
                    coroutineScope.launch { settings.setRsvpParagraphDelay(it) }
                })
                SettingsSwitchRow("Uzun kelimelerde ekstra bekle", null, longWordDelay, {
                    coroutineScope.launch { settings.setRsvpLongWordDelay(it) }
                }, contentPadding = PaddingValues(0.dp))
            }
            ReaderSettingsSection("Görünüm") {
                ReaderChoices("Yazı boyutu modu", rsvpFontSizeMode, listOf("Manuel", "Otomatik Sığdır"), {
                    coroutineScope.launch { settings.setRsvpFontSizeMode(it) }
                })
                if (rsvpFontSizeMode == "Otomatik Sığdır") {
                    Text(
                        if (autoFitFontSize < RsvpTypographyCalculator.MIN_READABLE_FONT_SIZE_SP) {
                            "Bu sayfadaki uzun kelimeler için boyut ${autoFitFontSize.toInt()} sp’ye düşürüldü."
                        } else {
                            "Bu sayfa için yazı boyutu: ${autoFitFontSize.toInt()} sp"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                } else {
                    ReaderSettingSlider("Yazı boyutu", rsvpFontSizeSp, 16f..80f, { "${it.toInt()} sp" }, {
                        coroutineScope.launch { settings.setRsvpFontSize(it) }
                    })
                }
                ReaderAppearanceOptions(fontFamilyName, themeName, {
                    coroutineScope.launch { settings.setFontFamily(it) }
                }, {
                    coroutineScope.launch { settings.setTheme(it) }
                })
                ReaderChoices("Hizalama", alignmentMode, listOf("Öbek merkezi", "Odak harfi"), {
                    coroutineScope.launch { settings.setRsvpAlignmentMode(it) }
                })
                ReaderChoices("Odak harfi rengi", rsvpLetterColorName, RsvpAccentColors.names, {
                    coroutineScope.launch { settings.setRsvpLetterColor(it) }
                }, swatch = { rsvpFocusColor(it, colors) })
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
                        color = MaterialTheme.colorScheme.onSurface,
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
                )
            }
        }

        if (display.state == RsvpDisplayState.Waiting) {
            Text(
                text = "Sayfa hazırlanıyor…",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
            )
        } else if (planFallbackNotice && display.state == RsvpDisplayState.Fallback) {
            Text(
                text = "Sayfa planı hazırlanamadı — standart görünüm kullanılıyor",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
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
    orpColor: Color = Color.Unspecified
): AnnotatedString {
    val joinedText = words.joinToString(" ")
    val base = BionicTextBuilder.build(joinedText, bionicLevel)
    return buildAnnotatedString {
        append(base)
        if (orpColor != Color.Unspecified && joinedText.isNotEmpty() && anchor != RsvpAnchor.GroupCenter) {
            val glyph = anchor.focalGlyph
            val start = glyph.startIndex.coerceIn(0, joinedText.length)
            val end = glyph.endExclusive.coerceIn(start, joinedText.length)
            if (end > start && !joinedText.isWhitespaceAt(start)) {
                addStyle(SpanStyle(color = orpColor), start, end)
            }
        }
    }
}
