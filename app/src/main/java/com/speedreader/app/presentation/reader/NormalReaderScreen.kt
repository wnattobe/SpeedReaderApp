package com.speedreader.app.presentation.reader

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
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
import com.speedreader.app.presentation.utils.BionicLevel
import com.speedreader.app.presentation.utils.BionicTextBuilder
import com.speedreader.app.domain.rsvp.ReadingTimeEstimator
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.items


@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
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

    var isFullScreen by remember { mutableStateOf(true) }
    var showSettings by remember { mutableStateOf(false) }
    var showToc by remember { mutableStateOf(false) }
    var showReadingModeMenu by remember { mutableStateOf(false) }
    var showThemeMenu by remember { mutableStateOf(false) }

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
                !showSettings && !showToc && !showReadingModeMenu && !showThemeMenu &&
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

    // Modal Bottom Sheet for Settings
    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            containerColor = MaterialTheme.colorScheme.background
        ) {
            LazyColumn(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                item {
                    Text("Okuma Ayarları", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(bottom = 16.dp))

                    // Font Size
                    Text("Yazı Boyutu: ${fontSizeSp.toInt()}sp", color = MaterialTheme.colorScheme.onBackground)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        var localFontSize by remember(fontSizeSp) { mutableStateOf(fontSizeSp) }
                        Text("A-", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
                        Slider(
                            value = localFontSize,
                            onValueChange = { localFontSize = it },
                            onValueChangeFinished = { coroutineScope.launch { viewModel.settingsRepository.setFontSize(localFontSize) } },
                            valueRange = 12f..40f,
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.onBackground, activeTrackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                        )
                        Text("A+", color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Line Spacing
                    Text("Satır Aralığı: ${String.format("%.1f", lineSpacing)}x", color = MaterialTheme.colorScheme.onBackground)
                    var localLineSpacing by remember(lineSpacing) { mutableStateOf(lineSpacing) }
                    Slider(
                        value = localLineSpacing,
                        onValueChange = { localLineSpacing = it },
                        onValueChangeFinished = { coroutineScope.launch { viewModel.settingsRepository.setLineSpacing(localLineSpacing) } },
                        valueRange = 1.2f..2.2f,
                        colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.onBackground, activeTrackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Paragraph Spacing
                    Text("Paragraf Boşluğu", color = MaterialTheme.colorScheme.onBackground)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        listOf("Dar" to "Sıfır", "Normal" to "Az", "Geniş" to "Çok").forEach { (key, label) ->
                            val isSelected = paragraphSpacing == key
                            Button(
                                onClick = { coroutineScope.launch { viewModel.settingsRepository.setParagraphSpacing(key) } },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f)
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                            ) {
                                Text(label, color = MaterialTheme.colorScheme.background, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    // Bionic Reading Options
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Biyonik Okuma Yüzdesi", color = MaterialTheme.colorScheme.onBackground)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        listOf("Hiçbiri", "%30 (Hafif)", "%50 (Orta)", "%70 (Güçlü)").forEach { level ->
                            val isSelected = bionicLevelStr == level
                            Button(
                                onClick = { coroutineScope.launch { viewModel.settingsRepository.setBionicLevel(level) } },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f)
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                            ) {
                                Text(level.substringBefore(" "), color = MaterialTheme.colorScheme.background, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Text Alignment
                    Text("Hizalama", color = MaterialTheme.colorScheme.onBackground)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    ) {
                        listOf("Sola Yaslı" to "Sola Yaslı", "İki Yana Yaslı" to "İki Yana Yaslı").forEach { (key, label) ->
                            val isSelected = textAlignName == key
                            Button(
                                onClick = { coroutineScope.launch { viewModel.settingsRepository.setTextAlign(key) } },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.2f)
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp)
                            ) {
                                Text(label, color = MaterialTheme.colorScheme.background, fontSize = 12.sp, maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Theme Selection
                    Text("Tema", color = MaterialTheme.colorScheme.onBackground)
                    Button(
                        onClick = { showThemeMenu = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(themeName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }

    // Modal Bottom Sheet for Reading Mode Selection
    if (showReadingModeMenu) {
        ModalBottomSheet(
            onDismissRequest = { showReadingModeMenu = false },
            containerColor = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text("Okuma Modu Seçimi", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground, modifier = Modifier.padding(bottom = 16.dp))
                
                ListItem(
                    headlineContent = { Text("Kelime Grubu (RSVP)", color = MaterialTheme.colorScheme.onBackground) },
                    supportingContent = { Text("Kelimeleri tek bir noktada art arda gösterir.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)) },
                    modifier = Modifier.clickable {
                        showReadingModeMenu = false
                        if (pages.isNotEmpty()) {
                            val page = pages[pagerState.currentPage]
                            viewModel.saveProgress(page.startGlobalIndex, page.sourcePdfPage, totalSourcePages)
                            val encodedUri = Uri.encode(viewModel.bookUriString)
                            navController.navigate(Screen.Rsvp.createRoute(encodedUri, page.startGlobalIndex))
                        }
                    }
                )
                
                ListItem(
                    headlineContent = { Text("Satır Bazlı Okuma", color = MaterialTheme.colorScheme.onBackground) },
                    supportingContent = { Text("Sayfa üzerinde satır satır ilerleyerek okumayı yönlendirir.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)) },
                    modifier = Modifier.clickable {
                        showReadingModeMenu = false
                        if (pages.isNotEmpty()) {
                            val page = pages[pagerState.currentPage]
                            viewModel.saveProgress(page.startGlobalIndex, page.sourcePdfPage, totalSourcePages)
                            val encodedUri = Uri.encode(viewModel.bookUriString)
                            navController.navigate(Screen.LineReader.createRoute("Line", encodedUri))
                        }
                    }
                )
                
                ListItem(
                    headlineContent = { Text("Göz Rehberi (Odak Noktası)", color = MaterialTheme.colorScheme.onBackground) },
                    supportingContent = { Text("Gözünüzün takip etmesi için hareketli bir rehber sunar.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)) },
                    modifier = Modifier.clickable {
                        showReadingModeMenu = false
                        if (pages.isNotEmpty()) {
                            val page = pages[pagerState.currentPage]
                            viewModel.saveProgress(page.startGlobalIndex, page.sourcePdfPage, totalSourcePages)
                            val encodedUri = Uri.encode(viewModel.bookUriString)
                            navController.navigate(Screen.LineReader.createRoute("EyeGuide", encodedUri))
                        }
                    }
                )
                ListItem(
                    headlineContent = { Text("Hareketli Okuma Rehberi", color = MaterialTheme.colorScheme.onBackground) },
                    supportingContent = { Text("Okunan satırın altında soldan sağa ilerleyen, hafif parlayan bir çizgi.", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)) },
                    modifier = Modifier.clickable {
                        showReadingModeMenu = false
                        if (pages.isNotEmpty()) {
                            val page = pages[pagerState.currentPage]
                            viewModel.saveProgress(page.startGlobalIndex, page.sourcePdfPage, totalSourcePages)
                            val encodedUri = Uri.encode(viewModel.bookUriString)
                            navController.navigate(Screen.LineReader.createRoute("Guide", encodedUri))
                        }
                    }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // ========== OVERLAY ARCHITECTURE (Root Box) ==========
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {

        // 1. Reading Content Layer â€” NEVER resizes when menus toggle
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { isFullScreen = !isFullScreen })
                },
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
                    text = "Hata:\n${errorMessage}",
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

        // 2. Minimal Page Number Overlay (visible in full-screen mode)
        AnimatedVisibility(
            visible = isFullScreen && pages.isNotEmpty() && !isPaginating,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 4.dp)
        ) {
            val pageLabel = if (isPdf && pages.isNotEmpty()) {
                val currentPdfPage = pages.getOrNull(pagerState.currentPage)?.sourcePdfPage ?: 1
                "$currentPdfPage/$totalSourcePages"
            } else {
                "${pagerState.currentPage + 1}/$totalPages"
            }
            Text(
                text = pageLabel,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.45f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Light
            )
        }

        // 3. Top Menu Overlay
        AnimatedVisibility(
            visible = !isFullScreen,
            enter = slideInVertically(initialOffsetY = { -it }),
            exit = slideOutVertically(targetOffsetY = { -it }),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            TopAppBar(
                title = {
                    val currentTitle = pages.getOrNull(pagerState.currentPage)?.title ?: document?.title ?: "Okuyucu"
                    Text(text = currentTitle, maxLines = 1, color = MaterialTheme.colorScheme.onBackground, fontSize = 16.sp)
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = MaterialTheme.colorScheme.onBackground)
                    }
                },
                actions = {

                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Filled.Settings, "Ayarlar", tint = MaterialTheme.colorScheme.onBackground)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.95f))
            )
        }

        AnimatedVisibility(
            visible = !isFullScreen && readingEstimate != null && !isPaginating,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 105.dp)
        ) {
            val estimate = readingEstimate ?: return@AnimatedVisibility
            Text(
                text = if (estimate.remainingWords == 0) "Kitap tamamlandı" else
                    "Kalan ${estimate.remainingWords} kelime • ${ReadingTimeEstimator.formatDuration(estimate.remainingMinutes)} • Bitiş ~${estimate.completionTime}",
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
                fontSize = 11.sp
            )
        }

        // 4. Bottom Menu Overlay
        AnimatedVisibility(
            visible = !isFullScreen,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Column(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.98f))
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
                        Icon(Icons.Filled.KeyboardArrowLeft, "Önceki", tint = MaterialTheme.colorScheme.onBackground)
                    }

                    // Calculate progress
                    val progressPercent = if (totalPages > 1)
                        ((pagerState.currentPage.toFloat() / (totalPages - 1)) * 100).toInt()
                    else 100

                    Slider(
                        value = pagerState.currentPage.toFloat(),
                        interactionSource = pageSliderInteraction,
                        onValueChange = { newValue ->
                            coroutineScope.launch { pagerState.scrollToPage(newValue.toInt()) }
                        },
                        valueRange = 0f..maxOf(0f, (totalPages - 1).toFloat()),
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.onBackground,
                            activeTrackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                        )
                    )

                    // Page info label
                    val pageInfoText = if (isPdf && pages.isNotEmpty()) {
                        val pdfPage = pages.getOrNull(pagerState.currentPage)?.sourcePdfPage ?: 1
                        "$pdfPage/$totalSourcePages"
                    } else {
                        "$progressPercent% (${pagerState.currentPage + 1}/$totalPages)"
                    }
                    Text(
                        text = pageInfoText,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )

                    IconButton(onClick = {
                        coroutineScope.launch { pagerState.animateScrollToPage(minOf(totalPages - 1, pagerState.currentPage + 1)) }
                    }) {
                        Icon(Icons.Filled.KeyboardArrowRight, "Sonraki", tint = MaterialTheme.colorScheme.onBackground)
                    }
                }

                // Toolbar
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp, top = 4.dp)
                ) {
                    IconButton(onClick = { navController.navigate(Screen.Main.route) { popUpTo(Screen.Main.route) { inclusive = false }; launchSingleTop = true } }) {
                        Icon(Icons.AutoMirrored.Filled.List, "Kütüphane", tint = MaterialTheme.colorScheme.onBackground)
                    }
                    IconButton(onClick = { showThemeMenu = true }) {
                        Icon(Icons.Filled.Palette, "Tema", tint = MaterialTheme.colorScheme.onBackground)
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Filled.FormatSize, "Aa", tint = MaterialTheme.colorScheme.onBackground)
                    }
                    IconButton(onClick = { showToc = true }) {
                        Icon(Icons.AutoMirrored.Filled.List, "Bölümler", tint = MaterialTheme.colorScheme.onBackground)
                    }
                    IconButton(onClick = {
                        showReadingModeMenu = true
                    }) {
                        Icon(Icons.Filled.PlayArrow, "Hızlı Oku", tint = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }

        // Modal Bottom Sheet for Theme Selection
        if (showThemeMenu) {
            ModalBottomSheet(
                onDismissRequest = { showThemeMenu = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Tema Seçimi", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(bottom = 16.dp))
                    
                    LazyColumn {
                        val themes = listOf("Açık", "Koyu", "Sepya", "Kitap", "Gece Mavisi", "OLED", "Forest", "Sıcak Krem")
                        items(themes) { t ->
                            val isSelected = themeName == t
                            ListItem(
                                headlineContent = { Text(t, color = MaterialTheme.colorScheme.onSurface) },
                                modifier = Modifier.clickable {
                                    coroutineScope.launch { viewModel.settingsRepository.setTheme(t) }
                                    showThemeMenu = false
                                },
                                colors = ListItemDefaults.colors(
                                    containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                trailingContent = if (isSelected) {
                                    { Icon(Icons.Filled.Check, contentDescription = "Seçili", tint = MaterialTheme.colorScheme.primary) }
                                } else null
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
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
