package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.StatusChip

/** Gallery entry of StatusChip: every state, with a real line for each. */
@Composable
fun StatusChipGallery(t: Lines) = States {
    val lines = mapOf(
        ChipStatus.OFFLINE to "chip.offline", ChipStatus.BACKED_UP to "chip.backedup", ChipStatus.WAITING to "chip.waiting",
        ChipStatus.ON_PHONE to "chip.onphone", ChipStatus.READY_OFFLINE to "s52.ready", ChipStatus.NEEDS_INTERNET to "s10.need",
        ChipStatus.CAMERA_ON to "cam.on", ChipStatus.CAMERA_OFF to "cam.off", ChipStatus.PUBLISHED to "s79b.pub",
        ChipStatus.PRACTICE to "s37.mark", ChipStatus.TIME_LEFT to "s56.time", ChipStatus.LAST_MINUTE to "s56.time",
    )
    for ((status, key) in lines) {
        Cell(status.mark) { StatusChip(status, t(key, "time" to if (status == ChipStatus.LAST_MINUTE) "0:58" else "12:40")) }
    }
}
