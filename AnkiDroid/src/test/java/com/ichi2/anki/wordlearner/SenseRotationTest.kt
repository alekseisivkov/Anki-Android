// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.wordlearner

import org.junit.Test
import kotlin.test.assertEquals

class SenseRotationTest {
    private fun card(senses: Int) = """<div class="wl back der">${"<div class=sense>…</div>".repeat(senses)}</div>"""

    /** The sense which is the first on each of the first showings */
    private fun first(
        senses: Int,
        showings: Int,
    ) = (0 until showings).map { reps ->
        val html = SenseRotation.apply(card(senses), reps)
        FIRST.find(html)!!.groupValues[1].ifEmpty { "1" }
    }

    @Test
    fun `the senses take turns, starting with the most frequent one`() {
        assertEquals(listOf("1", "2", "3", "1", "2"), first(senses = 3, showings = 5))
        assertEquals(listOf("1", "2", "1"), first(senses = 2, showings = 3))
    }

    @Test
    fun `a card with one sense or none stays as it is`() {
        assertEquals(card(1), SenseRotation.apply(card(1), 5))
        assertEquals(card(0), SenseRotation.apply(card(0), 5))
    }

    @Test
    fun `cards of other decks stay as they are`() {
        val other = "<div class=sense></div><div class=sense></div>"
        assertEquals(other, SenseRotation.apply(other, 1))
    }

    companion object {
        private val FIRST = Regex("""<div class="wl (?:first-(\d) )?back der">""")
    }
}
