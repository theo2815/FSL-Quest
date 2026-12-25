package ph.fslquest.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.CancellationException
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.CardScreen
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone

/** Runs [work]; false when the phone could not read or save. */
internal suspend fun tried(work: suspend () -> Unit): Boolean = try {
    work()
    true
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    false
}

/** The phone could not read or save: the website's line for a failed store (AccuracyTestScreen), a new try, and Home; [nav] is null where there is no Home to go to. */
@Composable
fun StoreFailedScreen(text: Text, nav: Nav?, onTryAgain: () -> Unit) = AppFrame {
    CardScreen {
        InlineStatus(
            R.drawable.ic_triangle_exclamation_point, text.t(TextKeys.err_generic),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite }, tone = Tone.MISS,
        )
        ActionRow {
            Button(text.t(TextKeys.btn_tryagain), onTryAgain, icon = R.drawable.ic_refresh_cw)
            if (nav != null) Button(text.t(TextKeys.btn_tohome), nav::home, kind = ButtonKind.SECOND)
        }
    }
}
