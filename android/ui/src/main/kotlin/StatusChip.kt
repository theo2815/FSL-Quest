package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** Each chip state with its mark, so the same state looks the same on every screen (design-system.md § Components). */
enum class ChipStatus(val mark: String, @DrawableRes val icon: Int) {
    OFFLINE("offline", R.drawable.ic_wifi_off), // FR-125
    BACKED_UP("backed-up", R.drawable.ic_cloud_check), // FR-126
    WAITING("waiting", R.drawable.ic_refresh_cw), // FR-126
    ON_PHONE("on-phone", R.drawable.ic_smartphone),
    READY_OFFLINE("ready-offline", R.drawable.ic_download),
    NEEDS_INTERNET("needs-internet", R.drawable.ic_wifi_off),
    CAMERA_ON("camera-on", R.drawable.ic_camera), // FR-54
    CAMERA_OFF("camera-off", R.drawable.ic_camera_off),
    PUBLISHED("published", R.drawable.ic_eye),
    PRACTICE("practice", R.drawable.ic_rotate_ccw),
    TIME_LEFT("time-left", R.drawable.ic_timer), // FR-98
    LAST_MINUTE("last-minute", R.drawable.ic_timer),
}

/** A state in the top bar or on a card. Not a control: it only shows a state, always with an icon and words (NFR-26). */
@Composable
fun StatusChip(status: ChipStatus, text: String, modifier: Modifier = Modifier) {
    // Three tones with a fill, so a state is told by more than the icon (AF-15): calm stays white with a tan edge;
    // "something is off" is tan with a dark edge (dashed while it waits); good is leaf. Each keeps its icon and words.
    var edge = Tokens.cLockedEdge
    var fill = Tokens.cSurface
    var ink = Tokens.cText
    var width = 2.dp
    when (status) {
        ChipStatus.OFFLINE, ChipStatus.NEEDS_INTERNET, ChipStatus.CAMERA_OFF, ChipStatus.WAITING -> { edge = Tokens.cOffline; fill = Tokens.cLocked }
        ChipStatus.BACKED_UP, ChipStatus.READY_OFFLINE, ChipStatus.PUBLISHED -> { edge = Tokens.cRight; fill = Tokens.cRightFill }
        // FR-54: the camera-on mark stands out in the sun colour the whole time the camera is on.
        ChipStatus.CAMERA_ON -> { edge = Tokens.cActionPress; fill = Tokens.cAction; ink = Tokens.cOnAction }
        // The last minute of an exam keeps its size, adds a coral fill and a 4 dp edge; it never flashes.
        ChipStatus.LAST_MINUTE -> { edge = Tokens.cMiss; fill = Tokens.cMissFill; width = 4.dp }
        else -> {}
    }
    // The exam countdown (FR-98): big, 48 dp tall, numbers that do not jump.
    val countdown = status == ChipStatus.TIME_LEFT || status == ChipStatus.LAST_MINUTE
    val size = if (countdown) Tokens.textLg else Tokens.textSm
    val shape = RoundedCornerShape(50)
    Row(
        modifier
            .testTag("status=${status.mark}")
            .semantics(mergeDescendants = true) {}
            .background(fill, shape)
            .then(if (status == ChipStatus.WAITING) Modifier.dashedBorder(width, edge, Tokens.radiusPill) else Modifier.border(width, edge, shape))
            .heightIn(min = if (countdown) Tokens.tapMin else Tokens.space6)
            .padding(horizontal = Tokens.space3 - (width - 2.dp), vertical = Tokens.space1),
        Arrangement.spacedBy(Tokens.space1),
        Alignment.CenterVertically,
    ) {
        Icon(status.icon, Modifier.size(em(size)), ink)
        BasicText(
            text,
            Modifier.weight(1f, fill = false),
            style = LocalType.current.body.copy(fontSize = size, fontWeight = Tokens.weightStrong, color = ink, lineHeight = Tokens.leadingTight.em, fontFeatureSettings = if (countdown) "tnum" else null),
        )
    }
}
