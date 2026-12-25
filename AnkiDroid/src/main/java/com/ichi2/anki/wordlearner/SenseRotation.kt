// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.wordlearner

/**
 * The senses of a word take turns to be the first: 1-2-3, 2-3-1, 3-1-2.
 *
 * Otherwise the order is memorised instead of the meanings. The order and the picture of the first sense are set by the
 * styles of the card (`build_deck.py`), the app only names the sense which comes first.
 */
object SenseRotation {
    private val SENSE = Regex("<div class=sense>")
    private const val CARD = "<div class=\"wl "

    /**
     * @param html one side of a word card
     * @param reps how often the card was answered: the question and its answer have the same order, the next showing another one
     */
    fun apply(
        html: String,
        reps: Int,
    ): String {
        val senses = SENSE.findAll(html).count()
        if (senses < 2) return html
        val first = reps % senses + 1
        return if (first == 1) html else html.replaceFirst(CARD, "${CARD}first-$first ")
    }
}
