package com.speedreader.app.data.parser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfTextReflowTest {

    private fun lexiconOf(vararg pages: String): PdfTextReflow.Lexicon =
        PdfTextReflow.buildLexicon(pages.toList())

    @Test
    fun hyphenatedLineBreakIsJoinedWithoutHyphenOrSpace() {
        val paragraphs = PdfTextReflow.buildParagraphs(
            listOf("kapıyı yavaşça kapat-", "tıktan sonra indi")
        )
        assertEquals(listOf("kapıyı yavaşça kapattıktan sonra indi"), paragraphs)
    }

    @Test
    fun trailingHyphenFollowedByUppercaseKeepsSpace() {
        val paragraphs = PdfTextReflow.buildParagraphs(listOf("birinci bölüm -", "İkinci bölüm"))
        assertEquals(listOf("birinci bölüm - İkinci bölüm"), paragraphs)
    }

    @Test
    fun softHyphenAtLineEndIsTreatedAsHyphenation() {
        // Real case from the "Altıncı Koğuş" PDF: the text layer uses U+00AD at line ends.
        val paragraphs = PdfTextReflow.buildParagraphs(
            listOf(
                "kor\u00AD",
                "kunç olan şey onun dövülmesi değil -buna alışmak müm\u00AD",
                "kündü-, hu aptal hayvanın dayak yerken sesini çıkarmama\u00AD",
                "sı, karşılık vermemesi"
            )
        )
        assertEquals(
            listOf("korkunç olan şey onun dövülmesi değil -buna alışmak mümkündü-, hu aptal hayvanın dayak yerken sesini çıkarmaması, karşılık vermemesi"),
            paragraphs
        )
    }

    @Test
    fun softHyphenInsideALineIsRemovedWithoutSplittingTheWord() {
        val paragraphs = PdfTextReflow.buildParagraphs(listOf("bu bir sır\u00ADra sahipti"))
        assertEquals(listOf("bu bir sırra sahipti"), paragraphs)
    }

    @Test
    fun splitWordWithoutHyphenIsRepaired() {
        val lexicon = lexiconOf(
            "Kadın pencereye baktı ve pencereye yaklaştı."
        )
        val paragraphs = PdfTextReflow.buildParagraphs(
            listOf("kadın kalkıp pence", "reye doğru yürüdü"),
            lexicon
        )
        assertEquals(listOf("kadın kalkıp pencereye doğru yürüdü"), paragraphs)
    }

    @Test
    fun splitWordWithoutPositiveEvidenceKeepsItsSpace() {
        // "merdivenlerden" never appears unbroken, so there is no evidence for gluing and the
        // conservative choice (a space) is taken rather than risking "sırrasahipti"-style damage.
        val lexicon = lexiconOf("adam aşağı indi")
        val paragraphs = PdfTextReflow.buildParagraphs(
            listOf("adam merdiven", "lerden indi"),
            lexicon
        )
        assertEquals(listOf("adam merdiven lerden indi"), paragraphs)
    }

    @Test
    fun realWordsKeepTheirSpace() {
        val lexicon = lexiconOf(
            "bir adam geldi. bir kadın gitti. adam gülümsedi. kadın sustu."
        )
        val paragraphs = PdfTextReflow.buildParagraphs(listOf("oraya bir", "adam geldi"), lexicon)
        assertEquals(listOf("oraya bir adam geldi"), paragraphs)
    }

    @Test
    fun capitalisedNextLineIsNeverMerged() {
        val lexicon = lexiconOf("metin")
        val paragraphs = PdfTextReflow.buildParagraphs(listOf("orada", "Mustafa durdu"), lexicon)
        assertEquals(listOf("orada Mustafa durdu"), paragraphs)
    }

    @Test
    fun punctuationAtLineEndIsNeverMerged() {
        val lexicon = lexiconOf("metin")
        // A finished short sentence closes the paragraph; the pieces are never glued into "geldisonra".
        val paragraphs = PdfTextReflow.buildParagraphs(listOf("geldi.", "sonra oturdu"), lexicon)
        assertEquals(listOf("geldi.", "sonra oturdu"), paragraphs)
    }

    @Test
    fun withoutLexiconNoNonHyphenRepairHappens() {
        val paragraphs = PdfTextReflow.buildParagraphs(listOf("kalkıp pence", "reye yürüdü"))
        assertEquals(listOf("kalkıp pence reye yürüdü"), paragraphs)
    }

    @Test
    fun shouldMergeFragmentsRejectsShortMergesAndNonLetters() {
        val lexicon = lexiconOf("metin pencereye")
        assertFalse(PdfTextReflow.shouldMergeFragments("bir", "a", lexicon))
        assertFalse(PdfTextReflow.shouldMergeFragments("geldi.", "sonra", lexicon))
        assertTrue(PdfTextReflow.shouldMergeFragments("pence", "reye", lexicon))
    }

    @Test
    fun knownWordsAreNotGluedWhenTheJoinedFormIsNotAWord() {
        val lexicon = lexiconOf("hoş bir sırra sahipti")
        assertFalse(PdfTextReflow.shouldMergeFragments("hoş bir sırra", "sahipti", lexicon))
    }

    @Test
    fun lexiconCountsWordsAcrossPagesAndIgnoresPunctuation() {
        val lexicon = lexiconOf("Kitap, kitap", "kitap!")
        assertEquals(3, lexicon.count("KİTAP"))
        assertEquals(0, lexicon.count("yok"))
    }

    @Test
    fun shortParagraphEndsAtSentenceBoundaryAndLongOneContinues() {
        val short = PdfTextReflow.buildParagraphs(listOf("Kısa bir cümle.", "Devamı geldi."))
        assertEquals(listOf("Kısa bir cümle.", "Devamı geldi."), short)

        val longLine = "Bu bir hayli uzun cümledir ve kırk karakterden fazladır."
        val merged = PdfTextReflow.buildParagraphs(listOf(longLine, "Devamı aynı paragrafta."))
        assertEquals(listOf("$longLine Devamı aynı paragrafta."), merged)
    }
}
