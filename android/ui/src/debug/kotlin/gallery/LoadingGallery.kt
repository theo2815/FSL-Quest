package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Loading

/** Gallery entry of Loading: the turning circle with words (still under reduced motion), and tan blocks. */
@Composable
fun LoadingGallery(t: Lines) = States {
    Cell("a turning circle and words") { Loading(t("s87c.load")) }
    Cell("tan blocks and words") { Loading(t("signer.loading"), blocks = 3) }
}
