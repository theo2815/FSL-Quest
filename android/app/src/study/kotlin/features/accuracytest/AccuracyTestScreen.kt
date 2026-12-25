package ph.fslquest.app.features.accuracytest

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import ph.fslquest.core.Counts
import ph.fslquest.core.Intent
import ph.fslquest.core.Outcome
import ph.fslquest.core.SignId
import ph.fslquest.core.TallyLine
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChoiceRow
import ph.fslquest.ui.ErrorState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.Tokens

enum class View { IDLE, TRYING, RESULT, PROBLEM }

data class SignChoice(val id: SignId, val label: String, val chosen: Boolean)

/**
 * @param savedName the file name of the last save.
 * @param failed the counts could not be read or written; they are as they were.
 * @param tooDark the room is too dark to see a hand, while a try runs (FR-51).
 */
data class AccuracyTestState(
    val view: View,
    val signs: List<SignChoice>,
    val intent: Intent,
    val outcome: Outcome? = null,
    val lines: List<TallyLine> = emptyList(),
    val savedName: String? = null,
    val failed: Boolean = false,
    val tooDark: Boolean = false,
)

class AccuracyTestEvents(
    val onBack: () -> Unit,
    val onPickSign: (SignId) -> Unit,
    val onIntent: (Intent) -> Unit,
    val onTry: () -> Unit,
    val onSave: () -> Unit,
    val onClear: () -> Unit,
)

private val MARK_WORDS = mapOf(Intent.CORRECT to TextKeys.s43_intent_correct, Intent.WRONG to TextKeys.s43_intent_wrong)

private class Out(val icon: Int, val words: TextKey, val tone: Tone = Tone.PLAIN)

private val OUT = mapOf(
    Outcome.MATCHED to Out(R.drawable.ic_circle_check, TextKeys.s43_out_matched, Tone.RIGHT),
    Outcome.NOT_MATCHED to Out(R.drawable.ic_x, TextKeys.s43_out_notMatched, Tone.MISS),
    Outcome.CANT_SEE to Out(R.drawable.ic_eye_off, TextKeys.s43_out_cantSee),
)

/**
 * SCR-43 Test mode (S3-30; F-51, FR-129), the twin of the website's AccuracyTestScreen: a plain tool page of the study
 * build. The owner picks a sign and a mark, runs one try, and sees the counts per sign. Counts only, never a rate.
 */
@Composable
fun AccuracyTestScreen(state: AccuracyTestState, text: Text, events: AccuracyTestEvents) {
    val choosing = state.view == View.IDLE || state.view == View.RESULT
    val back = text.t(TextKeys.btn_back)

    fun count(mark: Intent, c: Counts): String {
        val words = text.t(TextKeys.s43_count, Slots.matched to c.matched, Slots.notMatched to c.notMatched, Slots.cantSee to c.cantSee)
        return "${text.t(MARK_WORDS.getValue(mark))}: $words"
    }

    AppFrame(top = { TopBar(text.t(TextKeys.s43_title), exit = Exit(close = true, back, events.onBack)) }) {
        // One column, held to a reading width on a wide screen, as Settings.
        Column(Modifier.widthIn(max = Tokens.bpTablet), Arrangement.spacedBy(Tokens.space4)) {
            InlineStatus(R.drawable.ic_shield_check, text.t(TextKeys.s43_note))
            if (state.view == View.PROBLEM) {
                Instruction(R.drawable.ic_arrow_left, text.t(TextKeys.s43_problem_ins))
                ErrorState(text.t(TextKeys.s43_title), text.t(TextKeys.s43_problem), icon = R.drawable.ic_camera_off) {
                    ActionRow { Button(back, events.onBack, kind = ButtonKind.SECOND, icon = R.drawable.ic_arrow_left) }
                }
            } else {
                Instruction(R.drawable.ic_camera, text.t(if (state.view == View.TRYING) TextKeys.s43_trying else TextKeys.s43_ins))
                // No camera view here, so the dark room's message is a line of the page.
                if (state.tooDark) InlineStatus(R.drawable.ic_eye_off, text.t(TextKeys.cam_dark), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Group(text.t(TextKeys.s43_sign), R.drawable.ic_type) {
                    for (sign in state.signs) ChoiceRow(sign.label, sign.chosen, { events.onPickSign(sign.id) }, off = !choosing)
                }
                Group(text.t(TextKeys.s43_intent), R.drawable.ic_flag) {
                    for ((mark, words) in MARK_WORDS) ChoiceRow(text.t(words), state.intent == mark, { events.onIntent(mark) }, off = !choosing)
                }
                ActionRow {
                    Button(text.t(TextKeys.s43_try), events.onTry, kind = ButtonKind.GO, icon = R.drawable.ic_camera, off = !choosing || state.signs.isEmpty())
                }
                val out = state.outcome?.let(OUT::getValue)
                if (state.view == View.RESULT && out != null) InlineStatus(out.icon, text.t(out.words), tone = out.tone)
            }
            Group(text.t(TextKeys.s43_tally), R.drawable.ic_list_checks) {
                for (line in state.lines) {
                    ListRow(
                        state.signs.find { it.id.v == line.sign }?.label ?: line.sign,
                        notes = listOf(count(Intent.CORRECT, line.correct), count(Intent.WRONG, line.wrong)), flat = true,
                    )
                }
                if (state.lines.isEmpty()) InlineStatus(R.drawable.ic_circle_dashed, text.t(TextKeys.s43_empty))
                ActionRow(fit = true) {
                    Button(text.t(TextKeys.s43_save), events.onSave, kind = ButtonKind.SECOND, icon = R.drawable.ic_download)
                    Button(text.t(TextKeys.s43_clear), events.onClear, kind = ButtonKind.WARN, icon = R.drawable.ic_trash)
                }
                if (state.failed) InlineStatus(R.drawable.ic_triangle_exclamation_point, text.t(TextKeys.err_generic), tone = Tone.MISS)
                else if (state.savedName != null) {
                    InlineStatus(R.drawable.ic_circle_check, text.t(TextKeys.s43_saved, Slots.name to state.savedName), tone = Tone.RIGHT)
                }
            }
        }
    }
}
