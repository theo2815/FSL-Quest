package ph.fslquest.app.real

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ph.fslquest.app.AppContainer
import ph.fslquest.app.features.home.CourseId
import ph.fslquest.app.features.home.HomeViewModel
import ph.fslquest.app.features.home.QuestMapViewModel
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.CARDS
import ph.fslquest.core.LessonId
import ph.fslquest.core.StopKind
import ph.fslquest.core.cardStops
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.SavedRun
import ph.fslquest.core.engine.buildPlan
import ph.fslquest.core.engine.startRun
import ph.fslquest.core.rules.Best
import ph.fslquest.ui.StopStatus

/** Home (S2-22; F-067, F-183; FR-22, FR-23, FR-24, FR-125), the twin of the website's home.holder.test.ts, over the
 *  stand-in content and a database in memory. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class HomeViewModelTest {
    private fun home(c: AppContainer) = HomeViewModel(c).also { runBlocking { it.load() } }.state.value!!

    @Test
    fun `FR-22 FR-23 a fresh guest sees only FSL Alphabet open and the three other cards locked`() {
        val s = home(testContainer())
        assertEquals(StopStatus.NOT_STARTED, s.courses.single { it.id == CourseId.ALPHABET }.status)
        assertEquals(listOf(StopStatus.LOCKED, StopStatus.LOCKED, StopStatus.LOCKED), s.courses.filter { it.id != CourseId.ALPHABET }.map { it.status })
        assertTrue("the current card is Alphabet", s.courses.single { it.current }.id == CourseId.ALPHABET)
    }

    @Test
    fun `FR-23 after the last Alphabet lesson has 1 star the other 3 cards open`() {
        val c = testContainer()
        val lessons = alphabetLessons(c)
        runBlocking { for (id in lessons.dropLast(1)) c.best.save(id, STAR) }
        assertEquals("one lesson still has no star", 3, home(c).courses.count { it.status == StopStatus.LOCKED })
        runBlocking { c.best.save(lessons.last(), STAR) }
        assertEquals(emptyList<CourseId>(), home(c).courses.filter { it.status == StopStatus.LOCKED }.map { it.id })
    }

    @Test
    fun `the next step is Lesson 1 and says Start`() {
        val c = testContainer()
        val next = home(c).next!!
        assertEquals(L1, next.id)
        assertEquals(c.content.lessons.getValue(LessonId(L1)).name.en, next.name)
        assertFalse("Start, not Continue", next.started)
    }

    @Test
    fun `with a saved run the next step says Continue`() {
        val c = testContainer()
        val plan = buildPlan(Activity.LESSON, L1, c.content, c.numbers, emptySet(), ReplayRng(0))
        runBlocking { c.run.save(L1, SavedRun(plan, startRun(plan, NOW))) }
        val next = home(c).next!!
        assertEquals(L1, next.id)
        assertTrue("Continue", next.started)
    }

    @Test
    fun `with every Final Quest passed there is no next step`() {
        val c = testContainer()
        runBlocking { for (card in CARDS) for (s in cardStops(c.content, card)) c.best.save(s.id, STAR) }
        val s = home(c)
        assertNull(s.next)
        assertEquals(List(4) { StopStatus.COMPLETED }, s.courses.map { it.status })
    }

    @Test
    fun `Home's offline chip follows Connectivity`() {
        val online = MutableStateFlow(true)
        val vm = HomeViewModel(testContainer(online = online))
        runBlocking { vm.load() }
        idleUntil { vm.state.value?.offline == false }
        online.value = false
        idleUntil { vm.state.value?.offline == true }
        online.value = true
        idleUntil { vm.state.value?.offline == false }
    }

    @Test
    fun `first visit is true until a result exists`() {
        val c = testContainer()
        val map = { QuestMapViewModel(c, CARDS[0]).also { runBlocking { assertTrue(it.load()) } }.state.value!! }
        assertTrue(home(c).firstVisit)
        assertTrue(map().firstVisit)
        runBlocking { c.best.save(L1, Best(quiz = 2, stars = 0, points = 20, completed = false, quizPassed = false, signCheckPassed = false)) }
        assertFalse(home(c).firstVisit)
        assertFalse(map().firstVisit)
    }

    companion object {
        const val L1 = "lesson-alphabet-1"

        /** A completed result with one star. */
        val STAR = Best(quiz = 3, stars = 1, points = 30, completed = true, quizPassed = true, signCheckPassed = false)

        fun alphabetLessons(c: AppContainer) = cardStops(c.content, CARDS[0]).filter { it.kind == StopKind.LESSON }.map { it.id }
    }
}

/** Runs what is waiting on the main thread until [done] holds, for at most 5 seconds. */
fun idleUntil(done: () -> Boolean) {
    val end = System.currentTimeMillis() + 5_000
    while (!done()) {
        check(System.currentTimeMillis() < end) { "timed out" }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        Thread.sleep(10)
    }
}
