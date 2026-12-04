package ph.fslquest.app.screens

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import ph.fslquest.app.features.classes.CourseId
import ph.fslquest.app.features.classes.ExamItem
import ph.fslquest.app.features.classes.ItemKind
import ph.fslquest.app.features.classes.ItemResult
import ph.fslquest.app.features.classes.examRow
import ph.fslquest.app.features.classes.Section
import ph.fslquest.app.features.classes.WorkKind
import ph.fslquest.app.features.classes.WorkStatus
import ph.fslquest.app.features.classes.publicLesson
import ph.fslquest.app.features.classes.sections
import ph.fslquest.app.features.classes.workLine
import ph.fslquest.app.features.classes.workMark
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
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

    @Test
    fun `an exam item reads its name and its result in words, and only a missed or skipped camera item can be flagged`() {
        for ((item, want) in listOf(
            ExamItem(1, ItemKind.WATCH_PICK, ItemResult.RIGHT) to listOf("Item 1 · Watch & Pick", "Right", "right", false),
            ExamItem(2, ItemKind.MATCH, ItemResult.RIGHT) to listOf("Item 2 · Match", "Right", "right", false),
            ExamItem(3, ItemKind.WATCH_PICK, ItemResult.MISS, answer = TextKeys.letter_b) to
                listOf("Item 3 · Watch & Pick", "Not this one. The answer is B.", "miss", false),
            ExamItem(4, ItemKind.SIGN_CHECK, ItemResult.NOT_PASSED, TextKeys.letter_a) to listOf("Item 4 · Sign Check: A", "Not passed", "not-passed", true),
            ExamItem(5, ItemKind.SIGN_CHECK, ItemResult.SKIPPED, TextKeys.letter_c) to listOf("Item 5 · Sign Check: C", "Skipped (camera)", "skipped", true),
            ExamItem(6, result = ItemResult.RIGHT, to = 10) to listOf("Items 6 to 10", "Right", "right", false),
        )) {
            val row = text.examRow(item)
            assertEquals("$item", want, listOf(row.title, row.mark.text, row.mark.status, row.flag))
        }
    }

    @Test
    fun `a missed exam item is warm, never a score`() {
        assertEquals(Tone.MISS, text.examRow(ExamItem(4, ItemKind.SIGN_CHECK, ItemResult.NOT_PASSED, TextKeys.letter_a)).mark.tone)
    }
}
