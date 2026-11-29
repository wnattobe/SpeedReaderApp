package com.speedreader.app.domain.usecase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import nl.siegmann.epublib.epub.EpubReader
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import javax.inject.Inject

class CoverExtractor @Inject constructor() {

    /**
     * Extracts the cover from the document and saves it to internal storage.
     * @return The absolute path to the saved cover image, or null if it failed/doesn't exist.
     */
    suspend fun extractAndSaveCover(context: Context, uri: Uri, format: String): String? = withContext(Dispatchers.IO) {
        try {
            val coversDir = File(context.filesDir, "covers")
            if (!coversDir.exists()) {
                coversDir.mkdirs()
            }

            val hash = hashString(uri.toString())
            val coverFile = File(coversDir, "$hash.jpg")

            // If it already exists, just return the path
            if (coverFile.exists() && coverFile.length() > 0) {
                return@withContext coverFile.absolutePath
            }

            var bitmap: Bitmap? = null

            if (format.equals("PDF", ignoreCase = true)) {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    val renderer = PdfRenderer(pfd)
                    if (renderer.pageCount > 0) {
                        val page = renderer.openPage(0)
                        
                        // Increase resolution for better quality (e.g., 2x)
                        val width = (page.width * 2)
                        val height = (page.height * 2)
                        
                        bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bitmap?.eraseColor(Color.WHITE) // PDF backgrounds are often transparent
                        page.render(bitmap!!, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        page.close()
                    }
                    renderer.close()
                }
            } else if (format.equals("EPUB", ignoreCase = true)) {
                // PRIMARY: Existing EpubReader
                var extractedSuccessfully = false
                try {
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        val book = EpubReader().readEpub(inputStream)
                        val coverImage = book.coverImage
                        if (coverImage != null && coverImage.data != null) {
                            FileOutputStream(coverFile).use { out ->
                                out.write(coverImage.data)
                            }
                            extractedSuccessfully = true
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                if (extractedSuccessfully) {
                    android.util.Log.d("COVER_PIPELINE_DEBUG", "BOOK: $uri\nOldExtractor: SUCCESS\nFinal: OLD_COVER")
                    return@withContext coverFile.absolutePath
                } else {
                    android.util.Log.d("COVER_PIPELINE_DEBUG", "BOOK: $uri\nOldExtractor: NULL\nAdvancedExtractor: ATTEMPT")
                }

                // FALLBACK: AdvancedEpubCoverExtractor
                val advancedExtracted = AdvancedEpubCoverExtractor.extractCover(context, uri, coverFile)
                if (advancedExtracted) {
                    android.util.Log.d("COVER_PIPELINE_DEBUG", "Final: ADVANCED_COVER")
                    return@withContext coverFile.absolutePath
                } else {
                    android.util.Log.d("COVER_PIPELINE_DEBUG", "Final: NULL (Placeholder)")
                }
            }

            if (bitmap != null) {
                FileOutputStream(coverFile).use { out ->
                    bitmap!!.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                bitmap!!.recycle()
                return@withContext coverFile.absolutePath
            }

        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext null
    }
    
    fun getCoverPath(context: Context, uriString: String): String {
        val hash = hashString(uriString)
        val coverFile = File(File(context.filesDir, "covers"), "$hash.jpg")
        return coverFile.absolutePath
    }

    private fun hashString(input: String): String {
        val bytes = MessageDigest.getInstance("MD5").digest(input.toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
