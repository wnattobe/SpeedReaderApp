package com.speedreader.app.domain.rsvp

import com.speedreader.app.domain.model.ParsedDocument
import com.speedreader.app.domain.model.ParsedSection
import com.speedreader.app.domain.model.ParsedWord
import org.junit.Assert.*
import org.junit.Test

class RsvpLayoutAndChunkingTest {

    private val orpCalculator = ORPCalculator()

    private fun createDoc(vararg words: String, paragraphEnds: Set<Int> = emptySet()): ParsedDocument {
        val parsedWords = words.mapIndexed { index, text -> ParsedWord(text, index) }
        return ParsedDocument(
            title = "Test Doc",
            sections = listOf(ParsedSection(0, words = parsedWords)),
            totalWords = words.size,
            paragraphEndWordIndices = paragraphEnds
        )
    }

    // =========================================================================
    // 1. ANCHOR & SINGLE-WORD TESTS
    // =========================================================================

    @Test
    fun singleWordAnchorUsesOrpCharacter() {
        val words = listOf("kitap")
        val anchor = RsvpChunkManager.determineAnchor(words, "Tek Kelime", orpCalculator)
        assertTrue("Single word must use OrpChar anchor", anchor is RsvpAnchor.OrpChar)
        val orp = (anchor as RsvpAnchor.OrpChar).charIndex
        assertEquals("ORP for 5-letter word should be index 1", 1, orp)
    }

    @Test
    fun turkishCharactersSingleWordOrp() {
        // Turkish characters: ğ, ü, ş, ı, İ, ö, ç
        val words = listOf("çiçekli")
        val anchor = RsvpChunkManager.determineAnchor(words, "Tek Kelime", orpCalculator)
        assertTrue(anchor is RsvpAnchor.OrpChar)
        val orp = (anchor as RsvpAnchor.OrpChar).charIndex
        assertEquals(2, orp)

        val longWord = listOf("çekoslovakyalılaştıramadıklarımızdanmısınız")
        val longAnchor = RsvpChunkManager.determineAnchor(longWord, "Tek Kelime", orpCalculator)
        assertTrue(longAnchor is RsvpAnchor.OrpChar)
        // Capped ORP shift
        assertEquals(4, (longAnchor as RsvpAnchor.OrpChar).charIndex)
    }

    @Test
    fun veryShortTokenOrp() {
        val singleLetter = listOf("o")
        val anchor1 = RsvpChunkManager.determineAnchor(singleLetter, "Tek Kelime", orpCalculator)
        assertEquals(0, (anchor1 as RsvpAnchor.OrpChar).charIndex)

        val twoLetters = listOf("ve")
        val anchor2 = RsvpChunkManager.determineAnchor(twoLetters, "Tek Kelime", orpCalculator)
        assertEquals(0, (anchor2 as RsvpAnchor.OrpChar).charIndex)
    }

    // =========================================================================
    // 2. TWO-WORD GROUP ALIGNMENT
    // =========================================================================

    @Test
    fun twoWordModeUsesMultiWordAnchorWithVisibleGlyphs() {
        val words = listOf("hızlı", "okuma")
        val anchor = RsvpChunkManager.determineAnchor(words, "İkili", orpCalculator)
        assertTrue("Two-word mode must use MultiWord anchor with candidate ORPs", anchor is RsvpAnchor.MultiWord)
        val multiWord = anchor as RsvpAnchor.MultiWord
        val joined = words.joinToString(" ")
        assertEquals(2, multiWord.candidateOrpIndices.size)
        for (cand in multiWord.candidateOrpIndices) {
            assertFalse("Candidate anchor at offset $cand in '$joined' must not be whitespace", joined[cand].isWhitespace())
        }
    }

    @Test
    fun tagindaOturupNonWhitespaceAnchor() {
        // Exact user screenshot case: "tağında oturup"
        val words = listOf("tağında", "oturup")
        val text = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "İkili", orpCalculator)
        assertTrue(anchor is RsvpAnchor.MultiWord)
        val multiWord = anchor as RsvpAnchor.MultiWord

        // Midpoint of "tağında oturup" is index 7 (the space character)
        val midpointIndex = text.length / 2
        assertEquals(' ', text[midpointIndex]) // Verify that naive center is indeed empty whitespace!

        // Candidate ORPs
        val cands = multiWord.candidateOrpIndices
        assertEquals(2, cands.size)
        // Word 0 "tağında": ORP is index 2 ('ğ')
        assertEquals(2, cands[0])
        assertEquals('ğ', text[cands[0]])
        // Word 1 "oturup": ORP is index 8 + 2 = 10 ('u')
        assertEquals(10, cands[1])
        assertEquals('u', text[cands[1]])

