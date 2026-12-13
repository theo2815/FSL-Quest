package ph.fslquest.app.real

import android.app.Application
import java.io.File
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ph.fslquest.app.AppContainer
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.BuildKind
import ph.fslquest.core.Clock
import ph.fslquest.core.LessonId
import ph.fslquest.core.Rng
import ph.fslquest.core.rules.Best
import ph.fslquest.data.FslDatabase
import ph.fslquest.data.StoreMode
import ph.fslquest.data.findLesson
import ph.fslquest.signcheck.CheckState
import ph.fslquest.signcheck.CheckerError
import ph.fslquest.signcheck.CheckerFailure

/** The app's one wiring place (F-012): what every state holder is handed, like the website's getDeps(). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class AppContainerTest {
    private val app: Application = RuntimeEnvironment.getApplication()
    private val clock = Clock { "2026-12-06T09:00:00.000Z" }
    private val rng = object : Rng { override fun int(maxExclusive: Int) = 0 }

    private fun container(dbName: String) = AppContainer(app, clock = clock, rng = rng, opened = FslDatabase.open(app, dbName), online = flowOf(true))

    @Test
    fun theContainerHoldsContentNumbersAndStores() = runBlocking {
        val c = container("container-test.db")
        assertNotNull(findLesson(c.content, LessonId("lesson-alphabet-1")))
        assertEquals(60, c.numbers.quizGate)
        assertEquals(StoreMode.DEVICE, c.storeMode)
        val best = Best(quiz = 80, stars = 2, points = 30, completed = true, quizPassed = true, signCheckPassed = false)
        assertEquals(best, c.best.save("lesson-alphabet-1", best))
        assertEquals(best, c.best.get("lesson-alphabet-1"))
        assertEquals(emptyList<Any>(), c.notes.all())
        assertEquals(null, c.run.latest())
    }

    @Test
    fun theContainerKeepsTheKindItIsGiven() {
        val c = AppContainer(app, BuildKind.NORMAL, clock, rng, FslDatabase.open(app, "kind-test.db"), flowOf(true))
        assertEquals(BuildKind.NORMAL, c.kind)
    }

    @Test
    fun theDefaultCheckerIsUnavailableAndNeverFakesAPass() {
        val checker = container("checker-default.db").checker()
        assertEquals(CheckState.LOADING, checker.state)
        val e = assertThrows(CheckerError::class.java) { runBlocking { checker.start() } }
        assertEquals(CheckerFailure.LOAD, e.failure)
    }

    @Test
    fun theContainerTakesTheCheckerItIsGivenAndANewOneOnEachCall() {
        val c = AppContainer(app, clock = clock, rng = rng, opened = FslDatabase.open(app, "checker-given.db"), online = flowOf(true), checker = { FakeChecker(emptyList()) })
        val first = c.checker()
        assertTrue(first is FakeChecker)
        assertNotSame(first, c.checker())
    }

    @Test
    fun theContainerUsesAnInMemoryDatabaseWhenTheFileOneFails() {
        val notAFolder = File.createTempFile("not-a-folder", ".txt").apply { deleteOnExit() }
        assertEquals(StoreMode.MEMORY, container(File(notAFolder, "x.db").path).storeMode)
    }
}
