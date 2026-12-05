package ph.fslquest.app.features.teach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.core.SignId
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BuilderLayout
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChoiceRow
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Field
import ph.fslquest.ui.FieldKind
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.OptionGrid
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * PICK: 3 to 8 picked. FEW: fewer than 3, so "Next" is off and says why. FULL: 8 picked, the others are off. NONE: no
 * sign matches the search word (FR-82).
 */
enum class PickStatus {
    PICK, FEW, FULL, NONE;

    /** Its name for the checks, as the website's: `few`. */
    val mark get() = name.lowercase()
}

/** A course's signs that match the search, signs the teacher has not unlocked too. */
data class PickCourse(val course: CourseId, val signs: List<PickSign>)

/**
 * @param search the search word, in any of the 3 languages; it stays in the field when nothing matches.
 * @param picked the picked signs, in the order they were picked (the tray). Words too: a search can hide a picked sign's course.
 */
data class LessonPickSignsState(
    val status: PickStatus,
    val search: String = "",
    val courses: List<PickCourse> = emptyList(),
    val picked: List<SignRef> = emptyList(),
)

/**
 * SCR-78 Lesson builder, pick signs (F-39; FR-82), the twin of the website's LessonPickSignsScreen: the app's own list
 * only, searchable in the 3 languages, signs the teacher has not unlocked too; 3 to 8 signs, and "Next" is off with its
 * reason outside that. No upload control of any kind, and a sign is its word only, no picture. No character in a builder.
 * [onPick] is called once per sign, also by "Select all": its owner adds each pick to the latest list.
 */
@Composable
fun LessonPickSignsScreen(
    state: LessonPickSignsState,
    text: Text,
    onBack: () -> Unit,
    onSearch: (String) -> Unit,
    onPick: (sign: SignId, chosen: Boolean) -> Unit,
    onNext: () -> Unit,
) {
    val strong = LocalType.current.body.copy(fontWeight = Tokens.weightStrong)
    val ids = state.picked.map { it.id }
    AppFrame(top = { TopBar(text.t(TextKeys.s73_newlesson), exit = Exit(false, text.t(TextKeys.btn_back), onBack)) }, scrolls = false) {
        BuilderLayout(
            text.t(TextKeys.s78_tray),
            tray = {
                Column(verticalArrangement = Arrangement.spacedBy(Tokens.space1)) {
                    state.picked.forEachIndexed { i, sign -> BasicText("${i + 1}. ${sign.word}", style = strong) }
                }
            },
            bar = {
                BasicText(text.t(TextKeys.s78_count, Slots.n to state.picked.size), style = strong.copy(color = Tokens.cText2))
                if (state.status == PickStatus.FEW) InlineStatus(R.drawable.ic_triangle_exclamation_point, text.t(TextKeys.s78b_err), tone = Tone.MISS, status = PickStatus.FEW.mark)
                Button(text.t(TextKeys.btn_next), onNext, icon = R.drawable.ic_arrow_right, off = state.status == PickStatus.FEW)
            },
        ) {
            BasicText(text.t(TextKeys.s78_step), style = strong.copy(color = Tokens.cText2))
            when (state.status) {
                PickStatus.PICK -> Instruction(R.drawable.ic_search, text.t(TextKeys.s78_ins))
                PickStatus.FEW -> Instruction(R.drawable.ic_circle_check, text.t(TextKeys.s78b_ins))
                PickStatus.FULL -> {
                    Instruction(R.drawable.ic_arrow_right, text.t(TextKeys.s78c_ins))
                    // Near the top, so the reason the other signs are off is in view where they are.
                    InlineStatus(R.drawable.ic_info, text.t(TextKeys.s78c_full), status = PickStatus.FULL.mark)
                }
                PickStatus.NONE -> {}
            }
            Field(text.t(TextKeys.s78_search), kind = FieldKind.SEARCH, value = state.search, hint = text.t(TextKeys.s78_hint), onValueChange = onSearch)
            InlineStatus(R.drawable.ic_info, text.t(TextKeys.s78_noupload))
            if (state.status == PickStatus.NONE) {
                EmptyState(text.t(TextKeys.s78d_title), R.drawable.ic_search, text.t(TextKeys.s78d_ins))
            } else {
                for ((course, signs) in state.courses) {
                    val more = selectAll(signs, ids)
                    Group(text.t(course.title), R.drawable.ic_tree_palm) {
                        Button(text.t(TextKeys.s78_all), { more.forEach { onPick(it, true) } }, kind = ButtonKind.QUIET, icon = R.drawable.ic_list_checks, off = more.isEmpty())
                        // One column on a phone, two from 600 dp, as the website's grid of signs.
                        OptionGrid(signs.map { sign ->
                            @Composable {
                                val row = text.pickRow(sign, ids, state.status == PickStatus.FULL)
                                ChoiceRow(row.label, row.chosen, { onPick(sign.id, it) }, many = true, sub = row.sub, off = row.off)
                            }
                        })
                    }
                }
            }
        }
    }
}
