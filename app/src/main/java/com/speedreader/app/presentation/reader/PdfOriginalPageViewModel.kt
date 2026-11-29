package com.speedreader.app.presentation.reader

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.speedreader.app.data.local.BookDao
import com.speedreader.app.data.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import com.speedreader.app.domain.model.PdfPageGeometry
import com.speedreader.app.data.parser.PdfGeometryExtractor
import com.speedreader.app.domain.statistics.ReadingSessionTracker
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay
import android.util.Log
import javax.inject.Inject

data class PageRenderResult(
    val bitmap: Bitmap,
    val geometry: PdfPageGeometry?
)

@HiltViewModel
class PdfOriginalPageViewModel @Inject constructor(
    private val bookDao: BookDao,
    val settingsRepository: SettingsRepository,
    val sessionTracker: ReadingSessionTracker
) : ViewModel() {

    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private var pdDocument: PDDocument? = null
    
    // Unified cache to store both Bitmap and Geometry
    // Size is limited to 5 pages to prevent OOM on large PDFs
    private val pageCache = LruCache<String, PageRenderResult>(5)
    private val extractor = PdfGeometryExtractor()
    
    // Mutex to ensure PdfRenderer is accessed by one thread at a time
    private val renderMutex = Mutex()
    private var prefetchJob: Job? = null
    private var currentPrefetchGeneration = 0
    private var currentRenderWidth = 0
    private var currentUri = ""
    
    private val _pageCount = MutableStateFlow(0)
    val pageCount: StateFlow<Int> = _pageCount.asStateFlow()
    
    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()
    
    private val _savedPdfPage = MutableStateFlow(0)
    val savedPdfPage: StateFlow<Int> = _savedPdfPage.asStateFlow()

    fun loadPdf(context: Context, uriString: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _errorMessage.value = null
            _pageCount.value = 0
            try {
                currentUri = uriString
                val uri = Uri.parse(uriString)
                val bookEntity = bookDao.getBookByUri(uriString)
                
                if (bookEntity != null && bookEntity.lastPdfPage > 0) {
                    _savedPdfPage.value = bookEntity.lastPdfPage
                }

                withContext(Dispatchers.IO) {
                    // A seekable local copy gives PdfRenderer and PDFBox the same reliable source
                    // for content providers that cannot provide a usable file descriptor.
                    val sourceUri = uri
                    val metadata = runCatching {
                        context.contentResolver.query(sourceUri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME, android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE), null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                                val mimeIndex = cursor.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE)
                                (if (nameIndex >= 0) cursor.getString(nameIndex) else null) to
                                    (if (mimeIndex >= 0) cursor.getString(mimeIndex) else null)
                            } else null
                        }
                    }.getOrNull()
                    Log.d("PdfOriginalPage", "Source resolved: scheme=${sourceUri.scheme}, document=${metadata?.first?.substringAfterLast('/')?.take(80)}, mime=${metadata?.second}")
                    val tempFile = File.createTempFile("speedreader-pdf-", ".pdf", context.cacheDir)
                    try {
                        val input = context.contentResolver.openInputStream(sourceUri)
                            ?: throw java.io.FileNotFoundException("PDF URI açılamadı: sağlayıcı bir giriş akışı döndürmedi")
                        input.use { source -> FileOutputStream(tempFile).use(source::copyTo) }
                        if (!tempFile.isFile || tempFile.length() == 0L) {
                            throw java.io.IOException("PDF geçici kopyası dosya değil veya boş")
                        }
                        Log.d("PdfOriginalPage", "Temporary PDF copy complete: isFile=${tempFile.isFile}, bytes=${tempFile.length()}")

                        val descriptor = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
                        val renderer = try {
                            PdfRenderer(descriptor)
                        } catch (e: Exception) {
                            descriptor.close()
                            throw e
                        }
                        val document = try {
                            PDDocument.load(tempFile)
                        } catch (e: Exception) {
                            renderer.close()
                            throw e
                        }

                        fileDescriptor = descriptor
                        pdfRenderer = renderer
                        pdDocument = document
                        _pageCount.value = renderer.pageCount
                    } catch (e: Exception) {
                        tempFile.delete()
                        throw e
                    }
                }
            } catch (e: Exception) {
                Log.e("PdfOriginalPage", "PDF yüklenemedi (URI scheme=${Uri.parse(uriString).scheme})", e)
                _errorMessage.value = when (e) {
                    is java.io.FileNotFoundException, is SecurityException -> "PDF dosyasına erişilemiyor. Kitaplığı kullanarak dosyayı yeniden ekleyin."
                    else -> "PDF açılamadı: ${e.message ?: e.javaClass.simpleName}"
                }
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updatePrefetchTarget(currentPage: Int, width: Int, height: Int) {
        if (pdfRenderer == null || pdDocument == null || _pageCount.value == 0) return
        
        currentRenderWidth = width
        currentPrefetchGeneration++
        val gen = currentPrefetchGeneration
        
        prefetchJob?.cancel()
        
        prefetchJob = viewModelScope.launch(Dispatchers.IO) {
            // Priority: current, next, next+1, previous
            val targets = listOf(currentPage, currentPage + 1, currentPage + 2, currentPage - 1)
                .filter { it in 0 until _pageCount.value }
                .distinct()
                
            for (pageIndex in targets) {
                if (!isActive) break
                val cacheKey = "${currentUri}_${pageIndex}_$width"
                
                if (pageCache.get(cacheKey) != null) continue
                
                // Need to render
                renderMutex.withLock {
                    if (!isActive || gen != currentPrefetchGeneration) return@withLock
                    
                    // Double check cache
                    if (pageCache.get(cacheKey) != null) return@withLock
                    
                    var page: PdfRenderer.Page? = null
                    try {
                        android.util.Log.d("PDF_PREFETCH", "Rendering page $pageIndex for gen $gen")
                        val startTime = android.os.SystemClock.elapsedRealtime()
                        
                        page = pdfRenderer?.openPage(pageIndex)
                        if (page == null) return@withLock
                        
                        val pdfWidth = page.width.toFloat()
                        val pdfHeight = page.height.toFloat()
                        val ratio = pdfWidth / pdfHeight
                        
                        var finalWidth = width
                        var finalHeight = (width / ratio).toInt()
                        
                        if (finalHeight > height && height > 0) {
                            finalHeight = height
                            finalWidth = (height * ratio).toInt()
                        }
                        
                        val bitmap = Bitmap.createBitmap(finalWidth.coerceAtLeast(1), finalHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        
                        val renderTime = android.os.SystemClock.elapsedRealtime() - startTime
                        
                        val geoStartTime = android.os.SystemClock.elapsedRealtime()
                        val geometry = extractor.extractGeometry(pdDocument!!, pageIndex)
                        val geoTime = android.os.SystemClock.elapsedRealtime() - geoStartTime
                        
                        android.util.Log.d("PDF_PREFETCH", "Page $pageIndex complete. Render: ${renderTime}ms, Geometry: ${geoTime}ms")
                        
                        if (isActive && gen == currentPrefetchGeneration) {
                            pageCache.put(cacheKey, PageRenderResult(bitmap, geometry))
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        page?.close()
                    }
                }
            }
        }
    }
    
    suspend fun getPageData(pageIndex: Int, width: Int, height: Int): PageRenderResult? {
        val cacheKey = "${currentUri}_${pageIndex}_$width"
        
        // 1. Check cache (Cache Hit)
        pageCache.get(cacheKey)?.let { 
            android.util.Log.d("PDF_PREFETCH", "Cache HIT for page $pageIndex")
            return it 
        }
        
        // 2. Cache Miss - force update prefetch target to prioritize this page
        android.util.Log.d("PDF_PREFETCH", "Cache MISS for page $pageIndex, triggering priority render")
        updatePrefetchTarget(pageIndex, width, height)
        
        // 3. Wait for it to be rendered by the prefetch job
        val maxWaitMs = 5000L
        val intervalMs = 50L
        var waited = 0L
        
        while (waited < maxWaitMs) {
            pageCache.get(cacheKey)?.let { return it }
            delay(intervalMs)
            waited += intervalMs
        }
        
        return null
    }

    suspend fun getDocumentWordOffset(pageIndex: Int, width: Int, height: Int): Int {
        var total = 0
        for (index in 0 until pageIndex.coerceAtLeast(0)) {
            val result = pageCache.get("${currentUri}_${index}_$width") ?: continue
            total += result.geometry?.lines?.sumOf { line -> line.words.size } ?: 0
        }
        return total
    }
    
    fun saveProgress(uriString: String, pageIndex: Int) {
        val total = _pageCount.value
        if (total > 0) {
            val pdfPage = pageIndex + 1 // 1-indexed
            val percent = ((pdfPage.toFloat() / total) * 100).toInt().coerceIn(1, 100)
            viewModelScope.launch {
                bookDao.updatePdfProgress(uriString, pdfPage, total, percent)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        prefetchJob?.cancel()
        pdfRenderer?.close()
        fileDescriptor?.close()
        try {
            pdDocument?.close()
        } catch (e: Exception) {
            Log.w("PdfOriginalPage", "PDFBox belgesi kapatılamadı", e)
        }
        pageCache.evictAll()
    }
}




