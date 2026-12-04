package ph.fslquest.ui.gallery

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.LocalSheetInPlace
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.Sheet
import ph.fslquest.ui.theme.LocalType

/**
 * Gallery entry of Sheet: the sign-up reminder (SCR-08) and the leave-class confirm (SCR-63, a step that cannot be
 * undone), each open and drawn in place inside a frame, so the checks and the pictures see them: a bottom sheet at
 * 360 dp, a dialog from 600 dp of frame. Then a frame whose buttons open each in its own window (on the phone: the back
 * gesture, a tap outside or a swipe down closes it). The safe choice has `autofocus`.
 */
@Composable
fun SheetGallery(t: Lines) = States {
    val remind = @Composable { open: Boolean, close: () -> Unit ->
        Sheet(open, t("s08.title"), close, actions = {
            Button(t("btn.signup"), close, icon = R.drawable.ic_log_in)
            Button(t("btn.notnow"), close, kind = ButtonKind.SECOND, autofocus = true)
        }) {
            Mascot(line = t("s08.bubble"))
            Instruction(R.drawable.ic_cloud_check, t("s08.ins"))
            BasicText(t("s08.why"), style = LocalType.current.body)
        }
    }
    val leave = @Composable { open: Boolean, close: () -> Unit ->
        Sheet(open, t("s63.title"), close, actions = {
            Button(t("s53.leave"), close, kind = ButtonKind.WARN, icon = R.drawable.ic_log_out)
            Button(t("s63.stay"), close, kind = ButtonKind.SECOND, autofocus = true)
        }) {
            Instruction(R.drawable.ic_log_out, t("s63.ins"))
            BasicText(t("s63.hide"), style = LocalType.current.body)
        }
    }
    CompositionLocalProvider(LocalSheetInPlace provides true) {
        Cell("the reminder, open") { Shot(640.dp) { AppFrame { remind(true) {} } } }
        Cell("the confirm of a step that cannot be undone, open") { Shot(480.dp) { AppFrame { leave(true) {} } } }
    }
    Cell("opens each in its own window (closed here)") {
        Shot(240.dp) {
            AppFrame {
                var shown by remember { mutableStateOf<String?>(null) }
                Button(t("s08.title"), { shown = "remind" }, kind = ButtonKind.SECOND)
                Button(t("s63.title"), { shown = "leave" }, kind = ButtonKind.SECOND)
                remind(shown == "remind") { shown = null }
                leave(shown == "leave") { shown = null }
            }
        }
    }
}
