package ph.fslquest.ui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.Icon
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** Every packed icon, by its file name (generated from shared/icons/). Read from R so a new icon shows by itself. */
private val icons = R.drawable::class.java.fields.filter { it.name.startsWith("ic_") }.sortedBy { it.name }
    .map { it.name.removePrefix("ic_").replace('_', '-') to it.getInt(null) }

/** Gallery entry of Icon: every packed icon with its file name. Icon has one state. */
@Composable
fun IconGallery() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Tokens.space3), verticalArrangement = Arrangement.spacedBy(Tokens.space3)) {
        for ((name, id) in icons) {
            Row(
                Modifier.width(136.dp).background(Tokens.cSurface, RoundedCornerShape(Tokens.radiusSm)).padding(Tokens.space2),
                horizontalArrangement = Arrangement.spacedBy(Tokens.space2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(id)
                BasicText(name, style = LocalType.current.body.copy(fontSize = Tokens.textSm))
            }
        }
    }
}
