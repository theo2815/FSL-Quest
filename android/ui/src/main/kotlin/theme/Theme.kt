package ph.fslquest.ui.theme

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em

/** The two text looks every piece starts from: Atkinson Hyperlegible Next for running text, Lilita One for display only. */
@Immutable
class Type(val body: TextStyle, val display: TextStyle)

/** Motion times in ms. When the phone's animations are off, the moving ones are 0; fades stay (tokens.css). */
@Immutable
data class Motion(val reduced: Boolean, val durFast: Int, val durMove: Int, val durSlow: Int, val durFade: Int)

val LocalType = staticCompositionLocalOf<Type> { error("FslTheme is missing") }
val LocalMotion = staticCompositionLocalOf { motion(reduced = false) }

/** Whether the character is drawn. Only the gallery and its checks turn it off, for every Mascot at once; Mascot draws nothing then (NFR-23). */
val LocalCharacterShown = staticCompositionLocalOf { true }

fun motion(reduced: Boolean) =
    if (reduced) Motion(true, ReducedMotionTokens.durFast, ReducedMotionTokens.durMove, ReducedMotionTokens.durSlow, Tokens.durFade)
    else Motion(false, Tokens.durFast, Tokens.durMove, Tokens.durSlow, Tokens.durFade)

/**
 * The app's look: the packed fonts (copied from shared/fonts/ into the assets at build time), the page colour,
 * and the reduced-motion flag: on when the app's Pause motion setting is [paused] (FR-10), or when the phone's
 * "Remove animations" setting is on (read once). Pieces read the flag, never the settings.
 */
@Composable
fun FslTheme(paused: Boolean = false, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val phoneReduced = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val type = remember {
        val atkinson = "fonts/AtkinsonHyperlegibleNext[wght].ttf"
        val body = FontFamily(
            Font(atkinson, context.assets, Tokens.weightBody, variationSettings = FontVariation.Settings(FontVariation.weight(Tokens.weightBody.weight))),
            Font(atkinson, context.assets, Tokens.weightStrong, variationSettings = FontVariation.Settings(FontVariation.weight(Tokens.weightStrong.weight))),
        )
        val display = FontFamily(Font("fonts/LilitaOne-Regular.ttf", context.assets))
        Type(
            body = TextStyle(fontFamily = body, fontWeight = Tokens.weightBody, fontSize = Tokens.textMd, lineHeight = Tokens.leadingBody.em, color = Tokens.cText),
            display = TextStyle(fontFamily = display, fontWeight = FontWeight.Normal, lineHeight = Tokens.leadingTight.em, color = Tokens.cText),
        )
    }
    CompositionLocalProvider(LocalType provides type, LocalMotion provides motion(paused || phoneReduced)) {
        Box(Modifier.fillMaxSize().background(Tokens.cBg)) { content() }
    }
}
