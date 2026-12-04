package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.ui.FrameWidth
import ph.fslquest.ui.LocalFrameWidth
import ph.fslquest.ui.OptionGrid
import ph.fslquest.ui.OptionState
import ph.fslquest.ui.QuizOption

/** Gallery entry of OptionGrid: four letter options in one column (a phone), then 2 x 2 (from 600 dp), after a miss. */
@Composable
fun OptionGridGallery(t: Lines) = States {
    val options = listOf<@Composable () -> Unit>(
        { QuizOption({}, label = t("letter.a"), state = OptionState.OFF) },
        { QuizOption({}, label = t("letter.b"), state = OptionState.ANSWER, mark = t("mark.answer")) },
        { QuizOption({}, label = t("letter.c"), state = OptionState.OFF) },
        { QuizOption({}, label = t("letter.d"), state = OptionState.MISS, mark = t("mark.notthis")) },
    )
    Cell("phone: one column") { OptionGrid(options) }
    Cell("from 600 dp: 2 x 2") { CompositionLocalProvider(LocalFrameWidth provides FrameWidth.TABLET) { OptionGrid(options) } }
}
