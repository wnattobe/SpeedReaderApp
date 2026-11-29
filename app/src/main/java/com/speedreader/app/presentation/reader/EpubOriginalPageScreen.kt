package com.speedreader.app.presentation.reader

import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import android.util.Log

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpubOriginalPageScreen(
    navController: NavController,
    bookUriString: String,
    viewModel: EpubOriginalPageViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val currentChapterUrl by viewModel.currentChapterUrl.collectAsState()
    val chapterTitle by viewModel.currentChapterTitle.collectAsState()
    val currentChapterIndex by viewModel.currentChapterIndex.collectAsState()
    val chapterCount by viewModel.chapterCount.collectAsState()

    val totalGlobalPages by viewModel.totalGlobalPages.collectAsState()
    val currentGlobalPage by viewModel.currentGlobalPage.collectAsState()
    val isPaginationCalculated by viewModel.isPaginationCalculated.collectAsState()
    val chapterPageCounts by viewModel.chapterPageCounts.collectAsState()
    val currentChapterPageIndex by viewModel.currentChapterPageIndex.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, bookUriString) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) viewModel.sessionTracker.pause()
            else if (event == Lifecycle.Event.ON_RESUME) viewModel.sessionTracker.resume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.sessionTracker.finishSession()
        }
    }

    LaunchedEffect(bookUriString, chapterTitle, isLoading, currentGlobalPage) {
        if (!isLoading && bookUriString.isNotBlank() && chapterCount > 0) {
            viewModel.sessionTracker.startOrUpdateSession(
                bookUri = bookUriString,
                bookTitle = chapterTitle.ifBlank { "EPUB Belgesi" },
                documentType = "EPUB",
                readingMode = "OriginalEpub",
                startWord = (currentGlobalPage - 1).coerceAtLeast(0)
            )
            viewModel.sessionTracker.updateProgress((currentGlobalPage - 1).coerceAtLeast(0))
        }
    }

    LaunchedEffect(bookUriString) {
        viewModel.loadEpub(context, bookUriString)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        val heightPx = with(LocalDensity.current) { (maxHeight - 64.dp - 80.dp).toPx() }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = chapterTitle,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF1E1E1E))
                )
            },
            bottomBar = {
                if (chapterCount > 0) {
                    BottomAppBar(
                        containerColor = Color(0xFF1E1E1E),
                        contentColor = Color.White
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (currentChapterPageIndex > 0) {
                                        viewModel.setCurrentChapterPageIndex(currentChapterPageIndex - 1)
                                    } else {
                                        viewModel.previousChapter()
                                    }
                                },
                                enabled = currentChapterIndex > 0 || currentChapterPageIndex > 0
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Önceki Sayfa",
                                    tint = if (currentChapterIndex > 0 || currentChapterPageIndex > 0) Color.White else Color.Gray
                                )
                            }

                            val pageIndicator = if (isPaginationCalculated) {
                                "$currentGlobalPage / $totalGlobalPages"
                            } else {
                                "$currentGlobalPage / ..."
                            }
                            Text(text = pageIndicator, color = Color.White)

                            IconButton(
                                onClick = {
                                    val currentMaxPage = (chapterPageCounts[currentChapterIndex] ?: 1) - 1
                                    if (currentChapterPageIndex < currentMaxPage) {
                                        viewModel.setCurrentChapterPageIndex(currentChapterPageIndex + 1)
                                    } else {
                                        viewModel.nextChapter()
                                    }
                                },
                                enabled = currentChapterIndex < chapterCount - 1 ||
                                        currentChapterPageIndex < ((chapterPageCounts[currentChapterIndex] ?: 1) - 1)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Sonraki Sayfa",
                                    tint = if (currentChapterIndex < chapterCount - 1 ||
                                        currentChapterPageIndex < ((chapterPageCounts[currentChapterIndex] ?: 1) - 1))
                                        Color.White else Color.Gray
                                )
                            }
                        }
                    }
                }
            },
            containerColor = Color(0xFF1E1E1E)
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(Color(0xFF1E1E1E)),
                contentAlignment = Alignment.Center
            ) {
                // ── Reader content ───────────────────────────────────────────
                if (isLoading) {
                    CircularProgressIndicator(color = Color.White)
                } else if (errorMessage != null) {
                    Text(text = "Hata: $errorMessage", color = Color.Red, modifier = Modifier.padding(16.dp))
                } else if (currentChapterUrl != null) {
                    EpubWebView(
                        url = currentChapterUrl!!,
                        viewModel = viewModel,
                        currentPageIndex = currentChapterPageIndex,
                        currentGlobalPage = currentGlobalPage,
                        totalGlobalPages = totalGlobalPages,
                        currentChapterIndex = currentChapterIndex
                    )
                }

                if (chapterCount > 0 && !isPaginationCalculated) {
                    EpubPaginationEngine(viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
fun EpubPaginationEngine(
    viewModel: EpubOriginalPageViewModel
) {
    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .alpha(0f),
        factory = { context ->
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    useWideViewPort = false
                    loadWithOverviewMode = false
                }
                viewModel.startBackgroundPagination(this)
            }
        }
    )
}

