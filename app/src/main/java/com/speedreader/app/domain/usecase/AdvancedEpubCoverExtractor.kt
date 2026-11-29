package com.speedreader.app.domain.usecase

import android.content.Context
import android.net.Uri
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.parser.Parser
import java.io.File
import java.io.FileOutputStream
import java.net.URLDecoder
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream

object AdvancedEpubCoverExtractor {

    private const val TAG = "EPUB_COVER_DEBUG"

    suspend fun extractCover(context: Context, uri: Uri, outputFile: File): Boolean = withContext(Dispatchers.IO) {
        var opfPath = ""
        try {
            // 1. Find OPF Path
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                ZipInputStream(inputStream).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        if (entry!!.name.equals("META-INF/container.xml", ignoreCase = true)) {
                            val containerXml = zis.bufferedReader().readText()
                            val doc = Jsoup.parse(containerXml, "", Parser.xmlParser())
                            opfPath = doc.select("rootfile").attr("full-path")
                            break
                        }
                        entry = zis.nextEntry
                    }
                }
            }

            if (opfPath.isEmpty()) {
                Log.d(TAG, "strategy=NONE reason=OPF path not found in container.xml")
                return@withContext false
            }

            // 2. Read OPF Content
            var opfContent = ""
            val allZipEntries = mutableListOf<String>()
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                ZipInputStream(inputStream).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        allZipEntries.add(entry!!.name)
                        if (entry!!.name.equals(opfPath, ignoreCase = true)) {
                            opfContent = zis.bufferedReader().readText()
                        }
                        entry = zis.nextEntry
                    }
                }
            }

            if (opfContent.isEmpty()) {
                Log.d(TAG, "strategy=NONE opf=$opfPath reason=OPF file not found in zip")
                return@withContext false
            }

            val doc = Jsoup.parse(opfContent, "", Parser.xmlParser())
            
            // 3. Find Cover Candidate Href
            var coverHref = ""
            var strategy = "NONE"
            var coverMediaType = ""

            // Strategy 1: EPUB 3 properties="cover-image"
            val epub3Item = doc.select("item[properties~=.*cover-image.*]").firstOrNull()
            if (epub3Item != null) {
                coverHref = epub3Item.attr("href")
                coverMediaType = epub3Item.attr("media-type")
                strategy = "EPUB3_COVER_IMAGE"
            }

            // Strategy 2: EPUB 2 meta name="cover"
            if (coverHref.isEmpty()) {
                var coverId = doc.select("meta[name=cover]").attr("content")
                if (coverId.isEmpty()) {
                    coverId = doc.select("meta[property=cover]").attr("content")
                }
                if (coverId.isNotEmpty()) {
                    // find item by id
                    val epub2Item = doc.select("item[id=$coverId]").firstOrNull()
                    if (epub2Item != null) {
                        coverHref = epub2Item.attr("href")
                        coverMediaType = epub2Item.attr("media-type")
                        strategy = "EPUB2_META_COVER"
                    }
                }
            }

            // Strategy 2.5: EPUB 2 Guide Reference
            if (coverHref.isEmpty()) {
                val guideReference = doc.select("reference[type=cover]").firstOrNull()
                if (guideReference != null) {
                    val guideHref = guideReference.attr("href")
                    if (guideHref.isNotEmpty()) {
                        if (guideHref.endsWith(".jpg", true) || guideHref.endsWith(".png", true) || guideHref.endsWith(".jpeg", true)) {
                            coverHref = guideHref
                            coverMediaType = "image/*"
                            strategy = "EPUB2_GUIDE_IMAGE"
                        } else {
                            // It's probably an XHTML page
                            val resolvedXhtmlPath = resolvePath(opfPath, guideHref)
                            var xhtmlContent = ""
                            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                                ZipInputStream(inputStream).use { zis ->
                                    var entry: ZipEntry? = zis.nextEntry
                                    while (entry != null) {
                                        if (entry!!.name.equals(resolvedXhtmlPath, ignoreCase = true)) {
                                            xhtmlContent = zis.bufferedReader().readText()
                                            break
                                        }
                                        entry = zis.nextEntry
                                    }
                                }
                            }
                            if (xhtmlContent.isNotEmpty()) {
                                val xhtmlDoc = Jsoup.parse(xhtmlContent)
                                val img = xhtmlDoc.select("img, image").firstOrNull()
                                if (img != null) {
                                    val src = img.attr("src").ifEmpty { img.attr("xlink:href") }
                                    if (src.isNotEmpty()) {
                                        coverHref = resolvePath(guideHref, src)
                                        strategy = "EPUB2_GUIDE_XHTML"
                                        coverMediaType = "image/*"
                                    }
                                }
                            }
                        }
                    }
                }
            }
            
            // Strategy 3: XHTML Cover Page check
            if (coverHref.isEmpty()) {
                // If there's an item that is an XHTML file and id/href contains 'cover'
                val xhtmlCoverItem = doc.select("item").find { item ->
                    val id = item.attr("id").lowercase()
                    val href = item.attr("href").lowercase()
                    val media = item.attr("media-type").lowercase()
                    media.contains("html") && (id.contains("cover") || href.contains("cover"))
                }
                
                if (xhtmlCoverItem != null) {
                    val xhtmlHref = xhtmlCoverItem.attr("href")
                    val resolvedXhtmlPath = resolvePath(opfPath, xhtmlHref)
                    // We need to parse this XHTML from the ZIP
                    var xhtmlContent = ""
                    context.contentResolver.openInputStream(uri)?.use { inputStream ->
                        ZipInputStream(inputStream).use { zis ->
                            var entry: ZipEntry? = zis.nextEntry
                            while (entry != null) {
                                if (entry!!.name.equals(resolvedXhtmlPath, ignoreCase = true)) {
                                    xhtmlContent = zis.bufferedReader().readText()
                                    break
                                }
                                entry = zis.nextEntry
                            }
                        }
                    }
                    if (xhtmlContent.isNotEmpty()) {
                        val xhtmlDoc = Jsoup.parse(xhtmlContent)
                        val img = xhtmlDoc.select("img, image").firstOrNull()
                        if (img != null) {
                            val src = img.attr("src").ifEmpty { img.attr("xlink:href") }
                            if (src.isNotEmpty()) {
                                // The src is relative to the XHTML file!
                                coverHref = resolvePath(xhtmlHref, src) 
                                strategy = "XHTML_COVER_IMAGE"
                                coverMediaType = "image/*"
                            }
                        }
                    }
                }
            }

            // Strategy 4: Fallback by item id or href containing 'cover'
            if (coverHref.isEmpty()) {
                val fallbackItem = doc.select("item").find { item ->
                    val id = item.attr("id").lowercase()
                    val href = item.attr("href").lowercase()
                    val media = item.attr("media-type").lowercase()
                    media.startsWith("image/") && (id.contains("cover") || href.contains("cover") || href.contains("front"))
                }
                if (fallbackItem != null) {
                    coverHref = fallbackItem.attr("href")
                    coverMediaType = fallbackItem.attr("media-type")
                    strategy = "FILENAME_FALLBACK"
                }
            }
            
            // Strategy 5: Large Image Fallback
            if (coverHref.isEmpty()) {
                val items = doc.select("item").toList()
                val images = items.filter { it.attr("media-type").contains("image/", ignoreCase = true) }
                if (images.isNotEmpty()) {
                    // find first non-svg image
                    val validImage = images.find { !it.attr("media-type").contains("svg", ignoreCase = true) }
                    if (validImage != null) {
                        coverHref = validImage.attr("href")
                        coverMediaType = validImage.attr("media-type")
                        strategy = "FIRST_IMAGE_FALLBACK"
                    }
                }
            }

            if (coverHref.isEmpty()) {
                Log.d(TAG, "strategy=NONE opf=$opfPath reason=No cover metadata or matching image found")
                return@withContext false
            }

            // SVG Cover Wrapping check (If the selected cover is an SVG, try to unwrap it, otherwise fallback)
            if (coverMediaType.contains("svg") || coverHref.endsWith(".svg", ignoreCase = true)) {
                val resolvedSvgPath = resolvePath(opfPath, coverHref)
                var svgContent = ""
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    ZipInputStream(inputStream).use { zis ->
                        var entry: ZipEntry? = zis.nextEntry
                        while (entry != null) {
                            // Match exact or ignore case
                            if (entry!!.name.equals(resolvedSvgPath, ignoreCase = true)) {
                                svgContent = zis.bufferedReader().readText()
                                break
                            }
                            entry = zis.nextEntry
                        }
                    }
                }
                if (svgContent.isNotEmpty()) {
                    val svgDoc = Jsoup.parse(svgContent, "", Parser.xmlParser())
                    val img = svgDoc.select("image").firstOrNull()
                    if (img != null) {
                        val src = img.attr("xlink:href").ifEmpty { img.attr("href") }
                        if (src.isNotEmpty()) {
                            coverHref = src // src inside SVG is usually relative to the SVG file
                            val svgDir = if (coverHref.contains("/")) coverHref.substringBeforeLast("/") + "/" else ""
                            // Wait, resolvePath takes baseFile (the SVG path) and relativeHref (src).
                            // But the coverHref variable holds the SVG path relative to OPF.
                            // The src is relative to the SVG. So we resolve src against coverHref.
                            // We don't need to resolve against OPF yet. 
                            // Actually, coverHref is relative to OPF. If we replace coverHref with the new relative path from OPF,
                            // we should resolve src relative to coverHref.
                            coverHref = resolvePath(coverHref, src)
                            coverMediaType = "image/*"
                            strategy = "SVG_WRAPPED_IMAGE"
                            Log.d(TAG, "Unwrapped SVG cover to find real image: $coverHref")
                        }
                    }
                }
                
                // If it's still SVG (no wrapper found), we can't render it natively without coil-svg.
                if (coverMediaType.contains("svg") || coverHref.endsWith(".svg", ignoreCase = true)) {
                    Log.d(TAG, "strategy=$strategy href=$coverHref reason=SVG not supported natively, no wrapped image found. Aborting extraction for this cover.")
                    return@withContext false
                }
            }

            // 4. Resolve Path
            val resolvedPath = resolvePath(opfPath, coverHref)
            
            // Find actual exact entry in zip (handling case-insensitivity)
            var exactZipEntryName: String? = null
            for (entryName in allZipEntries) {
                if (entryName == resolvedPath) {
                    exactZipEntryName = entryName
                    break
                }
            }
            if (exactZipEntryName == null) {
                for (entryName in allZipEntries) {
                    if (entryName.equals(resolvedPath, ignoreCase = true)) {
                        exactZipEntryName = entryName
                        break
                    }
                }
            }

            if (exactZipEntryName == null) {
                Log.d(TAG, "strategy=$strategy opf=$opfPath href=$coverHref resolvedPath=$resolvedPath exists=false reason=File not found in zip")
                return@withContext false
            }

            // 5. Extract Cover File
            var extracted = false
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                ZipInputStream(inputStream).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        if (entry!!.name == exactZipEntryName) {
                            FileOutputStream(outputFile).use { out ->
                                zis.copyTo(out)
                            }
                            extracted = true
                            break
                        }
                        entry = zis.nextEntry
                    }
                }
            }

            Log.d(TAG, "strategy=$strategy opf=$opfPath href=$coverHref resolvedZipPath=$exactZipEntryName mediaType=$coverMediaType exists=true decode=$extracted")
            return@withContext extracted

        } catch (e: Exception) {
            e.printStackTrace()
            Log.d(TAG, "strategy=ERROR reason=${e.message}")
            return@withContext false
        }
    }

    private fun resolvePath(baseFile: String, relativeHref: String): String {
        // Decode URL encoding (e.g. %20 -> space)
        val decodedHref = try {
            URLDecoder.decode(relativeHref, "UTF-8")
        } catch (e: Exception) {
            relativeHref
        }

        val basePath = if (baseFile.contains("/")) {
            baseFile.substringBeforeLast("/") + "/"
        } else {
            ""
        }
        
        // Handle ../ and ./ in path
        var combined = basePath + decodedHref
        while (combined.contains("/./")) {
            combined = combined.replace("/./", "/")
        }
        
        while (combined.contains("../")) {
            val parts = combined.split("/")
            val newParts = mutableListOf<String>()
            for (part in parts) {
                if (part == "..") {
                    if (newParts.isNotEmpty() && newParts.last() != "..") {
                        newParts.removeAt(newParts.size - 1)
                    } else {
                        newParts.add("..") // keep it if root or preceded by another ..
                    }
                } else {
                    newParts.add(part)
                }
            }
            val check = newParts.joinToString("/")
            if (check == combined) break
            combined = check
        }
        
        if (combined.startsWith("./")) {
            combined = combined.substring(2)
        }
        
        return combined
    }
}
