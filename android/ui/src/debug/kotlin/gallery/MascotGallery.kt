package ph.fslquest.ui.gallery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.Crossing
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.R
import ph.fslquest.ui.Travel
import ph.fslquest.ui.bao
import ph.fslquest.ui.theme.Tokens

/** One use per mood (every face but Blink), each shown with the line of its first UI state. */
private val MOODS = listOf("welcome", "check-passed", "check-retry", "checker-loading", "quest-ready", "quest-passed", "empty-progress", "new-badge")

/**
 * Gallery entry of Mascot (CH-11C, the twin of the website's): every body still, a portrait for each of the eight moods
 * beside its line (Hello with its Blink, Hooray and Wait move once), small, the walk and swim cycles of the crossing, and
 * the lesson island after a crossing (a revisit: Bao already on the next island, CH-11G; the crossing itself is SCR-24a).
 * Hidden: the gallery's "Character off" link. The instruction and the button under it stay when the character is hidden
 * (NFR-23); the button plays the moves again.
 */
@Composable
fun MascotGallery(t: Lines) = States {
    val catalog = bao().catalog
    val uses = catalog.getJSONObject("uses")
    var played by remember { mutableIntStateOf(0) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Tokens.space4)) {
        for (body in catalog.getJSONObject("assets").getJSONObject("bodies").keys()) Cell(body) { Mascot(pose = body) }
    }
    key(played) {
        for (use in MOODS) {
            val u = uses.getJSONObject(use)
            val line = u.getJSONObject("states").let { it.getString(it.keys().next()) }
            Cell("$use: ${u.getString("face")}") { Mascot(use = use, line = t(line)) }
        }
    }
    Cell("small") { Mascot(pose = "hooray", line = t("s21.bubble"), small = true) }
    Cell("small, beside a longer line") { Mascot(use = "next-step", line = t("s87b.bubble"), small = true) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Tokens.space4)) {
        for (kind in listOf("walk", "swim")) Cell(kind) { Travel(kind) }
    }
    Cell("lesson-completed, a revisit: already on the next island") {
        val island = t("bao.lesson.island", "n" to 2)
        Mascot(
            use = "lesson-completed", line = t("bao.lesson.completed"),
            crossing = Crossing(t("bao.lesson.arrival", "island" to island, "topic" to t("bao.lesson.topic.l2")), t("bao.lesson.skip"), arrived = true),
        )
    }
    Cell("the words and the action stay when the character is hidden") {
        Instruction(R.drawable.ic_play, t("s35b.ins"))
        Button(t("btn.tryagain"), { played++ }, kind = ButtonKind.SECOND, icon = R.drawable.ic_play)
    }
}
