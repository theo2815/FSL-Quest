package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.CameraFrame
import ph.fslquest.ui.CameraState
import ph.fslquest.ui.CameraStep
import ph.fslquest.ui.HoldRing
import ph.fslquest.ui.theme.Tokens

/**
 * Gallery entry of CameraFrame: getting ready, ready, signing, can't see your hands, camera off. Each in a CameraStep,
 * as on a screen, so "Skip for now" sits under every frame (each skip named with its state, so none sound the same).
 */
@Composable
fun CameraFrameGallery(t: Lines) = States {
    val skip = t("btn.skip")
    val try1 = t("cam.try1", "n" to 1, "total" to 3)
    Cell("getting ready") {
        CameraStep(skip, {}, name = "$skip, getting ready") { CameraFrame(CameraState.GETTING_READY, t("s18a.title"), t("cam.on")) }
    }
    Cell("ready: the guide box, mirror view, try 1 of 3") {
        CameraStep(skip, {}, name = "$skip, ready") { CameraFrame(CameraState.READY, t("cam.guide"), t("cam.on"), mirror = t("cam.mirror"), tries = try1) }
    }
    Cell("signing: the hold ring") {
        CameraStep(skip, {}, name = "$skip, signing") {
            CameraFrame(CameraState.SIGNING, t("s20.now", "sign" to "A"), t("cam.on"), mirror = t("cam.mirror"), tries = try1) {
                HoldRing(1f / 3, t("s20.time", "s" to 2), color = Tokens.cOnPrimary)
            }
        }
    }
    Cell("can't see your hands: no try used") {
        CameraStep(skip, {}, name = "$skip, no hands") { CameraFrame(CameraState.NO_HANDS, t("s20b.alert"), t("cam.on"), mirror = t("cam.mirror"), tries = t("cam.notry")) }
    }
    Cell("camera off, with the Final Quest note") {
        CameraStep(skip, {}, note = t("s30.note"), name = "$skip, camera off") { CameraFrame(CameraState.OFF, t("s16.f3"), t("cam.off")) }
    }
}
