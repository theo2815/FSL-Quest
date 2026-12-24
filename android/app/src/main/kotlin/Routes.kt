package ph.fslquest.app

import androidx.navigation.NavController
import kotlinx.serialization.Serializable
import ph.fslquest.core.CardId
import ph.fslquest.core.ChallengeId
import ph.fslquest.core.FinalQuestId
import ph.fslquest.core.LessonId
import ph.fslquest.core.PracticeKind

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

/** Practice (SCR-36) and Progress (SCR-35), two main tabs (S2-26). */
@Serializable
data object PracticeRoute

@Serializable
data object ProgressRoute

/** The privacy notice, read only (SCR-03): its sign-up version comes with accounts (S4). */
@Serializable
data object PrivacyRoute

/** A lesson run, by its lesson ID. Its screen is registered by sessionGraph (S2-15b). */
@Serializable
data class LessonRoute(val id: String)

/** A Challenge run, by its Challenge ID (S2-24). */
@Serializable
data class ChallengeRoute(val id: String)

/** A Final Quest run, by its Final Quest ID (S2-24). */
@Serializable
data class FinalQuestRoute(val id: String)

/** A practice set (S2-26): [kind] is mistakes, shuffle or lesson, and [lessonId] the lesson a replay plays. Never saved. */
@Serializable
data class PracticeRunRoute(val kind: String, val lessonId: String? = null)

/** Sign Check later: the camera-only run of a lesson, by its lesson ID (S3-26a, FR-134). Never saved. */
@Serializable
data class SignCheckRoute(val lessonId: String)

/** The certificate door (S2-24, FR-63), by its card name; null: the Final Quest passed most recently. */
@Serializable
data class CertificateRoute(val card: String? = null)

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

    fun challenge(id: ChallengeId) = controller.navigate(ChallengeRoute(id.v))
    fun finalQuest(id: FinalQuestId) = controller.navigate(FinalQuestRoute(id.v))
    fun certificate(card: CardId? = null) = controller.navigate(CertificateRoute(card?.v))
    fun practiceRun(kind: PracticeKind, lessonId: LessonId? = null) = controller.navigate(PracticeRunRoute(kind.name.lowercase(), lessonId?.v))

    /** Sign Check later: the camera-only run of a lesson (FR-134). */
    fun signCheck(id: LessonId) = controller.navigate(SignCheckRoute(id.v))

    /** The course's quest map in the place of its Sign Check later run: the run, never resumed, leaves no entry behind, and a
     *  quest map it was opened from is not stacked twice. */
    fun courseAfterSignCheck(card: CardId) = controller.navigate(CourseRoute(card.v)) {
        popUpTo<SignCheckRoute> { inclusive = true }
        launchSingleTop = true
    }

    /** Practice as its tab opens it: a practice set, which is never resumed, leaves no entry behind. */
    fun practice() = controller.openTab(PracticeRoute)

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
