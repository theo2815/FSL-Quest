package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.Field
import ph.fslquest.ui.FieldKind

/**
 * Gallery entry of Field: every kind (a name is one line that wraps), and rest, focus, error (after the user left the
 * field) and off with its reason. A date says its value in words under it (AF-16); a date or a time opens its picker.
 * The first field holds an error that waits: leave it to see it.
 */
@Composable
fun FieldGallery(t: Lines) = States {
    Cell("rest: the error waits until you leave the field") { Field(t("s72.label"), hint = t("s72.hint"), error = t("s72b.err"), maxLength = 60) }
    Cell("focus") { Field(t("s04.first"), value = "Ana", interactionSource = still("focus")) }
    Cell("error, after the user left the field") { Field(t("s04.first"), error = t("s04.err"), left = true) }
    Cell("search") { Field(t("s78.search"), kind = FieldKind.SEARCH, hint = t("s78.hint")) }
    Cell("number") { Field(t("s83.limit"), kind = FieldKind.NUMBER, value = "20", hint = t("s83.limithint")) }
    Cell("date, in words under it") {
        Field(
            t("s79.due"), kind = FieldKind.DATE, value = "2026-12-05", hint = t("s79.duehint"), done = t("btn.done"), cancel = t("btn.cancel"),
            words = t("date.words", "wd" to t("date.wd6"), "m" to t("date.m12"), "d" to 5),
        )
    }
    Cell("time") { Field(t("s83.time"), kind = FieldKind.TIME, value = "09:00", done = t("btn.done"), cancel = t("btn.cancel")) }
    Cell("long text with a count") { Field(t("s79.note"), kind = FieldKind.LONG, value = t("cl.note"), maxLength = 500, hint = t("s79.count")) }
    Cell("name: one line, never a line break") { Field(t("s79.name"), kind = FieldKind.NAME, value = "Greetings", maxLength = 60) }
    Cell("name, 60 characters: wraps, never hidden") {
        Field(t("s79.name"), kind = FieldKind.NAME, value = "Greeting, thanks and goodbyes for our Grade 9 Narra FSL Club", maxLength = 60)
    }
    Cell("the class code") { Field(t("s50.label"), kind = FieldKind.CODE, hint = t("s50.hint")) }
    Cell("the class code, error") { Field(t("s50.label"), kind = FieldKind.CODE, value = "K7P2QX", error = t("s50b.err"), left = true) }
    Cell("off, with its reason") { Field(t("s50.label"), kind = FieldKind.CODE, off = t("s50e.ins")) }
}