@Composable
fun EpubWebView(
    url: String,
    viewModel: EpubOriginalPageViewModel,
    currentPageIndex: Int,
    currentGlobalPage: Int,
    totalGlobalPages: Int,
    currentChapterIndex: Int
) {
    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        factory = { context ->
            WebView(context).apply {
                settings.apply {
                    javaScriptEnabled = true
                    allowFileAccess = false
                    allowContentAccess = false
                    builtInZoomControls = false
                    displayZoomControls = false
                    setSupportZoom(false)
                    useWideViewPort = false
                    loadWithOverviewMode = false
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val requestUrl = request?.url?.toString()
                            ?: return super.shouldInterceptRequest(view, request)
                        val response = viewModel.getResourceResponse(requestUrl)
                        if (response != null) return response
                        return WebResourceResponse("text/plain", "UTF-8", null)
                    }

                    override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                        super.onPageFinished(view, loadedUrl)
                        if (view == null) return

                        val localPage = currentPageIndex
                        val gPage = currentGlobalPage
                        val tPages = totalGlobalPages
                        val chapIdx = currentChapterIndex

                        val js = """
                            (async function() {
                                await document.fonts.ready;
                                const images = Array.from(document.images);
                                await Promise.all(images.map(img => new Promise(res => {
                                    if(img.complete) res(); else { img.onload = res; img.onerror = res; }
                                })));

                                if (!document.querySelector('meta[name="viewport"]')) {
                                    const meta = document.createElement('meta');
                                    meta.name = 'viewport';
                                    meta.content = 'width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no';
                                    document.head.appendChild(meta);
                                }

                                const style = document.createElement('style');
                                style.innerHTML = `
                                    html {
                                        height: 100% !important; width: 100% !important;
                                        overflow: hidden !important;
                                        margin: 0 !important; padding: 0 !important;
                                    }
                                    body {
                                        height: 100% !important; width: 100% !important;
                                        margin: 0 !important; padding: 0 !important;
                                        box-sizing: border-box !important;
                                        column-width: 100vw !important;
                                        column-gap: 0px !important;
                                        column-fill: auto !important;
                                        overflow-y: hidden !important;
                                        overflow-x: visible !important;
                                        word-wrap: break-word !important;
                                        orphans: 1 !important; widows: 1 !important;
                                    }
                                    * {
                                        page-break-before: auto !important;
                                        page-break-after: auto !important;
                                        page-break-inside: auto !important;
                                        break-before: auto !important;
                                        break-after: auto !important;
                                        break-inside: auto !important;
                                        max-width: 100% !important;
                                    }
                                    img, svg, video {
                                        max-width: 100% !important; max-height: 100% !important;
                                        object-fit: contain !important;
                                        page-break-inside: avoid !important;
                                        break-inside: avoid !important;
                                        display: block !important; margin: 0 auto !important;
                                    }
                                `;
                                document.head.appendChild(style);
                                document.body.offsetHeight;
                                window.scrollTo($localPage * window.innerWidth, 0);
                            })();
                        """.trimIndent()

                        view.evaluateJavascript(js, null)
                        view.setOnTouchListener { _, _ -> true }
                    }

                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        return true
                    }
                }
            }
        },
        update = { webView ->
            if (webView.url != url) {
                webView.loadUrl(url)
            }
        }
    )
}
