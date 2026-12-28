// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.wordlearner

import android.content.Context
import androidx.core.content.edit
import anki.import_export.ImportAnkiPackageOptions
import anki.import_export.ImportAnkiPackageUpdateCondition
import anki.import_export.ImportResponse
import com.ichi2.anki.BackupManager
import com.ichi2.anki.CollectionManager.withCol
import com.ichi2.anki.common.preferences.sharedPrefs
import com.ichi2.anki.libanki.Collection
import com.ichi2.anki.observability.undoableOp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File

/**
 * Imports the deck of a course which is shipped in the app's assets, once per deck version.
 *
 * Notes have stable GUIDs: importing a newer version corrects texts and pictures and keeps the progress.
 * Words which the newer version does not have any more are removed, see [Repeats].
 */
object BundledDeck {
    private const val DECK = "deck.apkg"
    const val VERSION = "version.txt"

    /** Whether a version of the deck was imported completely before */
    fun wasImported(
        context: Context,
        course: CourseId,
    ): Boolean = context.sharedPrefs().getString(course.versionPreference, null) != null

    /** @return whether the deck was imported */
    suspend fun importIfNeeded(
        context: Context,
        course: CourseId,
    ): Boolean {
        val version = bundledVersion(context, course) ?: return false
        val prefs = context.sharedPrefs()
        val installed = prefs.getString(course.versionPreference, null)
        val repeats = Repeats.load(context, course)
        // words of an older deck are also left after an old collection was restored
        val repeatsAreLeft = withCol { repeats.areLeft(this) }
        if (installed == version && !repeatsAreLeft && withCol { decks.byName(course.root) } != null) return false
        Timber.i("importing bundled deck %s %s (was %s)", course.key, version, installed)
        val file =
            withContext(Dispatchers.IO) {
                File(context.cacheDir, DECK).also { target ->
                    context.assets.open("${course.assets}/$DECK").use { input -> target.outputStream().use { input.copyTo(it) } }
                }
            }
        if (repeatsAreLeft) backup()
        val complete =
            try {
                var skipped = 0
                undoableOp {
                    val response = import(this, file, course)
                    skipped = response.log.conflictingCount
                    response.changes
                }
                skipped == 0
            } finally {
                file.delete()
            }
        if (!complete) {
            // the version is not saved: the next start tries again
            Timber.e("bundled deck %s %s was not imported completely", course.key, version)
            return true
        }
        if (repeatsAreLeft) withCol { repeats.remove(this) }
        prefs.edit { putString(course.versionPreference, version) }
        return true
    }

    /** Words are going to be removed: the collection can be restored from "Restore from backup" */
    private suspend fun backup() =
        withCol {
            createBackup(BackupManager.getBackupDirectoryFromCollection(colDb), force = true, waitForCompletion = true)
        }

    private fun import(
        col: Collection,
        file: File,
        course: CourseId,
    ): ImportResponse {
        val isFirstImport = col.decks.byName(course.root) == null
        val options =
            ImportAnkiPackageOptions
                .newBuilder()
                // a newer deck may have additional fields
                .setMergeNotetypes(true)
                .setUpdateNotes(ImportAnkiPackageUpdateCondition.IMPORT_ANKI_PACKAGE_UPDATE_CONDITION_ALWAYS)
                .setUpdateNotetypes(ImportAnkiPackageUpdateCondition.IMPORT_ANKI_PACKAGE_UPDATE_CONDITION_ALWAYS)
                .setWithScheduling(false)
                // later imports must not reset options which were changed by the user
                .setWithDeckConfigs(isFirstImport)
                .build()
        val response = col.importAnkiPackage(file.path, options)
        if (isFirstImport) {
            col.config.set("fsrs", true)
            col.decks.byName(course.root)?.let { col.decks.select(it.id) }
        }
        return response
    }

    private fun bundledVersion(
        context: Context,
        course: CourseId,
    ): String? =
        try {
            context.assets
                .open("${course.assets}/$VERSION")
                .bufferedReader()
                .use { it.readText().trim() }
        } catch (_: java.io.IOException) {
            null // built without the private word data
        }
}
