// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.wordlearner

import android.content.Context
import com.ichi2.anki.libanki.CardType
import com.ichi2.anki.libanki.Collection
import com.ichi2.anki.libanki.NoteId
import com.ichi2.anki.libanki.QueueType
import org.json.JSONArray
import timber.log.Timber
import java.io.IOException

/**
 * Words of an older deck which were merged into an earlier word. An import never deletes notes, so the app removes them.
 *
 * It is safe to be interrupted: what is left to do is seen from the notes which still exist.
 */
class Repeats(
    private val repeats: List<Repeat>,
) {
    /**
     * @param gone the merged word
     * @param into the word which stays
     * @param newSense the word which stays got a sense which it did not have: it is learned again
     */
    data class Repeat(
        val gone: String,
        val into: String,
        val newSense: Boolean,
    )

    fun areLeft(col: Collection): Boolean = repeats.any { col.word(it.gone) != null }

    /** To be called after the import: the words which stay have their new texts already */
    fun remove(col: Collection) {
        for (repeat in repeats) {
            val gone = col.word(repeat.gone) ?: continue
            Timber.i("%s is merged into %s", repeat.gone, repeat.into)
            // first the word which stays: as long as the merged one exists, an interrupted run is repeated
            if (repeat.newSense) col.word(repeat.into)?.let { learnAgain(col, it) }
            col.removeNotes(noteIds = listOf(gone))
        }
    }

    private fun learnAgain(
        col: Collection,
        word: NoteId,
    ) {
        val started =
            col.getNote(word).cards(col).filter { it.type != CardType.New && it.queue != QueueType.Suspended }
        if (started.isNotEmpty()) col.sched.forgetCards(started.map { it.id }, restorePosition = true, resetCounts = true)
    }

    /** Notes of the deck have stable GUIDs: `wl-a2-grund` */
    private fun Collection.word(id: String): NoteId? = db.queryLongList("select id from notes where guid = ?", "wl-$id").firstOrNull()

    companion object {
        private const val FILE = "repeats.json"

        fun parse(json: String): Repeats {
            val array = JSONArray(json)
            return Repeats(
                (0 until array.length()).map(array::getJSONObject).map {
                    Repeat(it.getString("gone"), it.getString("into"), it.getBoolean("newSense"))
                },
            )
        }

        /** Empty when the app was built without the private word data */
        fun load(
            context: Context,
            course: CourseId,
        ): Repeats =
            try {
                parse(
                    context.assets
                        .open("${course.assets}/$FILE")
                        .bufferedReader()
                        .use { it.readText() },
                )
            } catch (_: IOException) {
                Repeats(emptyList())
            }
    }
}
