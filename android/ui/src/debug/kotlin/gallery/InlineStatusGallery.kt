package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone

/** Gallery entry of InlineStatus: plain, right, miss, locked, offline, quiet. */
@Composable
fun InlineStatusGallery(t: Lines) = States {
    Cell("plain") { InlineStatus(R.drawable.ic_shield_check, t("s03.law")) }
    Cell("right") { InlineStatus(R.drawable.ic_circle_check, t("s61.tpass"), tone = Tone.RIGHT, status = "teacher-pass") }
    Cell("miss") { InlineStatus(R.drawable.ic_x, t("s30b.status", "n" to 12), tone = Tone.MISS, status = "not-passed") }
    Cell("locked") { InlineStatus(R.drawable.ic_lock, t("s83c.lockwhy"), tone = Tone.LOCKED) }
    Cell("offline") { InlineStatus(R.drawable.ic_wifi_off, t("s79c.off"), tone = Tone.OFFLINE) }
    Cell("quiet") { InlineStatus(R.drawable.ic_lock, t("s52.e1", "work" to "Alphabet Check 1", "date" to "Dec 8"), status = "not-open", quiet = true) }
}
