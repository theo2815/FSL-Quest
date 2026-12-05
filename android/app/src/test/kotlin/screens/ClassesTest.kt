package ph.fslquest.app.screens

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import ph.fslquest.app.features.classes.CourseId
import ph.fslquest.app.features.classes.BoardRow
import ph.fslquest.app.features.classes.Count
import ph.fslquest.app.features.classes.Done
import ph.fslquest.app.features.classes.ExamResult
import ph.fslquest.app.features.classes.LessonResult
import ph.fslquest.app.features.classes.NeedsYou
import ph.fslquest.app.features.classes.Note
import ph.fslquest.app.features.classes.NotedItem
import ph.fslquest.app.features.classes.needsYou
import ph.fslquest.app.features.classes.notedRow
import ph.fslquest.app.features.classes.pointsText
import ph.fslquest.app.features.classes.reachLine
import ph.fslquest.app.features.classes.resultLines
import ph.fslquest.app.features.classes.ExamItem
import ph.fslquest.app.features.classes.ItemKind
import ph.fslquest.app.features.classes.ItemResult
import ph.fslquest.app.features.classes.examRow
import ph.fslquest.app.features.classes.Section
import ph.fslquest.app.features.classes.WorkKind
import ph.fslquest.app.features.classes.WorkStatus
import ph.fslquest.app.features.classes.publicLesson
import ph.fslquest.app.features.classes.SignRef
import ph.fslquest.core.SignId
import ph.fslquest.app.features.classes.sections
import ph.fslquest.app.features.classes.workLine
import ph.fslquest.app.features.classes.workMark
import ph.fslquest.data.Text
import ph.fslquest.ui.Mark
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone

/** What the class screens share, the same as the website's classes/main.test.ts (FR-81, FR-85, FR-89, FR-100,
 *  FR-105, FR-107, FR-110 to FR-113). */
