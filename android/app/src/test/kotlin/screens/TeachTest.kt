package ph.fslquest.app.screens

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ph.fslquest.app.features.teach.BestResult
import ph.fslquest.app.features.teach.CourseId
import ph.fslquest.app.features.teach.LessonResult
import ph.fslquest.app.features.teach.examNotes
import ph.fslquest.app.features.teach.itemLine
import ph.fslquest.app.features.teach.needsLook
import ph.fslquest.app.features.teach.resultMarks
import ph.fslquest.app.features.teach.Done
import ph.fslquest.app.features.teach.Due
import ph.fslquest.app.features.teach.PublicLesson
import ph.fslquest.app.features.teach.PickRow
import ph.fslquest.app.features.teach.PickSign
import ph.fslquest.app.features.teach.dateWords
import ph.fslquest.app.features.teach.ExamSign
import ph.fslquest.app.features.teach.ExamType
import ph.fslquest.app.features.teach.ItemStatus
import ph.fslquest.app.features.teach.When
import ph.fslquest.app.features.teach.cameraCount
import ph.fslquest.app.features.teach.examRow
import ph.fslquest.app.features.teach.itemMark
import ph.fslquest.app.features.teach.signCheckOff
import ph.fslquest.app.features.teach.whenWords
import ph.fslquest.app.features.teach.windowShort
import ph.fslquest.core.SignId
import ph.fslquest.app.features.teach.pickRow
import ph.fslquest.app.features.teach.selectAll
import ph.fslquest.app.features.teach.Section
import ph.fslquest.app.features.teach.TeachKind
import ph.fslquest.app.features.teach.TeachStatus
import ph.fslquest.app.features.teach.TeachWork
import ph.fslquest.app.features.teach.sections
import ph.fslquest.app.features.teach.workMark
import ph.fslquest.app.features.teach.workRow
import ph.fslquest.data.Text
import ph.fslquest.data.Lang
import ph.fslquest.data.TextKeys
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

    private fun ids(vararg v: String) = v.map(::SignId)
    private val hello = PickSign(SignId("sign-hello"), "Hello")
    private val book = PickSign(SignId("sign-book"), "Book")
    private val course = listOf(hello, PickSign(SignId("sign-morning"), "Good morning"), PickSign(SignId("sign-bye"), "Goodbye"))
    private val seven = ids("sign-afternoon", "sign-sorry", "sign-please", "sign-teacher", "sign-book", "sign-thanks", "sign-a")

    // A sign in the lesson builder's list, SCR-78 (FR-82), as the website's teach/main.test.ts: ticked or not; a sign
    // locked on the teacher's own map can still be picked and says so; once 8 are picked, the others are off.
    @Test
    fun `a picked sign is chosen and never off, even when the list is full`() {
        assertEquals(PickRow("Hello", chosen = true, off = false), text.pickRow(hello, ids("sign-hello"), full = true))
    }

    @Test
    fun `a sign not picked is off only when the list is full`() {
        assertEquals(PickRow("Book", chosen = false, off = false), text.pickRow(book, ids("sign-hello"), full = false))
        assertEquals(PickRow("Book", chosen = false, off = true), text.pickRow(book, ids("sign-hello"), full = true))
    }

    @Test
    fun `a pick is kept by ID, so a reworded sign is still the same pick`() {
        val one = PickSign(SignId("sign-a1"), "A")
        val two = PickSign(SignId("sign-a2"), "A")
        assertFalse(text.pickRow(one, ids("sign-a2"), full = false).chosen)
        assertTrue(text.pickRow(two, ids("sign-a2"), full = false).chosen)
        assertFalse(text.pickRow(one, ids("A"), full = false).chosen)
        assertEquals(PickRow("Kumusta", chosen = true, off = false), text.pickRow(PickSign(SignId("sign-hello"), "Kumusta"), ids("sign-hello"), full = false))
    }

    @Test
    fun `a sign locked on your map says so with the lock icon, and can still be picked`() {
        assertEquals(
            PickRow("Teacher", chosen = false, off = false, sub = Mark(R.drawable.ic_lock, "Locked on your map. You can still pick it.", Tone.LOCKED, "locked")),
            text.pickRow(PickSign(SignId("sign-teacher"), "Teacher", locked = true), emptyList(), full = false),
        )
    }

    @Test
    fun `an off sign never says You can still pick it`() {
        assertEquals(PickRow("Book", chosen = false, off = true), text.pickRow(book.copy(locked = true), ids("sign-hello"), full = true))
    }

    @Test
    fun `Select all picks the course's signs not yet picked, in list order, only as many as fit in 8`() {
        assertEquals(ids("sign-hello", "sign-bye"), selectAll(course, ids("sign-morning")))
        assertEquals(ids("sign-hello"), selectAll(course, seven))
        assertEquals(emptyList<SignId>(), selectAll(course, ids("sign-hello", "sign-morning", "sign-bye")))
    }

    @Test
    fun `Select all hands back sign IDs in list order and only as many as fit in 8`() {
        assertEquals(ids("sign-hello", "sign-morning", "sign-bye"), selectAll(course, ids("Hello")))
        assertEquals(ids("sign-hello", "sign-morning"), selectAll(course, seven.take(6)))
        assertEquals(emptyList<SignId>(), selectAll(course, seven + SignId("sign-z")))
    }

    // As the website's dateWords (text.test.ts): a date field's value in words under the field (AF-16).
    @Test
    fun `a date is said in words in the text language`() {
        assertEquals("Thu, Dec 10", text.dateWords("2026-12-10"))
        assertEquals("Sun, Jan 3", text.dateWords("2027-01-03"))
        assertEquals("Tue, Feb 29", text.dateWords("2028-02-29"))
        assertEquals("Wed, Dec 31", text.dateWords("1969-12-31"))
        assertEquals("Huw, Dis 10", text.inLang(Lang.FIL).dateWords("2026-12-10"))
        assertEquals("Dom, Ene 3", text.inLang(Lang.CEB).dateWords("2027-01-03"))
    }

    @Test
    fun `an empty or impossible date says nothing`() {
        for (bad in listOf("", "2026-02-30", "2026-13-01", "10/12/2026", "2026-1-5", "0050-01-01")) assertEquals(bad, "", text.dateWords(bad))
    }

    // The exam builder's signs and Sign Check, SCR-82 (FR-47, FR-91), as the website's teach/main.test.ts.
    private val examSigns = listOf(ExamSign(SignId("sign-a"), "A", camera = true), ExamSign(SignId("sign-j"), "J", camera = false), ExamSign(SignId("sign-z"), "Z", camera = false))

    @Test
    fun `a sign on the camera list is a plain row`() {
        assertEquals(PickRow("A", chosen = true, off = false), text.examRow(examSigns[0], ids("sign-a")))
    }

    @Test
    fun `a sign not on the camera list says so with the camera-off icon`() {
        assertEquals(
            PickRow("J", chosen = false, off = false, sub = Mark(R.drawable.ic_camera_off, "Not on the camera list. Watch & Pick and Match only.", Tone.PLAIN, "no-camera")),
            text.examRow(examSigns[1], emptyList()),
        )
    }

    @Test
    fun `Sign Check is off only when signs are picked and none of them is on the camera list`() {
        assertTrue(signCheckOff(examSigns, ids("sign-j", "sign-z")))
        assertFalse(signCheckOff(examSigns, ids("sign-a", "sign-j")))
        assertFalse(signCheckOff(examSigns, emptyList()))
        assertTrue("a word is not an ID", signCheckOff(examSigns, ids("A", "sign-j")))
    }

    @Test
    fun `names the question types`() {
        assertEquals(listOf("Watch & Pick", "Match", "Sign Check"), ExamType.entries.map { text.t(it.words) })
        assertEquals(listOf("watch-pick", "match", "sign-check"), ExamType.entries.map { it.mark })
    }

    @Test
    fun `counts the camera items, picked signs on the camera list, only while Sign Check is ticked`() {
        val all = ExamType.entries
        val picks = ids("sign-a", "sign-j")
        assertEquals("Camera items: 1, without camera: 1", text.cameraCount(examSigns, picks, all))
        assertEquals("Camera items: 0, without camera: 2", text.cameraCount(examSigns, picks, listOf(ExamType.WATCH_PICK)))
        assertEquals("Camera items: 0, without camera: 2", text.cameraCount(examSigns, ids("sign-j", "sign-z"), all))
    }

    @Test
    fun `a sign listed under two courses is still one pick, counted once by ID`() {
        val twice = examSigns + examSigns[0].copy(word = "A (Everyday)")
        assertEquals("Camera items: 1, without camera: 1", text.cameraCount(twice, ids("sign-a", "sign-j"), ExamType.entries))
        assertEquals("Camera items: 0, without camera: 2", text.cameraCount(twice, ids("A", "sign-j"), ExamType.entries))
        assertEquals(PickRow("A (Everyday)", chosen = true, off = false), text.examRow(twice.last(), ids("sign-a")))
    }

    // The recap before Publish, SCR-83, in Philippine time as the fields hold it (FR-93).
    @Test
    fun `says a date and time in words, the time on one line`() {
        val nb = ' '
        assertEquals("Thu, Dec 10, 9:00${nb}AM", text.whenWords(When("2026-12-10", "09:00")))
        assertEquals("Thu, Dec 10, 5:05${nb}PM", text.whenWords(When("2026-12-10", "17:05")))
        assertEquals("Thu, Dec 10, 12:30${nb}AM", text.whenWords(When("2026-12-10", "00:30")))
        assertEquals("Thu, Dec 10, 12:00${nb}PM", text.whenWords(When("2026-12-10", "12:00")))
        assertEquals("", text.whenWords(When("", "09:00")))
        assertEquals("", text.whenWords(When("2026-12-10", "")))
    }

    @Test
    fun `warns only when the open window is shorter than the time limit`() {
        val opens = When("2026-12-10", "09:00")
        val closes = When("2026-12-10", "17:00")
        assertFalse(windowShort("20", opens, closes))
        assertFalse(windowShort("480", opens, closes))
        assertTrue(windowShort("481", opens, closes))
        assertTrue(windowShort("20", opens, When("2026-12-10", "09:15")))
        assertFalse(windowShort("20", When("2026-12-09", "23:50"), When("2026-12-10", "00:10")))
    }

    // A camera item the teacher checks (SCR-89, SCR-90; FR-110, FR-111): an icon and words, a miss in the warm colour.
    @Test
    fun `a camera item's result is an icon and words`() {
        assertEquals(Mark(R.drawable.ic_flag, "Student says the camera was wrong", Tone.PLAIN, "flagged"), text.itemMark(ItemStatus.FLAGGED))
        assertEquals(Mark(R.drawable.ic_circle_dashed, text.t(TextKeys.mark_notpassed), Tone.MISS, "not-passed"), text.itemMark(ItemStatus.NOT_PASSED))
        assertEquals(Mark(R.drawable.ic_camera_off, text.t(TextKeys.s58_skipped), Tone.PLAIN, "skipped"), text.itemMark(ItemStatus.SKIPPED))
    }

    // The class's results, SCR-87 to SCR-89, as the website's teach/main.test.ts (FR-100, FR-104, FR-108, FR-110,
    // FR-111, NFR-26, NFR-42, NFR-43): each state is an icon and words, a result is items right, never a percent.
    @Test
    fun `a lesson result says its state with an icon and in words`() {
        for ((result, icon, words) in listOf(
            Triple(LessonResult.NOT_STARTED, R.drawable.ic_circle, "Not started"),
            Triple(LessonResult.IN_PROGRESS, R.drawable.ic_circle_dot, "In progress"),
            Triple(LessonResult.COMPLETED, R.drawable.ic_circle_check, "Completed"),
            Triple(LessonResult.MASTERED, R.drawable.ic_star, "Mastered"),
        )) {
            val mark = text.resultMarks(result).single()
            assertEquals("$result", icon, mark.icon)
            assertEquals("$result", words, mark.text)
            assertEquals("$result", result.mark, mark.status)
        }
        assertEquals("not-started", LessonResult.NOT_STARTED.mark)
    }

    @Test
    fun `an exam shows the best attempt as items right with the trophy, and marks the skipped camera items`() {
        assertEquals(
            listOf(Mark(R.drawable.ic_trophy, "8 of 10 right", Tone.PLAIN, "best"), Mark(R.drawable.ic_camera_off, "1 Skipped (camera)", Tone.PLAIN, "skipped")),
            text.resultMarks(BestResult(8, 10, skipped = 1)),
        )
        val marks = text.resultMarks(BestResult(9, 10))
        assertEquals(1, marks.size)
        assertFalse(marks[0].text.contains('%'))
    }

    @Test
    fun `a student needs a look when some work is not started or a camera item was skipped`() {
        assertTrue(needsLook(listOf(LessonResult.COMPLETED, LessonResult.NOT_STARTED)))
        assertTrue(needsLook(listOf(LessonResult.MASTERED, BestResult(7, 10, skipped = 1))))
        assertFalse(needsLook(listOf(LessonResult.IN_PROGRESS, BestResult(9, 10, skipped = 0), BestResult(9, 10))))
        assertFalse(needsLook(emptyList()))
    }

    @Test
    fun `an attempt with nothing to check says so`() {
        assertEquals(listOf(Mark(R.drawable.ic_circle_check, "Nothing to check", Tone.PLAIN, "none")), text.examNotes(skipped = 0, late = false, extra = 0))
    }

    @Test
    fun `notes a skipped camera item, a late attempt and an extra attempt in words, never by colour alone`() {
        assertEquals(
            listOf(
                Mark(R.drawable.ic_camera_off, "2 Skipped (camera)", Tone.PLAIN, "skipped"),
                Mark(R.drawable.ic_timer, "Received late", Tone.PLAIN, "late"),
                Mark(R.drawable.ic_info, "1 extra attempt, not counted", Tone.PLAIN, "extra"),
            ),
            text.examNotes(skipped = 2, late = true, extra = 1),
        )
    }

    @Test
    fun `names an exam's camera item by its number, a lesson's by its work`() {
        assertEquals("Alphabet Check 1 · item 4 · Sign Check: A", text.itemLine("Alphabet Check 1", null, 4, "A"))
        assertEquals("Colors · Sign Check: Red", text.itemLine("Colors", null, null, "Red"))
        assertEquals("Everyday FSL · Lesson 3 · Sign Check: Thank you", text.itemLine("", PublicLesson(CourseId.EVERYDAY, 3), null, "Thank you"))
    }
}
