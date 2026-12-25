// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.wordlearner

import com.ichi2.anki.wordlearner.AnswerChecker.Verdict
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SimilarWordTest {
    private val cause = SimilarWord(false, "Ursache", "die Ursache", "причина (что вызвало: сбой, болезнь)")
    private val beginning = SimilarWord(true, "Beginn", "der Beginn", "начало")

    @Test
    fun `the field of the note is read`() {
        assertEquals(
            listOf(cause, beginning),
            SimilarWord.parse("≠Ursache = die Ursache = причина (что вызвало: сбой, болезнь) ;; =Beginn = der Beginn = начало"),
        )
        assertEquals(emptyList(), SimilarWord.parse(""))
    }

    @Test
    fun `a similar word is a mistake which is explained`() {
        val result = AnswerChecker.check("Grund", "die ursache", listOf(cause))
        assertEquals(Verdict.WRONG, result.verdict)
        assertEquals("Grund", result.expected)
        assertEquals(cause, result.similar)
        assertEquals(cause, AnswerChecker.check("Grund", "Ursahce", listOf(cause)).similar, "with a typo")
    }

    @Test
    fun `an equal word is correct`() {
        val result = AnswerChecker.check("Anfang", "der Beginn", listOf(beginning))
        assertEquals(Verdict.CORRECT, result.verdict)
        assertEquals("Beginn", result.expected)
        assertEquals(beginning, result.similar)
        assertEquals(Verdict.TYPO, AnswerChecker.check("Anfang", "Begin", listOf(beginning)).verdict)
    }

    @Test
    fun `a similar word is not a typo of the answer`() {
        val prescribe = SimilarWord(false, "vorschreiben", "vorschreiben", "предписывать")
        val result = AnswerChecker.check("verschreiben", "vorschreiben", listOf(prescribe))
        assertEquals(Verdict.WRONG, result.verdict)
        assertEquals(prescribe, result.similar)
        // a typo of both words is a typo of the answer
        assertNull(AnswerChecker.check("verschreiben", "vrschreiben", listOf(prescribe)).similar)
    }

    @Test
    fun `the answer itself and any other word have no explanation`() {
        assertNull(AnswerChecker.check("Grund", "Grund", listOf(cause)).similar)
        assertNull(AnswerChecker.check("Grund", "Haus", listOf(cause)).similar)
        assertNull(AnswerChecker.check("Grund", "", listOf(cause)).similar)
    }
}
