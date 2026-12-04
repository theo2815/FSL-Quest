package ph.fslquest.app.features.teach

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Note
import ph.fslquest.ui.NoteKind
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * READY: the personal-data reminder first, what the file holds, "Download" (FR-114, FR-115). NO_STUDENTS: nothing to
 * export, so "Download" is off and says what to do first. OFFLINE: the file is made from the server's results, so
 * "Download" is off and says why (FR-125); the reminder still comes first.
 */
enum class ExportStatus { READY, NO_STUDENTS, OFFLINE }

/** @param file the file's name, shown while ready. The code that makes the file names it. */
data class ExportGradesState(val status: ExportStatus, val file: String? = null)

/**
 * SCR-92 Export grades (F-48; FR-76, FR-104, FR-114, FR-115, FR-125; RA 10173), the twin of the website's
 * ExportGradesSheet: the personal-data reminder comes first, above what the file holds and above "Download".
 * [onDownload] only reports an event: no file is made here. "Cancel" ([onCancel], also the back gesture or a tap
 * outside) is the safe choice.
 */
@Composable
fun ExportGradesSheet(state: ExportGradesState, text: Text, onDownload: () -> Unit, onCancel: () -> Unit) {
    Sheet(open = true, title = text.t(TextKeys.s92_title), onClose = onCancel, actions = {
        Button(text.t(TextKeys.s92_dl), onDownload, icon = R.drawable.ic_download, off = state.status != ExportStatus.READY)
        Button(text.t(TextKeys.btn_cancel), onCancel, kind = ButtonKind.SECOND, autofocus = true)
    }) {
        if (state.status == ExportStatus.NO_STUDENTS) {
            InlineStatus(R.drawable.ic_users, text.t(TextKeys.s92b_none), status = TeachMark.EMPTY.mark)
            Instruction(R.drawable.ic_share_2, text.t(TextKeys.s92b_ins))
            return@Sheet
        }
        Note(text.t(TextKeys.s92_remind), kind = NoteKind.PRIVATE)
        if (state.status == ExportStatus.OFFLINE) {
            InlineStatus(R.drawable.ic_wifi_off, text.t(TextKeys.s92c_off), tone = Tone.OFFLINE, status = ChipStatus.NEEDS_INTERNET.mark)
            Instruction(R.drawable.ic_wifi_off, text.t(TextKeys.s92c_ins))
        } else {
            BasicText(text.t(TextKeys.s92_in), style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong))
            Facts(listOfNotNull(
                Fact(R.drawable.ic_users, text.t(TextKeys.s92_rows)),
                Fact(R.drawable.ic_list_checks, text.t(TextKeys.s92_cols)),
                // Which personal data, and how a mark shows (OS-25: names only, no emails; FR-114, FR-115).
                Fact(R.drawable.ic_user, text.t(TextKeys.s92_data)),
                Fact(R.drawable.ic_star, text.t(TextKeys.s92_bestcol)),
                Fact(R.drawable.ic_user_minus, text.t(TextKeys.s92_removed)),
                Fact(R.drawable.ic_download, text.t(TextKeys.s92_xlsx)),
                state.file?.let { Fact(R.drawable.ic_clipboard_list, text.t(TextKeys.s92_file, Slots.file to it)) },
            ))
            Instruction(R.drawable.ic_download, text.t(TextKeys.s92_ins))
        }
    }
}
