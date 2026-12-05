package ph.fslquest.app.features.classes

import androidx.compose.runtime.CompositionLocalProvider
import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.core.SignId
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.LocalSheetInPlace

// The exam and its item are samples.
private fun Text.flag() = CameraWrongState(sampleSign("sign-a", TextKeys.letter_a), "Alphabet Check 1", 4)

/** A sample sign of the classes samples: its ID and its meaning in the text language. */
internal fun Text.sampleSign(id: String, key: TextKey) = SignRef(SignId(id), t(key))

private fun sample(mockup: String, state: (Text) -> CameraWrongState, send: String?) =
    Sample(mockup, mapOf("onSend" to send, "onClose" to "scr-58a")) { text, on ->
        CompositionLocalProvider(LocalSheetInPlace provides true) {
            AppFrame { CameraWrongSheet(state(text), text, onSend = on("onSend"), onClose = on("onClose")) }
        }
    }

/** The gallery's sample states of SCR-60 (never in a release build), drawn open in place so the checks and the pictures
 *  see them. */
val cameraWrongSheetSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-60a", { it.flag() }, "scr-60b"),
        sample(mockup = "scr-60b", { it.flag().copy(saved = true) }, null),
    ),
)
