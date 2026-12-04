package ph.fslquest.ui.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.LocalFrameWidth
import ph.fslquest.ui.NavItem
import ph.fslquest.ui.R
import ph.fslquest.ui.frameWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

// What every ui gallery entry shares (UB-17). Not an entry itself: GalleryListTest counts only *Gallery.kt files.

/**
 * An entry's words by their key's name (`t("btn.start")`, `t("s57.res", "n" to 7)`): :ui cannot see :data's typed keys,
 * so the app's gallery hands each entry this lookup (Entries.kt). A key that does not exist fails the gallery checks.
 */
fun interface Lines {
    operator fun invoke(key: String, vararg slots: Pair<String, Any>): String
}

/** One state of a piece, with its name under it (a gallery label, typed in English, as on the website). */
@Composable
fun Cell(name: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(bottom = Tokens.space4), Arrangement.spacedBy(Tokens.space2)) {
        content()
        BasicText(name, style = LocalType.current.body.copy(fontSize = Tokens.textSm, color = Tokens.cText2))
    }
}

/** A group of states, such as one kind of button. */
@Composable
fun Head(name: String) {
    BasicText(name, Modifier.padding(vertical = Tokens.space2).semantics { heading() }, style = LocalType.current.display.copy(fontSize = Tokens.textLg))
}

/** The states of an entry, one under the other. */
@Composable
fun States(content: @Composable ColumnScope.() -> Unit) = Column(content = content)

/** A source that already holds one interaction, so the gallery shows that look standing still (Mobile Design § 10). */
@Composable
fun still(look: String): MutableInteractionSource {
    val source = remember { MutableInteractionSource() }
    LaunchedEffect(source) {
        // The source keeps no history: wait a frame, so the button already listens when the interaction comes.
        withFrameNanos { }
        val held: Interaction = when (look) {
            "hover" -> HoverInteraction.Enter()
            "focus" -> FocusInteraction.Focus()
            else -> PressInteraction.Press(Offset.Zero)
        }
        source.emit(held)
    }
    return source
}

/**
 * A screen-high box for a frame (the website's `.shot`): the frame scrolls inside it as on a phone, and its bottom tabs
 * or bar stay at its bottom edge.
 */
@Composable
fun Shot(height: Dp = 560.dp, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().height(height).border(1.dp, Tokens.cLockedEdge)) { content() }
}

/** A piece that answers to its frame's width (TopBar, StepParts), shown at the width it has, as inside an AppFrame. */
@Composable
fun AsInFrame(content: @Composable () -> Unit) = BoxWithConstraints {
    CompositionLocalProvider(LocalFrameWidth provides frameWidth(maxWidth, LocalDensity.current.fontScale)) { content() }
}

/** The four main tabs, [current] this page; [looks] gives a tab a still hover, focus or pressed look. */
@Composable
fun mainTabs(t: Lines, current: Int, looks: List<String?> = List(4) { null }, name: String? = null) =
    listOf("nav.home" to R.drawable.ic_house, "nav.practice" to R.drawable.ic_rotate_ccw, "nav.progress" to R.drawable.ic_trophy, "nav.settings" to R.drawable.ic_settings)
        .mapIndexed { i, (key, icon) -> NavItem(t(key), icon, i == current, looks[i]?.let { still(it) }, name?.let { "${t(key)}, $it" }) }

/** The three parts of a lesson. */
fun lessonParts(t: Lines) = listOf(t("part.learn") to R.drawable.ic_book_open, t("part.quiz") to R.drawable.ic_list_checks, t("part.check") to R.drawable.ic_camera)
