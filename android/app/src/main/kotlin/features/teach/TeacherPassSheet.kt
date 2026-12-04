package ph.fslquest.app.features.teach

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.ChoiceRow
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * @param student the student's first and last name (FR-06).
 * @param title a class lesson's name, as typed (FR-20); or [lesson], an assigned public lesson by its course and number.
 * @param sign the camera item's sign.
 * @param status its result now: flagged "camera was wrong", not passed, or skipped (FR-110, FR-111), shown first.
 * @param checked "I checked this sign in person" is ticked; "Pass" stays off until it is (FR-111). The app opens it
 *   unticked (OS-20).
 * @param offline a pass changes the server and the student's record, so "Pass" is off and says why (FR-125).
 */
data class TeacherPassState(
    val student: String,
    val sign: TextKey,
    val status: ItemStatus,
    val title: String = "",
    val lesson: PublicLesson? = null,
    val checked: Boolean = false,
    val offline: Boolean = false,
)

/**
 * SCR-90 Passed by teacher (F-46; FR-111, FR-112, FR-125), the twin of the website's TeacherPassSheet: only after the
 * teacher checked the sign in person, so "Pass" stays off until "I checked this sign in person" is ticked. On a class
 * lesson it counts as passed and toward Mastered; on an assigned public lesson it counts for the class only, and the
 * sheet says so before the pass. "Cancel" ([onCancel], also the back gesture or a tap outside) is the safe choice.
 */
@Composable
fun TeacherPassSheet(state: TeacherPassState, text: Text, onPass: () -> Unit, onCancel: () -> Unit) {
    var checked by remember { mutableStateOf(state.checked) }
    val facts = if (state.lesson == null) {
        listOf(Fact(R.drawable.ic_circle_check, text.t(TextKeys.s90_counts)), Fact(R.drawable.ic_star, text.t(TextKeys.s90_mastery)))
    } else {
        listOf(Fact(R.drawable.ic_tree_palm, text.t(TextKeys.s90b_classonly)), Fact(R.drawable.ic_map, text.t(TextKeys.s90b_own)))
    }
    Sheet(open = true, title = text.t(TextKeys.s90_title), onClose = onCancel, actions = {
        Button(text.t(TextKeys.s90_pass), onPass, icon = R.drawable.ic_circle_check, off = state.offline || !checked)
        Button(text.t(TextKeys.btn_cancel), onCancel, kind = ButtonKind.SECOND, autofocus = true)
    }) {
        val body = LocalType.current.body
        BasicText(state.student, style = body.copy(fontWeight = Tokens.weightStrong))
        BasicText(text.t(TextKeys.s90_item, Slots.work to text.workTitle(state.title, state.lesson), Slots.sign to text.t(state.sign)), style = body)
        // Its result now, before what a pass does: the same mark as on the flags list (SCR-89).
        InlineStatus(text.itemMark(state.status))
        if (state.offline) {
            InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s90c_off), tone = Tone.OFFLINE, status = ChipStatus.NEEDS_INTERNET.mark)
            Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s90c_ins))
        } else {
            Facts(facts + Fact(R.drawable.ic_shield_check, text.t(TextKeys.s90_record)))
            ChoiceRow(text.t(TextKeys.s90_check), checked, { checked = it }, many = true)
            Instruction(R.drawable.ic_circle_check, text.t(TextKeys.s90_ins))
        }
    }
}
