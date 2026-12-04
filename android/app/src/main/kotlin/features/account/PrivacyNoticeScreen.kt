package ph.fslquest.app.features.account

import androidx.compose.runtime.Composable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.ErrorState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Note
import ph.fslquest.ui.NoteKind
import ph.fslquest.ui.R
import ph.fslquest.ui.TopBar

/**
 * READY: the notice; OFFLINE: sign-up needs internet (FR-125); FAILED: the Google sign-in did not finish (NFR-33);
 * READ: a signed-in user rereads it from the Privacy notice row, with only Back (AF-33b).
 */
enum class PrivacyStatus { READY, OFFLINE, FAILED, READ }

data class PrivacyNoticeState(val status: PrivacyStatus = PrivacyStatus.READY)

/**
 * SCR-03 Privacy notice at sign-up (F-04; FR-14, NFR-13, NFR-16, NFR-18, RA 10173), the twin of the website's
 * PrivacyNoticeScreen: what is kept, what is never kept, who sees it, how to delete it, and the under-18 line. The
 * wording is a draft (Q-25). No character. The account is made only after "I agree" ([onAgree]); no Google code here.
 */
@Composable
fun PrivacyNoticeScreen(
    state: PrivacyNoticeState,
    text: Text,
    onBack: () -> Unit,
    onAgree: () -> Unit,
    onNotNow: () -> Unit,
    onTryAgain: () -> Unit,
    onGuest: () -> Unit,
) {
    val status = state.status
    AppFrame(
        top = {
            TopBar(
                text.t(if (status == PrivacyStatus.READ) TextKeys.s38_privacy else TextKeys.s03_title),
                exit = Exit(close = false, text.t(TextKeys.btn_back), onBack),
                chips = if (status == PrivacyStatus.OFFLINE) listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline)) else emptyList(),
            )
        },
        // "I agree" stays in view under the notice while it scrolls (AF-25). The read state has no bar: its one way out is
        // the top bar's Back, always in view here; a second "Back" would be two items TalkBack reads the same.
        bar = if (status != PrivacyStatus.READY) null else ({
            ActionRow(sticky = true) {
                Button(text.t(TextKeys.s03_agree), onAgree, icon = R.drawable.ic_check)
                Button(text.t(TextKeys.btn_notnow), onNotNow, kind = ButtonKind.QUIET)
            }
        }),
    ) {
        CardScreen {
            when (status) {
                PrivacyStatus.OFFLINE -> {
                    Instruction(R.drawable.ic_refresh_cw, text.t(TextKeys.s03_off_ins))
                    ErrorState(text.t(TextKeys.s03_off_title), text.t(TextKeys.s03_off_more), icon = R.drawable.ic_wifi_off) {
                        ActionRow {
                            Button(text.t(TextKeys.btn_tryagain), onTryAgain, icon = R.drawable.ic_refresh_cw)
                            Button(text.t(TextKeys.s03_off_guest), onGuest, kind = ButtonKind.SECOND)
                        }
                    }
                }
                PrivacyStatus.FAILED -> {
                    Instruction(R.drawable.ic_refresh_cw, text.t(TextKeys.s03_err_ins))
                    ErrorState(text.t(TextKeys.s03_err_title), text.t(TextKeys.s03_err_more)) {
                        ActionRow {
                            Button(text.t(TextKeys.btn_tryagain), onTryAgain, icon = R.drawable.ic_refresh_cw)
                            Button(text.t(TextKeys.btn_notnow), onNotNow, kind = ButtonKind.QUIET)
                        }
                    }
                }
                PrivacyStatus.READY, PrivacyStatus.READ -> {
                    Instruction(R.drawable.ic_shield_check, text.t(if (status == PrivacyStatus.READ) TextKeys.s03_read_ins else TextKeys.s03_ins))
                    Facts(
                        listOf(
                            Fact(R.drawable.ic_clipboard_list, text.t(TextKeys.s03_what), text.t(TextKeys.s03_what_h)),
                            Fact(R.drawable.ic_camera_off, text.t(TextKeys.s03_cam), text.t(TextKeys.s03_cam_h)),
                            Fact(R.drawable.ic_users, text.t(TextKeys.s03_who), text.t(TextKeys.s03_who_h)),
                            Fact(R.drawable.ic_trash, text.t(TextKeys.s03_del), text.t(TextKeys.s03_del_h)),
                        ),
                    )
                    Note(text.t(TextKeys.s03_under18), kind = NoteKind.UNDER18)
                    InlineStatus(R.drawable.ic_shield_check, text.t(TextKeys.s03_law))
                }
            }
        }
    }
}
