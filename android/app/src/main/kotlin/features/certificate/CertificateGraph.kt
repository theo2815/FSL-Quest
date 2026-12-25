package ph.fslquest.app.features.certificate

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import ph.fslquest.app.AppContainer
import ph.fslquest.app.CertificateRoute
import ph.fslquest.app.Nav
import ph.fslquest.app.StoreFailedScreen
import ph.fslquest.app.tried
import ph.fslquest.core.CARDS
import ph.fslquest.core.CardId
import ph.fslquest.data.TextKeys

/** The course whose certificate is asked: [asked] when its Final Quest is passed, else the Final Quest passed most
 *  recently; null when none is passed. [asked] is outside input: only a course whose Final Quest is passed counts. */
internal suspend fun certificateCard(c: AppContainer, asked: String?): CardId? {
    val best = c.best.all()
    val passed = CARDS.mapNotNull { card ->
        val row = c.content.cards[card]?.let { best[it.finalQuest.id.v] }
        val at = row?.passedAt
        if (row?.completed == true && at != null) card to at else null
    }
    return (passed.firstOrNull { it.first.v == asked } ?: passed.maxByOrNull { it.second })?.first
}

/**
 * The certificate address (S2-24; F-025, F-182, FR-63), the website's routes/certificate. S2 has no account, so every
 * learner is a guest: a guest who passed a Final Quest is told the certificate needs an account, with no sign-up button
 * until accounts exist (S4). With no Final Quest passed it goes to Home. The certificate itself is S4's.
 */
fun NavGraphBuilder.certificateGraph(c: AppContainer, nav: Nav) {
    composable<CertificateRoute> { entry ->
        val route = entry.toRoute<CertificateRoute>()
        var shown by remember { mutableStateOf<Boolean?>(null) } // null while the stored rows are read
        var failed by remember { mutableStateOf(false) }
        var tries by remember { mutableIntStateOf(0) }
        LaunchedEffect(route, tries) { failed = !tried { shown = certificateCard(c, route.card) != null } }
        if (failed) StoreFailedScreen(c.text, nav, { failed = false; tries++ })
        if (shown == false) LaunchedEffect(Unit) { nav.home() } // navigates from the main thread, as the quest map's
        // offline = false: its offline variant talks about the sign-up button, which a guest does not see yet.
        if (shown == true) CertificateNeedsAccountScreen(
            CertificateNeedsAccountState(TextKeys.s10_final, offline = false, accounts = c.accounts),
            c.text,
            onClose = { nav.home() },
            onSignUp = {},
            onNotNow = { nav.home() },
        )
    }
}
