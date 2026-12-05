package ph.fslquest.app.features.teach

import androidx.annotation.DrawableRes
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.em
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import ph.fslquest.core.SignId
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Mark
import ph.fslquest.ui.NavItem
import ph.fslquest.ui.R
import ph.fslquest.ui.RowAction
import ph.fslquest.ui.TableBar
import ph.fslquest.ui.TableCell
import ph.fslquest.ui.TableRow
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

// What the teacher's class screens share, the twin of the website's teach/main.ts: a piece of class work's row and
// state, an assigned public lesson's name, the class's section links and the main tabs.

/** The 4 public courses (FR-22). Named here too: a feature never names another feature. */
enum class CourseId(val title: TextKey) {
    ALPHABET(TextKeys.course_alphabet),
    EVERYDAY(TextKeys.course_everyday),
    SCHOOL(TextKeys.course_school),
    HEALTH(TextKeys.course_health),
}

/** A sign: its ID (NFR-49) and its meaning, already in the text language. Named here too: a feature never names another feature. */
data class SignRef(val id: SignId, val word: String)

/**
 * A sign of the app's list in the lesson builder (FR-82): its ID, its meaning in the text language, and whether it is not
 * yet unlocked on the teacher's own map (it can still be picked).
 */
data class PickSign(val id: SignId, val word: String, val locked: Boolean = false)

/** A sign's row, handed to ChoiceRow. */
data class PickRow(val label: String, val chosen: Boolean, val off: Boolean, val sub: Mark? = null)

/**
 * A sign's row: ticked or not; off once 8 are picked ([full]) and it is not one of them (a line at the top says why); a
 * locked sign that can be picked says so.
 */
fun Text.pickRow(sign: PickSign, picked: List<SignId>, full: Boolean): PickRow {
    val chosen = sign.id in picked
    val off = full && !chosen
    val sub = if (sign.locked && !off) Mark(R.drawable.ic_lock, t(TextKeys.s78_locked), Tone.LOCKED, Tone.LOCKED.mark) else null
    return PickRow(sign.word, chosen, off, sub)
}

/** A course's "Select all" (SCR-78): its signs not yet picked, in list order, only as many as still fit in the 8. */
fun selectAll(signs: List<PickSign>, picked: List<SignId>): List<SignId> =
    signs.map { it.id }.filter { it !in picked }.take(maxOf(0, 8 - picked.size))

private val WEEKDAYS = listOf(TextKeys.date_wd0, TextKeys.date_wd1, TextKeys.date_wd2, TextKeys.date_wd3, TextKeys.date_wd4, TextKeys.date_wd5, TextKeys.date_wd6)
private val MONTHS = listOf(
    TextKeys.date_m1, TextKeys.date_m2, TextKeys.date_m3, TextKeys.date_m4, TextKeys.date_m5, TextKeys.date_m6,
    TextKeys.date_m7, TextKeys.date_m8, TextKeys.date_m9, TextKeys.date_m10, TextKeys.date_m11, TextKeys.date_m12,
)

/**
 * A date field's value (YYYY-MM-DD) in words, "Thu, Dec 10", shown under the field (AF-16), as the website's dateWords.
 * Empty or impossible: "". Only the date itself is read, never the clock.
 */
fun Text.dateWords(value: String): String {
    // ISO_LOCAL_DATE is strict: two-digit month and day, a real day of that month.
    val date = runCatching { LocalDate.parse(value) }.getOrNull()?.takeIf { it.year >= 1000 } ?: return ""
    return t(TextKeys.date_words, Slots.wd to t(WEEKDAYS[date.dayOfWeek.value % 7]), Slots.m to t(MONTHS[date.monthValue - 1]), Slots.d to date.dayOfMonth)
}

/** The state names the checks read on the exam builder, the teacher's sheets and the results, as the website's: `no-camera`. */
enum class TeachMark {
    NONE, NO_CAMERA, OPEN, WINDOW_SHORT, HIDDEN, EMPTY, BEST, LATE, EXTRA;

    val mark get() = name.lowercase().replace('_', '-')
}

/** A sign of the app's list in the exam builder (FR-91): its ID, its meaning, and whether it is on the camera list (FR-47). */
data class ExamSign(val id: SignId, val word: String, val camera: Boolean)

/** A sign's row: ticked or not; a sign not on the camera list says so (Watch & Pick and Match only). */
fun Text.examRow(sign: ExamSign, picked: List<SignId>) = PickRow(
    sign.word, sign.id in picked, off = false,
    sub = if (sign.camera) null else Mark(R.drawable.ic_camera_off, t(TextKeys.s82_oncam), Tone.PLAIN, TeachMark.NO_CAMERA.mark),
)

