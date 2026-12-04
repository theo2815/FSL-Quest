package ph.fslquest.app.screens

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.fslquest.app.features.teach.CourseId
import ph.fslquest.app.features.teach.Done
import ph.fslquest.app.features.teach.Due
import ph.fslquest.app.features.teach.PublicLesson
import ph.fslquest.app.features.teach.Section
import ph.fslquest.app.features.teach.TeachKind
import ph.fslquest.app.features.teach.TeachStatus
import ph.fslquest.app.features.teach.TeachWork
import ph.fslquest.app.features.teach.sections
import ph.fslquest.app.features.teach.workMark
import ph.fslquest.app.features.teach.workRow
import ph.fslquest.data.Text
import ph.fslquest.ui.Mark
import ph.fslquest.ui.R
import ph.fslquest.ui.TableBar
import ph.fslquest.ui.Tone

/** What the teacher's class screens share, the same as the website's teach/main.test.ts for SCR-73 and the section
 *  links (FR-81, FR-85, FR-86, FR-89, FR-108). */
class TeachTest {
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })

    private val greetings = TeachWork(TeachKind.LESSON, TeachStatus.PUBLISHED, "Greetings", date = "Dec 5", done = Done(3, 5))
    private val colors = TeachWork(TeachKind.LESSON, TeachStatus.DRAFT, "Colors")
    private val assigned = TeachWork(TeachKind.ASSIGNED, TeachStatus.ASSIGNED, lesson = PublicLesson(CourseId.EVERYDAY, 3), date = "Dec 6", done = Done(1, 5))
    private val exam = TeachWork(TeachKind.EXAM, TeachStatus.NOT_OPEN, "Alphabet Check 1", date = "Dec 8, 9:00 AM")

    @Test
    fun `each piece of work says its state with an icon and in words`() {
        for ((work, icon, words) in listOf(
            Triple(greetings, R.drawable.ic_eye, "Published"),
            Triple(colors, R.drawable.ic_pencil, "Draft. Students can't see it yet."),
            Triple(assigned, R.drawable.ic_eye, "Assigned"),
            Triple(exam, R.drawable.ic_lock, "Not open yet"),
        )) {
            val mark = text.workMark(work.status)
            assertEquals("${work.status}", icon, mark.icon)
            assertEquals("${work.status}", words, mark.text)
            assertEquals("${work.status}", work.status.mark, mark.status)
        }
        assertEquals("not-open", TeachStatus.NOT_OPEN.mark)
    }

    @Test
    fun `a row is title, type, date, state, and students done as words and a bar with Open under it`() {
        var opened = 0
        val row = text.workRow(greetings) { opened++ }
        assertEquals("Greetings", row.head)
        assertEquals(listOf("Class lesson", "Due Dec 5"), row.cells.take(2).map { it.text })
        assertEquals(TableBar(3, 5, "3 of 5 students done"), row.cells[3].bar)
        assertEquals("Open shares the progress cell, so its word never breaks on a tablet", 4, row.cells.size)
        val open = row.cells[3].actions.single()
        assertEquals("Open", open.label)
        assertEquals(R.drawable.ic_arrow_right, open.icon)
        assertEquals("every row's Open names its work for TalkBack", "Open, Greetings", open.name)
        open.onClick()
        assertEquals(1, opened)
        val words = row.cells.joinToString { listOfNotNull(it.text, it.bar?.text).joinToString() + it.marks.joinToString { m -> m.text } }
        assertFalse("never a percent: $words", words.contains('%'))
    }

    @Test
    fun `an assigned lesson is named by its course and number, an exam by its open time, a draft has no date`() {
        for ((work, head, type, date) in listOf(
            listOf(colors, "Colors", "Class lesson", "No due date"),
            listOf(assigned, "Everyday FSL · Lesson 3", "Assigned lesson", "Due Dec 6"),
            listOf(exam, "Alphabet Check 1", "Exam", "Opens Dec 8, 9:00 AM"),
        )) {
            val row = text.workRow(work as TeachWork) {}
            assertEquals("a number stays on its line", head, row.head.replace(' ', ' '))
            assertEquals(listOf(type, date), row.cells.take(2).map { it.text })
        }
    }

    @Test
    fun `work nobody can do yet has no count, only Open`() {
        for (work in listOf(greetings.copy(done = Done(0, 0)), colors, exam)) {
            val row = text.workRow(work) {}
            assertNull("${work.title}: no bar", row.cells[3].bar)
            assertEquals(1, row.cells[3].actions.size)
        }
    }

    @Test
    fun `due soon is plain and overdue is warm, beside the state, never on a draft or without a date`() {
        fun marks(work: TeachWork) = text.workRow(work) {}.cells[2].marks
        assertEquals(listOf(text.workMark(TeachStatus.PUBLISHED)), marks(greetings))
        assertEquals(
            listOf(text.workMark(TeachStatus.ASSIGNED), Mark(R.drawable.ic_timer, "Due soon", Tone.PLAIN, "due-soon")),
            marks(assigned.copy(due = Due.DUE_SOON)),
        )
        assertEquals(
            listOf(text.workMark(TeachStatus.PUBLISHED), Mark(R.drawable.ic_timer, "Overdue", Tone.MISS, "overdue")),
            marks(greetings.copy(due = Due.OVERDUE)),
        )
        assertEquals("never on a draft", listOf(text.workMark(TeachStatus.DRAFT)), marks(colors.copy(due = Due.OVERDUE)))
        assertEquals("never without a date", listOf(text.workMark(TeachStatus.PUBLISHED)), marks(greetings.copy(date = null, due = Due.DUE_SOON)))
    }

    @Test
    fun `the section links mark the current one and link the others`() {
        val picked = mutableListOf<Section>()
        val links = text.sections(Section.STUDENTS) { picked += it }
        assertEquals(listOf("Work", "Students", "Results", "Class settings"), links.map { it.label })
        assertEquals(listOf(false, true, false, false), links.map { it.current })
        links.forEach { it.onSelect() }
        assertEquals("the current one opens nothing", listOf(Section.WORK, Section.RESULTS, Section.SETTINGS), picked)
        assertTrue(text.sections(Section.WORK) {}[0].current)
    }
}
