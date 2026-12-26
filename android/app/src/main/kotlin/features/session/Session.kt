package ph.fslquest.app.features.session

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import ph.fslquest.app.LocalNumbers
import ph.fslquest.core.Numbers
import ph.fslquest.core.SignId
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CameraStep
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Exit
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.R
import ph.fslquest.ui.StepParts
import ph.fslquest.ui.TimeLeft
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

// What the lesson's screens share, the twin of the website's session/main.ts and SessionTop.svelte: the header. It is
// part of each screen's state, because a Challenge, a Final Quest, a practice set and an exam reuse these screens with
// another header (SCR-27, SCR-30, SCR-37, SCR-56, SCR-62).

/** A Challenge or a Final Quest run (SCR-27, SCR-30), a practice set (SCR-37, FR-69), an exam (SCR-56) or a redo of one
 *  exam item (SCR-62, FR-100). A lesson has none. */
enum class Run { CHALLENGE, FINAL, PRACTICE, EXAM, REDO }

/** The backup chip (SCR-41, FR-126): a guest's results stay on this phone; an account's are backed up. */
enum class Backup(val chip: ChipStatus, val words: TextKey) {
    ON_PHONE(ChipStatus.ON_PHONE, TextKeys.chip_onphone), BACKED_UP(ChipStatus.BACKED_UP, TextKeys.chip_backedup),
}

/** An exam's countdown (FR-98): the seconds left of its time limit. A sample holds a fixed value; a screen never reads the clock. */
data class Timer(val left: Int, val limit: Int)

/**
 * @param title the app's own name for the run, from the text files. Null when [typed] holds the name.
 * @param typed a name shown as it is: a teacher's title (FR-20), or a lesson's name from content; shown instead of [title].
 * @param part the lesson part now (FR-26): 0 Learn, 1 Quick Quiz, 2 Sign Check. Null: the parts are not shown.
 * @param offline the offline chip (FR-125).
 * @param cameraOff the "Camera off" chip, when a camera step cannot use the camera or the demo plays (FR-54).
 * @param noCamera this lesson, Challenge or Final Quest has no camera step; the camera list is empty (FR-48).
 */
data class Header(
    val title: TextKey? = null,
    val typed: String? = null,
    val part: Int? = null,
    val offline: Boolean = false,
    val cameraOff: Boolean = false,
    val run: Run? = null,
    val backup: Backup? = null,
    val timer: Timer? = null,
    val noCamera: Boolean = false,
)

/** The run could not be read from the phone, or its result not saved in full: try again, or leave. What was saved stays saved. */
data object StoreFailed : LessonView, ChallengeView, FinalQuestView, PracticeRunView, SignCheckLaterView

/** "Sign 2 of 5", "Question 4 of 5". */
data class Count(val n: Int, val total: Int)

/** The count line's words: a lesson's own ("Sign 2 of 5"), "Item 12 of 20" in a Challenge, a Final Quest or an exam,
 *  or a practice set's "Sign 2 of 5". */
fun countKey(header: Header, lesson: TextKey): TextKey =
    if (header.run == Run.PRACTICE) TextKeys.s37_count else if (header.run != null) TextKeys.fq_count else lesson

/** The count line, filled. */
fun Text.count(header: Header, lesson: TextKey, count: Count) = t(countKey(header, lesson), Slots.n to count.n, Slots.total to count.total)

/** No character from the start of an exam to the end of its timer, nor on a redo of an exam item (screens-class). */
fun withBao(header: Header) = header.run != Run.EXAM && header.run != Run.REDO

/** "Skip for now" in a run (the website's skipWords): its second line, and the note said before it. A Final Quest says
 *  first that a skip counts as not passed (FR-38); an exam's and a redo's skip is saved as Skipped (camera). */
fun skipKeys(run: Run?): Pair<TextKey?, TextKey?> = when (run) {
    Run.FINAL -> TextKeys.s30_skipsub to TextKeys.s30_note
    Run.EXAM -> TextKeys.s56_skipsub to null
    Run.REDO -> TextKeys.s62_skipsub to null
    else -> null to null
}

/** A camera step of a lesson screen: [CameraStep], so "Skip for now" is always under it, with the run's words. */
@Composable
internal fun SessionStep(
    header: Header,
    text: Text,
    onSkip: () -> Unit,
    main: Boolean = false,
    actions: (@Composable () -> Unit)? = null,
    row: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val (sub, note) = skipKeys(header.run)
    CameraStep(text.t(TextKeys.btn_skip), onSkip, sub = sub?.let { text.t(it) }, note = note?.let { text.t(it) }, main = main, actions = actions, row = row, content = content)
}

/** From the last minute of numbers.json the countdown is the last minute, said in words as well as by its own chip look (OS-22). */
fun lastMinute(left: Int, n: Numbers) = left <= n.limits.lastMinuteSeconds

/** The countdown chip: "12:40 left", or "Last minute: 0:58" (the numbers stay). */
internal fun Text.countdown(left: Int, n: Numbers): Pair<ChipStatus, String> {
    val time = "${left / 60}:${(left % 60).toString().padStart(2, '0')}"
    return if (lastMinute(left, n)) ChipStatus.LAST_MINUTE to t(TextKeys.s56_last, Slots.time to time)
    else ChipStatus.TIME_LEFT to t(TextKeys.s56_time, Slots.time to time)
}

