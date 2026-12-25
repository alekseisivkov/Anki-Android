// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.wordlearner

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ichi2.anki.RobolectricTest
import com.ichi2.anki.libanki.Card
import com.ichi2.anki.libanki.CardType
import com.ichi2.anki.libanki.Note
import com.ichi2.anki.libanki.QueueType
import com.ichi2.anki.libanki.sched.SetDueDateDays
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class RepeatsTest : RobolectricTest() {
    private val repeats =
        Repeats.parse(
            """[{"gone": "a2-mathe", "into": "a2-mathematik", "newSense": false},
                {"gone": "a2-trennen-2", "into": "a2-trennen", "newSense": true}]""",
        )

    private fun addWord(
        id: String,
        days: Int = 0,
        suspended: Boolean = false,
    ): Note {
        val note = addBasicAndReversedNote(id, "x")
        col.db.execute("update notes set guid = ? where id = ?", "wl-$id", note.id)
        if (days > 0) col.sched.setDueDate(note.cardIds(col), SetDueDateDays("$days"))
        if (suspended) col.sched.suspendCards(note.cardIds(col))
        return note
    }

    private fun words() = col.db.queryStringList("select substr(guid, 4) from notes where guid like 'wl-%' order by guid")

    private fun Note.states(): List<Pair<CardType, Int>> = cards(col).map { card: Card -> card.type to card.ivl }

    @Test
    fun `the merged words are removed, the others keep their progress`() {
        val math = addWord("a2-mathematik", days = 30)
        val other = addWord("a2-grund", days = 7)
        addWord("a2-mathe", days = 3)
        val before = math.states() + other.states()
        assertTrue(repeats.areLeft(col))

        repeats.remove(col)

        assertEquals(listOf("a2-grund", "a2-mathematik"), words())
        assertEquals(before, math.states() + other.states())
        assertFalse(repeats.areLeft(col))
    }

    @Test
    fun `a word with a new sense is learned again`() {
        val part = addWord("a2-trennen", days = 30)
        addWord("a2-trennen-2")
        repeats.remove(col)
        assertEquals(listOf(CardType.New to 0, CardType.New to 0), part.states())
        assertEquals(listOf("a2-trennen"), words())
    }

    @Test
    fun `suspended cards stay suspended with their progress`() {
        val part = addWord("a2-trennen", days = 30, suspended = true)
        val before = part.states()
        addWord("a2-trennen-2")
        repeats.remove(col)
        assertEquals(before, part.states())
        assertTrue(part.cards(col).all { it.queue == QueueType.Suspended })
    }

    @Test
    fun `the second run changes nothing`() {
        val part = addWord("a2-trennen", days = 30)
        addWord("a2-trennen-2")
        repeats.remove(col)
        col.sched.setDueDate(part.cardIds(col), SetDueDateDays("5"))
        val before = part.states()
        repeats.remove(col)
        assertEquals(before, part.states())
    }

    @Test
    fun `a new collection has nothing to merge`() {
        addWord("a2-trennen")
        assertFalse(repeats.areLeft(col))
        repeats.remove(col)
        assertEquals(listOf("a2-trennen"), words())
    }
}
