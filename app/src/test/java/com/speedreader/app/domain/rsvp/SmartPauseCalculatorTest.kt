package com.speedreader.app.domain.rsvp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartPauseCalculatorTest {
    private val calculator = SmartPauseCalculator()

    private fun delay(word: String, next: String? = null, level: String = "Normal", long: Boolean = true) =
        calculator.getDelayMultiplier(word, next, level, long, "Normal")

    @Test
    fun normalWordsKeepBaseSpeedAndLongWordsHaveABoundedIncrease() {
        assertEquals(1f, delay("öğretmen", long = false), 0f)
        assertTrue(delay("çağrışımlaştırılamayan") > delay("kısa"))
        assertTrue(delay("a".repeat(500)) <= 1.52f)
    }

    @Test
    fun punctuationPausesIncreaseInExpectedOrderAndAreCapped() {
        val plain = delay("kelime", long = false)
        val comma = delay("kelime,", long = false)
        val semicolon = delay("kelime;", long = false)
        val sentence = delay("kelime.", long = false)
        val ellipsis = delay("bilmiyorum…", long = false)
        assertEquals(1f, plain, 0f)
        assertTrue(comma < semicolon)
        assertTrue(semicolon < sentence)
        assertTrue(sentence < ellipsis)
        assertTrue(delay("olağanüstüuzunkelime…", level = "Belirgin") <= 3.5f)
    }

    @Test
    fun closingQuotesDecimalsAndCommonAbbreviationsDoNotCreateSentencePause() {
        assertEquals(delay("kelime", long = false), delay("kelime,”", long = false), 0.5f)
        assertEquals(1f, delay("3.14", "sonra", long = false), 0f)
        assertEquals(1f, delay("Dr.", "Ahmet", long = false), 0f)
        assertEquals(1f, delay("Prof.", "Yılmaz", long = false), 0f)
        assertTrue(delay("mi?!", long = false) > 1f)
    }

    @Test
    fun quotedClausePunctuationPausesLikeUnquotedPunctuation() {
        val comma = delay("geldi,", long = false)
        val semicolon = delay("geldi;", long = false)
        val colon = delay("geldi:", long = false)

        for (quoted in listOf("\"geldi,\"", "'geldi,'", "«geldi,»", "(geldi,)", "geldi,\"")) {
            assertEquals("Comma inside $quoted must pause like a bare comma", comma, delay(quoted, long = false), 0.0001f)
        }
        for (quoted in listOf("\"geldi;\"", "'geldi;'", "«geldi;»", "(geldi;)")) {
            assertEquals("Semicolon inside $quoted must pause like a bare semicolon", semicolon, delay(quoted, long = false), 0.0001f)
        }
        assertEquals(colon, delay("«geldi:»", long = false), 0.0001f)
        assertTrue("Clause pauses must stay below sentence pauses", comma < delay("geldi.", long = false))
    }

    @Test
    fun quotedSentencePunctuationStillUsesTheSentenceDelay() {
        val sentence = delay("geldi.", long = false)
        for (quoted in listOf("\"geldi.\"", "'geldi.'", "«geldi.»", "(geldi!)", "geldi?\"")) {
            assertTrue(
                "Sentence punctuation inside $quoted must keep the sentence pause",
                delay(quoted, long = false) >= sentence
            )
        }
    }

    @Test
    fun quotedAbbreviationsAndDecimalsRemainUnpaused() {
        assertEquals(1f, delay("Dr.\"", "Ahmet", long = false), 0f)
        assertEquals(1f, delay("\"3.14\"", "sonra", long = false), 0f)
        assertEquals(1f, delay("«3.14»", "sonra", long = false), 0f)
    }

    @Test
    fun smartPausesCanBeDisabledWithoutChangingTheBaseWpmMultiplier() {
        assertEquals(1f, calculator.getDelayMultiplier("uzunbirkelime...", null, "Kapalı", false, "Normal"), 0f)
    }
}
