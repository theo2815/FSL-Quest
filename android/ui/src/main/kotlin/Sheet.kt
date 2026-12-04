package ph.fslquest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * Only the gallery and its checks set it: an open Sheet then draws its panel where it stands, not in a window of its
 * own, so the checks and the pictures see it (they read one window).
 */
val LocalSheetInPlace = staticCompositionLocalOf { false }

/**
 * A sheet, the twin of web/src/lib/ui/Sheet.svelte: a bottom sheet under 600 dp of AppFrame (Material 3's, inside :ui
 * only), a centred dialog above. It closes with the back gesture, a tap outside or, on a phone, a swipe down; [onClose]
 * says when the user closed it. Its host screen opens it. The safe choice gets the focus: give its Button `autofocus`.
 *
 * @param open shown while true. The host sets it.
 * @param actions the buttons, stacked at full width, the main one first; they stay in view under words that scroll.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(open: Boolean, title: String, onClose: () -> Unit, actions: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    if (!open) return
    val bottom = LocalFrameWidth.current == FrameWidth.PHONE
    val panel = @Composable { Panel(title, bottom, actions, content) }
    when {
        // A phone's height at most, so the words scroll inside it as in a window.
        LocalSheetInPlace.current -> Box(Modifier.fillMaxWidth().heightIn(max = 560.dp), contentAlignment = Alignment.Center) { panel() }
        bottom -> ModalBottomSheet(
            onDismissRequest = onClose,
            shape = RoundedCornerShape(topStart = Tokens.radiusLg, topEnd = Tokens.radiusLg),
            containerColor = Tokens.cSurface,
            contentColor = Tokens.cText,
            scrimColor = Tokens.cText.copy(alpha = 0.6f),
            dragHandle = { BottomSheetDefaults.DragHandle(color = Tokens.cLockedEdge) },
        ) { panel() }
        else -> Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.padding(Tokens.space4)) { panel() }
        }
    }
}

@Composable
private fun Panel(title: String, bottom: Boolean, actions: (@Composable () -> Unit)?, content: @Composable ColumnScope.() -> Unit) {
    val look = if (bottom) {
        val shape = RoundedCornerShape(topStart = Tokens.radiusLg, topEnd = Tokens.radiusLg)
        Modifier.fillMaxWidth().background(Tokens.cSurface, shape)
    } else {
        val shape = RoundedCornerShape(Tokens.radiusLg)
        Modifier.widthIn(max = 480.dp).fillMaxWidth().edgeBelow(Tokens.cText, Tokens.pressDepth, Tokens.radiusLg)
            .background(Tokens.cSurface, shape).border(3.dp, Tokens.cText, shape)
    }
    Column(look.semantics { paneTitle = title }) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = Tokens.space5, end = Tokens.space5, top = if (bottom) 0.dp else Tokens.space5),
            Arrangement.spacedBy(Tokens.space3),
        ) {
            BasicText(title, Modifier.semantics { heading() }, style = LocalType.current.display.copy(fontSize = Tokens.textXl))
            content()
        }
        // Stacked at full width, the main one first, so no label wraps beside another (AF-5).
        Layout({ actions?.invoke() }, Modifier.fillMaxWidth().padding(start = Tokens.space5, end = Tokens.space5, top = Tokens.space3, bottom = Tokens.space5)) { buttons, constraints ->
            val gap = Tokens.space3.roundToPx()
            val placed = buttons.map { it.measure(Constraints.fixedWidth(constraints.maxWidth)) }
            layout(constraints.maxWidth, placed.sumOf { it.height } + gap * (placed.size - 1).coerceAtLeast(0)) {
                var y = 0
                for (p in placed) { p.placeRelative(0, y); y += p.height + gap }
            }
        }
    }
}
