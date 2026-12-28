// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.anki.wordlearner

import android.app.Dialog
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.RadioButton
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.setFragmentResult
import com.ichi2.anki.R

/**
 * The choice of the course: on the first start, where it has to be answered, and later from the menu.
 *
 * One tap on a course is the answer, it is sent to the activity as a fragment result, see [listen].
 */
class CourseDialog : DialogFragment() {
    private val active: CourseId? get() = arguments?.getString(ACTIVE)?.let(CourseId::ofKey)

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val active = active
        isCancelable = active != null
        val view = layoutInflater.inflate(R.layout.wordlearner_course_dialog, null)
        view.findViewById<TextView>(R.id.wl_course_note).setText(
            if (active == null) R.string.wordlearner_course_first_note else R.string.wordlearner_course_note,
        )
        val rows = view.findViewById<ViewGroup>(R.id.wl_courses)
        CourseId.bundled(requireContext()).forEach { rows.addView(row(it, rows)) }
        return AlertDialog
            .Builder(requireContext())
            .setTitle(if (active == null) R.string.wordlearner_course_first_title else R.string.wordlearner_course_title)
            .setView(view)
            .apply { if (active != null) setNegativeButton(R.string.dialog_cancel, null) }
            .create()
    }

    private fun row(
        course: CourseId,
        parent: ViewGroup,
    ): View {
        val row = layoutInflater.inflate(R.layout.wordlearner_course_row, parent, false)
        row.tag = course
        row.findViewById<TextView>(R.id.wl_course_title).text = course.title
        row.findViewById<TextView>(R.id.wl_course_size).apply {
            text = Course.load(context, course)?.let { ProgressText.size(it, course) }
            isVisible = text.isNotEmpty()
        }
        row.findViewById<RadioButton>(R.id.wl_course_active).apply {
            isVisible = active != null
            isChecked = course == active
        }
        row.setOnClickListener {
            setFragmentResult(RESULT, bundleOf(COURSE to course.key))
            dismiss()
        }
        return row
    }

    companion object {
        const val TAG = "wordlearner_course"
        private const val RESULT = "wordlearner_course"
        private const val COURSE = "course"
        private const val ACTIVE = "active"

        /** @param active the course which is active now, `null` on the first start: then the dialog has no way out */
        fun show(
            activity: FragmentActivity,
            active: CourseId?,
        ) {
            val manager = activity.supportFragmentManager
            // after a rotation the dialog is restored by the system, and the startup asks for it again
            if (manager.isStateSaved || manager.findFragmentByTag(TAG) != null) return
            CourseDialog().apply { arguments = bundleOf(ACTIVE to active?.key) }.showNow(manager, TAG)
        }

        fun listen(
            activity: FragmentActivity,
            onChosen: (CourseId) -> Unit,
        ) = activity.supportFragmentManager.setFragmentResultListener(RESULT, activity) { _, result ->
            result.getString(COURSE)?.let(CourseId::ofKey)?.let(onChosen)
        }
    }
}
