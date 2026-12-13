package com.clock.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class TextChallengeTest {
    private val s = "I am ready to start my day."

    @Test fun exactSentencePasses() = assertTrue(TextChallenge.verify(s, "I am ready to start my day."))

    @Test fun capitalAndSmallLettersDoNotMatter() {
        assertTrue(TextChallenge.verify(s, "i am ready to start my day."))
        assertTrue(TextChallenge.verify(s, "I AM READY TO START MY DAY."))
    }

    @Test fun punctuationDoesNotMatter() {
        assertTrue(TextChallenge.verify(s, "I am ready to start my day"))
        assertTrue(TextChallenge.verify(s, "I, am ready, to start my day!"))
        assertTrue(TextChallenge.verify(s, "I am ready to start my day\u0964")) // Bengali danda
        assertTrue(TextChallenge.verify(s, "I am ready to start my day.."))
    }

    @Test fun extraLeadingAndTrailingSpacesDoNotMatter() =
        assertTrue(TextChallenge.verify(s, "  I am   ready to start my day. "))

    @Test fun misspelledMissingExtraOrJoinedWordsFail() {
        assertFalse(TextChallenge.verify(s, "I am raedy to start my day."))
        assertFalse(TextChallenge.verify(s, "I am ready to start day."))
        assertFalse(TextChallenge.verify(s, "I am very ready to start my day."))
        assertFalse(TextChallenge.verify(s, "I am readyto start my day."))
    }

    @Test fun emptyInputFails() {
        assertFalse(TextChallenge.verify(s, ""))
        assertFalse(TextChallenge.verify(s, "... ,,,"))
    }

    @Test fun reportsMisspelledWordAndWhatWasTyped() {
        val r = TextChallenge.check(s, "I am raedy to start my day.")
        val bad = r.words.filter { it.status != WordStatus.CORRECT }
        assertEquals(1, bad.size)
        assertEquals("ready", bad[0].expected)
        assertEquals(WordStatus.WRONG, bad[0].status)
        assertEquals("raedy", bad[0].typed)
        assertTrue(r.extraWords.isEmpty())
    }

    @Test fun missingWordDoesNotShiftTheRest() {
        val bad = TextChallenge.check(s, "I am ready to my day.").words.filter { it.status != WordStatus.CORRECT }
        assertEquals(1, bad.size)
        assertEquals("start", bad[0].expected)
        assertEquals(WordStatus.MISSING, bad[0].status)
    }

    @Test fun extraWordIsReported() {
        val r = TextChallenge.check(s, "I am very ready to start my day.")
        assertEquals(listOf("very"), r.extraWords)
        assertTrue(r.words.all { it.status == WordStatus.CORRECT })
    }

    @Test fun displayWordKeepsItsPunctuation() {
        val r = TextChallenge.check(s, "i am ready to start my dya")
        assertEquals("day.", r.words.last().expected)
        assertEquals(WordStatus.WRONG, r.words.last().status)
        assertEquals(1, r.problemCount)
    }

    @Test fun emptyInputMarksEveryWordMissing() {
        val r = TextChallenge.check(s, "")
        assertTrue(r.words.all { it.status == WordStatus.MISSING })
        assertFalse(r.passed)
    }

    @Test fun bankIsValid() {
        assertTrue(SentenceBank.sentences.contains(s))
        assertTrue(SentenceBank.sentences.size >= 10)
        assertEquals(SentenceBank.sentences.size, SentenceBank.sentences.toSet().size)
        for (x in SentenceBank.sentences) {
            assertTrue(x, x.length <= 60)
            assertTrue(x, TextChallenge.verify(x, x.lowercase().replace(".", "")))
        }
        assertEquals(SentenceBank.pick(Random(7)), SentenceBank.pick(Random(7)))
    }
}
