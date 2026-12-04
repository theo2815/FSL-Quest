package ph.fslquest.app.features.classes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.em
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Mark
import ph.fslquest.ui.NavItem
import ph.fslquest.ui.R
import ph.fslquest.ui.RowAction
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

// What the class screens share, the twin of the website's classes/main.ts: the names of an assigned public lesson, the
// line and the mark under a piece of class work, the class's section links and the main tabs.

/** The 4 public courses (FR-22). Named here too: a feature never names another feature. */
enum class CourseId(val title: TextKey) {
    ALPHABET(TextKeys.course_alphabet),
    EVERYDAY(TextKeys.course_everyday),
    SCHOOL(TextKeys.course_school),
    HEALTH(TextKeys.course_health),
}

/** An assigned public lesson: its course and its number (FR-89, FR-90). */
data class PublicLesson(val course: CourseId, val n: Int)

/** "Everyday FSL · Lesson 3". */
fun Text.publicLesson(course: CourseId, n: Int): String = t(TextKeys.s53_a1, Slots.course to t(course.title), Slots.n to n)

/** A class lesson, an assigned public lesson or an exam (FR-81), with the icon of its row. */
enum class WorkKind(@DrawableRes val icon: Int) {
    LESSON(R.drawable.ic_book_open),
    ASSIGNED(R.drawable.ic_tree_palm),
    EXAM(R.drawable.ic_list_checks),
}

/** The state of a piece of class work on the class page (FR-81, FR-85), with its mark. */
enum class WorkStatus(@DrawableRes val icon: Int, val words: TextKey, val tone: Tone) {
    NOT_STARTED(R.drawable.ic_circle, TextKeys.mark_notstarted, Tone.PLAIN),
    NOT_OPEN(R.drawable.ic_lock, TextKeys.s53_notopen, Tone.LOCKED),
    // A passed due date is said in words, warm, and the work can still be done (suggested in the mockup).
    LATE(R.drawable.ic_triangle_exclamation_point, TextKeys.s53_late, Tone.MISS),
    COMPLETED(R.drawable.ic_circle_check, TextKeys.mark_completed, Tone.RIGHT);

    /** Its name for the checks, as the website's: `not-started`. */
    val mark get() = name.lowercase().replace('_', '-')
}

/** The kind and the date in one line: "Class lesson · due Dec 5", "Exam · opens Dec 8, 9:00 AM". */
fun Text.workLine(kind: WorkKind, status: WorkStatus, date: String): String = t(
    when {
        kind == WorkKind.EXAM -> TextKeys.s53_e1_meta
        kind == WorkKind.ASSIGNED -> TextKeys.s53_a1_meta
        status == WorkStatus.COMPLETED -> TextKeys.s53_l0_meta
        status == WorkStatus.LATE -> TextKeys.s53_l2_meta
        else -> TextKeys.s53_l1_meta
    },
    Slots.date to date,
)

/** The work's state: an icon and words (NFR-26). */
fun Text.workMark(status: WorkStatus) = Mark(status.icon, t(status.words), status.tone, status.mark)

/** "7 of 10 right", "Attempt 1 of 2". */
data class Count(val n: Int, val total: Int)

/** An exam item's kind, with the line that names it. */
enum class ItemKind(val words: TextKey) {
    WATCH_PICK(TextKeys.s58_i1), MATCH(TextKeys.s58_i2), SIGN_CHECK(TextKeys.s58_i4),
}

/** An exam item's result (FR-102): MISS is a quiz item answered wrong, with its right answer; NOT_PASSED a camera item
 *  missed 3 times (FR-101). */
enum class ItemResult(@DrawableRes val icon: Int, val tone: Tone, val words: TextKey) {
    RIGHT(R.drawable.ic_circle_check, Tone.RIGHT, TextKeys.mark_right),
    MISS(R.drawable.ic_x, Tone.MISS, TextKeys.s13_miss),
    NOT_PASSED(R.drawable.ic_x, Tone.MISS, TextKeys.mark_notpassed),
    SKIPPED(R.drawable.ic_skip_forward, Tone.PLAIN, TextKeys.s58_skipped);

    /** Its name for the checks, as the website's: `not-passed`. */
    val mark get() = name.lowercase().replace('_', '-')
}

/** One item of an exam, as the review shows it (FR-102). With [to], a run of items with the same result.
 *  @param sign a Sign Check item's sign. @param answer a missed quiz item's right answer. */
data class ExamItem(
    val n: Int,
    val kind: ItemKind = ItemKind.WATCH_PICK,
    val result: ItemResult,
    val sign: TextKey? = null,
    val answer: TextKey? = null,
    val to: Int? = null,
)

/** An item's row: its name, its result as an icon and words, and whether "Report a camera miss" shows on it. */
data class ExamRow(val title: String, val mark: Mark, val flag: Boolean)

/** The website's examRow: only a missed or skipped camera item can be flagged (FR-110). */
fun Text.examRow(item: ExamItem): ExamRow {
    val r = item.result
    return ExamRow(
        if (item.to != null) t(TextKeys.s58_more, Slots.from to item.n, Slots.to to item.to)
        else t(item.kind.words, Slots.n to item.n, Slots.sign to (item.sign?.let { t(it) } ?: "")),
        Mark(r.icon, t(r.words, Slots.answer to (item.answer?.let { t(it) } ?: "")), r.tone, r.mark),
        item.kind == ItemKind.SIGN_CHECK && (r == ItemResult.NOT_PASSED || r == ItemResult.SKIPPED),
    )
}

/** "Report a camera miss" on an item's row (SCR-60). Every flagged row has the same words, so TalkBack also hears the
 *  item's name after them. */
fun Text.flagAction(row: ExamRow, onClick: () -> Unit): RowAction {
    val label = t(TextKeys.s57_flag)
    return RowAction(label, R.drawable.ic_flag, name = "${label}: ${row.title}", onClick = onClick)
}

/** The class's sections (SCR-53, SCR-59, SCR-61). */
enum class Section(val words: TextKey, @DrawableRes val icon: Int) {
    WORK(TextKeys.s53_work, R.drawable.ic_book_open),
    BOARD(TextKeys.s53_board, R.drawable.ic_trophy),
    RESULTS(TextKeys.s53_results, R.drawable.ic_clipboard_list),
}

/** The section links: the leaderboard only while the teacher leaves it on (FR-107). The current one opens nothing. */
fun Text.sections(current: Section, board: Boolean, onSelect: (Section) -> Unit): List<NavItem> =
    Section.entries.filter { board || it != Section.BOARD }.map {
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

/** A smaller heading in the body font, as the website's h3. */
@Composable
internal fun Subtitle(words: String) = BasicText(
    words,
    Modifier.semantics { heading() },
    style = LocalType.current.body.copy(fontSize = Tokens.textLg, fontWeight = Tokens.weightStrong, lineHeight = Tokens.leadingTight.em),
)
