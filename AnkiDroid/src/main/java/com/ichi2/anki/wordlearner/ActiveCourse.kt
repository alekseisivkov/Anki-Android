// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.wordlearner

import android.content.Context
import androidx.core.content.edit
import com.ichi2.anki.CollectionManager.withCol
import com.ichi2.anki.common.preferences.sharedPrefs

/** The course which "Начать учиться", the progress screen and new cards belong to. The other course keeps its progress. */
object ActiveCourse {
    private const val PREF = "wordlearner_course"

    /** @return `null` when it was not chosen yet, or is only known after looking into the collection, see [resolve] */
    fun get(context: Context): CourseId? =
        context.sharedPrefs().getString(PREF, null)?.let(CourseId::ofKey)
            // the app was installed before there was a second course
            ?: CourseId.PLUSPUNKT.takeIf { BundledDeck.wasImported(context, it) }

    fun set(
        context: Context,
        course: CourseId,
    ) = context.sharedPrefs().edit { putString(PREF, course.key) }

    /**
     * Without a stored choice, for example on a new phone with a restored collection, the course is the one whose words
     * the collection has.
     *
     * @return `null` when the user has to choose
     */
    suspend fun resolve(context: Context): CourseId? {
        get(context)?.let { return it }
        val bundled = CourseId.bundled(context)
        val inCollection = withCol { CourseId.entries.filter { decks.byName(it.root) != null } }
        return inCollection.singleOrNull()
            ?: if (bundled.size > 1) null else bundled.firstOrNull() ?: CourseId.PLUSPUNKT
    }
}
