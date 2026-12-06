package ph.fslquest.app.real

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ph.fslquest.app.AppContainer
import ph.fslquest.app.features.session.LearnState
import ph.fslquest.app.features.session.LessonView
import ph.fslquest.app.features.session.LessonViewModel
import ph.fslquest.app.features.settings.SettingsViewModel
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.LessonId
import ph.fslquest.core.rules.Best
import ph.fslquest.data.Lang

/**
 * A text-language switch in the middle of a lesson (S2-20; F-031; FR-17, FR-19): Settings changes the container's text,
 * and the lesson, opened again from its saved run, is at the same card with the same stars, in the new words.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class LanguageSwitchTest {
    private val main = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun settle(done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            main.scheduler.advanceUntilIdle()
            if (done()) return
            check(System.currentTimeMillis() < end) { "the view did not settle" }
            Thread.sleep(2)
        }
    }

    /** The lesson opened with the container's text, as its address opens it. */
    private fun open(c: AppContainer) =
        LessonViewModel(c, LessonId(L1)).also { vm -> settle { vm.view.value !is LessonView.Loading } }

    private fun LessonViewModel.tap(f: LessonViewModel.() -> Unit) {
        val before = view.value
        f()
        settle { view.value != before }
    }

    /** The third sign card of Lesson 1, in English. */
    private fun atThirdCard(c: AppContainer): LearnState {
        val vm = open(c)
        repeat(3) { vm.tap { next() } }
        return (vm.view.value as LessonView.Learn).state
    }

    private fun learn(vm: LessonViewModel): LearnState {
        val v = vm.view.value
        assertTrue("the view is $v", v is LessonView.Learn)
        return (v as LessonView.Learn).state
    }

    @Test
    fun `FR-17 FR-18 switching the language in the middle of a card keeps the position and the stars`() {
        val c = testContainer()
        val best = Best(quiz = 5, stars = 3, points = 50, completed = true, quizPassed = true, signCheckPassed = false)
        val saved = runBlocking { c.best.save(L1, best) }
        val before = atThirdCard(c)
        runBlocking { SettingsViewModel(c).setLang(Lang.FIL) }
        val after = learn(open(c))
        assertEquals(before.count, after.count)
        assertEquals(before.sign.id, after.sign.id)
        assertEquals(saved, runBlocking { c.best.get(L1) })
    }

    @Test
    fun `FR-19 a sign card gives the meaning in the other two languages after a switch`() {
        val c = testContainer()
        val id = atThirdCard(c).sign.id
        val meaning = c.content.signs.getValue(id).meaning
        runBlocking { SettingsViewModel(c).setLang(Lang.CEB) }
        val card = learn(open(c)).sign
        assertEquals(meaning.ceb, card.word)
        assertEquals(meaning.en to meaning.fil, card.others)
    }

    private companion object {
        const val L1 = "lesson-alphabet-1"
    }
}
