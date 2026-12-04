package ph.fslquest.app.features.session

import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Badge
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet

/** A badge: its name and the rule that earns it (FR-58). */
data class BadgeRule(val name: TextKey, val rule: TextKey)

/** @param badge the badge just earned. */
data class NewBadgeState(val badge: BadgeRule)

/**
 * SCR-25 New badge (F-17; FR-58), the twin of the website's NewBadgeSheet: the badge just earned, with its rule and its
 * state in an icon and words. A bottom sheet on a phone, a centred dialog from a tablet. Its host screen, the lesson
 * summary, opens it; "OK, got it" (also the back gesture or a tap outside, [onOk]) has the focus.
 */
@Composable
fun NewBadgeSheet(state: NewBadgeState, text: Text, onOk: () -> Unit) {
    Sheet(open = true, title = text.t(TextKeys.s25_title), onClose = onOk, actions = {
        Button(text.t(TextKeys.btn_ok), onOk, kind = ButtonKind.GO, autofocus = true)
    }) {
        Mascot(use = BaoUse.new_badge, small = true, line = text.t(TextKeys.bao_s25))
        Badge(earned = true, name = text.t(state.badge.name), rule = text.t(state.badge.rule), state = text.t(TextKeys.badge_earned))
        Instruction(R.drawable.ic_trophy, text.t(TextKeys.s25_ins))
    }
}
