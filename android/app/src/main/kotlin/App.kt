package ph.fslquest.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.serialization.Serializable
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.Icon
import ph.fslquest.ui.R
import ph.fslquest.ui.theme.FslTheme
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** The start screen's address. Each feature adds its own screens here, opened with IDs only (code-structure § 3). */
@Serializable
data object Start

/** The navigation host. In S1 it has one start screen; the screens are seen in the gallery (UB-10). */
@Composable
fun App(text: Text) {
    FslTheme {
        NavHost(rememberNavController(), startDestination = Start) {
            composable<Start> { StartScreen(text) }
        }
    }
}

/** The app's name, one line and one icon, in both fonts: the same start page as the website's. */
@Composable
private fun StartScreen(text: Text) {
    val type = LocalType.current
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal = Tokens.space4, vertical = Tokens.space6),
        verticalArrangement = Arrangement.spacedBy(Tokens.space3),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(R.drawable.ic_tree_palm, color = Tokens.cPrimary)
        BasicText(
            text.t(TextKeys.brand),
            Modifier.semantics { heading() },
            style = type.display.copy(fontSize = Tokens.text3xl, textAlign = TextAlign.Center),
        )
        BasicText(text.t(TextKeys.s02_lead), style = type.body.copy(fontSize = Tokens.textLg, textAlign = TextAlign.Center))    }
}
