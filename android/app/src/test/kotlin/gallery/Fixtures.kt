package ph.fslquest.app.gallery

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Icon
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.LocalCharacterShown
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

// Self-test fixtures (UB-10), the twins of web/tests/fixtures/: every check must pass on Good and fail on Bad.
// Never in the app (test code only). Raw clickable and colours are fine here: this is not a feature.

val good = Entry("fixture/Good", Kind.FIXTURE, "Good", draw = { text, _ -> Good(text) })
val bad = Entry("fixture/Bad", Kind.FIXTURE, "Bad", draw = { text, _ -> Bad(text) })

@Composable
private fun Good(text: Text) {
    val body = LocalType.current.body
    Column(Modifier.testTag("camera-step"), verticalArrangement = Arrangement.spacedBy(Tokens.space3)) {
        Row(Modifier.testTag("instruction")) { Icon(R.drawable.ic_skip_forward); BasicText(text.t(TextKeys.s17b_ins), style = body) }
        if (LocalCharacterShown.current) BasicText("Bao", Modifier.testTag("mascot"), style = body)
        Row(Modifier.testTag("status=offline")) { Icon(R.drawable.ic_wifi_off); BasicText(text.t(TextKeys.chip_offline), style = body) }
        BasicText(text.t(TextKeys.s02_lead), Modifier.background(Tokens.cBg), style = body)
        Loop(followsReducedMotion = true)
        Box(Modifier.testTag("skip").heightIn(min = Tokens.tapMin).widthIn(min = Tokens.tapMin).clickable(role = Role.Button) {}) {
            BasicText(text.t(TextKeys.btn_skip), style = body)
        }
    }
}

@Composable
private fun Bad(text: Text) {
    val body = LocalType.current.body
    // skip: a camera step with no "Skip for now"
    Column(Modifier.testTag("camera-step"), verticalArrangement = Arrangement.spacedBy(Tokens.space3)) {
        // no-character: the only instruction is inside the character
        if (LocalCharacterShown.current) Box(Modifier.testTag("mascot")) {
            Row(Modifier.testTag("instruction")) { Icon(R.drawable.ic_camera); BasicText(text.t(TextKeys.s17b_ins), style = body) }
        }
        // status: a status with no words
        Row(Modifier.testTag("status=offline")) { Icon(R.drawable.ic_wifi_off) }
        // accessibility: grey text on sand
        BasicText(text.t(TextKeys.s02_lead), Modifier.background(Tokens.cBg), style = body.copy(color = Tokens.cLocked))
        // targets: a 40 dp button
        Box(Modifier.size(40.dp).clickable(role = Role.Button) {}) { BasicText(text.t(TextKeys.btn_ok), style = body) }
        // motion: a loop that still moves under reduced motion
        Loop(followsReducedMotion = false)
        // overflow: a 2000 dp box
        Box(Modifier.requiredWidth(2000.dp).height(Tokens.space2).background(Tokens.cPrimary))
    }
}

@Composable
private fun Loop(followsReducedMotion: Boolean) {
    val still = followsReducedMotion && LocalMotion.current.reduced
    val turn = if (still) 0f else rememberInfiniteTransition().animateFloat(0f, 360f, infiniteRepeatable(tween(1000, easing = LinearEasing))).value
    Box(Modifier.size(Tokens.space6).graphicsLayer { rotationZ = turn }.background(Tokens.cPrimary))
}
