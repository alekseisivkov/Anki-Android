// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.wordlearner

import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.edit
import androidx.core.view.children
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ichi2.anki.DeckPicker
import com.ichi2.anki.R
import com.ichi2.anki.RobolectricTest
import com.ichi2.anki.common.preferences.sharedPrefs
import com.ichi2.anki.deckPicker
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class CourseSwitchTest : RobolectricTest() {
    private fun addWord(course: CourseId): Long {
        val did = addDeck("${course.root}::A2::${course.lessonDeck} 01::Teil 1")
        val note = addBasicNote("Platz", "место")
        col.setDeck(note.cardIds(col), did)
        return note.cardIds(col).single()
    }

    private fun rootId(course: CourseId) = assertNotNull(col.decks.byName(course.root)).id

    @Test
    fun `an app which was updated stays with the first course`() =
        runTest {
            targetContext.sharedPrefs().edit { putString("wordlearner_deck_version", "0123456789ab") }
            assertEquals(CourseId.PLUSPUNKT, ActiveCourse.get(targetContext))
            assertEquals(CourseId.PLUSPUNKT, ActiveCourse.resolve(targetContext))
        }

    @Test
    fun `nothing is known about a new app`() = assertNull(ActiveCourse.get(targetContext))

    @Test
    fun `a restored collection tells the course`() =
        runTest {
            addWord(CourseId.NETZWERK)
            assertEquals(CourseId.NETZWERK, ActiveCourse.resolve(targetContext))
        }

    @Test
    fun `the choice is kept`() =
        runTest {
            targetContext.sharedPrefs().edit { putString("wordlearner_deck_version", "0123456789ab") }
            CourseId.entries.forEach { addWord(it) }
            ActiveCourse.set(targetContext, CourseId.NETZWERK)
            assertEquals(CourseId.NETZWERK, ActiveCourse.resolve(targetContext))
        }

    @Test
    fun `a deck belongs to its course only`() {
        assertEquals(CourseId.PLUSPUNKT, CourseId.ofDeck("Deutsch::B1"))
        assertEquals(CourseId.NETZWERK, CourseId.ofDeck("Netzwerk"))
        assertNull(CourseId.ofDeck("Netzwerke"))
        assertNull(CourseId.ofDeck("Default"))
    }

    @Test
    fun `switching changes the screen and the button, and keeps the progress`() {
        val known = addWord(CourseId.PLUSPUNKT)
        CourseId.entries.forEach { addWord(it) }
        col.db.execute("update cards set type = 2, queue = 2, ivl = 30, due = ? where id = ?", col.sched.today + 9, known)
        val before = allCards()
        ActiveCourse.set(targetContext, CourseId.PLUSPUNKT)
        CourseId.entries.forEach(::pretendImported)
        deckPicker {
            progressScreen.reload()
            assertEquals("1", text(R.id.wl_remembered))

            openCourse(CourseId.NETZWERK)
            progressScreen.reload()
            assertEquals(CourseId.NETZWERK, ActiveCourse.get(this))
            assertEquals("0", text(R.id.wl_remembered))
            assertEquals("A2, глава 1, часть 1", text(R.id.wl_current))
            assertEquals(rootId(CourseId.NETZWERK), col.decks.selected())
            assertEquals(rootId(CourseId.NETZWERK), StartStudyingButton.deckToStudy(col, CourseId.NETZWERK))

            openCourse(CourseId.PLUSPUNKT)
            progressScreen.reload()
            assertEquals("1", text(R.id.wl_remembered))
            assertEquals("A2, урок 1, часть 1", text(R.id.wl_current))
        }
        assertEquals(before, allCards())
    }

    @Test
    fun `the title counts the cards of the active course only`() {
        repeat(2) { addWord(CourseId.PLUSPUNKT) }
        addWord(CourseId.NETZWERK)
        ActiveCourse.set(targetContext, CourseId.PLUSPUNKT)
        CourseId.entries.forEach(::pretendImported)
        deckPicker {
            suspend fun title(course: CourseId): String {
                openCourse(course)
                viewModel.loadDeckCounts?.join()
                advanceRobolectricLooper()
                return supportActionBar?.subtitle.toString()
            }
            assertEquals("2 cards due", title(CourseId.PLUSPUNKT))
            assertEquals("1 card due", title(CourseId.NETZWERK))
            // the counts are the same as before: only the course changes
            assertEquals("2 cards due", title(CourseId.PLUSPUNKT))
        }
    }

    @Test
    fun `opening a deck of the other course does not switch`() {
        CourseId.entries.forEach { addWord(it) }
        ActiveCourse.set(targetContext, CourseId.PLUSPUNKT)
        CourseId.entries.forEach(::pretendImported)
        deckPicker {
            col.decks.select(rootId(CourseId.NETZWERK))
            NewCardMix.ensureAvailable(col)
            assertEquals(CourseId.PLUSPUNKT, ActiveCourse.resolve(this))
        }
    }

    @Test
    fun `the first choice has to be made, a later one can be cancelled`() {
        CourseId.entries.forEach { addWord(it) }
        CourseId.entries.forEach(::pretendImported)
        ActiveCourse.set(targetContext, CourseId.PLUSPUNKT)
        deckPicker {
            fun dialog() = supportFragmentManager.findFragmentByTag(CourseDialog.TAG) as CourseDialog
            CourseDialog.show(this, active = null)
            assertFalse(dialog().isCancelable)
            // a second request does not open a second dialog
            CourseDialog.show(this, active = CourseId.PLUSPUNKT)
            assertFalse(dialog().isCancelable)
            dialog().dismissNow()

            CourseDialog.show(this, active = CourseId.PLUSPUNKT)
            assertTrue(dialog().isCancelable)
            val rows = assertNotNull(dialog().dialog).findViewById<ViewGroup>(R.id.wl_courses)
            assertEquals(CourseId.bundled(this), rows.children.map { it.tag }.toList())
        }
    }

    private fun allCards() =
        col.db.queryStringList(
            "select id || ' ' || did || ' ' || type || ' ' || ivl || ' ' || due from cards order by id",
        )

    private fun DeckPicker.text(id: Int) = findViewById<TextView>(id).text.toString().replace('\u00a0', ' ')

    /** The words of the test are used, not the deck in the assets */
    private fun pretendImported(course: CourseId) {
        val version =
            runCatching {
                targetContext.assets
                    .open("${course.assets}/${BundledDeck.VERSION}")
                    .bufferedReader()
                    .use { it.readText().trim() }
            }.getOrDefault("none")
        targetContext.sharedPrefs().edit { putString(course.versionPreference, version) }
    }
}
