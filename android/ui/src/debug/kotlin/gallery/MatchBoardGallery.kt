package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.MatchBoard
import ph.fslquest.ui.MatchItem
import ph.fslquest.ui.OptionState

/**
 * Gallery entry of MatchBoard: a board at rest, one with a right pair, a chosen sign and a pair that is not one, and signs
 * as video. The
 * second board's open meaning is D, so no two controls on the page sound the same.
 */
@Composable
fun MatchBoardGallery(t: Lines) = States {
    Cell("rest") {
        MatchBoard(listOf("match.s1", "match.s2", "match.s3").map { MatchItem(t(it)) }, listOf("letter.b", "letter.a", "letter.c").map { MatchItem(t(it)) }, { _, _ -> })
    }
    Cell("a right pair, a chosen sign, not a pair") {
        MatchBoard(
            listOf(
                MatchItem(t("match.s1"), OptionState.RIGHT, t("mark.right")),
                MatchItem(t("match.s2"), mark = t("mark.chosen"), chosen = true),
                MatchItem(t("match.s3"), OptionState.MISS, t("mark.notpair")),
            ),
            listOf(
                MatchItem(t("letter.a"), OptionState.RIGHT, t("mark.right")),
                MatchItem(t("letter.d")),
                MatchItem(t("letter.c"), OptionState.MISS, t("mark.notpair")),
            ),
            { _, _ -> },
        )
    }
    Cell("signs as video") {
        MatchBoard(listOf("match.s1", "match.s2").map { MatchItem(t(it), photo = false) }, listOf("letter.e", "letter.d").map { MatchItem(t(it)) }, { _, _ -> })
    }
}