/** The hand-in confirm's count of the items with no answer yet (OS-21). */
fun Text.handInLine(unanswered: Int, total: Int) =
    if (unanswered > 0) t(TextKeys.s56h_left, Slots.n to unanswered, Slots.total to total) else t(TextKeys.s56h_all)

/**
 * The top bar of every lesson screen: close, the lesson's name, the offline, backup and camera-off chips, and the lesson
 * parts (two when the lesson has no camera step). A Challenge, a Final Quest or a practice set names its own close button; practice has its mark. An exam
 * has no close button and shows its countdown, as words and a bar, always in view (FR-98); its way out is one steady
 * "Hand in now" under the bar ([onClose] opens the confirm, OS-21).
 */
@Composable
fun SessionTop(header: Header, text: Text, onClose: () -> Unit) {
    val run = header.run
    val close = when (run) {
        Run.CHALLENGE -> TextKeys.ch_close
        Run.FINAL -> TextKeys.fq_close
        Run.PRACTICE -> TextKeys.s37_close
        else -> TextKeys.lesson_close
    }
    val timer = header.timer?.let { text.countdown(it.left, LocalNumbers.current) }
    // TopBar shows the first two chips: Camera off is about this step, so offline or backup never pushes it out.
    val chips = listOfNotNull(
        timer,
        if (run == Run.PRACTICE) ChipStatus.PRACTICE to text.t(TextKeys.s37_mark) else null,
        if (header.cameraOff) ChipStatus.CAMERA_OFF to text.t(TextKeys.cam_off) else null,
        if (header.offline) ChipStatus.OFFLINE to text.t(TextKeys.chip_offline) else null,
        header.backup?.let { it.chip to text.t(it.words) },
    )
    TopBar(
        header.typed ?: header.title?.let { text.t(it) }.orEmpty(),
        exit = if (run == Run.EXAM) null else Exit(close = true, text.t(close), onClose),
        chips = chips,
        time = header.timer?.let { TimeLeft(it.left, it.limit, text.t(TextKeys.s56_timebar)) },
        content = when {
            run == Run.EXAM -> ({
                if (timer?.first == ChipStatus.LAST_MINUTE) InlineStatus(R.drawable.ic_timer, text.t(TextKeys.s56_lastline))
                Button(text.t(TextKeys.s56g_handin), onClose, kind = ButtonKind.QUIET, icon = R.drawable.ic_check)
            })
            header.part == null -> null
            else -> ({
                StepParts(
                    text.t(TextKeys.lesson_parts),
                    listOfNotNull(
                        text.t(TextKeys.part_learn) to R.drawable.ic_book_open,
                        text.t(TextKeys.part_quiz) to R.drawable.ic_list_checks,
                        if (header.noCamera) null else text.t(TextKeys.part_check) to R.drawable.ic_camera,
                    ),
                    now = header.part,
                    done = text.t(TextKeys.mark_completed),
                )
            })
        },
    )
}

/** A screen's heading in the display font, as the website's h2 and h3 of the lesson screens. */
@Composable
internal fun Heading(words: String, size: TextUnit) = BasicText(
    words,
    Modifier.semantics { heading() },
    style = LocalType.current.display.copy(fontSize = size, lineHeight = Tokens.leadingTight.em),
)

/** The sign asked for, big, as the website's `.word` line ("Sign: A"). */
@Composable
internal fun SignWord(words: String) =
    BasicText(words, style = LocalType.current.display.copy(fontSize = Tokens.text2xl, lineHeight = Tokens.leadingTight.em))

/** A sign's mark in signs in a row (SCR-27, FR-34): each sign is checked on its own. */
enum class RowMark(val icon: Int, val tone: Tone, val words: TextKey) {
    PASSED(R.drawable.ic_circle_check, Tone.RIGHT, TextKeys.mark_passed),
    NOW(R.drawable.ic_circle_dot, Tone.PLAIN, TextKeys.mark_now),
    UP_NEXT(R.drawable.ic_circle, Tone.PLAIN, TextKeys.mark_upnext),
}

/** A sign of the content: its ID, and its word in the text language, ready to show. */
data class SignRef(val id: SignId, val word: String)

/** One sign of a Challenge item of 2 or 3 signs in a row, in order (FR-34). */
data class RowSign(val sign: SignRef, val mark: RowMark)

/** The signs in a row, the twin of the website's SignRow: the signs in order, each with its own mark (an icon and words).
 *  Drawn on one screen only (SCR-27), so it stays in this feature, made of `:ui` pieces only; a feature draws no edge,
 *  so the sign checked now is said by its mark alone (the website also gives it the main colour's edge). */
@Composable
internal fun SignRow(row: List<RowSign>, text: Text) {
    val chain = text.t(TextKeys.s27_chain, Slots.n to row.size)
    Column(Modifier.fillMaxWidth().semantics { contentDescription = chain; isTraversalGroup = true }, Arrangement.spacedBy(Tokens.space2)) {
        for (item in row) {
            FlowRow(
                Modifier.fillMaxWidth(),
                Arrangement.SpaceBetween,
                Arrangement.spacedBy(Tokens.space1),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                SignWord(item.sign.word)
                InlineStatus(item.mark.icon, text.t(item.mark.words), tone = item.mark.tone)
            }
        }
    }
}
