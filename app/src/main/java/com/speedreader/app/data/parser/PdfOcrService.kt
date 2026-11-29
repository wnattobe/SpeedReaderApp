package com.speedreader.app.data.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PdfOcrService @Inject constructor(
    @ApplicationContext private val context: Context
) {
    // Sadece bir sayfanın OCR işlemi yapılsın (OOM önlemek için)
    private val ocrMutex = Mutex()
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /**
     * Sadece ihtiyaç duyulan sayfayı render edip OCR'dan geçirir.
     */
    suspend fun extractTextFromPage(uri: Uri, pageNumber: Int): String = withContext(Dispatchers.IO) {
        ocrMutex.withLock {
            var pfd: ParcelFileDescriptor? = null
            var pdfRenderer: PdfRenderer? = null
            var page: PdfRenderer.Page? = null
            var bitmap: Bitmap? = null

            try {
                pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: throw Exception("Cannot open file descriptor")
                pdfRenderer = PdfRenderer(pfd)

                // PageNumber is 1-indexed in our app, but PdfRenderer is 0-indexed
                val renderPageIndex = pageNumber - 1
                if (renderPageIndex < 0 || renderPageIndex >= pdfRenderer.pageCount) {
                    return@withLock ""
                }

                page = pdfRenderer.openPage(renderPageIndex)
                
                // OCR için yeterli kalite elde etmek adına PDF sayfasını 2x büyütüyoruz.
                // Ortalama A4 (595x842) boyutu -> ~1190x1684 olur. RAM dostudur.
                val densityDpi = context.resources.displayMetrics.densityDpi
                val scale = 2.0f 
                val width = (page.width * scale).toInt()
                val height = (page.height * scale).toInt()
                
                bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                // Arka planı beyaza boya ki siyah metinler okunsun
                bitmap.eraseColor(android.graphics.Color.WHITE)
                
                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                
                val image = InputImage.fromBitmap(bitmap, 0)
                val result = recognizer.process(image).await()
                
                return@withLock result.text
            } catch (e: Exception) {
                e.printStackTrace()
                return@withLock ""
            } finally {
                // Kaynakları güvenli bir şekilde kapatıyoruz
                try {
                    bitmap?.recycle()
                    page?.close()
                    pdfRenderer?.close()
                    pfd?.close()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}