class ClassesTest {
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })
    private fun sign(word: String) = SignRef(SignId("sign-${word.lowercase()}"), word)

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
            ExamItem(3, ItemKind.WATCH_PICK, ItemResult.MISS, answer = sign("B")) to
                listOf("Item 3 · Watch & Pick", "Not this one. The answer is B.", "miss", false),
            ExamItem(4, ItemKind.SIGN_CHECK, ItemResult.NOT_PASSED, sign("A")) to listOf("Item 4 · Sign Check: A", "Not passed", "not-passed", true),
            ExamItem(5, ItemKind.SIGN_CHECK, ItemResult.SKIPPED, sign("C")) to listOf("Item 5 · Sign Check: C", "Skipped (camera)", "skipped", true),
            ExamItem(6, result = ItemResult.RIGHT, to = 10) to listOf("Items 6 to 10", "Right", "right", false),
        )) {
            val row = text.examRow(item)
            assertEquals("$item", want, listOf(row.title, row.mark.text, row.mark.status, row.flag))
        }
    }

    @Test
    fun `an item row names the sign by its ready word and keeps its ID for the redo`() {
        assertEquals("Item 4 · Sign Check: Ey", text.examRow(ExamItem(4, ItemKind.SIGN_CHECK, ItemResult.RIGHT, SignRef(SignId("sign-a"), "Ey"))).title)
        assertEquals("Not this one. The answer is Bi.", text.examRow(ExamItem(3, ItemKind.WATCH_PICK, ItemResult.MISS, answer = SignRef(SignId("sign-b"), "Bi"))).mark.text)
        val en = NotedItem(sign("C"), Note.REDO, 5)
        val fil = NotedItem(SignRef(SignId("sign-c"), "Si"), Note.REDO, 5)
        assertEquals("Item 5 · Sign Check: C", text.notedRow(en).title)
        assertEquals("Item 5 · Sign Check: Si", text.notedRow(fil).title)
        fun work(item: NotedItem) = listOf(ExamResult("A", attempts = 1, result = Count(8, 10), items = listOf(item)))
        assertEquals(SignId("sign-c"), needsYou(work(fil)).single().item.sign.id)
        assertEquals(needsYou(work(en)).single().item.sign.id, needsYou(work(fil)).single().item.sign.id)
    }

    @Test
    fun `a missed exam item is warm, never a score`() {
        assertEquals(Tone.MISS, text.examRow(ExamItem(4, ItemKind.SIGN_CHECK, ItemResult.NOT_PASSED, sign("A"))).mark.tone)
    }

    @Test
    fun `a piece of class work on My results says its kind and its items right, never a percent`() {
        for ((work, want) in listOf(
            ExamResult("Sample", attempts = 1, result = Count(8, 10)) to listOf("Exam · best of 1 attempt", "8 of 10 right"),
            ExamResult("Sample", attempts = 2, result = Count(9, 9), out = 1) to listOf("Exam · best of 2 attempts", "9 of 9 right. Left out: 1"),
            LessonResult("Sample") to listOf("Class lesson", null),
        )) {
            val lines = text.resultLines(work)
            assertEquals("$work", want, listOf(lines.meta, lines.count))
            assertFalse("$work", (lines.count ?: "").contains("%"))
        }
    }

    @Test
    fun `a finished class lesson is Completed or Mastered`() {
        assertEquals(Mark(R.drawable.ic_star, "Mastered", Tone.RIGHT, "mastered"), text.resultLines(LessonResult("Sample", done = Done.MASTERED)).mark)
        assertEquals("Completed", text.resultLines(LessonResult("Sample", done = Done.COMPLETED)).mark?.text)
    }

    @Test
    fun `a count says so only when a teacher's pass is in it, and an excused item stays left out`() {
        val pass = NotedItem(sign("A"), Note.TEACHER_PASS, 4)
        val exam = ExamResult("Sample", attempts = 1, result = Count(8, 10), items = listOf(pass))
        assertEquals("8 of 10 right, with your teacher's pass", text.resultLines(exam).count)
        assertEquals("8 of 10 right", text.resultLines(exam.copy(items = listOf(NotedItem(sign("C"), Note.REDO, 5)))).count)
        assertEquals("8 of 10 right, with your teacher's pass. Left out: 1", text.resultLines(exam.copy(out = 1)).count)
    }

    @Test
    fun `a noted item reads its name, the teacher's decision in words, and why`() {
        for ((item, want) in listOf(
            NotedItem(sign("A"), Note.TEACHER_PASS, 4) to
                listOf("Item 4 · Sign Check: A", "Passed by teacher", "teacher-pass", "You flagged it. Your teacher checked the sign in person."),
            NotedItem(sign("C"), Note.REDO, 5) to listOf("Item 5 · Sign Check: C", "Redo allowed", "redo", null),
            NotedItem(sign("E"), Note.EXCUSED, 6) to listOf("Item 6 · Sign Check: E", "Excused by teacher", "excused", "It is left out of your result."),
            NotedItem(sign("K"), Note.FLAGGED) to listOf("Sign Check: K", "Flag sent. Waiting for your teacher.", "flagged", null),
        )) {
            val row = text.notedRow(item)
            assertEquals("$item", want, listOf(row.title, row.mark.text, row.mark.status, row.why))
        }
    }

    @Test
    fun `Needs you lists only the numbered items with a redo allowed, with their work's place`() {
        val redo = NotedItem(sign("C"), Note.REDO, 5)
        val results = listOf(
            ExamResult("A", attempts = 1, result = Count(8, 10), items = listOf(NotedItem(sign("A"), Note.TEACHER_PASS, 4), redo)),
            LessonResult("B", items = listOf(NotedItem(sign("K"), Note.FLAGGED), NotedItem(sign("B"), Note.REDO))),
            ExamResult("C", attempts = 1, result = Count(9, 9), items = listOf(NotedItem(sign("B"), Note.REDO, 2))),
        )
        assertEquals(listOf(NeedsYou(0, "A", redo), NeedsYou(2, "C", NotedItem(sign("B"), Note.REDO, 2))), needsYou(results))
        assertEquals(emptyList<NeedsYou>(), needsYou(listOf(results[1])))
    }

    @Test
    fun `the leaderboard says the points to the next place on the student's own row only`() {
        val board = listOf(BoardRow("A", 180), BoardRow("B", 150), BoardRow("C", 120, you = true), BoardRow("D", 60))
        assertEquals(listOf(null, null, "30 points to reach number 2", null), board.indices.map { text.reachLine(board, it) })
        assertNull("at the top", text.reachLine(listOf(BoardRow("A", 90, you = true), BoardRow("B", 60)), 0))
        assertNull("on a tie", text.reachLine(listOf(BoardRow("A", 90), BoardRow("B", 90, you = true)), 1))
        assertEquals("last place", "30 points to reach number 1", text.reachLine(listOf(BoardRow("A", 90), BoardRow("B", 60, you = true)), 1))
    }

    @Test
    fun `one point is said in the singular`() {
        assertEquals("1 point to reach number 1", text.reachLine(listOf(BoardRow("A", 61), BoardRow("B", 60, you = true)), 1))
        assertEquals(listOf("1 point", "2 points", "0 points"), listOf(1, 2, 0).map { text.pointsText(it) })
    }
}
