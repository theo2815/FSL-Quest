package ph.fslquest.app

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.InlineStatus
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.Tokens

/** A dev or study build says what it is: stand-in content, signs not reviewed yet (FR-21; the website's +layout.svelte). */
@Composable
fun PreviewLine(text: Text) =
    InlineStatus(R.drawable.ic_info, text.t(TextKeys.build_preview), Modifier.padding(horizontal = Tokens.space4, vertical = Tokens.space2))
