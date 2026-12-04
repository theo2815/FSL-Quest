package ph.fslquest.app.features.teach

import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.Mark
import ph.fslquest.ui.R
import ph.fslquest.ui.ResultLine
import ph.fslquest.ui.RowAction
import ph.fslquest.ui.Sheet

/** A camera item of an attempt to decide on: its number, its sign, not passed or "Skipped (camera)" (FR-100, FR-111). */
data class AttemptItem(val n: Int, val sign: TextKey, val status: ItemStatus)

/** Whether an attempt counts: counted, the best of those counted, or extra and not counted (NFR-43), with its mark. */
enum class Counted(@DrawableRes val icon: Int, val words: TextKey) {
    COUNTED(R.drawable.ic_check, TextKeys.s88c_counted),
    BEST(R.drawable.ic_trophy, TextKeys.s88c_bestmark),
    NOT_COUNTED(R.drawable.ic_eye_off, TextKeys.s88c_notcounted);

    /** Its name for the checks, as the website's: `not-counted`. */
    val mark get() = name.lowercase().replace('_', '-')
}

/** An attempt from one of several devices: the device, when it started (as shown), its result, whether it counts. */
data class DeviceAttempt(val device: String, val started: String, val result: BestResult, val counted: Counted)

/**
 * One student's attempt, opened from SCR-88 (NFR-44); times are Philippine time, as shown. Either [One], or [Extra]:
 * the attempts that came from more than one device.
 */
sealed interface AttemptState {
    /** First and last name (FR-06). */
    val student: String
    val allowed: Int

    /**
     * @param n this attempt's number, of the attempts allowed (FR-94).
     * @param late started in time, reached the server after the close time: it still counts (NFR-42).
     */
    data class One(
        override val student: String,
        val n: Int,
        override val allowed: Int,
        val result: BestResult,
        val started: String,
        val ended: String,
        val received: String,
        val late: Boolean,
        val items: List<AttemptItem>,
    ) : AttemptState

    /** @param attempts in the order they started; the earliest allowed ones count, the best of those is the result. */
    data class Extra(override val student: String, val phones: Int, override val allowed: Int, val attempts: List<DeviceAttempt>) : AttemptState
}

/**
 * SCR-88 One attempt, a sheet over the exam results (F-43; FR-100, FR-104, FR-111, NFR-42 to NFR-44), the twin of the
 * website's AttemptSheet: the device's start and end times and the server's, "Received late" in words, and what to do
 * with each camera item; or the attempts from more than one device, each said counted, best or not counted, never by
 * colour alone. "Passed by teacher" opens SCR-90 ([onPass]); "Excuse" and "Allow a redo" only open their confirm (OS-2).
 * Each event gets the item's place in the list.
 */
@Composable
fun AttemptSheet(state: AttemptState, text: Text, onPass: (Int) -> Unit, onExcuse: (Int) -> Unit, onRedo: (Int) -> Unit, onDone: () -> Unit) {
    fun result(r: BestResult) = text.t(TextKeys.s57_res, Slots.n to r.right, Slots.total to r.total)
    val title = when (state) {
        is AttemptState.One -> text.t(TextKeys.s88b_title, Slots.name to state.student, Slots.n to state.n, Slots.total to state.allowed)
        is AttemptState.Extra -> text.t(TextKeys.s88c_title, Slots.name to state.student, Slots.n to state.attempts.size)
    }
    Sheet(open = true, title = title, onClose = onDone, actions = { Button(text.t(TextKeys.btn_done), onDone, autofocus = true) }) {
        when (state) {
            is AttemptState.One -> {
                ResultLine(result(state.result), small = true)
                Facts(listOf(
                    Fact(R.drawable.ic_smartphone, text.t(TextKeys.s88b_start, Slots.date to state.started)),
                    Fact(R.drawable.ic_smartphone, text.t(TextKeys.s88b_end, Slots.date to state.ended)),
                    Fact(R.drawable.ic_cloud_check, text.t(TextKeys.s88b_server, Slots.date to state.received)),
                ))
                if (state.late) InlineStatus(R.drawable.ic_timer, text.t(TextKeys.s88b_latewhy), status = TeachMark.LATE.mark)
                if (state.items.isNotEmpty()) {
                    Instruction(R.drawable.ic_camera_off, text.t(TextKeys.s88b_ins))
                    state.items.forEachIndexed { i, item ->
                        ListRow(
                            text.t(TextKeys.s58_i4, Slots.n to item.n, Slots.sign to text.t(item.sign)),
                            status = text.itemMark(item.status),
                            actions = if (item.status == ItemStatus.SKIPPED) listOf(
                                RowAction(text.t(TextKeys.s88b_excuse), R.drawable.ic_eye_off, note = text.t(TextKeys.s88b_excuse_why)) { onExcuse(i) },
                                RowAction(text.t(TextKeys.s88b_redo), R.drawable.ic_refresh_cw, note = text.t(TextKeys.s88b_redo_why)) { onRedo(i) },
                            ) else listOf(
                                RowAction(text.t(TextKeys.s61_tpass), R.drawable.ic_circle_check, note = text.t(TextKeys.s89_pass_why), kind = ButtonKind.SECOND) { onPass(i) },
                            ),
                        )
                    }
                }
            }
            is AttemptState.Extra -> {
                InlineStatus(R.drawable.ic_info, text.t(TextKeys.s88c_why, Slots.n to state.attempts.size, Slots.phones to state.phones, Slots.allowed to state.allowed), status = TeachMark.EXTRA.mark)
                Instruction(R.drawable.ic_info, text.t(TextKeys.s88c_ins))
                state.attempts.forEachIndexed { i, a ->
                    ListRow(
                        text.t(TextKeys.s88c_at1, Slots.n to i + 1, Slots.device to a.device, Slots.date to a.started, Slots.result to result(a.result)),
                        status = Mark(a.counted.icon, text.t(a.counted.words), status = a.counted.mark),
                    )
                }
            }
        }
    }
}
