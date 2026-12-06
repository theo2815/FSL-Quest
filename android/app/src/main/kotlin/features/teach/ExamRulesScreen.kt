package ph.fslquest.app.features.teach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.data.dateWords
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.Field
import ph.fslquest.ui.FieldKind
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet
import ph.fslquest.ui.Switch
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * NEW: before it is published. CLOSE_BEFORE_OPEN: the close time is before the open time, said at the close date (FR-93,
 * NFR-33). OFFLINE: publishing needs internet, and what was set stays (FR-125). OPEN: after the open time; the signs,
 * the question types and the time limit are locked (FR-103).
 */
enum class RulesStatus { NEW, CLOSE_BEFORE_OPEN, OFFLINE, OPEN }

/** What the teacher set, handed over with Publish and Save changes; the numbers as the number fields hold them. */
data class ExamRules(val limit: String, val opens: When, val closes: When, val attempts: String, val shuffle: Boolean)

/**
 * @param limit the time limit in minutes (FR-92).
 * @param attempts for each student; the best counts (FR-94, FR-104).
 * @param shuffle each student gets the questions in another order (FR-95).
 * @param title the exam's name, as typed (FR-20), and [signs] its signs: for the recap before Publish, and the locked
 *   list once open.
 * @param recap the recap sheet is open: a tap on Publish opens it, and only its own Publish publishes.
 * @param closesAt once open: the close time as shown, such as "Dec 8, 5:00 PM".
 *   A sample value until S5: the teach screens' state holders fill it with dateTimeWords.
 * @param types once open: the question types, shown locked.
 */
data class ExamRulesState(
    val status: RulesStatus,
    val limit: String,
    val opens: When,
    val closes: When,
    val attempts: String,
    val shuffle: Boolean,
    val title: String,
    val signs: List<SignRef>,
    val recap: Boolean = false,
    val closesAt: String = "",
    val types: List<ExamType> = emptyList(),
)

/**
 * SCR-83 Exam builder, time and rules (F-42; FR-92 to FR-96, FR-103, FR-130), the twin of the website's
 * ExamRulesScreen: the time limit in minutes, the open and close date and time in Philippine time (and the screen says
 * so), attempts, shuffle; "Publish". After the open time the signs, the question types and the time limit are locked,
 * with the reason; "Stop this exam for students" opens SCR-84 ([onCancelExam]). Offline what was set stays and
 * "Publish" is off, with the reason in words (FR-125). "Publish" first opens a recap sheet of what goes live; only the
 * sheet's own "Publish" publishes, and only from a new exam. No character in a builder.
 */
