package ph.fslquest.app.features.home

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.em
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Mark
import ph.fslquest.ui.NavItem
import ph.fslquest.ui.R
import ph.fslquest.ui.StopStatus
import ph.fslquest.ui.Tone
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

// What Home and the quest map share, the twin of the website's home/main.ts: the marks of FR-24, the top bar's chips
// and the main tabs, with Home as this page.

/** The 4 public courses (FR-22), each with its title and its line. */
enum class CourseId(val title: TextKey, val line: TextKey) {
    ALPHABET(TextKeys.course_alphabet, TextKeys.course_alphabet_text),
    EVERYDAY(TextKeys.course_everyday, TextKeys.course_everyday_text),
    SCHOOL(TextKeys.course_school, TextKeys.course_school_text),
    HEALTH(TextKeys.course_health, TextKeys.course_health_text),
}

/** The backup chip (SCR-41, FR-126): a guest's results stay on this phone; an account's are backed up or wait. */
enum class Backup(val chip: ChipStatus, val key: TextKey) {
    ON_PHONE(ChipStatus.ON_PHONE, TextKeys.chip_onphone),
    BACKED_UP(ChipStatus.BACKED_UP, TextKeys.chip_backedup),
    WAITING(ChipStatus.WAITING, TextKeys.chip_waiting),
}

/** The offline chip on every main screen (SCR-40, FR-125), then the backup chip (SCR-41, FR-126). */
fun Text.chips(offline: Boolean, backup: Backup): List<Pair<ChipStatus, String>> =
    (if (offline) listOf(ChipStatus.OFFLINE to t(TextKeys.chip_offline)) else emptyList()) + (backup.chip to t(backup.key))

/** A course's or a step's mark: its icon and its words (FR-24, NFR-26). */
fun Text.mark(status: StopStatus): Mark {
    val (key, tone) = when (status) {
        StopStatus.LOCKED -> TextKeys.mark_locked to Tone.LOCKED
        StopStatus.NOT_STARTED -> TextKeys.mark_notstarted to Tone.PLAIN
        StopStatus.IN_PROGRESS -> TextKeys.mark_inprogress to Tone.PLAIN
        StopStatus.COMPLETED -> TextKeys.mark_completed to Tone.RIGHT
        StopStatus.MASTERED -> TextKeys.mark_mastered to Tone.RIGHT
    }
    return Mark(status.icon, t(key), tone, status.mark)
}

/** The main tabs, Home as this page. */
fun Text.tabs(onPractice: () -> Unit, onProgress: () -> Unit, onSettings: () -> Unit) = listOf(
    NavItem(t(TextKeys.nav_home), R.drawable.ic_house, current = true),
    NavItem(t(TextKeys.nav_practice), R.drawable.ic_rotate_ccw, onSelect = onPractice),
    NavItem(t(TextKeys.nav_progress), R.drawable.ic_trophy, onSelect = onProgress),
    NavItem(t(TextKeys.nav_settings), R.drawable.ic_settings, onSelect = onSettings),
)

/** A smaller heading in the body font, as the website's h3. */
@Composable
internal fun Subtitle(words: String) = BasicText(
    words,
    Modifier.semantics { heading() },
    style = LocalType.current.body.copy(fontSize = Tokens.textLg, fontWeight = Tokens.weightStrong, lineHeight = Tokens.leadingTight.em),
)

/** Home's heading in the display font, as the website's h2. */
@Composable
internal fun Title(words: String) = BasicText(
    words,
    Modifier.semantics { heading() },
    style = LocalType.current.display.copy(fontSize = Tokens.text2xl, lineHeight = Tokens.leadingTight.em),
)