/** Sign Check is off when signs are picked and none of them is on the camera list (FR-91); the screen says why. */
fun signCheckOff(signs: List<ExamSign>, picked: List<SignId>) = picked.isNotEmpty() && signs.none { it.camera && it.id in picked }

/** The question types of an exam (FR-91). */
enum class ExamType(val words: TextKey) {
    WATCH_PICK(TextKeys.s82_wp),
    MATCH(TextKeys.s82_match),
    SIGN_CHECK(TextKeys.s82_sc);

    /** Its name for the checks, as the website's: `watch-pick`. */
    val mark get() = name.lowercase().replace('_', '-')
}

/** The tray's count of camera items: the picked signs on the camera list, while Sign Check is ticked (FR-47). */
fun Text.cameraCount(signs: List<ExamSign>, picked: List<SignId>, types: List<ExamType>): String {
    val cam = if (ExamType.SIGN_CHECK in types) picked.count { id -> signs.any { it.camera && it.id == id } } else 0
    return t(TextKeys.s82_cam, Slots.cam to cam, Slots.off to picked.size - cam)
}

/** A date and a time as the fields hold them (YYYY-MM-DD, HH:MM), in Philippine time (FR-93). */
data class When(val date: String, val time: String)

/**
 * A date and time in words, "Thu, Dec 10, 9:00 AM" (FR-93), with a no-break space before AM or PM so the time stays on
 * one line. AM and PM are English in every text language, as on the website; java.time writes them. Empty: "".
 */
fun Text.whenWords(at: When): String {
    val time = runCatching { LocalTime.parse(at.time) }.getOrNull()
    val date = dateWords(at.date)
    if (time == null || date.isEmpty()) return ""
    val clock = time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.US)).map { if (it.isWhitespace()) ' ' else it }
    return "$date, ${clock.joinToString("")}"
}

/** The exam is open for less time than its time limit. Both times are Philippine time, so no zone is needed. */
fun windowShort(limit: String, opens: When, closes: When): Boolean {
    fun at(w: When) = runCatching { LocalDate.parse(w.date).atTime(LocalTime.parse(w.time)) }.getOrNull()
    val from = at(opens) ?: return false
    val to = at(closes) ?: return false
    return Duration.between(from, to).toMinutes() < (limit.toLongOrNull() ?: 0)
}

/** A camera item the teacher checks: flagged "camera was wrong" (FR-110), not passed, or skipped (FR-111). */
enum class ItemStatus(@DrawableRes val icon: Int, val words: TextKey, val tone: Tone) {
    FLAGGED(R.drawable.ic_flag, TextKeys.s89_flagged, Tone.PLAIN),
    NOT_PASSED(R.drawable.ic_circle_dashed, TextKeys.mark_notpassed, Tone.MISS),
    SKIPPED(R.drawable.ic_camera_off, TextKeys.s58_skipped, Tone.PLAIN);

    /** Its name for the checks, as the website's: `not-passed`. */
    val mark get() = name.lowercase().replace('_', '-')
}

/** A camera item's result: an icon and words (NFR-26), a miss in the warm colour. */
fun Text.itemMark(status: ItemStatus) = Mark(status.icon, t(status.words), status.tone, status.mark)

/**
 * A camera item by its work and sign; an exam's ([n], its number) also by its number: "Alphabet Check 1 · item 4 ·
 * Sign Check: A". The work is its title as typed, or [lesson], an assigned public lesson.
 */
fun Text.itemLine(title: String, lesson: PublicLesson?, n: Int?, sign: String): String {
    val work = workTitle(title, lesson)
    return if (n == null) t(TextKeys.s90_item, Slots.work to work, Slots.sign to sign)
    else t(TextKeys.s89_e4, Slots.work to work, Slots.n to n, Slots.sign to sign)
}

/** A student's result on one piece of class work (FR-108): a lesson's state, or an exam's best attempt. Never a percent. */
sealed interface WorkResult

/** A class lesson's or an assigned lesson's state, with its mark. */
enum class LessonResult(@DrawableRes val icon: Int, val words: TextKey, val tone: Tone) : WorkResult {
    NOT_STARTED(R.drawable.ic_circle, TextKeys.mark_notstarted, Tone.PLAIN),
    IN_PROGRESS(R.drawable.ic_circle_dot, TextKeys.mark_inprogress, Tone.PLAIN),
    COMPLETED(R.drawable.ic_circle_check, TextKeys.mark_completed, Tone.RIGHT),
    MASTERED(R.drawable.ic_star, TextKeys.mark_mastered, Tone.RIGHT);

