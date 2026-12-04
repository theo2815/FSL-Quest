package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.R

/** Gallery entry of Facts: a list of icon and line, with heads, the big form, and the tiles. */
@Composable
fun FactsGallery(t: Lines) = States {
    Cell("a list") {
        Facts(listOf(Fact(R.drawable.ic_users, t("s92.rows")), Fact(R.drawable.ic_list_checks, t("s92.cols")), Fact(R.drawable.ic_user_minus, t("s92.removed"))))
    }
    Cell("with heads") {
        Facts(listOf(Fact(R.drawable.ic_users, t("cl.name"), t("s51.class.h")), Fact(R.drawable.ic_graduation_cap, t("cl.teacher"), t("s51.teacher.h"))))
    }
    Cell("big") { Facts(listOf(Fact(R.drawable.ic_sparkles, t("s15b.points", "points" to 40))), big = true) }
    Cell("tiles") {
        Facts(
            listOf(
                Fact(R.drawable.ic_star, t("s35.stars.of", "total" to 36), t("s35.stars", "n" to 14)),
                Fact(R.drawable.ic_trophy, t("s35.points.best"), t("s35.points", "n" to 320)),
                Fact(R.drawable.ic_award, t("s35.badges.of", "total" to 6), t("s35.badges", "n" to 2)),
            ),
            tiles = true,
        )
    }
}
