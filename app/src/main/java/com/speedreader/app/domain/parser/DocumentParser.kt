package com.speedreader.app.domain.parser

import android.content.Context
import android.net.Uri
import com.speedreader.app.domain.model.ParsedDocument

interface DocumentParser {
    suspend fun parse(
        context: Context, 
        uri: Uri, 
        onProgress: ((currentPage: Int, totalPages: Int, statusMessage: String) -> Unit)? = null
    ): ParsedDocument
}
