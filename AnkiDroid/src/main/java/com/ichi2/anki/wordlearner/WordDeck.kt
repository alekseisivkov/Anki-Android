// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.wordlearner

import com.ichi2.anki.libanki.Card
import com.ichi2.anki.libanki.Collection

/** Names shared with the deck builder, see also [CourseId] */
object WordDeck {
    const val NOTE_TYPE = "Wörter"

    fun isWordCard(
        col: Collection,
        card: Card,
    ): Boolean = card.noteType(col).name == NOTE_TYPE
}
