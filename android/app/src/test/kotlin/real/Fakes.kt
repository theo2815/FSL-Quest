package ph.fslquest.app.real

import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.robolectric.RuntimeEnvironment
import ph.fslquest.app.AppContainer
import ph.fslquest.core.BuildKind
import ph.fslquest.core.Clock
import ph.fslquest.core.Content
import ph.fslquest.core.Rng
import ph.fslquest.data.ContentLoader
import ph.fslquest.data.FslDatabase
import ph.fslquest.data.Opened

// What a test of a real state holder is handed (S2-15b): S2-20, S2-22, S2-24 and S2-26 reuse it.

const val NOW = "2026-12-05T09:00:00.000Z"

/** The time stands still until a test moves it. */
class FakeClock(var at: String = NOW) : Clock {
    override fun now() = at
}

/** Replays [ints] in a loop, each taken modulo the bound: the website's replayRng. */
class ReplayRng(private vararg val ints: Int) : Rng {
    private var next = 0
    override fun int(maxExclusive: Int) = if (ints.isEmpty()) 0 else ints[next++ % ints.size] % maxExclusive
}

/** A Room database in memory, what the app gets when the phone refuses storage: FslDatabase.open on a path it cannot open. */
fun memoryDb(): Opened {
    val notAFolder = File.createTempFile("not-a-folder", ".txt").apply { deleteOnExit() }
    return FslDatabase.open(RuntimeEnvironment.getApplication(), File(notAFolder, "x.db").path)
}

/** The real content and numbers the build packs into the assets (shared/content, shared/rules/numbers.json). */
fun realContent(): Content = ContentLoader.fromAssets(RuntimeEnvironment.getApplication().assets, BuildKind.DEV)

/** The app's container over the real content and numbers, a database in memory and the clock, rng and online given. */
fun testContainer(
    clock: Clock = FakeClock(),
    rng: Rng = ReplayRng(0),
    online: Flow<Boolean> = flowOf(true),
    opened: Opened = memoryDb(),
    content: Content = realContent(),
) = AppContainer(RuntimeEnvironment.getApplication(), BuildKind.DEV, clock, rng, opened, online, content)
