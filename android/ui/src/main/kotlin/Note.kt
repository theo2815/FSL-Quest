package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** Each kind's icon, edge and icon colour, and the state it shows, if any (a note with a state reads without colour). */
enum class NoteKind(@DrawableRes val icon: Int, val edge: Color, val ink: Color, val status: String?) {
    PLAIN(R.drawable.ic_info, Tokens.cLockedEdge, Tokens.cText, null),
    MISTAKE(R.drawable.ic_triangle_exclamation_point, Tokens.cMissFill, Tokens.cMiss, "miss"), // FR-27: the common mistake
    RIGHT(R.drawable.ic_circle_check, Tokens.cRightFill, Tokens.cRight, "right"),
    TEACHER(R.drawable.ic_graduation_cap, Tokens.cPrimary, Tokens.cText2, null), // FR-84: the teacher's note, as typed (FR-20)
    PRIVATE(R.drawable.ic_shield_check, Tokens.cPrimary, Tokens.cPrimary, "private"), // FR-115, RA 10173: the personal-data reminder
    UNDER18(R.drawable.ic_shield_check, Tokens.cPrimary, Tokens.cPrimary, null), // SCR-03: the under-18 line, marked like the reminder
}

/**
 * A side note beside the main words: a common mistake, a right answer, the teacher's note, a reminder.
 * @param head a bold start ("Common mistake:"), or the teacher's note's heading. A teacher's text shows as typed.
 */
@Composable
fun Note(text: String, modifier: Modifier = Modifier, kind: NoteKind = NoteKind.PLAIN, head: String? = null) {
    val body = LocalType.current.body
    when (kind) {
        NoteKind.TEACHER -> Column(
            modifier.semantics(mergeDescendants = true) {}.startEdge(kind.edge, Tokens.radiusMd, Tokens.cBg2)
                .padding(start = Tokens.space4 + 6.dp, end = Tokens.space4, top = Tokens.space3, bottom = Tokens.space3),
            Arrangement.spacedBy(Tokens.space2),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space2), verticalAlignment = Alignment.CenterVertically) {
                Icon(kind.icon, Modifier.size(em(Tokens.textMd)), kind.ink)
                BasicText(head.orEmpty(), style = body.copy(color = Tokens.cText2, fontWeight = Tokens.weightStrong))
            }
            BasicText(text, style = body.copy(fontSize = Tokens.textLg))
        }
        else -> {
            // The personal-data reminder and the under-18 line come first and stand out by a border, a shield and
            // words, not alarm red.
            val boxed = kind == NoteKind.PRIVATE || kind == NoteKind.UNDER18
            val shape = RoundedCornerShape(Tokens.radiusMd)
            Row(
                modifier
                    .then(if (kind.status != null) Modifier.testTag("status=${kind.status}") else Modifier)
                    .semantics(mergeDescendants = true) {}
                    .then(
                        if (boxed) Modifier.background(Tokens.cBg2, shape).border(3.dp, Tokens.cPrimary, shape)
                            .padding(horizontal = Tokens.space4, vertical = Tokens.space3)
                        else Modifier.startEdge(kind.edge, Tokens.radiusSm, Tokens.cBg).padding(start = Tokens.space3 + 6.dp, end = Tokens.space3, top = Tokens.space3, bottom = Tokens.space3),
                    ),
                Arrangement.spacedBy(Tokens.space2),
            ) {
                Icon(kind.icon, Modifier.padding(top = 2.dp).size(em(Tokens.textMd)), kind.ink)
                val words = buildAnnotatedString {
                    if (head != null) withStyle(SpanStyle(fontWeight = Tokens.weightStrong)) { append("$head ") }
                    append(text)
                }
                BasicText(words, style = if (boxed) body.copy(fontWeight = Tokens.weightStrong) else body)
            }
        }
    }
}

/** The note's 6 dp edge on its starting side, inside its rounded shape. */
private fun Modifier.startEdge(edge: Color, corner: androidx.compose.ui.unit.Dp, fill: Color) =
    clip(RoundedCornerShape(corner)).background(fill).drawBehind {
        val w = 6.dp.toPx()
        drawRect(edge, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - w else 0f, 0f), Size(w, size.height))
    }
