package com.speedreader.app.presentation.reader

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceResponse
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.data.local.BookDao
import com.speedreader.app.data.repository.SettingsRepository
import com.speedreader.app.domain.statistics.ReadingSessionTracker
import com.speedreader.app.data.parser.EpubParser
import com.speedreader.app.data.parser.openDocumentInputStream
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import nl.siegmann.epublib.domain.Book
import nl.siegmann.epublib.epub.EpubReader
import java.net.URLDecoder
import javax.inject.Inject

@HiltViewModel
class EpubOriginalPageViewModel @Inject constructor(
    private val bookDao: BookDao,
    private val epubParser: EpubParser,
    val settingsRepository: SettingsRepository,
    val sessionTracker: ReadingSessionTracker
) : ViewModel() {

    private val _isLoading = MutableStateFlow(true)
    val isLoading = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage = _errorMessage.asStateFlow()

    private val _chapterCount = MutableStateFlow(0)
    val chapterCount = _chapterCount.asStateFlow()

    // --- Pagination States ---
    private val _chapterPageCounts = MutableStateFlow<Map<Int, Int>>(emptyMap())
    val chapterPageCounts = _chapterPageCounts.asStateFlow()
    
    private val _totalGlobalPages = MutableStateFlow(0)
    val totalGlobalPages = _totalGlobalPages.asStateFlow()
    
    private val _currentChapterPageIndex = MutableStateFlow(0)
    val currentChapterPageIndex = _currentChapterPageIndex.asStateFlow()
    
    private val _currentGlobalPage = MutableStateFlow(1)
    val currentGlobalPage = _currentGlobalPage.asStateFlow()

    private val _isPaginationCalculated = MutableStateFlow(false)
    val isPaginationCalculated = _isPaginationCalculated.asStateFlow()
    // -------------------------

    private val _currentChapterIndex = MutableStateFlow(0)
    val currentChapterIndex = _currentChapterIndex.asStateFlow()

    private val _currentChapterUrl = MutableStateFlow<String?>(null)
    val currentChapterUrl = _currentChapterUrl.asStateFlow()
    
    private val _currentChapterTitle = MutableStateFlow("")
    val currentChapterTitle = _currentChapterTitle.asStateFlow()

    var book: Book? = null
        private set

    val BASE_URL = "https://epub.local/"

    fun loadEpub(context: Context, uriString: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            try {
                withContext(Dispatchers.IO) {
                    val uri = Uri.parse(uriString)
                    context.openDocumentInputStream(uri).use { inputStream ->
                        book = EpubReader().readEpub(inputStream)
                    }
                }
                
                if (book != null) {
                    val spineSize = book?.spine?.spineReferences?.size ?: 0
                    _chapterCount.value = spineSize
                    if (spineSize > 0) {
                        _currentChapterPageIndex.value = 0
                        loadChapter(0)
                    } else {
                        _errorMessage.value = "EPUB dosyasında okunabilir bölüm bulunamadı."
                    }
                } else {
                    _errorMessage.value = "EPUB dosyası okunamadı."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _errorMessage.value = context.documentErrorMessage(e) ?: run {
                    android.util.Log.e("EpubOriginalPage", "EPUB yüklenemedi", e)
                    "EPUB dosyası okunamadı."
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    private fun loadChapter(index: Int) {
        val currentBook = book ?: return
        if (index in 0 until currentBook.spine.spineReferences.size) {
            _currentChapterIndex.value = index
            val resource = currentBook.spine.spineReferences[index].resource
            
            // Try to find the title in TOC if possible, else fallback
            val tocReferences = currentBook.tableOfContents.tocReferences
            var foundTitle = "Bölüm ${index + 1}"
            
            // Simple linear search for matching href in TOC
            for (toc in tocReferences) {
                if (toc.resourceId == resource.id || toc.completeHref.startsWith(resource.href)) {
                    foundTitle = toc.title
                    break
                }
                // Check children
                for (child in toc.children) {
                    if (child.resourceId == resource.id || child.completeHref.startsWith(resource.href)) {
                        foundTitle = child.title
                        break
                    }
                }
            }
            _currentChapterTitle.value = foundTitle
            
            _currentChapterUrl.value = BASE_URL + resource.href
            updateGlobalPage()
        }
    }
    
    fun setChapterPageCount(chapterIndex: Int, pageCount: Int) {
        val currentCounts = _chapterPageCounts.value.toMutableMap()
        currentCounts[chapterIndex] = pageCount
        _chapterPageCounts.value = currentCounts
    }
    
    // --- BACKGROUND PAGINATION ENGINE ---
    
    private var _measuringIndex = 0
    private var _isInjectingJs = false
    
    fun startBackgroundPagination(webView: android.webkit.WebView) {
        val currentBook = book ?: return
        if (_isPaginationCalculated.value) return
        
        _measuringIndex = 0
        _isInjectingJs = false
        _chapterPageCounts.value = emptyMap()
        
        webView.webViewClient = object : android.webkit.WebViewClient() {
            override fun shouldInterceptRequest(view: android.webkit.WebView?, request: android.webkit.WebResourceRequest?): WebResourceResponse? {
                val requestUrl = request?.url?.toString() ?: return super.shouldInterceptRequest(view, request)
                return getResourceResponse(requestUrl) ?: WebResourceResponse("text/plain", "UTF-8", null)
            }
            
            override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (view == null) return
                
                val currentResource = currentBook.spine.spineReferences.getOrNull(_measuringIndex)?.resource ?: return
                val expectedUrl = BASE_URL + currentResource.href
                
                // Allow exact match or if url is a variation (like having an anchor)
                if (url != expectedUrl && url?.startsWith(expectedUrl) != true) return
                
                if (_isInjectingJs) return
                _isInjectingJs = true
                
                val jsSetup = """
                    (async function() {
                        await document.fonts.ready;
                        const images = Array.from(document.images);
                        await Promise.all(images.map(img => new Promise(res => { if(img.complete) res(); else { img.onload = res; img.onerror = res; } })));
                        
                        if (!document.querySelector('meta[name="viewport"]')) {
                            const meta = document.createElement('meta');
                            meta.name = 'viewport';
                            meta.content = 'width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no';
                            document.head.appendChild(meta);
                        }
                        
                        const style = document.createElement('style');
                        style.innerHTML = `
                            html {
                                height: 100% !important;
                                width: 100% !important;
                                overflow: hidden !important;
                                margin: 0 !important;
                                padding: 0 !important;
                            }
                            body {
                                height: 100% !important;
                                width: 100% !important;
                                margin: 0 !important;
                                padding: 0 !important;
                                box-sizing: border-box !important;
                                
                                column-width: 100vw !important;
                                column-gap: 0px !important;
                                column-fill: auto !important;
                                
                                overflow-y: hidden !important;
                                overflow-x: visible !important;
                                
                                word-wrap: break-word !important;
                                
                                orphans: 1 !important;
                                widows: 1 !important;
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
                                max-width: 100% !important;
                                max-height: 100% !important;
                                object-fit: contain !important;
                                page-break-inside: avoid !important;
                                break-inside: avoid !important;
                                display: block !important;
                                margin: 0 auto !important;
                            }
                        `;
                        document.head.appendChild(style);
                        
                        document.body.offsetHeight;
                        window.__layoutReady = true;
                    })();
                """.trimIndent()
                
                view.evaluateJavascript(jsSetup, null)
                
                viewModelScope.launch {
                    var isReady = false
                    var attempts = 0
                    while (!isReady && attempts < 50) { // Timeout after 5 seconds
                        kotlinx.coroutines.delay(100)
                        view.evaluateJavascript("window.__layoutReady") { res ->
                            if (res == "true") isReady = true
                        }
                        attempts++
                    }
                    
                    val measureJs = """
                        (function() {
                            const sw = document.documentElement.scrollWidth;
                            const cw = window.innerWidth;
                            return Math.ceil(sw / cw);
                        })();
                    """.trimIndent()
                    
                    view.evaluateJavascript(measureJs) { res ->
                        val count = res?.toIntOrNull() ?: 1
                        setChapterPageCount(_measuringIndex, count.coerceAtLeast(1))
                        
                        _isInjectingJs = false
                        _measuringIndex++
                        loadNextMeasureChapter(view)
                    }
                }
            }
        }
        
        loadNextMeasureChapter(webView)
    }
    
    private fun loadNextMeasureChapter(webView: android.webkit.WebView) {
        val currentBook = book ?: return
        if (_measuringIndex >= _chapterCount.value) {
            // Finished measuring all chapters!
            val total = _chapterPageCounts.value.values.sum()
            _totalGlobalPages.value = total
            _isPaginationCalculated.value = true
            updateGlobalPage()
            
            android.util.Log.d("PaginationEngine", "EPUB PAGINATION SUMMARY")
            _chapterPageCounts.value.toSortedMap().forEach { (idx, pages) ->
                android.util.Log.d("PaginationEngine", "Chapter ${'$'}idx = ${'$'}pages pages")
            }
            android.util.Log.d("PaginationEngine", "TOTAL = ${'$'}total pages")
            return
        }
        
        val resource = currentBook.spine.spineReferences.getOrNull(_measuringIndex)?.resource
        if (resource != null) {
            val url = BASE_URL + resource.href
            webView.loadUrl(url)
        } else {
            // Skip invalid resource
            setChapterPageCount(_measuringIndex, 1)
            _measuringIndex++
            loadNextMeasureChapter(webView)
        }
    }
    // ------------------------------------
    
    fun setCurrentChapterPageIndex(pageIndex: Int) {
        val maxPage = (_chapterPageCounts.value[_currentChapterIndex.value] ?: 1) - 1
        val safeIndex = pageIndex.coerceIn(0, maxPage.coerceAtLeast(0))
        _currentChapterPageIndex.value = safeIndex
        updateGlobalPage()
    }
    
    private fun updateGlobalPage() {
        if (!_isPaginationCalculated.value) {
            _currentGlobalPage.value = _currentChapterPageIndex.value + 1
            return
        }
        
        var globalPage = 1
        for (i in 0 until _currentChapterIndex.value) {
            globalPage += _chapterPageCounts.value[i] ?: 1
        }
        globalPage += _currentChapterPageIndex.value
        _currentGlobalPage.value = globalPage
    }
    
    fun resetPagination() {
        _chapterPageCounts.value = emptyMap()
        _totalGlobalPages.value = 0
        _isPaginationCalculated.value = false
    }

    fun nextChapter() {
        val next = _currentChapterIndex.value + 1
        if (next < _chapterCount.value) {
            _currentChapterPageIndex.value = 0
            loadChapter(next)
        }
    }

    fun previousChapter() {
        val prev = _currentChapterIndex.value - 1
        if (prev >= 0) {
            // Default to first page of previous chapter if not calculated, else last page
            val prevChapterPages = _chapterPageCounts.value[prev] ?: 1
            _currentChapterPageIndex.value = (prevChapterPages - 1).coerceAtLeast(0)
            loadChapter(prev)
        }
    }

    fun getResourceResponse(url: String): WebResourceResponse? {
        val currentBook = book ?: return null
        if (url.startsWith(BASE_URL)) {
            try {
                // Extract href
                val hrefWithAnchor = url.removePrefix(BASE_URL)
                // Remove anchor # if present
                val href = hrefWithAnchor.substringBefore("#")
                // Remove query ? if present
                val cleanHref = href.substringBefore("?")
                
                val decodedHref = URLDecoder.decode(cleanHref, "UTF-8")
                
                val resource = currentBook.resources.getByHref(decodedHref)
                if (resource != null) {
                    val mimeType = resource.mediaType.name
                    // Some resources might not have a clean charset
                    return WebResourceResponse(mimeType, null, resource.inputStream)
                } else {
                    android.util.Log.w("EPUB_WEBVIEW", "Resource not found for href: $decodedHref")
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return null
    }
}
