package ph.fslquest.app.features.teach

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.fslquest.core.SignId
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BuilderLayout
import ph.fslquest.ui.Button
import ph.fslquest.ui.ChoiceRow
import ph.fslquest.ui.Exit
import ph.fslquest.ui.Field
import ph.fslquest.ui.FieldKind
import ph.fslquest.ui.Group
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mark
import ph.fslquest.ui.OptionGrid
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** A course's signs in the exam builder, each marked on the camera list or not (FR-47, FR-91). */
data class ExamCourse(val course: CourseId, val signs: List<ExamSign>)

/**
 * @param name the exam's name, as typed (FR-20). No requirement names this field (plan § Fields for AR-2).
 * @param picked the picked signs, in the order they were picked (the tray). None: "Next" is off and says why.
 * @param types the ticked question types. Sign Check is off, with its reason, when no picked sign is on the camera list.
 */
data class ExamPickState(
    val name: String = "",
    val courses: List<ExamCourse> = emptyList(),
    val picked: List<SignId> = emptyList(),
    val types: List<ExamType> = emptyList(),
)

/**
 * SCR-82 Exam builder, signs and question types (F-42; FR-47, FR-91), the twin of the website's ExamPickScreen: signs
 * from the app's own list, no upload; Watch & Pick, Match and Sign Check, with Sign Check only for signs on the camera
 * list. A sign off the list says so, and Sign Check is never hidden without its reason. No sign picked: "Next" is off
 * and says why. [onNext] gets the name as typed. No character in a builder.
 */
@Composable
fun ExamPickScreen(
    state: ExamPickState,
    text: Text,
    onBack: () -> Unit,
    onPick: (sign: SignId, chosen: Boolean) -> Unit,
    onType: (type: ExamType, chosen: Boolean) -> Unit,
    onNext: (name: String) -> Unit,
) {
    var name by remember { mutableStateOf(state.name) }
    val none = state.picked.isEmpty()
    val signs = state.courses.flatMap { it.signs }
    val scOff = signCheckOff(signs, state.picked)
    val strong = LocalType.current.body.copy(fontWeight = Tokens.weightStrong)
    AppFrame(top = { TopBar(text.t(TextKeys.s73_newexam), exit = Exit(false, text.t(TextKeys.btn_back), onBack)) }, scrolls = false) {
        BuilderLayout(
            text.t(TextKeys.s78_tray),
            tray = {
                if (!none) {
                    Column(verticalArrangement = Arrangement.spacedBy(Tokens.space1)) {
                        // A picked ID with no sign in the list is skipped.
                        state.picked.mapNotNull { id -> signs.find { it.id == id } }.forEachIndexed { i, sign -> BasicText("${i + 1}. ${sign.word}", style = strong) }
                    }
                    // How many camera items the exam will have, from the picks (FR-47).
                    InlineStatus(R.drawable.ic_camera, text.cameraCount(signs, state.picked, state.types))
                }
            },
            // The count and Next stay in view on a phone while the long list scrolls, as on SCR-78.
            bar = {
                BasicText(text.t(TextKeys.s82_count, Slots.n to state.picked.size), style = strong.copy(color = Tokens.cText2))
                if (none) InlineStatus(R.drawable.ic_triangle_exclamation_point, text.t(TextKeys.s82b_err), tone = Tone.MISS, status = TeachMark.NONE.mark)
                Button(text.t(TextKeys.btn_next), { onNext(name) }, icon = R.drawable.ic_arrow_right, off = none)
            },
        ) {
            BasicText(text.t(TextKeys.s82_step), style = strong.copy(color = Tokens.cText2))
            when {
                none -> Instruction(R.drawable.ic_search, text.t(TextKeys.s82b_ins))
                scOff -> Instruction(R.drawable.ic_list_checks, text.t(TextKeys.s82c_ins))
                else -> Instruction(R.drawable.ic_search, text.t(TextKeys.s82_ins))
            }
            // 60 characters, as the website; no requirement names a longest name (plan § Fields for AR-2).
            Field(text.t(TextKeys.s82_name), kind = FieldKind.NAME, value = name, maxLength = 60, onValueChange = { name = it })
            InlineStatus(R.drawable.ic_info, text.t(TextKeys.s78_noupload))
            for ((course, courseSigns) in state.courses) {
                Group(text.t(course.title), R.drawable.ic_tree_palm) {
                    // One column on a phone, two from 600 dp, as the website's grid of signs.
                    OptionGrid(courseSigns.map { sign ->
                        @Composable {
                            val row = text.examRow(sign, state.picked)
                            ChoiceRow(row.label, row.chosen, { onPick(sign.id, it) }, many = true, sub = row.sub)
                        }
                    })
                }
            }
            Group(text.t(TextKeys.s82_types), R.drawable.ic_list_checks, hint = text.t(TextKeys.s82_typeshint)) {
                for (type in ExamType.entries) {
                    val off = type == ExamType.SIGN_CHECK && scOff
                    val sub = when {
                        type != ExamType.SIGN_CHECK -> null
                        off -> Mark(R.drawable.ic_camera_off, text.t(TextKeys.s82c_off), status = TeachMark.NO_CAMERA.mark)
                        else -> Mark(R.drawable.ic_camera, text.t(TextKeys.s82_schint))
                    }
                    ChoiceRow(text.t(type.words), !off && type in state.types, { onType(type, it) }, many = true, sub = sub, off = off)
                }
            }
        }
    }
}