    /** Its name for the checks, as the website's: `not-started`. */
    val mark get() = name.lowercase().replace('_', '-')
}

/** An exam's best counted attempt as items right, with the camera items skipped in it (FR-99, FR-100, FR-104). */
data class BestResult(val right: Int, val total: Int, val skipped: Int = 0) : WorkResult

private fun Text.skippedMark(n: Int) = Mark(R.drawable.ic_camera_off, t(TextKeys.s87_skip1, Slots.n to n), Tone.PLAIN, ItemStatus.SKIPPED.mark)

/**
 * A result cell of the class progress (SCR-87): an icon and words for each state, skipped camera items marked. A score
 * takes the trophy, never the star, which means Mastered and lesson stars (AF-14, AF-43).
 */
fun Text.resultMarks(result: WorkResult): List<Mark> = when (result) {
    is LessonResult -> listOf(Mark(result.icon, t(result.words), result.tone, result.mark))
    is BestResult -> listOfNotNull(
        Mark(R.drawable.ic_trophy, t(TextKeys.s57_res, Slots.n to result.right, Slots.total to result.total), Tone.PLAIN, TeachMark.BEST.mark),
        result.skipped.takeIf { it > 0 }?.let { skippedMark(it) },
    )
}

/** A student the teacher follows up on the class progress (SCR-87, AF-43): some work not started, or a camera item skipped. */
fun needsLook(results: List<WorkResult>) = results.any { it == LessonResult.NOT_STARTED || (it is BestResult && it.skipped > 0) }

/** What an exam's results note for one student (SCR-88): skipped camera items, a late attempt (NFR-42), extra attempts (NFR-43). */
fun Text.examNotes(skipped: Int, late: Boolean, extra: Int): List<Mark> {
    val notes = listOfNotNull(
        skipped.takeIf { it > 0 }?.let { skippedMark(it) },
        if (late) Mark(R.drawable.ic_timer, t(TextKeys.s88_late), Tone.PLAIN, TeachMark.LATE.mark) else null,
        extra.takeIf { it > 0 }?.let { Mark(R.drawable.ic_info, t(TextKeys.s88_extra, Slots.n to it), Tone.PLAIN, TeachMark.EXTRA.mark) },
    )
    return notes.ifEmpty { listOf(Mark(R.drawable.ic_circle_check, t(TextKeys.s88_nonotes), Tone.PLAIN, TeachMark.NONE.mark)) }
}

/** An assigned public lesson: its course and its number (FR-89). */
data class PublicLesson(val course: CourseId, val n: Int)

/** "3 of 5 students done": counted in students, never a percent (FR-108). */
data class Done(val n: Int, val total: Int)

/** Due within the next days, or past its due date: handed in, since a feature never reads the clock. Overdue is warm. */
enum class Due(val words: TextKey, val tone: Tone) {
    DUE_SOON(TextKeys.s73_soon, Tone.PLAIN),
    OVERDUE(TextKeys.s73_late, Tone.MISS);

    /** Its name for the checks, as the website's: `due-soon`. */
    val mark get() = name.lowercase().replace('_', '-')
}

/** A class lesson, an assigned public lesson or an exam (FR-81), with the words of its type. */
enum class TeachKind(val words: TextKey) {
    LESSON(TextKeys.s73_t_lesson),
    ASSIGNED(TextKeys.s73_t_assigned),
    EXAM(TextKeys.s73_t_exam),
}

/** A piece of work's state as its teacher sees it (FR-86, FR-89), with its mark. */
enum class TeachStatus(@DrawableRes val icon: Int, val words: TextKey, val tone: Tone) {
    PUBLISHED(R.drawable.ic_eye, TextKeys.s73_st_pub, Tone.PLAIN),
    DRAFT(R.drawable.ic_pencil, TextKeys.s73b_l2_st, Tone.PLAIN),
    ASSIGNED(R.drawable.ic_eye, TextKeys.s73_st_asg, Tone.PLAIN),
    NOT_OPEN(R.drawable.ic_lock, TextKeys.s53_notopen, Tone.LOCKED);

    /** Its name for the checks, as the website's: `not-open`. */
    val mark get() = name.lowercase().replace('_', '-')
}

/**
 * A piece of class work as its teacher sees it (FR-81, FR-86, FR-89): a class lesson, published or a draft; an
 * assigned public lesson, by its course and number ([lesson]); an exam, with its open time.
 * @param title as the teacher typed it (FR-20).
 * @param date the due date, or an exam's open time, as it is shown; none: no due date. A sample value until S2.
 * @param done how many students are done; none before anyone can do it.
 */
