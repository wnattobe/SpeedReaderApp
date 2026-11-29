package com.speedreader.app.data.parser

import com.speedreader.app.domain.model.PdfLineGeometry
import com.speedreader.app.domain.model.PdfPageGeometry
import com.speedreader.app.domain.model.PdfWordGeometry
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter
import kotlin.math.max
import kotlin.math.min

class PdfGeometryExtractor : PDFTextStripper() {

    private val words = mutableListOf<PdfWordGeometry>()
    private val lines = mutableListOf<PdfLineGeometry>()
    
    private var currentLineIndex = 0
    private var currentWordIndexInLine = 0
    
    private var pageRotation = 0

    init {
        sortByPosition = true
    }

    fun extractGeometry(document: PDDocument, pageIndex: Int): PdfPageGeometry {
        words.clear()
        lines.clear()
        currentLineIndex = 0
        currentWordIndexInLine = 0
        
        startPage = pageIndex + 1
        endPage = pageIndex + 1
        
        val page = document.getPage(pageIndex)
        val cropBox = page.cropBox
        val pageWidth = cropBox.width
        val pageHeight = cropBox.height
        pageRotation = page.rotation
        
        // This triggers processTextPosition and writeString
        val dummyStream = ByteArrayOutputStream()
        val writer = OutputStreamWriter(dummyStream)
        writeText(document, writer)
        
        return PdfPageGeometry(
            lines = lines.toList(),
            pageWidth = pageWidth,
            pageHeight = pageHeight,
            rotation = pageRotation
        )
    }

    override fun writeString(text: String, textPositions: List<TextPosition>) {
        if (text.isBlank() || textPositions.isEmpty()) return
        
        // Sometimes PDFBox groups entire lines into writeString. 
        // We need to split them by whitespace to form words.
        
        var wordStartIndex = -1
        
        for (i in textPositions.indices) {
            val tp = textPositions[i]
            val isWhitespace = tp.unicode.isBlank()
            
            if (!isWhitespace && wordStartIndex == -1) {
                wordStartIndex = i
            } else if (isWhitespace && wordStartIndex != -1) {
                // Word ends
                extractWord(textPositions, wordStartIndex, i - 1)
                wordStartIndex = -1
            }
        }
        
        if (wordStartIndex != -1) {
            extractWord(textPositions, wordStartIndex, textPositions.size - 1)
        }
    }
    
    private fun extractWord(textPositions: List<TextPosition>, startIndex: Int, endIndex: Int) {
        val wordPositions = textPositions.subList(startIndex, endIndex + 1)
        if (wordPositions.isEmpty()) return
        
        val sb = StringBuilder()
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = Float.MIN_VALUE
        var maxY = Float.MIN_VALUE
        
        for (tp in wordPositions) {
            sb.append(tp.unicode)
            
            val tx = tp.xDirAdj
            val ty = tp.yDirAdj
            val tw = tp.widthDirAdj
            // For standard horizontal text, yDirAdj is the baseline. 
            // We approximate bounding box by subtracting font height.
            val th = tp.heightDir
            
            // Adjust bounds based on baseline. PDFTextStripper normalizes coords so Y increases downwards.
            val top = ty - th
            val bottom = ty + (th * 0.2f) // Descender approx
            
            minX = min(minX, tx)
            minY = min(minY, top)
            maxX = max(maxX, tx + tw)
            maxY = max(maxY, bottom)
        }
        
        val wordText = sb.toString().trim()
        if (wordText.isBlank()) return
        
        val wordGeometry = PdfWordGeometry(
            text = wordText,
            x = minX,
            y = minY,
            width = maxX - minX,
            height = maxY - minY,
            lineIndex = currentLineIndex, // Temporarily assign
            wordIndex = words.size
        )
        words.add(wordGeometry)
    }

    override fun writeLineSeparator() {
        if (words.isNotEmpty()) {
            // Commit current words to a line
            // PDFBox might call writeLineSeparator often. Let's gather all words that haven't been assigned to a line.
            
            val wordsInLine = mutableListOf<PdfWordGeometry>()
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = Float.MIN_VALUE
            var maxY = Float.MIN_VALUE
            
            var addedAny = false
            
            // Find words that belong to the current line (approximated by order)
            val startIndex = lines.sumOf { it.words.size }
            for (i in startIndex until words.size) {
                val w = words[i]
                val assignedWord = w.copy(lineIndex = currentLineIndex, wordIndex = currentWordIndexInLine++)
                wordsInLine.add(assignedWord)
                words[i] = assignedWord
                
                minX = min(minX, assignedWord.x)
                minY = min(minY, assignedWord.y)
                maxX = max(maxX, assignedWord.x + assignedWord.width)
                maxY = max(maxY, assignedWord.y + assignedWord.height)
                
                addedAny = true
            }
            
            if (addedAny) {
                lines.add(PdfLineGeometry(
                    words = wordsInLine,
                    x = minX,
                    y = minY,
                    width = maxX - minX,
                    height = maxY - minY,
                    lineIndex = currentLineIndex
                ))
                currentLineIndex++
                currentWordIndexInLine = 0
            }
        }
        super.writeLineSeparator()
    }
}
