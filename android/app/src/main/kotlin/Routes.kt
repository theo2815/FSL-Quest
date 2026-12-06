package ph.fslquest.app

import androidx.navigation.NavController
import kotlinx.serialization.Serializable
import ph.fslquest.core.CardId
import ph.fslquest.core.ChallengeId
import ph.fslquest.core.FinalQuestId
import ph.fslquest.core.LessonId

// The app's addresses. They carry IDs only (F-039, F-076); each feature opens another through Nav, never directly.

/** The first open's text-language choice (SCR-01), then Welcome (SCR-02); both leave the back stack at Home (S2-20). */
@Serializable
data object LanguageRoute

@Serializable
data object WelcomeRoute

/** Home (SCR-09), registered by homeGraph. */
@Serializable
data object HomeRoute

/** A course's quest map (SCR-10), by its card name. */
@Serializable
data class CourseRoute(val card: String)

@Serializable
data object SettingsRoute

/** The privacy notice, read only (SCR-03): its sign-up version comes with accounts (S4). */
@Serializable
data object PrivacyRoute

/** A lesson run, by its lesson ID. Its screen is registered by sessionGraph (S2-15b). */
@Serializable
data class LessonRoute(val id: String)

/**
 * A main tab (F-186): Home always at the bottom and at most one other tab above it, so tabs never pile up, Back from a
 * tab returns to Home and Back from Home leaves the app.
 */
fun NavController.openTab(route: Any) {
    if (route == HomeRoute && popBackStack<HomeRoute>(inclusive = false)) return
    navigate(route) {
        popUpTo<HomeRoute>()
        launchSingleTop = true
    }
}

/** How a screen moves on: the website's Nav in web/src/routes/wiring.ts. */
class Nav(private val controller: NavController, private val finish: () -> Unit) {
    fun lesson(id: LessonId) = controller.navigate(LessonRoute(id.v))
    fun course(card: CardId) = controller.navigate(CourseRoute(card.v))

    // shortcut: no screen until S2-24, which adds ChallengeRoute and FinalQuestRoute
    @Suppress("UNUSED_PARAMETER")
    fun challenge(id: ChallengeId) {}

    // shortcut: no screen until S2-24
    @Suppress("UNUSED_PARAMETER")
    fun finalQuest(id: FinalQuestId) {}

    /** The tab callbacks of the main screens. */
    fun tab(route: Any) = controller.openTab(route)
    fun language() = controller.navigate(LanguageRoute)
    fun welcome() = controller.navigate(WelcomeRoute) { launchSingleTop = true }
    fun settings() = controller.navigate(SettingsRoute) { launchSingleTop = true }
    fun privacy() = controller.navigate(PrivacyRoute) { launchSingleTop = true }

    /** Home with nothing under it: Back from Home leaves the app, never back to the first open's screens or a tab. */
    fun home() = controller.navigate(HomeRoute) {
        popUpTo(controller.graph.id) { inclusive = true }
        launchSingleTop = true
    }

    /** Pops one entry, or leaves the app when the start screen is the last one. */
    fun back() {
        if (controller.previousBackStackEntry == null) finish() else controller.popBackStack()
    }
}
