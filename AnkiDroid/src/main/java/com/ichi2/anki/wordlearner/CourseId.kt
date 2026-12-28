// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.wordlearner

import android.content.Context
import com.ichi2.anki.libanki.Collection
import java.io.IOException

/**
 * The courses of the app. They are independent: each has its own decks, words and progress, also for a word which both have.
 *
 * What a course contains is described by [Course].
 */
enum class CourseId(
    /** Stored in the preferences */
    val key: String,
    /** Shown in the menu */
    val shortTitle: String,
    val title: String,
    /** The top deck, a name shared with the deck builder */
    val root: String,
    /** The decks of the lessons: `Lektion 01` */
    val lessonDeck: String,
    val lesson: LessonWord,
    /** Where the files of the course are in the app's assets */
    val assets: String,
    /** The preference with the version of the deck which was imported */
    val versionPreference: String,
) {
    PLUSPUNKT(
        key = "pluspunkt",
        shortTitle = "Pluspunkt",
        title = "Pluspunkt A2–B1",
        root = "Deutsch",
        lessonDeck = "Lektion",
        lesson = LessonWord(one = "урок", several = "уроки", few = "урока", of = "уроков", next = "следующим уроком"),
        assets = "wordlearner",
        versionPreference = "wordlearner_deck_version",
    ),
    NETZWERK(
        key = "netzwerk",
        shortTitle = "Netzwerk neu",
        title = "Netzwerk neu A2",
        root = "Netzwerk",
        lessonDeck = "Kapitel",
        lesson = LessonWord(one = "глава", several = "главы", few = "главы", of = "глав", next = "следующей главой"),
        assets = "wordlearner/netzwerk",
        versionPreference = "wordlearner_deck_version_netzwerk",
    ),
    ;

    /** What the course calls its lessons */
    data class LessonWord(
        val one: String,
        /** nominative plural: уроки 1–12 */
        val several: String,
        /** after 2, 3 and 4 */
        val few: String,
        /** genitive plural: слова уроков */
        val of: String,
        /** instrumental: со следующим уроком */
        val next: String,
    )

    fun hasDeck(deckName: String): Boolean = deckName == root || deckName.startsWith("$root::")

    /** The ids of all decks of the course, for an SQL list */
    fun deckIds(col: Collection): String =
        col.decks
            .allNamesAndIds()
            .filter { hasDeck(it.name) }
            .joinToString(",") { it.id.toString() }
            .ifEmpty { "-1" }

    /** `false` when the app was built without the private word data of this course */
    fun isBundled(context: Context): Boolean =
        try {
            context.assets.open("$assets/${BundledDeck.VERSION}").close()
            true
        } catch (_: IOException) {
            false
        }

    companion object {
        fun ofKey(key: String): CourseId? = entries.firstOrNull { it.key == key }

        fun ofDeck(deckName: String): CourseId? = entries.firstOrNull { it.hasDeck(deckName) }

        fun bundled(context: Context): List<CourseId> = entries.filter { it.isBundled(context) }
    }
}
