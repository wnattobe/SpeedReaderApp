package com.speedreader.app.data.parser

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import nl.siegmann.epublib.domain.Relator
import nl.siegmann.epublib.epub.EpubReader
import javax.inject.Inject

internal class DocumentAuthorExtractor @Inject constructor() {
    // Call on IO. An unreadable source can still have a valid library entry and cached cover.
    fun read(context: Context, uri: Uri, format: String): String? = try {
        context.contentResolver.openInputStream(uri)?.use { input ->
            when (format) {
                "EPUB" -> EpubReader().readEpub(input).metadata.authors
                    .filter { it.relator == Relator.AUTHOR }
                    .map { author ->
                        listOfNotNull(author.firstname, author.lastname)
                            .map(String::trim).filter(String::isNotEmpty).joinToString(" ")
                    }
                    .filter(String::isNotEmpty).distinct().joinToString(", ")
                "PDF" -> {
                    val memory = MemoryUsageSetting.setupMixed(8L * 1024 * 1024).setTempDir(context.cacheDir)
                    PDDocument.load(input, memory).use { it.documentInformation.author }
                }
                else -> null
            }
        }?.trim()?.takeIf(String::isNotEmpty)
    } catch (_: Exception) {
        null
    }
}
