package ph.fslquest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.Tokens

/** The three layouts of the frames: bottom tabs on a phone, a rail on a tablet, a rail and a side panel on a laptop. */
enum class FrameWidth { PHONE, TABLET, LAPTOP }

/**
 * The layout for [width] at the phone's text size. The website measures its breakpoints in em (37.5em and 64em), so a
 * bigger text size moves a screen to the narrower layout; dividing by the font scale does the same here.
 */
internal fun frameWidth(width: Dp, fontScale: Float): FrameWidth {
    val em = width.value / fontScale
    return when {
        em >= 1024 -> FrameWidth.LAPTOP
        em >= 600 -> FrameWidth.TABLET
        else -> FrameWidth.PHONE
    }
}

/** The layout of the AppFrame around a piece, as the website's `@container app`: the frames inside it answer to it. */
internal val LocalFrameWidth = staticCompositionLocalOf { FrameWidth.PHONE }

/**
 * The shell of every screen (design-system.md § Components), the twin of web/src/lib/ui/AppFrame.svelte: the top bar,
 * the screen's content and, on a main screen, the tabs. One navigation, three layouts, from the frame's own width
 * ([frameWidth]): bottom tabs under 600 dp, a rail from 600 dp, a rail and the side panel beside the content from 1024 dp.
 * The frame pads for the system bars and the keyboard, so a screen never handles insets.
 *
 * @param top the TopBar.
 * @param nav the NavTabs of a main screen; a lesson, a form or a sheet has none.
 * @param side a side panel (the character, a hint): above the content, beside it from 1024 dp.
 * @param bar stays in view under the content while it scrolls: an `ActionRow(sticky = true)`.
 * @param scrolls the content scrolls in the frame. False for a piece that scrolls its own parts (BuilderLayout).
 */
@Composable
fun AppFrame(
    modifier: Modifier = Modifier,
    top: (@Composable () -> Unit)? = null,
    nav: (@Composable () -> Unit)? = null,
    side: (@Composable () -> Unit)? = null,
    bar: (@Composable () -> Unit)? = null,
    scrolls: Boolean = true,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxSize().background(Tokens.cBg).imePadding()) {
        val layout = frameWidth(maxWidth, LocalDensity.current.fontScale)
        CompositionLocalProvider(LocalFrameWidth provides layout) {
            val bottomTabs = nav != null && layout == FrameWidth.PHONE
            Row(Modifier.fillMaxSize()) {
                if (nav != null && !bottomTabs) Box(Modifier.fillMaxHeight()) { nav() }
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    if (top != null) top() else Box(Modifier.windowInsetsPadding(WindowInsets.statusBars))
                    Main(layout, side, scrolls, Modifier.weight(1f), content)
                    // The tabs below pad for the navigation bar themselves; the bar does so only when it is the last thing.
                    if (bar != null) Box((if (bottomTabs) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier).padding(horizontal = Tokens.space4)) { bar() }
                    if (bottomTabs) nav()
                    else if (bar == null) Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
                }
            }
        }
    }
}

@Composable
private fun Main(layout: FrameWidth, side: (@Composable () -> Unit)?, scrolls: Boolean, modifier: Modifier, content: @Composable () -> Unit) {
    val parts = @Composable { modifier: Modifier -> Column(modifier, Arrangement.spacedBy(Tokens.space4)) { content() } }
    val frame = modifier.fillMaxWidth().then(if (scrolls) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(Tokens.space4)
    when {
        side == null -> parts(frame)
        layout == FrameWidth.LAPTOP -> Row(frame, Arrangement.spacedBy(Tokens.space5), Alignment.Top) {
            parts(Modifier.weight(1f))
            Column(
                Modifier.width(320.dp).background(Tokens.cBg2, RoundedCornerShape(Tokens.radiusLg)).padding(Tokens.space4),
                Arrangement.spacedBy(Tokens.space4),
            ) { side() }
        }
        else -> Column(frame, Arrangement.spacedBy(Tokens.space5)) {
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.space4)) { side() }
            parts(if (scrolls) Modifier else Modifier.weight(1f))
        }
    }
}
