package ph.fslquest.app.screens

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import ph.fslquest.app.features.classes.CourseId
import ph.fslquest.app.features.classes.Section
import ph.fslquest.app.features.classes.WorkKind
import ph.fslquest.app.features.classes.WorkStatus
import ph.fslquest.app.features.classes.publicLesson
import ph.fslquest.app.features.classes.sections
import ph.fslquest.app.features.classes.workLine
import ph.fslquest.app.features.classes.workMark
import ph.fslquest.data.Text
import ph.fslquest.ui.Mark
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone

/** What the class page and the class work start share, the same as the website's classes/main.test.ts (FR-81, FR-85,
 *  FR-89, FR-107). */
class ClassesTest {
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })

    @Test
    fun `the line under a piece of class work says its kind and date`() {
        for ((kind, status, line) in listOf(
            Triple(WorkKind.LESSON, WorkStatus.NOT_STARTED, "Class lesson · due Dec 5"),
            Triple(WorkKind.LESSON, WorkStatus.LATE, "Class lesson · was due Dec 5"),
            Triple(WorkKind.LESSON, WorkStatus.COMPLETED, "Class lesson · done Dec 5"),
            Triple(WorkKind.ASSIGNED, WorkStatus.NOT_STARTED, "Assigned lesson · due Dec 5"),
            Triple(WorkKind.EXAM, WorkStatus.NOT_OPEN, "Exam · opens Dec 5"),
        )) assertEquals("$kind $status", line, text.workLine(kind, status, "Dec 5"))
    }

    @Test
    fun `a passed due date is warm, with an icon and words`() {
        assertEquals(
            Mark(R.drawable.ic_triangle_exclamation_point, "Due date passed. You can still do it.", Tone.MISS, "late"),
            text.workMark(WorkStatus.LATE),
        )
    }

    @Test
    fun `an assigned public lesson is named by its course and number`() {
        // The number keeps to its word: a no-break space, as in the text file.
        assertEquals("Everyday FSL · Lesson 3", text.publicLesson(CourseId.EVERYDAY, 3))
    }

    @Test
    fun `the leaderboard link shows only while it is on, and the current section is marked`() {
        assertEquals(listOf("Class work", "Leaderboard", "My results"), text.sections(Section.WORK, board = true) {}.map { it.label })
        assertEquals(listOf("Class work", "My results"), text.sections(Section.WORK, board = false) {}.map { it.label })
        assertEquals(listOf(true, false, false), text.sections(Section.WORK, board = true) {}.map { it.current })
    }
}