data class TeachWork(
    val kind: TeachKind,
    val status: TeachStatus,
    val title: String = "",
    val lesson: PublicLesson? = null,
    val date: String? = null,
    val done: Done? = null,
    val due: Due? = null,
)

/** The work's name: as typed, or "Everyday FSL · Lesson 3" for an assigned public lesson. */
fun Text.workTitle(work: TeachWork): String = workTitle(work.title, work.lesson)

/** What names a piece of class work: its title as typed (FR-20), or [lesson], an assigned public lesson. */
data class WorkName(val title: String = "", val lesson: PublicLesson? = null)

/** A work's name from its title as typed, or the assigned public lesson's course and number. */
fun Text.workTitle(title: String, lesson: PublicLesson?): String =
    lesson?.let { t(TextKeys.s53_a1, Slots.course to t(it.course.title), Slots.n to it.n) } ?: title

/** The work's state: an icon and words (NFR-26). */
fun Text.workMark(status: TeachStatus) = Mark(status.icon, t(status.words), status.tone, status.mark)

/**
 * The work as a row of the class page's table (SCR-73, AF-41): its title, type, date, state with a due-soon or overdue
 * mark, how many students are done as words and a bar, counted in students, never a percent (FR-108), and "Open", to
 * its builder or its results. The website gives "Open" a column of its own; here it sits under the bar, as the Table
 * gallery shows, since a sixth column broke its word in two at 1024 dp.
 */
fun Text.workRow(work: TeachWork, onOpen: () -> Unit): TableRow {
    val title = workTitle(work)
    val date = when {
        work.kind == TeachKind.EXAM && work.date != null -> t(TextKeys.s73_d_opens, Slots.date to work.date)
        work.date != null -> t(TextKeys.s73_d_due, Slots.date to work.date)
        else -> t(TextKeys.s73_d_none)
    }
    // A due mark only on work students can see that has a due date, so it never contradicts "No due date" or a draft.
    val due = work.due?.takeIf { work.date != null && work.status != TeachStatus.DRAFT }?.let { Mark(R.drawable.ic_timer, t(it.words), it.tone, it.mark) }
    val done = work.done?.takeIf { it.total > 0 } // no bar before anyone joins
    val open = t(TextKeys.s88_open)
    return TableRow(title, listOf(
        TableCell(t(work.kind.words)),
        TableCell(date),
        TableCell(marks = listOfNotNull(workMark(work.status), due)),
        TableCell(
            bar = done?.let { TableBar(it.n, it.total, t(TextKeys.s73_done, Slots.n to it.n, Slots.total to it.total)) },
            // Every row's "Open" has the same words, so TalkBack also hears the work's name.
            actions = listOf(RowAction(open, R.drawable.ic_arrow_right, name = "$open, $title", onClick = onOpen)),
        ),
    ))
}

/** The class's sections: Work, Students, Results, Class settings. */
enum class Section(val words: TextKey, @DrawableRes val icon: Int) {
    WORK(TextKeys.s73_work, R.drawable.ic_book_open),
    STUDENTS(TextKeys.s73_students, R.drawable.ic_users),
    RESULTS(TextKeys.s73_results, R.drawable.ic_clipboard_list),
    SETTINGS(TextKeys.s73_clsettings, R.drawable.ic_settings),
}

/** The section links. The current one opens nothing. */
fun Text.sections(current: Section, onSelect: (Section) -> Unit): List<NavItem> = Section.entries.map {
    if (it == current) NavItem(t(it.words), it.icon, current = true) else NavItem(t(it.words), it.icon, onSelect = { onSelect(it) })
}

/** The main tabs on a class page, with Home as this page (a class is reached from Home). */
fun Text.tabs(onPractice: () -> Unit, onProgress: () -> Unit, onSettings: () -> Unit) = listOf(
    NavItem(t(TextKeys.nav_home), R.drawable.ic_house, current = true),
    NavItem(t(TextKeys.nav_practice), R.drawable.ic_rotate_ccw, onSelect = onPractice),
    NavItem(t(TextKeys.nav_progress), R.drawable.ic_trophy, onSelect = onProgress),
    NavItem(t(TextKeys.nav_settings), R.drawable.ic_settings, onSelect = onSettings),
)

/** A card's heading in the display font, as the website's h2. */
@Composable
internal fun Title(words: String) = BasicText(
    words,
    Modifier.semantics { heading() },
    style = LocalType.current.display.copy(fontSize = Tokens.text2xl, lineHeight = Tokens.leadingTight.em),
)
