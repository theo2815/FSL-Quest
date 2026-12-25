package ph.fslquest.ui.gallery

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.ui.CameraFrame
import ph.fslquest.ui.CameraState
import ph.fslquest.ui.CameraStep
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/**
 * Gallery entry of CameraFrame: getting ready, ready, hands seen, a picture in the slot, signing, can't see your
 * hands, a dark room, camera off. Each in a CameraStep, as on a screen, so "Skip for now" sits under every frame (each skip named with its state, so none sound the same).
 */
@Composable
fun CameraFrameGallery(t: Lines) = States {
    val skip = t("btn.skip")
    val try1 = t("cam.try1", "n" to 1, "total" to 3)
    Cell("getting ready") {
        CameraStep(skip, {}, name = "$skip, getting ready") { CameraFrame(CameraState.GETTING_READY, t("s18a.title"), t("cam.on")) }
    }
    Cell("getting ready, the camera not open yet") {
        CameraStep(skip, {}, name = "$skip, not open yet") { CameraFrame(CameraState.GETTING_READY, t("s18a.title"), t("cam.off"), cameraOff = true) }
    }
    Cell("ready: the words in the strip, mirror view, try 1 of 3") {
        CameraStep(skip, {}, name = "$skip, ready") { CameraFrame(CameraState.READY, t("cam.guide"), t("cam.on"), mirror = t("cam.mirror"), tries = try1) }
    }
    Cell("hands seen: before a try is used") {
        CameraStep(skip, {}, name = "$skip, hands seen") { CameraFrame(CameraState.HANDS_SEEN, t("cam.handsSeen"), t("cam.on"), mirror = t("cam.mirror"), tries = try1) }
    }
    Cell("ready with a plain element as the picture: mirrored behind the strip") {
        CameraStep(skip, {}, name = "$skip, picture") {
            CameraFrame(CameraState.READY, t("cam.guide"), t("cam.on"), mirror = t("cam.mirror"), tries = try1, preview = {
                BasicText("F", style = LocalType.current.display.copy(fontSize = Tokens.text2xl, color = Tokens.cOnPrimary))
            })
        }
    }
    Cell("signing: the sign asked for, no clock") {
        CameraStep(skip, {}, name = "$skip, signing") { CameraFrame(CameraState.SIGNING, t("s20.now", "sign" to "A"), t("cam.on"), mirror = t("cam.mirror"), tries = try1) }
    }
    Cell("can't see your hands: no try used") {
        CameraStep(skip, {}, name = "$skip, no hands") { CameraFrame(CameraState.NO_HANDS, t("s20b.alert.nohand"), t("cam.on"), mirror = t("cam.mirror"), tries = t("cam.notry")) }
    }
    Cell("a dark room: the message above the middle of the picture") {
        CameraStep(skip, {}, name = "$skip, dark room") { CameraFrame(CameraState.READY, t("cam.guide"), t("cam.on"), mirror = t("cam.mirror"), tries = try1, dark = t("cam.dark")) }
    }
    Cell("camera off, with the Final Quest note") {
        CameraStep(skip, {}, note = t("s30.note"), name = "$skip, camera off") { CameraFrame(CameraState.OFF, t("s16.f3"), t("cam.off")) }
    }
}
