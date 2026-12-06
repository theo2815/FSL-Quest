package ph.fslquest.app.features.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ph.fslquest.data.Lang
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ActionRow
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.ChoiceRow
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.ListRow
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.NavItem
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.R
import ph.fslquest.ui.Switch
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** The backup chip (SCR-41, FR-126): a guest's results stay on this phone; an account's are backed up or wait. */
enum class Backup(val chip: ChipStatus, val words: TextKey) {
    ON_PHONE(ChipStatus.ON_PHONE, TextKeys.chip_onphone),
    BACKED_UP(ChipStatus.BACKED_UP, TextKeys.chip_backedup),
    WAITING(ChipStatus.WAITING, TextKeys.chip_waiting),
}

/**
 * @param lang the text language now (FR-17). It changes only the words; the signs stay FSL (FR-18).
 * @param name logged in: the user's name on the Account row. Null, a guest: teacher mode is off and says why (F-34).
 * @param teacher teacher mode is on (SCR-70, FR-12): no approval step.
 * @param tip the first-time tip, right after teacher mode is switched on (SCR-70).
 * @param offline shows the offline chip (SCR-40, FR-125).
 * @param accounts false until accounts exist (S4): a guest gets no Log in button (audit answer 3).
 */
data class SettingsState(
    val lang: Lang,
    val backup: Backup,
    val name: String? = null,
    val teacher: Boolean = false,
    val tip: Boolean = false,
    val offline: Boolean = false,
    val accounts: Boolean = true,
)

private val LANG_WORDS = mapOf(Lang.EN to TextKeys.lang_en, Lang.FIL to TextKeys.lang_fil, Lang.CEB to TextKeys.lang_ceb)

/**
 * SCR-38 Settings (F-02; FR-17, FR-18) and SCR-70, the teacher mode switch (F-34; FR-12, FR-13), the twin of the
 * website's SettingsScreen. The setting is "Text language" and says the signs stay FSL. Teacher mode needs no approval;
 * a guest sees why it is off. [onPrivacy] opens the notice again (SCR-03, FR-14); [onLogin] is a guest's way to it.
 */
@Composable
fun SettingsScreen(
    state: SettingsState,
    text: Text,
    onLang: (Lang) -> Unit,
    onTeacher: (Boolean) -> Unit,
    onAccount: () -> Unit,
    onLogin: () -> Unit,
    onPrivacy: () -> Unit,
    onCreateClass: () -> Unit,
    onNotNow: () -> Unit,
    onHome: () -> Unit,
    onPractice: () -> Unit,
    onProgress: () -> Unit,
) {
    val chips = (if (state.offline) listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline)) else emptyList()) +
        (state.backup.chip to text.t(state.backup.words))
    AppFrame(
        top = { TopBar(text.t(TextKeys.nav_settings), chips = chips) },
        nav = {
            NavTabs(text.t(TextKeys.nav_label), listOf(
                NavItem(text.t(TextKeys.nav_home), R.drawable.ic_house, onSelect = onHome),
                NavItem(text.t(TextKeys.nav_practice), R.drawable.ic_rotate_ccw, onSelect = onPractice),
                NavItem(text.t(TextKeys.nav_progress), R.drawable.ic_trophy, onSelect = onProgress),
                NavItem(text.t(TextKeys.nav_settings), R.drawable.ic_settings, current = true),
            ))
        },
    ) {
        // One column, held to a reading width on a wide screen.
        Column(Modifier.widthIn(max = Tokens.bpTablet), Arrangement.spacedBy(Tokens.space4)) {
            Instruction(R.drawable.ic_settings, text.t(TextKeys.s38_ins))
            Group(text.t(TextKeys.s38_lang), R.drawable.ic_languages, hint = text.t(TextKeys.s38_keep)) {
                for (lang in Lang.entries) ChoiceRow(text.t(LANG_WORDS.getValue(lang)), state.lang == lang, { onLang(lang) })
                InlineStatus(R.drawable.ic_info, text.t(TextKeys.s38_fsl), color = Tokens.cText) // a product promise: ink, not grey
            }
            Group(text.t(TextKeys.s38_teach), R.drawable.ic_graduation_cap) {
                Switch(
                    text.t(TextKeys.s38_teacher), state.teacher, onTeacher, text.t(TextKeys.mark_on), text.t(TextKeys.mark_off),
                    text = text.t(TextKeys.s38_teacher_text),
                    off = if (state.name == null) text.t(TextKeys.s38_needacc) else null,
                )
                if (state.tip) {
                    Column(Modifier.padding(top = Tokens.space3), Arrangement.spacedBy(Tokens.space3)) {
                        Mascot(line = text.t(TextKeys.s70_bubble))
                        Instruction(R.drawable.ic_plus, text.t(TextKeys.s70_ins))
                        BasicText(text.t(TextKeys.s70_both), style = LocalType.current.body)
                        ActionRow {
                            Button(text.t(TextKeys.s70_create), onCreateClass, kind = ButtonKind.GO, icon = R.drawable.ic_plus)
                            Button(text.t(TextKeys.btn_notnow), onNotNow, kind = ButtonKind.QUIET)
                        }
                    }
                }
            }
            Group(text.t(TextKeys.s38_account), R.drawable.ic_user, hint = if (state.name == null) text.t(TextKeys.s38b_why) else null) {
                if (state.name != null) ListRow(state.name, icon = R.drawable.ic_user, text = text.t(TextKeys.s38_account_text), onOpen = onAccount)
                else InlineStatus(R.drawable.ic_smartphone, text.t(TextKeys.s02_guestnote), status = ChipStatus.ON_PHONE.mark)
                ListRow(text.t(TextKeys.s38_privacy), icon = R.drawable.ic_shield_check, text = text.t(TextKeys.s38_privacy_text), onOpen = onPrivacy)
            }
            if (state.name == null && state.accounts) {
                ActionRow { Button(text.t(TextKeys.btn_login), onLogin, kind = ButtonKind.SECOND, icon = R.drawable.ic_log_in) }
            }
        }
    }
}
