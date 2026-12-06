package ph.fslquest.app.features.account

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import ph.fslquest.app.AppContainer
import ph.fslquest.app.Nav
import ph.fslquest.app.PrivacyRoute

/** SCR-03 read only, opened from Settings (S2-20, F-182): Back is its only way out. Its sign-up events come with S4. */
fun NavGraphBuilder.accountGraph(c: AppContainer, nav: Nav) {
    composable<PrivacyRoute> {
        PrivacyNoticeScreen(PrivacyNoticeState(PrivacyStatus.READ), c.text, onBack = nav::back, onAgree = {}, onNotNow = {}, onTryAgain = {}, onGuest = {})
    }
}
