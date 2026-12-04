package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.R
import ph.fslquest.ui.RewardBurst

/** Gallery entry of RewardBurst: it pops in once (still under reduced motion), and the still picture itself. */
@Composable
fun RewardBurstGallery(t: Lines) = States {
    Cell("plays once") { RewardBurst(t("s21.word"), line = t("s21.line", "sign" to "A")) }
    Cell("still: what reduced motion shows") { RewardBurst(t("s31a.title"), line = t("s31a.line", "n" to 18, "total" to 20), still = true) }
    Cell("still: Challenge mastered (SCR-28a)") { RewardBurst(t("s28a.title"), icon = R.drawable.ic_star, still = true) }
    Cell("still: the longest single reward word (SCR-32)") { RewardBurst(t("s32.word"), icon = R.drawable.ic_graduation_cap, still = true) }
}
