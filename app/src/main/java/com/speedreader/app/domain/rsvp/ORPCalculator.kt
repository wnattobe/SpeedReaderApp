package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.text.graphemeRanges
import javax.inject.Inject

class ORPCalculator @Inject constructor() {
    fun calculateORPIndex(word: String): Int {
        val graphemes = word.graphemeRanges()
        val cleanIndices = graphemes.map { it.first }.filter { Character.isLetterOrDigit(word.codePointAt(it)) }
        if (cleanIndices.isEmpty()) return graphemes.getOrNull(graphemes.size / 2)?.first ?: 0

        val length = cleanIndices.size
        
        // Smart ORP logic: slightly left of center for longer words to reduce eye movement
        val orpIndexInClean = when {
            length <= 1 -> 0
            length == 2 -> 0
            length == 3 -> 1
            length == 4 -> 1
            length == 5 -> 1
            length <= 7 -> 2
            length <= 9 -> 3
            length <= 13 -> 4
            else -> 4 // Cap ORP shift for very long words so it doesn't get too far from center
        }

        return cleanIndices[orpIndexInClean]
    }
}