@Composable
fun ExamRulesScreen(
    state: ExamRulesState,
    text: Text,
    onBack: () -> Unit,
    onPublish: (ExamRules) -> Unit,
    onSave: (ExamRules) -> Unit,
    onCancelExam: () -> Unit,
) {
    var limit by remember { mutableStateOf(state.limit) }
    var opens by remember { mutableStateOf(state.opens) }
    var closes by remember { mutableStateOf(state.closes) }
    var attempts by remember { mutableStateOf(state.attempts) }
    var shuffle by remember { mutableStateOf(state.shuffle) }
    var recap by remember { mutableStateOf(state.status != RulesStatus.OPEN && state.recap) }
    val typed = { ExamRules(limit, opens, closes, attempts, shuffle) }
    val open = state.status == RulesStatus.OPEN
    val offline = state.status == RulesStatus.OFFLINE
    val strong = LocalType.current.body.copy(fontWeight = Tokens.weightStrong)
    val chips = when {
        open -> listOf(ChipStatus.BACKED_UP to text.t(TextKeys.chip_backedup))
        offline -> listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline))
        else -> emptyList()
    }

    // The date and the time side by side when both fit 10 text sizes wide, one under the other when not, as the
    // website's grid. Not OptionGrid: its rows ask for intrinsic sizes, which a Field cannot give.
    @Composable
    fun WhenGroup(title: String, at: When, error: String? = null, onChange: (When) -> Unit) = Group(title, R.drawable.ic_timer) {
        val date = @Composable { m: Modifier ->
            Field(
                text.t(TextKeys.s83_date), m, kind = FieldKind.DATE, name = "${text.t(TextKeys.s83_date)}, $title", value = at.date, words = text.dateWords(at.date), error = error, left = true,
                done = text.t(TextKeys.btn_done), cancel = text.t(TextKeys.btn_cancel), onValueChange = { onChange(at.copy(date = it)) },
            )
        }
        val time = @Composable { m: Modifier ->
            Field(
                text.t(TextKeys.s83_time), m, kind = FieldKind.TIME, name = "${text.t(TextKeys.s83_time)}, $title", value = at.time,
                done = text.t(TextKeys.btn_done), cancel = text.t(TextKeys.btn_cancel), onValueChange = { onChange(at.copy(time = it)) },
            )
        }
        val gap = Arrangement.spacedBy(Tokens.space3)
        val field = (10 * Tokens.textMd.value * LocalDensity.current.fontScale).dp
        BoxWithConstraints {
            if (maxWidth >= field * 2 + Tokens.space3) Row(horizontalArrangement = gap) { date(Modifier.weight(1f)); time(Modifier.weight(1f)) }
            else Column(verticalArrangement = gap) { date(Modifier); time(Modifier) }
        }
    }

    AppFrame(top = { TopBar(text.t(if (open) TextKeys.s83c_title else TextKeys.s73_newexam), exit = Exit(false, text.t(TextKeys.btn_back), onBack), chips = chips) }) {
        // The recap reads the same values Publish hands over, so what the teacher checks is what goes live. In the
        // gallery it draws in place, above the form; in the app it is a sheet over it.
        Sheet(open = recap, title = text.t(TextKeys.s83e_title), onClose = { recap = false }, actions = {
            Button(text.t(TextKeys.s79_publish), { onPublish(typed()) }, icon = R.drawable.ic_eye, off = state.status != RulesStatus.NEW)
            // Named with the sheet's title, so TalkBack tells it from the top bar's Back.
            Button(text.t(TextKeys.btn_back), { recap = false }, kind = ButtonKind.SECOND, autofocus = true, name = "${text.t(TextKeys.btn_back)}, ${text.t(TextKeys.s83e_title)}")
        }) {
            BasicText(state.title, style = strong)
            Facts(listOf(
                Fact(R.drawable.ic_type, text.t(TextKeys.s82_count, Slots.n to state.signs.size)),
                Fact(R.drawable.ic_timer, text.t(TextKeys.s83c_limit, Slots.n to limit)),
                Fact(R.drawable.ic_lock_open, text.whenWords(opens), head = text.t(TextKeys.s83_opens)),
                Fact(R.drawable.ic_lock, text.whenWords(closes), head = text.t(TextKeys.s83_closes)),
                Fact(R.drawable.ic_refresh_cw, attempts, head = text.t(TextKeys.s83_att)),
            ))
            if (windowShort(limit, opens, closes)) {
                InlineStatus(R.drawable.ic_triangle_exclamation_point, text.t(TextKeys.s83e_short), tone = Tone.MISS, status = TeachMark.WINDOW_SHORT.mark)
            }
            Instruction(R.drawable.ic_eye, text.t(TextKeys.s83e_ins))
        }
        FocusScreen(head = { BasicText(if (open) state.title else text.t(TextKeys.s83_step), style = strong.copy(color = Tokens.cText2)) }) {
            if (open) {
                InlineStatus(R.drawable.ic_lock_open, text.t(TextKeys.s83c_open, Slots.date to state.closesAt), status = TeachMark.OPEN.mark)
                Group(text.t(TextKeys.mark_locked), R.drawable.ic_lock) {
                    InlineStatus(R.drawable.ic_lock, text.t(TextKeys.s83c_lockwhy), tone = Tone.LOCKED, status = Tone.LOCKED.mark)
                    Facts(listOf(
                        Fact(R.drawable.ic_type, text.t(TextKeys.s83c_signs, Slots.signs to state.signs.joinToString(", ") { it.word })),
                        Fact(R.drawable.ic_list_checks, text.t(TextKeys.s83c_types, Slots.types to state.types.joinToString(", ") { text.t(it.words) })),
                        Fact(R.drawable.ic_timer, text.t(TextKeys.s83c_limit, Slots.n to state.limit)),
                    ))
                }
                Instruction(R.drawable.ic_pencil, text.t(TextKeys.s83c_ins))
                WhenGroup(text.t(TextKeys.s83_closes), closes) { closes = it }
                Field(text.t(TextKeys.s83_att), kind = FieldKind.NUMBER, value = attempts, hint = text.t(TextKeys.s83_atthint), onValueChange = { attempts = it })
                ActionRow { Button(text.t(TextKeys.s83c_save), { onSave(typed()) }, icon = R.drawable.ic_check) }
                // Under Save and on its own, so it is never read as "discard my edits". Opens SCR-84 (FR-130).
                ActionRow { Button(text.t(TextKeys.s83c_stop), onCancelExam, kind = ButtonKind.WARN, icon = R.drawable.ic_x) }
            } else {
                if (state.status == RulesStatus.NEW) Instruction(R.drawable.ic_timer, text.t(TextKeys.s83_ins))
                if (state.status == RulesStatus.CLOSE_BEFORE_OPEN) Instruction(R.drawable.ic_pencil, text.t(TextKeys.s83b_ins))
                Field(text.t(TextKeys.s83_limit), kind = FieldKind.NUMBER, value = limit, hint = text.t(TextKeys.s83_limithint), onValueChange = { limit = it })
                WhenGroup(text.t(TextKeys.s83_opens), opens) { opens = it }
                WhenGroup(text.t(TextKeys.s83_closes), closes, if (state.status == RulesStatus.CLOSE_BEFORE_OPEN) text.t(TextKeys.s83b_err) else null) { closes = it }
                InlineStatus(R.drawable.ic_globe, text.t(TextKeys.s83_tz))
                Field(text.t(TextKeys.s83_att), kind = FieldKind.NUMBER, value = attempts, hint = text.t(TextKeys.s83_atthint), onValueChange = { attempts = it })
                Switch(text.t(TextKeys.s83_shuffle), shuffle, { shuffle = it }, text.t(TextKeys.mark_on), text.t(TextKeys.mark_off), text = text.t(TextKeys.s83_shuffle_text))
                if (offline) {
                    InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s83d_off), tone = Tone.OFFLINE, status = ChipStatus.NEEDS_INTERNET.mark)
                    Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s83d_ins))
                } else {
                    InlineStatus(R.drawable.ic_download, text.t(TextKeys.s83_dl))
                }
                ActionRow { Button(text.t(TextKeys.s79_publish), { recap = true }, icon = R.drawable.ic_eye, off = offline) }
            }
        }
    }
}