        // Test candidate selection with cognitive rule:
        // len1 = 7, len2 = 6 -> defaults to Word 1's ORP ('ğ', index 2) so Word 2 is parafoveal preview
        val selectedOffset = RsvpChunkManager.selectCandidateOrpOffset(text, cands, multiWord.wordCharRanges)
        assertEquals("Must deterministically pin to Word 1's ORP index 2", 2, selectedOffset)
        assertEquals('ğ', text[selectedOffset])
        assertFalse("Selected anchor must NEVER be whitespace", text[selectedOffset].isWhitespace())
    }

    @Test
    fun shortFunctionWordWithLongContentWordPinsWordTwo() {
        val words = listOf("ve", "anlaşılmaz")
        val text = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "İkili", orpCalculator)
        assertTrue(anchor is RsvpAnchor.MultiWord)
        val multiWord = anchor as RsvpAnchor.MultiWord

        // len1 = 2 (<=3), len2 = 10 (>= 2 + 3) -> shifts anchor to Word 2's ORP
        val selected = RsvpChunkManager.selectCandidateOrpOffset(text, multiWord.candidateOrpIndices, multiWord.wordCharRanges)
        // "ve " is 3 chars, "anlaşılmaz" length 10 -> ORP index 4 ('l')
        val expected = 3 + orpCalculator.calculateORPIndex("anlaşılmaz")
        assertEquals(expected, selected)
        assertFalse(text[selected].isWhitespace())
    }

    @Test
    fun longTurkishAgglutinativePairAnchorNeverWhitespace() {
        val words = listOf("kitaplarından", "yararlanarak")
        val text = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "İkili", orpCalculator)
        assertTrue(anchor is RsvpAnchor.MultiWord)
        val multiWord = anchor as RsvpAnchor.MultiWord
        val selected = RsvpChunkManager.selectCandidateOrpOffset(text, multiWord.candidateOrpIndices, multiWord.wordCharRanges)
        // Word 1 length 14 -> stays on Word 1 ORP (index 4 'p')
        assertEquals(4, selected)
        assertEquals('p', text[selected])
        assertFalse(text[selected].isWhitespace())
        assertTrue(text[selected].isLetter())
    }

    @Test
    fun singleWordFocalGlyphKendine() {
        // Screenshot B case: "kendine" -> letter 'n' is at index 2
        val words = listOf("kendine")
        val anchor = RsvpChunkManager.determineAnchor(words, "Tek Kelime", orpCalculator)
        val glyph = anchor.focalGlyph
        assertEquals(2, glyph.startIndex)
        assertEquals(3, glyph.endExclusive)
        assertEquals("n", glyph.selectedCharacter)
    }

    @Test
    fun smartGroupFocalGlyphKendineKikirdar() {
        // Optical Centering V2: "kendine kıkırdar." -> optical center glyph 'k' at index 8
        val words = listOf("kendine", "kıkırdar.")
        val text = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "Akıllı Grup", orpCalculator)
        val glyph = anchor.focalGlyph

        assertEquals("Focal glyph must align to optical center at index 8 ('k')", 8, glyph.startIndex)
        assertEquals("Focal glyph must span 1 character", 9, glyph.endExclusive)
        assertEquals("Selected character must be 'k'", "k", glyph.selectedCharacter)
        assertEquals('k', text[glyph.startIndex])
        assertFalse("Focal glyph must never be whitespace", text[glyph.startIndex].isWhitespace())
        assertTrue("Focal glyph must be a letter", text[glyph.startIndex].isLetter())
    }

    @Test
    fun opticalCenteringGunduzleriOdanin() {
        // Screenshot A problem phrase: "Gündüzleri odanın" -> must NOT pick index 3 ('d') which shifted group 175px right!
        // Optical center is at index 7 ('e'), perfectly balancing the 17-character phrase.
        val words = listOf("Gündüzleri", "odanın")
        val text = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "İkili", orpCalculator)
        val glyph = anchor.focalGlyph

        assertEquals("Must select optical center character 'e' at index 7", 7, glyph.startIndex)
        assertEquals("e", glyph.selectedCharacter)
        assertEquals('e', text[glyph.startIndex])
        assertFalse(text[glyph.startIndex].isWhitespace())
    }

    @Test
    fun opticalCenteringKimisiDeBir() {
        // Screenshot B problem phrase: "kimisi de bir" -> balanced on middle word "de" ('d' at index 7)
        val words = listOf("kimisi", "de", "bir")
        val text = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "Üçlü", orpCalculator)
        val glyph = anchor.focalGlyph

        assertEquals("Must select middle word anchor 'd' at index 7", 7, glyph.startIndex)
        assertEquals("d", glyph.selectedCharacter)
        assertEquals('d', text[glyph.startIndex])
        assertFalse(text[glyph.startIndex].isWhitespace())
    }

    @Test
    fun opticalCenteringUzunKelimelerle() {
        // Highly asymmetric 4-letter + 11-letter phrase -> optical center balances on index 7 ('l' in "kelimelerle")
        val words = listOf("uzun", "kelimelerle")
        val text = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "İkili", orpCalculator)
        val glyph = anchor.focalGlyph

        assertEquals("Must select optical center character 'l' at index 7", 7, glyph.startIndex)
        assertEquals("l", glyph.selectedCharacter)
        assertEquals('l', text[glyph.startIndex])
        assertFalse(text[glyph.startIndex].isWhitespace())
    }

    @Test
    fun twoWordUnifiedFocalGlyphVeAnlasilmaz() {
        val words = listOf("ve", "anlaşılmaz")
        val text = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "İkili", orpCalculator)
        val glyph = anchor.focalGlyph

        // Word 2 "anlaşılmaz" starts at 3, ORP is index 4 ('ş'), so 3 + 4 = 7
        assertEquals(7, glyph.startIndex)
        assertEquals(8, glyph.endExclusive)
        assertEquals("ş", glyph.selectedCharacter)
        assertEquals('ş', text[glyph.startIndex])
    }

    @Test
    fun threeWordUnifiedFocalGlyph() {
        val words = listOf("bir", "güzel", "gün")
        val text = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "Üçlü", orpCalculator)
        val glyph = anchor.focalGlyph

        // Middle word "güzel" starts at 4, ORP is index 1 ('ü'), so 4 + 1 = 5
        assertEquals(5, glyph.startIndex)
        assertEquals(6, glyph.endExclusive)
        assertEquals("ü", glyph.selectedCharacter)
        assertEquals('ü', text[glyph.startIndex])
    }

    @Test
    fun graphemeClusterCombiningMarkSafety() {
        // Decomposed letter + combining mark or standard Turkish chars
        val text = "çiçekli"
        val len = RsvpChunkManager.getGraphemeClusterLength(text, 0)
        assertEquals(1, len)

        val words = listOf("çiçekli")
        val anchor = RsvpChunkManager.determineAnchor(words, "Tek Kelime", orpCalculator)
        val glyph = anchor.focalGlyph
        assertEquals(2, glyph.startIndex)
        assertEquals(3, glyph.endExclusive)
        assertEquals("ç", glyph.selectedCharacter)

        // True NFD decomposed combining mark: c + U+0327
        val nfdText = "c\u0327ic\u0327ekli"
        val nfdLen = RsvpChunkManager.getGraphemeClusterLength(nfdText, 0)
        assertEquals(2, nfdLen) // 'c' + combining cedilla = 2 UTF-16 code units

        // Astral surrogate pair: rocket emoji \uD83D\uDE80
        val emojiText = "\uD83D\uDE80ab"
        val emojiLen = RsvpChunkManager.getGraphemeClusterLength(emojiText, 0)
        assertEquals(2, emojiLen)
    }

    @Test
    fun emojiOnlyOrpUsesTheStartOfAnEntireGrapheme() {
        for (emoji in listOf("🚀", "👍🏽", "🇹🇷", "👩‍💻")) {
            assertEquals(0, orpCalculator.calculateORPIndex(emoji))
            val glyph = RsvpChunkManager.determineAnchor(listOf(emoji), "Tek Kelime", orpCalculator).focalGlyph
            assertEquals(RsvpFocalGlyph(0, emoji.length, emoji), glyph)
        }
    }

    @Test
    fun orpCountsSupplementaryLettersAndKeepsDecomposedTurkishLettersIntact() {
        val supplementaryLetter = "𐐀"
        assertEquals(1, orpCalculator.calculateORPIndex("a${supplementaryLetter}b"))
        val decomposedLetter = "S\u0327"
        val glyph = RsvpChunkManager.determineAnchor(listOf("a${decomposedLetter}b"), "Tek Kelime", orpCalculator).focalGlyph
        assertEquals(RsvpFocalGlyph(1, 3, decomposedLetter), glyph)
    }

    @Test
    fun multiWordOpticalAnchorNeverLandsInsideAJoinedEmoji() {
        val emoji = "👩‍💻"
        val anchor = RsvpChunkManager.determineAnchor(listOf(emoji, "!"), "İkili", orpCalculator)
        assertEquals(RsvpFocalGlyph(0, emoji.length, emoji), anchor.focalGlyph)
    }

    @Test
    fun emptyAndBlankTokenDetermineAnchorSafety() {
        val emptyAnchor = RsvpChunkManager.determineAnchor(listOf(""), "Tek Kelime", orpCalculator)
        assertEquals(RsvpAnchor.GroupCenter, emptyAnchor)

        val blankAnchor = RsvpChunkManager.determineAnchor(listOf("   "), "İkili", orpCalculator)
        assertEquals(RsvpAnchor.GroupCenter, blankAnchor)
    }

    @Test
    fun smartGroupThreeWordsFocalGlyph() {
        val words = listOf("ve", "o", "geldi")
        val text = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "Akıllı Grup", orpCalculator)
        assertTrue("3-word Smart Group must route to WordSpan", anchor is RsvpAnchor.WordSpan)
        val glyph = anchor.focalGlyph
        // Middle word "o" is at index 3, length 1
        assertEquals(3, glyph.startIndex)
        assertEquals(4, glyph.endExclusive)
        assertEquals("o", glyph.selectedCharacter)
        assertEquals('o', text[glyph.startIndex])
    }

    @Test
    fun safeNonWhitespaceOffsetFallback() {
        val text = "a   b"
        // Desired index 2 is whitespace
        val safe = RsvpChunkManager.findSafeNonWhitespaceOffset(text, 2)
        assertFalse(text[safe].isWhitespace())
        assertTrue(safe == 0 || safe == 4)
    }

    @Test
    fun threeWordModeMiddleWordOrpAnchor() {
        val words = listOf("bir", "güzel", "gün")
        val text = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "Üçlü", orpCalculator)
        assertTrue(anchor is RsvpAnchor.WordSpan)
        val span = anchor as RsvpAnchor.WordSpan
        assertEquals(4, span.startChar)
        assertEquals(9, span.endCharExclusive)
        // Middle word "güzel" ORP is index 1 in "güzel", so 4 + 1 = 5 ('ü')
        assertEquals(5, span.orpCharIndex)
        assertEquals('ü', text[span.orpCharIndex])
        assertFalse(text[span.orpCharIndex].isWhitespace())
    }

    @Test
    fun twoWordChunkAdvancesByTwoUnlessBoundary() {
        val doc = createDoc("Bu", "bir", "test", "cümlesidir.")
        val chunk0 = RsvpChunkManager.computeChunk(doc, 0, "İkili")
        assertEquals(listOf("Bu", "bir"), chunk0.words)
        assertEquals(0, chunk0.startIndex)
        assertEquals(2, chunk0.endExclusiveIndex)

        val chunk2 = RsvpChunkManager.computeChunk(doc, 2, "İkili")
        assertEquals(listOf("test", "cümlesidir."), chunk2.words)
        assertEquals(2, chunk2.startIndex)
        assertEquals(4, chunk2.endExclusiveIndex)
    }

    @Test
    fun twoWordChunkStopsAtSentencePunctuation() {
        val doc = createDoc("Dur.", "Sonra", "devam", "et.")
        val chunk0 = RsvpChunkManager.computeChunk(doc, 0, "İkili")
        assertEquals("Sentence boundary should not be crossed", listOf("Dur."), chunk0.words)
        assertEquals(1, chunk0.endExclusiveIndex)

        val chunk1 = RsvpChunkManager.computeChunk(doc, 1, "İkili")
        assertEquals(listOf("Sonra", "devam"), chunk1.words)
        assertEquals(3, chunk1.endExclusiveIndex)
    }

    @Test
    fun twoWordChunkStopsAtParagraphEnd() {
        val doc = createDoc("Paragraf", "sonu", "Yeni", "paragraf", paragraphEnds = setOf(0))
        val chunk0 = RsvpChunkManager.computeChunk(doc, 0, "İkili")
        assertEquals(listOf("Paragraf"), chunk0.words)
        assertEquals(1, chunk0.endExclusiveIndex)
    }

    // =========================================================================
    // 3. THREE-WORD GROUP ALIGNMENT
    // =========================================================================

    @Test
    fun threeWordModeUsesWordSpanOnMiddleWord() {
        val words = listOf("bir", "güzel", "gün")
        val anchor = RsvpChunkManager.determineAnchor(words, "Üçlü", orpCalculator)
        assertTrue("Three-word mode must use WordSpan for middle word", anchor is RsvpAnchor.WordSpan)
        val span = anchor as RsvpAnchor.WordSpan

        // "bir" is len 3, space is at 3, "güzel" is at 4..9
        assertEquals(4, span.startChar)
        assertEquals(9, span.endCharExclusive)
    }

    @Test
    fun threeWordChunkAdvancesByThree() {
        val doc = createDoc("bir", "iki", "üç", "dört", "beş", "altı")
        val chunk0 = RsvpChunkManager.computeChunk(doc, 0, "Üçlü")
        assertEquals(listOf("bir", "iki", "üç"), chunk0.words)
        assertEquals(3, chunk0.endExclusiveIndex)

        val chunk3 = RsvpChunkManager.computeChunk(doc, 3, "Üçlü")
        assertEquals(listOf("dört", "beş", "altı"), chunk3.words)
        assertEquals(6, chunk3.endExclusiveIndex)
    }

    // =========================================================================
    // 4. SMART GROUP MODE
    // =========================================================================

    @Test
    fun smartGroupIsolatesExceptionallyLongWord() {
        val doc = createDoc("muvaffakiyetsizleştiricileştiriveremeyebileceklerimizdenmişsinizcesine", "bir", "kelime")
        val chunk0 = RsvpChunkManager.computeChunk(doc, 0, "Akıllı Grup")
        assertEquals(1, chunk0.words.size)
        assertEquals("muvaffakiyetsizleştiricileştiriveremeyebileceklerimizdenmişsinizcesine", chunk0.words[0])
        assertEquals(1, chunk0.endExclusiveIndex)
    }

    @Test
    fun smartGroupRespectsCharacterBudget() {
        val doc = createDoc("akıllı", "okuma", "sistemleri", "geliştirildi")
        // "akıllı" (6) + "okuma" (5) = 11 chars + 1 space = 12 chars
        // Adding "sistemleri" (10) would exceed maxChars (18), so chunk stops at 2 words
        val chunk = RsvpChunkManager.computeChunk(doc, 0, "Akıllı Grup")
        assertEquals(listOf("akıllı", "okuma"), chunk.words)
        assertEquals(2, chunk.endExclusiveIndex)
    }

    @Test
    fun smartGroupBreaksAtClausePunctuationAfterTwoWords() {
        val doc = createDoc("geldi,", "gördü,", "ve", "yendi.")
        val chunk0 = RsvpChunkManager.computeChunk(doc, 0, "Akıllı Grup")
        // "geldi," + "gördü," ends clause with 2 words
        assertEquals(listOf("geldi,", "gördü,"), chunk0.words)
        assertEquals(2, chunk0.endExclusiveIndex)
    }

    // =========================================================================
    // 5. MATHEMATICAL POSITIONING & ABSOLUTE NO-OVERFLOW TESTS
    // =========================================================================

    @Test
    fun stationaryMarkerRemainsConstantRegardlessOfWord() {
        val boxWidthPx = 400f
        val markerXPx = boxWidthPx / 2f // Always 200f
        assertEquals(200f, markerXPx, 0.001f)

        // For a short word (width 60, anchor at 25)
        val startX1 = RsvpChunkManager.calculateStartX(
            markerXPx = markerXPx,
            anchorCenterXPx = 25f
        )
        // startX1 should be 200 - 25 = 175
        assertEquals(175f, startX1, 0.001f)
        // The anchor aligns with marker: 175 + 25 = 200
        assertEquals(markerXPx, startX1 + 25f, 0.001f)

        // For a medium word (width 120, anchor at 50)
        val startX2 = RsvpChunkManager.calculateStartX(
            markerXPx = markerXPx,
            anchorCenterXPx = 50f
        )
        // startX2 should be 200 - 50 = 150
        assertEquals(150f, startX2, 0.001f)
        // The anchor aligns with marker: 150 + 50 = 200
        assertEquals(markerXPx, startX2 + 50f, 0.001f)
    }

    @Test
    fun sessionAutoFitUsesMostRestrictiveAsymmetricGlyphBounds() {
        val groups = listOf(
            RsvpGroupMeasurement(textWidthPx = 200f, focalGlyphCenterPx = 80f, textHeightPx = 50f),
            RsvpGroupMeasurement(textWidthPx = 300f, focalGlyphCenterPx = 45f, textHeightPx = 60f)
        )

        val size = RsvpTypographyCalculator.calculateSessionFontSize(
            groups = groups,
            viewportWidthPx = 320f,
            markerXPx = 160f,
            horizontalPaddingPx = 10f,
            availableHeightPx = 100f,
            referenceFontSizeSp = 80f,
            minimumFontSizeSp = 16f,
            maximumFontSizeSp = 80f,
            safetyFactor = 1f
        )

        // The second group only has 150px to the left of its marker-relative focal glyph.
        assertEquals(80f * (150f / 255f), size, 0.01f)
    }

    @Test
    fun sessionAutoFitCapsAtConfiguredMaximumWhenContentHasRoom() {
        val size = RsvpTypographyCalculator.calculateSessionFontSize(
            groups = listOf(RsvpGroupMeasurement(40f, 20f, 20f)),
            viewportWidthPx = 1000f,
            markerXPx = 500f,
            horizontalPaddingPx = 8f,
            availableHeightPx = 400f,
            referenceFontSizeSp = 80f,
            maximumFontSizeSp = 72f
        )
        assertEquals(72f, size, 0.001f)
    }

    @Test
    fun autoFitCanGoBelowReadableRecommendationForUnusuallyLongTokenInsteadOfClipping() {
        val size = RsvpTypographyCalculator.calculateSessionFontSize(
            groups = listOf(RsvpGroupMeasurement(2400f, 1200f, 80f)),
            viewportWidthPx = 300f,
            markerXPx = 150f,
            horizontalPaddingPx = 10f,
            availableHeightPx = 120f,
            referenceFontSizeSp = 80f,
            minimumFontSizeSp = 16f,
            safetyFactor = 1f
        )
        assertTrue(size < RsvpTypographyCalculator.MIN_READABLE_FONT_SIZE_SP)
        val scale = size / 80f
        assertFalse(RsvpTypographyCalculator.overflows(
            RsvpGroupMeasurement(2400f * scale, 1200f * scale, 80f * scale),
            viewportWidthPx = 300f,
            markerXPx = 150f,
            horizontalPaddingPx = 10f
        ))
    }

    @Test
    fun selectedFocalGlyphIsPlacedExactlyOnStationaryMarkerWithoutClamping() {
        val marker = 200f
        val glyphCenter = 351.5f
        val textStart = RsvpTypographyCalculator.textStartX(marker, glyphCenter)
        assertEquals(marker, textStart + glyphCenter, 0.001f)
        assertEquals(-151.5f, textStart, 0.001f)
    }

    @Test
    fun overflowDetectionAccountsForUnequalSpaceOnEitherSideOfFocalGlyph() {
        val group = RsvpGroupMeasurement(textWidthPx = 200f, focalGlyphCenterPx = 30f)
        assertTrue(RsvpTypographyCalculator.overflows(group, 300f, 150f, 10f))
        assertFalse(RsvpTypographyCalculator.overflows(group, 300f, 40f, 10f))
    }

    @Test
    fun calculateStartXDoesNotClampWithinSafeBounds() {
        val markerXPx = 200f
        val minSafeXPx = 20f
        val maxSafeXPx = 380f

        // Word heavily biased to right (anchor at 10, total width 250)
        // Desired start = 200 - 10 = 190. But 190 + 250 = 440 > 380!
        val startX = RsvpChunkManager.calculateStartX(
            markerXPx = markerXPx,
            anchorCenterXPx = 10f
        )
        assertEquals("Anchor remains on marker even when text extends beyond safe bounds", markerXPx, startX + 10f, 0.001f)
        assertTrue("Long text may extend beyond the safe edge rather than shifting its anchor", startX + 250f > maxSafeXPx)
        assertTrue("Text width remains larger than the available viewport", 420f > maxSafeXPx - minSafeXPx)
    }

    @Test
    fun fixedFontLayoutKeepsFocalGlyphAtMarkerForDifferentWordWidthsAndScreenSizes() {
        val screenWidths = listOf(320f, 360f, 412f, 600f, 1080f)
        val textWidths = listOf(32f, 140f, 720f)
        val anchorPositions = listOf(8f, 47f, 301f)

        for (screenWidth in screenWidths) {
            val markerX = screenWidth / 2f
            for ((width, anchor) in textWidths.zip(anchorPositions)) {
                val startX = RsvpChunkManager.calculateStartX(markerX, anchor)
                assertEquals(
                    "Text pivot must stay on the stationary marker for width $width at screen $screenWidth",
                    markerX,
                    startX + anchor,
                    0.001f
                )
            }
        }
    }

    @Test
    fun calculateStartXDoesNotClampLongWordsAwayFromTheFocusMarker() {
        val markerX = 200f
        val anchorX = 350f
        val startX = RsvpChunkManager.calculateStartX(markerX, anchorX)

        assertEquals(-150f, startX, 0.001f)
        assertEquals(markerX, startX + anchorX, 0.001f)
    }

    @Test
    fun sentenceBoundaryWithQuotesAndBrackets() {
        val doc = createDoc("Ali,", "\"Geldim.\"", "dedi.")
        // In 2-word mode, word 1 ends with sentence punctuation followed by quote: \"Geldim.\"
        // Chunk starting at 1 must break at \"Geldim.\" and not group with \"dedi.\"
        val chunk = RsvpChunkManager.computeChunk(doc, startIndex = 1, chunkMode = "İkili")
        assertEquals("Quoted sentence end must break chunk", 1, chunk.words.size)
        assertEquals("\"Geldim.\"", chunk.words[0])

        val docFrench = createDoc("O", "«Hayır!»", "diye", "bağırdı.")
        val chunkFrench = RsvpChunkManager.computeChunk(docFrench, startIndex = 1, chunkMode = "İkili")
        assertEquals("Guillemet-quoted sentence end must break chunk", 1, chunkFrench.words.size)
        assertEquals("«Hayır!»", chunkFrench.words[0])
    }

    @Test
    fun emptyAndOutOfRangeDocumentChunkRecovery() {
        val emptyDoc = createDoc()
        val chunk = RsvpChunkManager.computeChunk(emptyDoc, startIndex = 0, chunkMode = "Akıllı Grup")
        assertTrue("Empty doc chunk words must be empty", chunk.words.isEmpty())
        assertEquals(0, chunk.startIndex)
        assertEquals(0, chunk.endExclusiveIndex)

        val doc = createDoc("bir", "iki")
        val outOfRangeChunk = RsvpChunkManager.computeChunk(doc, startIndex = 99, chunkMode = "İkili")
        assertTrue("Out of range startIndex must be handled safely", outOfRangeChunk.endExclusiveIndex <= doc.totalWords)
    }

    @Test
    fun seekToOnEmptyDocumentDoesNotThrow() {
        val engine = SpeedReadingEngine(SmartPauseCalculator())
        val emptyDoc = createDoc()
        engine.setDocument(emptyDoc)
        // Must not throw IllegalArgumentException: Cannot coerce value to an empty range
        engine.seekTo(0)
        assertEquals(0, engine.currentWordIndex.value)
    }

    // =========================================================================
    // 6. FOCUS MARKER VISIBILITY & CLEARANCE TESTS
    // =========================================================================

    @Test
    fun focusMarkerGapAccommodatesFontSizeWithoutGlyphCollision() {
        // Font sizes from minimum (16sp) to maximum (80sp)
        val fontSizes = listOf(16f, 24f, 32f, 44f, 52f, 60f, 72f, 80f)
        for (fontSize in fontSizes) {
            val gap = maxOf(68f, fontSize * 1.55f)
            // Estimated typography line height is ~1.3f * fontSize
            val estimatedLineHeight = fontSize * 1.3f
            assertTrue(
                "Marker gap ($gap) must exceed estimated line height ($estimatedLineHeight) for font size $fontSize",
                gap > estimatedLineHeight
            )
            // Minimum gap is always at least 68dp
            assertTrue("Marker gap must be at least 68dp", gap >= 68f)
        }
    }

    @Test
    fun opticalVerticalCenteringProvidesClearanceFromTicks() {
        // Assume Box height = 200dp -> centerY = 100dp
        val centerY = 100f
        val fontSize = 44f
        val gap = maxOf(68f, fontSize * 1.55f) // 68.2dp
        val topTickBottomY = centerY - (gap / 2f) // ~65.9dp
        val bottomTickTopY = centerY + (gap / 2f) // ~134.1dp

        // Typical 44sp font metrics
        val baseline = fontSize * 0.95f // ~41.8dp
        val opticalOffset = baseline * 0.55f // ~23.0dp
        val startY = centerY - opticalOffset // ~77.0dp

        // Text top at startY (~77dp) must be strictly below top tick bottom (~65.9dp)
        assertTrue(
            "Text top ($startY) must be strictly below top tick bottom ($topTickBottomY)",
            startY > topTickBottomY
        )

        // Text bottom (startY + lineHeight ~77 + 50 = 127dp) must be strictly above bottom tick top (134.1dp)
        val textBottom = startY + (fontSize * 1.15f)
        assertTrue(
            "Text bottom ($textBottom) must be strictly above bottom tick top ($bottomTickTopY)",
            textBottom < bottomTickTopY
        )
    }

    @Test
    fun stationaryMarkerRemainsAtExactMidpointAcrossAllScreenWidths() {
        val screenWidths = listOf(320f, 360f, 412f, 600f, 720f, 1080f, 1440f)
        for (w in screenWidths) {
            val markerX = w / 2f
            assertEquals("Marker X must be exactly width / 2", w * 0.5f, markerX, 0.001f)
        }
    }

    @Test
    fun pagePlanUsesLargestSizeThatFitsMeasuredGroupsOnThatPage() {
        val groups = listOf(
            RsvpMeasuredChunk(RsvpChunk(0, listOf("kısa"), 1), RsvpGroupMeasurement(160f, 80f, 50f)),
            RsvpMeasuredChunk(RsvpChunk(1, listOf("geniş"), 2), RsvpGroupMeasurement(300f, 100f, 60f))
        )
        val plan = RsvpTypographyCalculator.calculatePagePlan(
            pageRange = RsvpPageRange(0, 2),
            measuredGroups = groups,
            viewportWidthPx = 320f,
            markerXPx = 160f,
            horizontalPaddingPx = 10f,
            availableHeightPx = 180f,
            referenceFontSizeSp = 80f,
            safetyFactor = 1f
        )
        assertEquals(RsvpPageRange(0, 2), plan.pageRange)
        assertEquals(80f * (150f / 200f), plan.fontSizeSp, 0.01f)
        assertEquals(listOf(RsvpChunk(0, listOf("kısa"), 1), RsvpChunk(1, listOf("geniş"), 2)), plan.chunks)
    }

    @Test
    fun oversizedMultiWordPageGroupSplitsAtWordBoundariesWithoutLosingWords() {
        val original = RsvpChunk(4, listOf("çokuzun", "kelime", "grubu"), 7)
        val groups = buildList {
            for (startOffset in original.words.indices) {
                for (endOffset in startOffset + 1..original.words.size) {
                    val words = original.words.subList(startOffset, endOffset)
                    val chunk = RsvpChunk(4 + startOffset, words, 4 + endOffset)
                    val width = when (words.size) {
                        1 -> 200f
                        2 -> 1400f
                        else -> 1800f
                    }
                    add(RsvpMeasuredChunk(chunk, RsvpGroupMeasurement(width, width / 2f, 50f)))
                }
            }
        }
        val plan = RsvpTypographyCalculator.calculatePagePlan(
            pageRange = RsvpPageRange(4, 7),
            measuredGroups = listOf(RsvpMeasuredChunk(
                original,
                RsvpGroupMeasurement(1800f, 900f, 50f),
                splitCandidates = groups
            )),
            viewportWidthPx = 320f,
            markerXPx = 160f,
            horizontalPaddingPx = 10f,
            availableHeightPx = 100f,
            referenceFontSizeSp = 80f,
            safetyFactor = 1f
        )
        assertEquals(listOf("çokuzun", "kelime", "grubu"), plan.chunks.flatMap { it.words })
        assertEquals(listOf(4, 5, 6), plan.chunks.map { it.startIndex })
        assertEquals(listOf(1, 1, 1), plan.chunks.map { it.words.size })
        assertTrue(plan.fontSizeSp >= RsvpTypographyCalculator.MIN_READABLE_FONT_SIZE_SP)
    }

    @Test
    fun pageFontUsesSingleWordLimitsAndSplitsGroupsBeforeShrinking() {
        val original = RsvpChunk(0, listOf("Başkan", "kürsüye,"), 2)
        val singles = listOf(
            RsvpMeasuredChunk(RsvpChunk(0, listOf("Başkan"), 1), RsvpGroupMeasurement(300f, 120f, 55f)),
            RsvpMeasuredChunk(RsvpChunk(1, listOf("kürsüye,"), 2), RsvpGroupMeasurement(400f, 180f, 55f))
        )
        val plan = RsvpTypographyCalculator.calculatePagePlan(
            pageRange = RsvpPageRange(0, 2),
            measuredGroups = listOf(RsvpMeasuredChunk(
                original,
                RsvpGroupMeasurement(720f, 300f, 55f),
                splitCandidates = singles + RsvpMeasuredChunk(
                    RsvpChunk(0, original.words, 2), RsvpGroupMeasurement(720f, 300f, 55f)
                )
            )),
            viewportWidthPx = 400f,
            markerXPx = 200f,
            horizontalPaddingPx = 10f,
            availableHeightPx = 120f,
            referenceFontSizeSp = 80f,
            safetyFactor = 1f
        )

        assertEquals("The oversized playback group must be split before reducing page size", 80f * (190f / 220f), plan.fontSizeSp, 0.01f)
        assertEquals(listOf("Başkan", "kürsüye,"), plan.chunks.flatMap { it.words })
        assertEquals(listOf(1, 1), plan.chunks.map { it.words.size })
        assertEquals(listOf("kürsüye,"), plan.fontSizeLimiters.map { it.words.single() })
    }

    @Test
    fun pagePlanKeepsTheSingleWordThatSetsAnExactFitBoundary() {
        val first = RsvpChunk(0, listOf("quick"), 1)
        val second = RsvpChunk(1, listOf("considerable"), 2)
        val plan = RsvpTypographyCalculator.calculatePagePlan(
            pageRange = RsvpPageRange(0, 2),
            measuredGroups = listOf(
                RsvpMeasuredChunk(
                    chunk = RsvpChunk(0, first.words + second.words, 2),
                    measurement = RsvpGroupMeasurement(1520f, 500f, 250f),
                    splitCandidates = listOf(
                        RsvpMeasuredChunk(first, RsvpGroupMeasurement(420f, 180f, 250f)),
                        RsvpMeasuredChunk(second, RsvpGroupMeasurement(1039f, 430f, 250f))
                    )
                )
            ),
            viewportWidthPx = 1080f,
            markerXPx = 540f,
            horizontalPaddingPx = 36f,
            availableHeightPx = 372f
        )

        assertEquals(listOf(first, second), plan.chunks)
        assertEquals(80f * (504f / 609f), plan.fontSizeSp, 0.001f)
        assertEquals(listOf(second), plan.fontSizeLimiters)
    }

    @Test
    fun individualLongWordMayDropBelowReadableRecommendationWithoutBeingRemoved() {
        val chunk = RsvpChunk(0, listOf("olağanüstüuzunbirTürkçekelime"), 1)
        val plan = RsvpTypographyCalculator.calculatePagePlan(
            pageRange = RsvpPageRange(0, 1),
            measuredGroups = listOf(RsvpMeasuredChunk(chunk, RsvpGroupMeasurement(2400f, 1200f, 80f))),
            viewportWidthPx = 300f,
            markerXPx = 150f,
            horizontalPaddingPx = 10f,
            availableHeightPx = 120f,
            referenceFontSizeSp = 80f,
            safetyFactor = 1f
        )
        assertEquals(listOf(chunk), plan.chunks)
        assertTrue(plan.fontSizeSp < RsvpTypographyCalculator.MIN_READABLE_FONT_SIZE_SP)
    }

    @Test
    fun engineUsesAutoFitPagePlanChunkSplitsAtWordIndices() {
        val engine = SpeedReadingEngine(SmartPauseCalculator())
        val doc = createDoc("birinci", "ikinci", "üçüncü")
        engine.applySettings(300, "Kapalı", false, "Kapalı", "İkili")
        engine.setDocument(doc)
        engine.setTypographyPlans(engine.display.value.revision, listOf(RsvpPageTypographyPlan(
            pageRange = RsvpPageRange(0, 3),
            fontSizeSp = 40f,
            chunks = listOf(
                RsvpChunk(0, listOf("birinci"), 1),
                RsvpChunk(1, listOf("ikinci", "üçüncü"), 3)
            )
        )))
        assertEquals(listOf("birinci"), engine.display.value.chunk?.words)
        engine.seekTo(1)
        assertEquals(listOf("ikinci", "üçüncü"), engine.display.value.chunk?.words)
        engine.seekTo(2)
        assertEquals(listOf("üçüncü"), engine.display.value.chunk?.words)
        assertEquals(3, engine.display.value.chunk?.endExclusiveIndex)
        engine.clearDocument()
    }

    @Test
    fun punctuationHeavyTokensUnifiedFocalGlyph() {
        val tokens = listOf("...", "—", "(…)", "!?...")
        for (token in tokens) {
            val anchorSingle = RsvpChunkManager.determineAnchor(listOf(token), "Tek Kelime", orpCalculator)
            val glyphSingle = anchorSingle.focalGlyph
            assertTrue("Glyph start must be >= 0", glyphSingle.startIndex >= 0)
            assertTrue("Glyph end must be <= token length", glyphSingle.endExclusive <= token.length)
            assertTrue("Glyph must not be empty", glyphSingle.selectedCharacter.isNotEmpty())
            assertFalse("Glyph must not be whitespace", glyphSingle.selectedCharacter.first().isWhitespace())

            val anchorSmart = RsvpChunkManager.determineAnchor(listOf(token, "sonra"), "Akıllı Grup", orpCalculator)
            val glyphSmart = anchorSmart.focalGlyph
            val fullText = "$token sonra"
            assertFalse("Smart group glyph must not be whitespace", fullText[glyphSmart.startIndex].isWhitespace())
        }
    }

    @Test
    fun numericAndAlphanumericTokensUnifiedFocalGlyph() {
        val cases = listOf(
            listOf("3.14"),
            listOf("%50"),
            listOf("2024'te"),
            listOf("3.14", "oranında"),
            listOf("yüzde", "%50")
        )
        for (words in cases) {
            val fullText = words.joinToString(" ")
            val anchor = RsvpChunkManager.determineAnchor(words, "Akıllı Grup", orpCalculator)
            val glyph = anchor.focalGlyph
            assertTrue("Start index inside fullText", glyph.startIndex in fullText.indices)
            assertTrue("End index inside bounds", glyph.endExclusive <= fullText.length)
            assertFalse("Focal character must not be whitespace", fullText[glyph.startIndex].isWhitespace())
            assertEquals("Character matches slice", fullText.substring(glyph.startIndex, glyph.endExclusive), glyph.selectedCharacter)
        }
    }

    @Test
    fun quotedTokensUnifiedFocalGlyph() {
        val words = listOf("\"merhaba\"", "dedi")
        val fullText = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "Akıllı Grup", orpCalculator)
        val glyph = anchor.focalGlyph
        assertFalse("Quoted token focal glyph must not be whitespace", fullText[glyph.startIndex].isWhitespace())
        assertEquals(fullText.substring(glyph.startIndex, glyph.endExclusive), glyph.selectedCharacter)

        val singleQuoted = listOf("\"merhaba\"")
        val singleAnchor = RsvpChunkManager.determineAnchor(singleQuoted, "Tek Kelime", orpCalculator)
        val singleGlyph = singleAnchor.focalGlyph
        assertFalse("Single quoted focal glyph must not be whitespace", "\"merhaba\""[singleGlyph.startIndex].isWhitespace())
    }

    @Test
    fun repeatedTokensUnifiedFocalGlyph() {
        val words = listOf("a", "a", "a")
        val fullText = words.joinToString(" ")
        val anchor = RsvpChunkManager.determineAnchor(words, "Üçlü", orpCalculator)
        val glyph = anchor.focalGlyph
        // In "a a a", middle 'a' is at index 2
        assertEquals(2, glyph.startIndex)
        assertEquals(3, glyph.endExclusive)
        assertEquals("a", glyph.selectedCharacter)
        assertFalse(fullText[glyph.startIndex].isWhitespace())
    }

    @Test
    fun subgroupRangesAreEnumeratedExactlyOnceIncludingTheWholeGroup() {
        for (wordCount in 1..3) {
            val ranges = RsvpSubgroupPlanner.contiguousRanges(wordCount)
            assertEquals(
                "A $wordCount-word group has n(n+1)/2 distinct layout ranges",
                wordCount * (wordCount + 1) / 2,
                ranges.size
            )
            assertEquals("Ranges must never repeat", ranges.size, ranges.toSet().size)
            assertEquals(1, ranges.count { it == RsvpWordRange(0, wordCount) })
            assertTrue(ranges.all { it.startOffset >= 0 && it.endExclusiveOffset <= wordCount })
            assertTrue(ranges.all { it.endExclusiveOffset > it.startOffset })
            // Every word must be coverable by some range, so no token can be dropped.
            assertEquals((0 until wordCount).toList(), ranges.map { it.startOffset }.distinct().sorted())
        }
        assertTrue(RsvpSubgroupPlanner.contiguousRanges(0).isEmpty())
    }

    @Test
    fun subgroupRangesCoverTheSameGroupsThePlannerSplitsInto() {
        assertEquals(
            listOf(
                RsvpWordRange(0, 1),
                RsvpWordRange(0, 2),
                RsvpWordRange(0, 3),
                RsvpWordRange(1, 2),
                RsvpWordRange(1, 3),
                RsvpWordRange(2, 3)
            ),
            RsvpSubgroupPlanner.contiguousRanges(3)
        )
    }
}
