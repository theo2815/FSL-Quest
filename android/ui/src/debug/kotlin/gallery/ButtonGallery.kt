package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.R

private val looks = listOf("hover", "focus", "pressed")

/**
 * Gallery entry of Button: every kind in every state. Hover, focus and pressed are shown standing still. The same words
 * stand on many buttons here, so each gets a TalkBack name with its state (the accessibility check fails on two
 * buttons that sound the same).
 */
@Composable
fun ButtonGallery(t: Lines) {
    val kinds = listOf(
        ButtonKind.MAIN to "btn.continue", ButtonKind.GO to "btn.start", ButtonKind.SECOND to "btn.tryagain",
        ButtonKind.QUIET to "btn.notnow", ButtonKind.WARN to "btn.remove",
    )
    States {
        for ((kind, key) in kinds) {
            val k = kind.name.lowercase()
            Head(k)
            Cell("rest") { Button(t(key), {}, kind = kind, name = "${t(key)}, $k") }
            for (look in looks) Cell(look) { Button(t(key), {}, kind = kind, interactionSource = still(look), name = "${t(key)}, $k $look") }
            Cell("off") { Button(t(key), {}, kind = kind, off = true, name = "${t(key)}, $k off") }
            Cell("loading") { Button(t(key), {}, kind = kind, loading = t("signer.loading"), name = "${t("signer.loading")}, $k") }
            Cell("toggle, not chosen") { Button(t("btn.half"), {}, kind = kind, icon = R.drawable.ic_timer, chosen = false, name = "${t("btn.half")}, $k") }
            Cell("chosen") { Button(t("btn.half"), {}, kind = kind, icon = R.drawable.ic_timer, chosen = true, name = "${t("btn.half")}, $k chosen") }
        }
        val back = t("btn.back")
        Head("icon only")
        Cell("rest · $back") { Button(back, {}, kind = ButtonKind.QUIET, icon = R.drawable.ic_arrow_left, iconOnly = true) }
        for (look in looks) Cell(look) { Button(back, {}, kind = ButtonKind.QUIET, icon = R.drawable.ic_arrow_left, iconOnly = true, interactionSource = still(look), name = "$back, $look") }
        Cell("off") { Button(back, {}, kind = ButtonKind.QUIET, icon = R.drawable.ic_arrow_left, iconOnly = true, off = true, name = "$back, off") }
        Cell("loading") { Button(back, {}, icon = R.drawable.ic_arrow_left, iconOnly = true, loading = t("signer.loading"), name = "${t("signer.loading")}, icon only") }
        Cell("chosen · ${t("btn.pause")}") { Button(t("btn.pause"), {}, kind = ButtonKind.SECOND, icon = R.drawable.ic_pause, iconOnly = true, chosen = true) }
        Head("big, with a second line")
        Cell("rest") { Button(t("lang.fil"), {}, kind = ButtonKind.SECOND, icon = R.drawable.ic_globe, sub = t("lang.fil.sub")) }
        Cell("focus") { Button(t("lang.ceb"), {}, kind = ButtonKind.SECOND, icon = R.drawable.ic_globe, sub = t("lang.ceb.sub"), interactionSource = still("focus")) }
        Cell("game colour") { Button(t("lang.en"), {}, kind = ButtonKind.GO, sub = t("lang.en.sub")) }
    }
}
