// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.wordlearner

/**
 * Another word of the course with nearly the same meaning: "die Ursache" on the card of "der Grund".
 *
 * @param accepted whether it is a correct answer too ("Beginn" for "Anfang")
 * @param forms what may be typed, separated by `|`
 * @param name the word as it is shown, with its article
 */
data class SimilarWord(
    val accepted: Boolean,
    val forms: String,
    val name: String,
    val meaning: String,
) {
    companion object {
        /** The field of the note */
        const val FIELD = "Synonyme"

        /** `≠Ursache = die Ursache = причина (…) ;; =Beginn = der Beginn = начало` */
        fun parse(field: String): List<SimilarWord> =
            field.split(" ;; ").filter { it.isNotEmpty() }.map { entry ->
                val (forms, name, meaning) = entry.drop(1).split(" = ", limit = 3)
                SimilarWord(accepted = entry.startsWith("="), forms, name, meaning)
            }
    }
}
