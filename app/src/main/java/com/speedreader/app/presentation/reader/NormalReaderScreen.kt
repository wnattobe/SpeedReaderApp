package com.speedreader.app.presentation.reader

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import com.speedreader.app.presentation.navigation.Screen
import com.speedreader.app.presentation.theme.AppSpacing
import com.speedreader.app.presentation.utils.BionicLevel
import com.speedreader.app.presentation.utils.BionicTextBuilder
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch


@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NormalReaderScreen(
    navController: NavController,
    viewModel: NormalReaderViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.loadDocument(context)
    }

    val isLoading by viewModel.isLoading.collectAsState()
    val document by viewModel.document.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val readerViewMode by viewModel.readerViewMode.collectAsState()

    val isOriginalMode = remember(readerViewMode) { readerViewMode == "OriginalPage" || readerViewMode == "OriginalEpub" }
    LaunchedEffect(isOriginalMode, readerViewMode, viewModel.bookUriString) {
        if (isOriginalMode) {
            val route = if (readerViewMode == "OriginalPage") "pdf_original" else "epub_original"
            navController.navigate("$route/${Uri.encode(viewModel.bookUriString)}") {
                popUpTo(Screen.Reader.route) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    if (!isOriginalMode) {
        val savedPdfPage by viewModel.savedPdfPage.collectAsState()
        val savedGlobalIndex by viewModel.savedGlobalIndex.collectAsState()

    // DataStore settings
    val fontSizeSp by viewModel.settingsRepository.fontSizeFlow.collectAsState(initial = 18f)
    val lineSpacing by viewModel.settingsRepository.lineSpacingFlow.collectAsState(initial = 1.5f)
    val paragraphSpacing by viewModel.settingsRepository.paragraphSpacingFlow.collectAsState(initial = "Normal")
    val fontFamilyName by viewModel.settingsRepository.fontFamilyFlow.collectAsState(initial = "System")
    val themeName by viewModel.settingsRepository.themeFlow.collectAsState(initial = "Açık")
    val textAlignName by viewModel.settingsRepository.textAlignFlow.collectAsState(initial = "Sola Yaslı")
    val marginSizeName by viewModel.settingsRepository.marginSizeFlow.collectAsState(initial = "Normal")
    
    val bionicLevelStr by viewModel.settingsRepository.bionicLevelFlow.collectAsState(initial = "Hiçbiri")
    val bionicLevel = remember(bionicLevelStr) {
        when (bionicLevelStr) {
            "%30 (Hafif)" -> BionicLevel.LIGHT
            "%50 (Orta)" -> BionicLevel.MEDIUM
            "%70 (Güçlü)" -> BionicLevel.STRONG
            else -> BionicLevel.NONE
        }
    }

    

    val currentFontFamily = when (fontFamilyName) {
        "Serif" -> FontFamily.Serif
        "Sans-Serif" -> FontFamily.SansSerif
        else -> FontFamily.Default
    }

    val currentTextAlign = if (textAlignName == "Sola Yaslı") TextAlign.Left else TextAlign.Justify

    val paragraphSpacingDp = when (paragraphSpacing) {
        "Dar" -> 4.dp
        "Geniş" -> 24.dp
        else -> 14.dp
    }

    var controlsVisible by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showToc by remember { mutableStateOf(false) }
    var showReadingModeMenu by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }

    var pages by remember { mutableStateOf<List<ReaderPage>>(emptyList()) }
    var isPaginating by remember { mutableStateOf(false) }

    val isPdf = document?.isPdf == true
    val totalSourcePages = document?.totalSourcePages ?: 0
    val totalPages = if (pages.isNotEmpty()) pages.size else 1
    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
    val rsvpWpm by viewModel.settingsRepository.rsvpWpmFlow.collectAsState(initial = 300)
    val readingTimeCosts by viewModel.readingTimeCosts.collectAsState()
    val currentReaderPage = pages.getOrNull(pagerState.currentPage)
    val readerWordIndex = currentReaderPage?.startGlobalIndex
    val readingEstimate = remember(readingTimeCosts, document, readerWordIndex, rsvpWpm) {
        readerWordIndex?.let { index -> readingTimeCosts?.takeIf { it.document === document }?.estimate(index, rsvpWpm) }
    }

    // Restore saved position after pagination
    var hasRestoredPosition by remember { mutableStateOf(false) }
    var positionPageIndex by remember { mutableIntStateOf(0) }

    // Restore before the pager can write a position. Reflow keeps the current page's first word.
    LaunchedEffect(document, fontSizeSp, isLoading) {
        if (isLoading) return@LaunchedEffect
        val doc = document ?: return@LaunchedEffect
        val currentPage = pages.getOrNull(pagerState.settledPage)
        val resumeIndex = currentPage?.startGlobalIndex ?: savedGlobalIndex
        val resumePdfPage = currentPage?.sourcePdfPage ?: savedPdfPage
        isPaginating = true
        try {
            val newPages = PaginationEngine.paginate(doc, fontSizeSp)
            pages = newPages
            if (newPages.isNotEmpty()) {
                pagerState.scrollToPage(newPages.pageIndexForPosition(resumeIndex, resumePdfPage))
            }
            positionPageIndex = pagerState.settledPage
            hasRestoredPosition = true
        } finally {
            isPaginating = false
        }
    }

    val settledPage = pages.getOrNull(pagerState.settledPage)
    LaunchedEffect(settledPage, hasRestoredPosition, isPaginating, isLoading) {
        // Restoring a word position must not overwrite it with the start of its page.
        val pageIndex = pagerState.settledPage
        if (hasRestoredPosition && !isPaginating && !isLoading && settledPage != null && pageIndex != positionPageIndex) {
            positionPageIndex = pageIndex
            viewModel.saveProgress(settledPage.startGlobalIndex, settledPage.sourcePdfPage, totalSourcePages)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    val tracker = viewModel.sessionTracker
    val sessionOwner = viewModel.sessionOwner
    var visiblePage by remember { mutableStateOf<VisibleNormalPage?>(null) }
    val pageSliderInteraction = remember { MutableInteractionSource() }
    val isScrubbing by pageSliderInteraction.collectIsDraggedAsState()
    val latestWpm by rememberUpdatedState(rsvpWpm)
    DisposableEffect(sessionOwner) {
        onDispose { tracker.finishSession(owner = sessionOwner) }
    }
    LaunchedEffect(pagerState, lifecycleOwner, sessionOwner) {
        var lastCreditedPage: ReaderPage? = null
        fun readablePage(): VisibleNormalPage? = visiblePage?.takeIf {
            hasRestoredPosition && !isLoading && !isPaginating && !isScrubbing && !pagerState.isScrollInProgress &&
                !showSettings && !showToc && !showReadingModeMenu && !showSpeed &&
                it.scroll.maxValue != Int.MAX_VALUE && pages.getOrNull(pagerState.settledPage) == it.page
        }

        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            snapshotFlow { readablePage() }.collectLatest { visible ->
                val doc = document ?: return@collectLatest
                val page = visible?.page ?: return@collectLatest
                val words = page.wordCount().coerceAtMost(doc.totalWords - page.startGlobalIndex)
                if (words <= 0) return@collectLatest
                if (lastCreditedPage != page) tracker.updateProgress(page.startGlobalIndex, sessionOwner)
                tracker.startOrUpdateSession(
                    viewModel.bookUriString, doc.title, if (doc.isPdf) "PDF" else "EPUB", "Normal",
                    page.startGlobalIndex, owner = sessionOwner
                )
                try {
                    if (lastCreditedPage != page) {
                        awaitNormalPageExposure(words, latestWpm, snapshotFlow { !visible.scroll.canScrollForward })
                        if (readablePage() === visible) {
                            tracker.recordExposure(words, page.startGlobalIndex + words, sessionOwner)
                            lastCreditedPage = page
                        }
                    }
                    awaitCancellation()
                } finally {
                    tracker.pause(sessionOwner)
                }
            }
        }
    }

    // Modal Bottom Sheet for TOC
    if (showToc) {
        ModalBottomSheet(
            onDismissRequest = { showToc = false },
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                Text("Bölümler", fontSize = 20.sp, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold)
                HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f))
                LazyColumn {
                    val chapters = mutableListOf<Pair<String, Int>>()
                    var lastTitle = ""
                    for (i in pages.indices) {
                        if (pages[i].title != lastTitle) {
                            chapters.add(pages[i].title to i)
                            lastTitle = pages[i].title
                        }
                    }

                    itemsIndexed(chapters) { _, chapter ->
                        Text(
                            text = chapter.first,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    coroutineScope.launch { pagerState.scrollToPage(chapter.second) }
                                    showToc = false
                                }
                                .padding(16.dp),
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 16.sp
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.1f))
                    }
                }
            }
        }
    }

    val settings = viewModel.settingsRepository
    if (showSpeed) {
        ReaderSpeedSheet(rsvpWpm, { coroutineScope.launch { settings.setRsvpWpm(it) } }, { showSpeed = false })
    }
    if (showSettings) {
        ReaderSettingsSheet("Okuma ayarları", onDismiss = { showSettings = false }) {
            ReaderSettingsSection("Görünüm") {
                ReaderAppearanceOptions(fontFamilyName, themeName, {
                    coroutineScope.launch { settings.setFontFamily(it) }
                }, {
                    coroutineScope.launch { settings.setTheme(it) }
                })
                ReaderSettingSlider("Yazı boyutu", fontSizeSp, 12f..40f, { "${it.toInt()} sp" }, {
                    coroutineScope.launch { settings.setFontSize(it) }
                })
                ReaderChoices("Biyonik okuma", bionicLevelStr, listOf("Hiçbiri", "%30 (Hafif)", "%50 (Orta)", "%70 (Güçlü)"), {
                    coroutineScope.launch { settings.setBionicLevel(it) }
                }) { it.substringBefore(" ") }
            }
            ReaderSettingsSection("Metin düzeni") {
                ReaderSettingSlider("Satır aralığı", lineSpacing, 1f..2.5f, { String.format("%.1f×", it) }, {
                    coroutineScope.launch { settings.setLineSpacing(it) }
                })
                ReaderChoices("Paragraf boşluğu", paragraphSpacing, listOf("Dar", "Normal", "Geniş"), {
                    coroutineScope.launch { settings.setParagraphSpacing(it) }
                })
                ReaderChoices("Hizalama", textAlignName, listOf("Sola Yaslı", "İki Yana Yaslı"), {
                    coroutineScope.launch { settings.setTextAlign(it) }
                })
            }
        }
    }

    if (showReadingModeMenu) {
        ReaderModeSheet(onDismiss = { showReadingModeMenu = false }) { mode ->
            showReadingModeMenu = false
            val page = pages.getOrNull(pagerState.currentPage)
            if (page != null) {
                viewModel.saveProgress(page.startGlobalIndex, page.sourcePdfPage, totalSourcePages)
                val encodedUri = Uri.encode(viewModel.bookUriString)
                val route = if (mode == "RSVP") {
                    Screen.Rsvp.createRoute(encodedUri, page.startGlobalIndex)
                } else {
                    Screen.LineReader.createRoute(mode, encodedUri)
                }
                navController.navigate(route)
            }
        }
    }

    val ready = pages.isNotEmpty() && !isPaginating
    val pageLabel = if (isPdf && currentReaderPage != null) {
        "Sayfa ${currentReaderPage.sourcePdfPage} / $totalSourcePages"
    } else {
        "Sayfa ${pagerState.currentPage + 1} / $totalPages"
    }
    val bookProgress = if (totalPages > 1) pagerState.currentPage.toFloat() / (totalPages - 1) else 0f

    ReaderChrome(
        controlsVisible = controlsVisible,
        onCanvasTap = { controlsVisible = !controlsVisible },
        topBar = {
            ReaderTopBar(
                title = currentReaderPage?.title?.ifBlank { null } ?: document?.title ?: "Okuyucu",
                onBack = { navController.popBackStack() }
            ) {
                ReaderIconButton(Icons.Filled.Settings, "Okuma ayarları", { showSettings = true })
            }
        },
        dock = {
            ReaderDock(actions = {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ReaderIconButton(Icons.Filled.LocalLibrary, "Kütüphane", {
                        navController.navigate(Screen.Main.route) {
                            popUpTo(Screen.Main.route)
                            launchSingleTop = true
                        }
                    })
                    ReaderIconButton(Icons.AutoMirrored.Filled.List, "Bölümler", { showToc = true }, ready)
                    Button(onClick = { showReadingModeMenu = true }, enabled = ready, modifier = Modifier.heightIn(min = AppSpacing.touchTarget)) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(AppSpacing.xs))
                        Text("Hızlı Oku")
                    }
                }
            }) {
                ReaderDockMetrics(rsvpWpm, readingEstimate, bookProgress, pageLabel, onSpeedClick = { showSpeed = true })
                ReaderPositionControls(
                    previousIcon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                    previousLabel = "Önceki sayfa",
                    onPrevious = { coroutineScope.launch { pagerState.animateScrollToPage(maxOf(0, pagerState.currentPage - 1)) } },
                    nextIcon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    nextLabel = "Sonraki sayfa",
                    onNext = { coroutineScope.launch { pagerState.animateScrollToPage(minOf(totalPages - 1, pagerState.currentPage + 1)) } },
                    enabled = ready && totalPages > 1
                ) {
                    Slider(
                        value = pagerState.currentPage.toFloat(),
                        interactionSource = pageSliderInteraction,
                        onValueChange = { newValue -> coroutineScope.launch { pagerState.scrollToPage(newValue.toInt()) } },
                        valueRange = 0f..(totalPages - 1).coerceAtLeast(1).toFloat(),
                        enabled = ready && totalPages > 1,
                        modifier = Modifier.fillMaxWidth().heightIn(min = AppSpacing.touchTarget)
                            .semantics { contentDescription = "Sayfa konumu" }
                    )
                }
            }
        }
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val hPadding = when (marginSizeName) {
                "Dar" -> 8.dp
                "Geniş" -> 32.dp
                else -> 16.dp
            }

            if (isLoading || (isPaginating && pages.isEmpty())) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onBackground)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = if (isPaginating) "Sayfalar hesaplanıyor..." else "Yükleniyor...",
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            } else if (errorMessage != null) {
                Text(
                    text = errorMessage.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(16.dp)
                )
            } else if (pages.isNotEmpty()) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = !isPaginating,
                    modifier = Modifier.fillMaxSize()
                ) { pageIndex ->
                    val readerPage = pages.getOrNull(pageIndex) ?: return@HorizontalPager

                    // For EPUB and PDF, render the paragraphs as modifiable text
                    val paragraphs = readerPage.paragraphs
                    val scroll = rememberScrollState()
                    if (pageIndex == pagerState.settledPage) {
                        SideEffect { visiblePage = VisibleNormalPage(readerPage, scroll) }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = hPadding)
                            .padding(top = 16.dp, bottom = 28.dp)
                    ) {
                        SelectionContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(scroll)
                            ) {
                                paragraphs.forEachIndexed { index, paragraph ->
                                    val annotatedString = remember(paragraph, bionicLevel) {
                                        BionicTextBuilder.build(paragraph, bionicLevel)
                                    }
                                    Text(
                                        text = annotatedString,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontSize = fontSizeSp.sp,
                                        fontFamily = currentFontFamily,
                                        lineHeight = (fontSizeSp * lineSpacing).sp,
                                        textAlign = currentTextAlign,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (index < paragraphs.lastIndex) {
                                        Spacer(modifier = Modifier.height(paragraphSpacingDp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!controlsVisible && ready) {
            Text(
                text = pageLabel,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = AppSpacing.xs)
            )
        }
    }
    }
}

private data class VisibleNormalPage(val page: ReaderPage, val scroll: ScrollState)

/** Passive reading is estimated from dwell at the configured pace and reaching the page bottom. */
internal suspend fun awaitNormalPageExposure(wordCount: Int, wpm: Int, reachedEnd: Flow<Boolean>) {
    delay(wordCount * 60_000L / wpm.coerceAtLeast(1))
    reachedEnd.first { it }
}
