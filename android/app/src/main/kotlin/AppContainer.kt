package ph.fslquest.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import ph.fslquest.core.BuildKind
import ph.fslquest.core.Clock
import ph.fslquest.core.Content
import ph.fslquest.core.LessonId
import ph.fslquest.core.Numbers
import ph.fslquest.core.Rng
import ph.fslquest.data.BadgeStore
import ph.fslquest.data.BestStore
import ph.fslquest.data.Connectivity
import ph.fslquest.data.ContentLoader
import ph.fslquest.data.FslDatabase
import ph.fslquest.data.NoteStore
import ph.fslquest.data.Opened
import ph.fslquest.data.RulesLoader
import ph.fslquest.data.RunStore
import ph.fslquest.data.SettingsStore
import ph.fslquest.data.StoreMode
import ph.fslquest.data.Text
import ph.fslquest.signcheck.SignCheckerFactory
import ph.fslquest.signcheck.createUnavailableChecker

/** The app reads the clock here, never in :core; written as the website's Clock writes it (2026-12-06T09:00:00.000Z). */
private object SystemClock : Clock {
    private val format = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)
    override fun now(): String = format.format(Instant.now())
}

private object RandomRng : Rng {
    override fun int(maxExclusive: Int) = Random.nextInt(maxExclusive)
}

/**
 * What every state holder is handed (F-012), the website's Deps in web/src/routes/wiring.ts. Built once by
 * [FslApplication], so every screen shares one database; a test hands in its own clock, rng, database, online and content.
 */
class AppContainer(
    context: Context,
    val kind: BuildKind = BuildKind.DEV,
    val clock: Clock = SystemClock,
    val rng: Rng = RandomRng,
    opened: Opened = FslDatabase.open(context),
    val online: Flow<Boolean> = Connectivity(context).online,
    // shortcut: the database opens and content loads on the main thread at start, fine while it is one lesson and the letters; move both off when the real sign list arrives.
    val content: Content = ContentLoader.fromAssets(context.assets, kind),
    // The one place a checker is made, per run and released by its holder (it holds the camera). The default never fakes a pass;
    // a test hands in a FakeChecker; FslApplication hands in the real one. Not loaded here: the model loads on the first camera step,
    // never at start (F-239).
    val checker: SignCheckerFactory = ::createUnavailableChecker,
    // For :remote, which has no BuildConfig (F-346); app/build.gradle.kts sets them per kind of build. The key is the public one.
    val buildNo: Int = BuildConfig.BUILD_NO,
    val supabaseUrl: String = BuildConfig.SUPABASE_URL,
    val supabaseKey: String = BuildConfig.SUPABASE_KEY,
) {
    val numbers: Numbers = RulesLoader.numbersFromAssets(context.assets)
    val storeMode: StoreMode = opened.mode
    val best = BestStore(opened.db, clock)
    val run = RunStore(opened.db)
    val notes = NoteStore(opened.db)
    val badges = BadgeStore(opened.db)
    val settings = SettingsStore(context)

    /** The activity is being left (onUserLeaveHint) or left the screen (ON_STOP): every camera owner parks its run (FR-54). */
    val stopCamera = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Lessons finished but not yet seen at their summary, which still names what they earned (FR-58, FR-59), and the badges
     *  each had by then. Forgotten when the app ends. */
    val unseenSummaries = mutableMapOf<LessonId, List<String>>()

    // Held as Compose state, so every screen redraws at once when Settings changes them (S2-20, FR-17).
    var text: Text by mutableStateOf(Text.fromAssets(context.assets))
    var paused: Boolean by mutableStateOf(false)

    // shortcut: no account exists until S4; this is the one switch for every log-in and sign-up door
    val accounts: Boolean = false
}
