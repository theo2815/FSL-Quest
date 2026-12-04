package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.HeadLine
import ph.fslquest.ui.OtherMeaning
import ph.fslquest.ui.SignCard
import ph.fslquest.ui.SignerBox
import ph.fslquest.ui.SignerKind
import ph.fslquest.ui.SignerState

/**
 * Gallery entry of SignCard: the meaning closed; the meaning open with half speed on; a photo with no video tools. The
 * first card has Pause and the second Half speed, and the three meanings differ (there are two sign words, so the
 * photo shows the letter itself), so no two controls sound the same.
 */
@Composable
fun SignCardGallery(t: Lines) = States {
    val howto = listOf("howto.shape", "howto.where", "howto.move").map { HeadLine(t(it), t("reviewer.words")) }
    val mistake = HeadLine(t("note.mistake"), t("reviewer.words"))
    fun others(sign: String) = listOf(OtherMeaning(t("meaning.other1"), t("$sign.other1")), OtherMeaning(t("meaning.other2"), t("$sign.other2")))
    Cell("the meaning closed, with \"Also signed as\"") {
        SignCard(
            { SignerBox(t("s12c.video")) }, t("s12b.word"), t("meaning.more"), others("s12b"), howto,
            pauseLabel = t("btn.pause"), mistake = mistake, also = HeadLine(t("note.also"), t("reviewer.words")),
        )
    }
    Cell("the meaning open; half speed on") {
        SignCard(
            { SignerBox(t("signer.half"), state = SignerState.HALF) }, t("s12a.word"), t("meaning.more"), others("s12a"), howto,
            halfLabel = t("btn.half"), half = true, open = true, mistake = mistake,
        )
    }
    Cell("a photo (a letter holds still): no video tools") {
        SignCard({ SignerBox(t("s12a.photo"), kind = SignerKind.PHOTO) }, t("letter.a"), t("meaning.more"), others("s12a"), howto, mistake = mistake)
    }
}
