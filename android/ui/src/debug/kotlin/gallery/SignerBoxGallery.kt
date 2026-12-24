package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.SignerBox
import ph.fslquest.ui.SignerKind
import ph.fslquest.ui.SignerState

/** Gallery entry of SignerBox: video, photo, demo; half speed on; loading; missing offline; small. */
@Composable
fun SignerBoxGallery(t: Lines) = States {
    Cell("video") { SignerBox(t("signer.video")) }
    Cell("photo") { SignerBox(t("signer.photo"), kind = SignerKind.PHOTO) }
    Cell("photo image") { SignerBox(t("signer.photo"), kind = SignerKind.PHOTO, photoPath = "media/alphabet/a.webp") }
    Cell("demo") { SignerBox(t("signer.demo"), kind = SignerKind.DEMO) }
    Cell("half speed on") { SignerBox(t("signer.half"), state = SignerState.HALF) }
    Cell("loading") { SignerBox(t("signer.loading"), state = SignerState.LOADING) }
    Cell("missing offline: says what to do") { SignerBox(t("signer.missing"), state = SignerState.MISSING) }
    Cell("missing offline, with Try again") { SignerBox(t("signer.missing"), state = SignerState.MISSING, retryLabel = t("btn.tryagain")) }
    Cell("small (in a Match option)") { SignerBox(t("match.s1"), kind = SignerKind.PHOTO, small = true) }
}
