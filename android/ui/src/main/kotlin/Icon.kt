package ph.fslquest.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import ph.fslquest.ui.theme.Tokens

/**
 * One of the packed icons (`R.drawable.ic_*`, generated from shared/icons/, Lucide, ISC licence), drawn in [color].
 * Decorative, so TalkBack skips it: a state always also has words beside its icon (NFR-26).
 * The test tag `icon` lets the gallery's status check see it.
 */
@Composable
fun Icon(@DrawableRes id: Int, modifier: Modifier = Modifier, color: Color = Tokens.cText) {
    Image(painterResource(id), contentDescription = null, modifier.size(Tokens.space5).testTag("icon"), colorFilter = ColorFilter.tint(color))
}
