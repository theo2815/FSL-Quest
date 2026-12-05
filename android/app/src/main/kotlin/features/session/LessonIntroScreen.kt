package ph.fslquest.app.features.session

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.FocusScreen
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.SignerBox
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** @param note the lesson's own note from content (FR-33); null keeps the app's FSL line. */
data class LessonIntroState(val header: Header, val note: String? = null)

/**
 * SCR-11 First-lesson intro (F-10; FR-33), the twin of the website's LessonIntroScreen: about 30 seconds on FSL and
 * RA 11106, the camera tips, the line that a sign done another region's way may be missed, and that "Skip for now" is
 * always there. [onStart] opens the first sign card (NFR-30). The lesson's own note replaces the FSL line; with no
 * camera step, no camera tips (FR-48).
 */
@Composable
fun LessonIntroScreen(state: LessonIntroState, text: Text, onClose: () -> Unit, onStart: () -> Unit) {
    AppFrame(
        top = { SessionTop(state.header, text, onClose) },
        bar = { ActionRow(sticky = true) { Button(text.t(TextKeys.btn_start), onStart, kind = ButtonKind.GO, icon = R.drawable.ic_play) } },
    ) {
        FocusScreen(media = {
            SignerBox(text.t(TextKeys.s11_video))
            InlineStatus(R.drawable.ic_timer, text.t(TextKeys.s11_time))
            Mascot(use = BaoUse.lesson_start, line = text.t(TextKeys.bao_lesson_start))
        }) {
            Heading(text.t(TextKeys.s11_title), Tokens.text2xl)
            BasicText(state.note ?: text.t(TextKeys.s11_fsl), style = LocalType.current.body)
            if (!state.header.noCamera) {
                Heading(text.t(TextKeys.s11_tips), Tokens.textLg)
                Facts(
                    listOf(
                        Fact(R.drawable.ic_sparkles, text.t(TextKeys.s11_tip_light)),
                        Fact(R.drawable.ic_eye, text.t(TextKeys.s11_tip_frame)),
                        Fact(R.drawable.ic_map, text.t(TextKeys.s11_tip_region)),
                        Fact(R.drawable.ic_skip_forward, text.t(TextKeys.s11_tip_skip)),
                    ),
                )
            }
            Instruction(R.drawable.ic_play, text.t(TextKeys.s11_ins))
        }
    }
}
