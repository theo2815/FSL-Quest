package ph.fslquest.app.real

import android.content.ComponentName
import android.content.pm.ActivityInfo
import android.content.pm.FeatureInfo
import android.content.pm.PackageManager
import android.os.Looper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ph.fslquest.app.AppContainer
import ph.fslquest.app.features.home.HomeViewModel
import ph.fslquest.app.features.home.QuestMapViewModel
import ph.fslquest.app.features.onboarding.OnboardingViewModel
import ph.fslquest.app.features.practice.PracticeViewModel
import ph.fslquest.app.features.progress.ProgressViewModel
import ph.fslquest.app.features.session.ChallengeView
import ph.fslquest.app.features.session.ChallengeViewModel
import ph.fslquest.app.features.session.FinalQuestView
import ph.fslquest.app.features.session.FinalQuestViewModel
import ph.fslquest.app.features.session.LessonView
import ph.fslquest.app.features.session.LessonViewModel
import ph.fslquest.app.features.session.PracticeRunView
import ph.fslquest.app.features.session.PracticeRunViewModel
import ph.fslquest.app.features.settings.SettingsViewModel
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.CardId
import ph.fslquest.core.ChallengeId
import ph.fslquest.core.FinalQuestId
import ph.fslquest.core.LessonId
import ph.fslquest.core.PracticeKind
import ph.fslquest.core.engine.Step
import ph.fslquest.data.Lang
import ph.fslquest.ui.MatchSide

/**
 * SR-16 on Android in S2 (S2-30; F-185; FR-120, FR-125, NFR-46): with Connectivity saying offline every main screen
 * shows the offline label, and the public rows of the SR-16 table run with the network off.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class Sr16Test {
    private val main = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() = Dispatchers.resetMain()

    private fun offline() = testContainer(online = flowOf(false))

    /** Runs the holders' work (Room answers on its own thread) until [done] holds. */
    private fun settle(done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            main.scheduler.advanceUntilIdle()
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            check(System.currentTimeMillis() < end) { "the view did not settle" }
            Thread.sleep(2)
        }
    }

    /** One event, then its saves: every event of a run changes the view once its writes are done. */
    private fun <T> StateFlow<T>.after(event: () -> Unit) {
        val before = value
        event()
        settle { value != before }
    }

    /** Answers the question on screen right: a watch-and-pick by its English label, a Match board pair by pair. */
    private fun <T> StateFlow<T>.answer(c: AppContainer, id: String, labels: List<String>?, pick: (Int) -> Unit, match: (MatchSide, Int) -> Unit) {
        val q = runBlocking { c.run.get(id) }!!.let { (it.plan.steps[it.state.index] as Step.Quiz).item }
        if (labels != null) return after { pick(labels.indexOf(c.content.signs.getValue(q.sign).meaning.en)) }
        val meanings = q.options.sortedBy { it.v }
        for (s in q.options.indices) {
            after { match(MatchSide.SIGN, s) }
            after { match(MatchSide.MEANING, meanings.indexOf(q.options[s])) }
        }
    }

    private fun lesson(c: AppContainer) =
        LessonViewModel(c, LessonId(L1), c.text.inLang(Lang.EN)).also { vm -> settle { vm.view.value !is LessonView.Loading } }

    @Test
    fun `sr16 FR-125 the offline label shows on Home, the quest map, Practice, Progress and Settings when Connectivity says offline`() {
        val c = offline()
        val home = HomeViewModel(c).also { runBlocking { it.load() } }
        val map = QuestMapViewModel(c, CardId("alphabet")).also { runBlocking { assertTrue(it.load()) } }
        val practice = PracticeViewModel(c).also { runBlocking { it.load() } }
        val progress = ProgressViewModel(c).also { runBlocking { it.load() } }
        val settings = SettingsViewModel(c)
        settle {
            home.state.value?.offline == true && map.state.value?.offline == true && practice.state.value?.offline == true &&
                progress.state.value?.offline == true && settings.state.value.offline
        }
        // Welcome's offline state only says Log in needs the internet, and S2 has no Log in (S2-19, S2-20).
        assertFalse(OnboardingViewModel(c).state.value.offline)
    }

    @Test
    fun `sr16 the offline label shows in a lesson's header`() {
        val vm = lesson(offline())
        settle { (vm.view.value as LessonView.Intro).state.header.offline }
    }

    @Test
    fun `sr16 FR-120 SR-16 NFR-46 a lesson, a Challenge, a Final Quest, practice and Progress run with the network off`() {
        val c = offline()

        val l = lesson(c)
        l.view.after { l.next() }
        repeat(5) { l.view.after { l.next() } }
        repeat(5) {
            l.view.answer(c, L1, (l.view.value as? LessonView.WatchPick)?.state?.options?.map { it.label }, { l.pick(it) }, { s, i -> l.pick(s, i) })
            l.view.after { l.next() }
        }
        l.view.after { l.next() }
        val summary = (l.view.value as LessonView.Summary).state
        assertEquals(3, summary.stars)
        assertTrue(summary.header.offline)

        val ch = ChallengeViewModel(c, ChallengeId(CH), c.text.inLang(Lang.EN)).also { vm -> settle { vm.view.value !is ChallengeView.Loading } }
        val chItems = (ch.view.value as ChallengeView.Start).state.items
        ch.view.after { ch.begin() }
        repeat(chItems) {
            ch.view.answer(c, CH, (ch.view.value as? ChallengeView.WatchPick)?.state?.options?.map { it.label }, { ch.pick(it) }, { s, i -> ch.pick(s, i) })
            ch.view.after { ch.next() }
        }
        assertTrue((ch.view.value as ChallengeView.Result).state.header.offline)

        val fq = FinalQuestViewModel(c, FinalQuestId(FQ), c.text.inLang(Lang.EN)).also { vm -> settle { vm.view.value !is FinalQuestView.Loading } }
        val fqItems = (fq.view.value as FinalQuestView.Start).state.items
        fq.view.after { fq.begin() }
        repeat(fqItems) {
            fq.view.answer(c, FQ, (fq.view.value as? FinalQuestView.WatchPick)?.state?.options?.map { it.label }, { fq.pick(it) }, { s, i -> fq.pick(s, i) })
            fq.view.after { fq.next() }
        }
        assertTrue((fq.view.value as FinalQuestView.Result).state.header.offline)

        // ReplayRng(0) puts each practice question's right answer first.
        val p = PracticeRunViewModel(c, PracticeKind.SHUFFLE, null, c.text.inLang(Lang.EN)).also { vm -> settle { vm.view.value !is PracticeRunView.Loading } }
        while (p.view.value is PracticeRunView.WatchPick) {
            p.view.after { p.pick(0) }
            p.view.after { p.next() }
        }
        val end = (p.view.value as PracticeRunView.End).state
        assertEquals(end.total, end.right)
        assertTrue(end.header.offline)

        val progress = ProgressViewModel(c).also { runBlocking { it.load() } }
        settle { progress.state.value?.offline == true }
        assertTrue(progress.state.value!!.done!!.courses.isNotEmpty())
    }

    @Test
    fun `sr16 SR-16 changing the text language works with the network off`() {
        val c = offline()
        runBlocking { SettingsViewModel(c).setLang(Lang.FIL) }
        assertEquals(Lang.FIL, c.text.lang)
        val vm = LessonViewModel(c, LessonId(L1)).also { vm -> settle { vm.view.value !is LessonView.Loading } }
        val intro = (vm.view.value as LessonView.Intro).state
        assertEquals(c.content.lessons.getValue(LessonId(L1)).intro!!.note.fil, intro.note)
        assertTrue(intro.header.offline)
    }

    @Test
    fun `sr16 NFR-20 SR-16 the app asks for the network-state and camera permissions and for no other, so it cannot open a connection`() {
        val app = RuntimeEnvironment.getApplication()
        val asked = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
        assertEquals(
            setOf("android.permission.ACCESS_NETWORK_STATE", "android.permission.CAMERA"),
            asked.filter { it.startsWith("android.permission.") }.toSet(),
        )
    }

    @Test
    fun `sr16 FR-45 F-246 a phone with no camera can still install the app`() {
        val app = RuntimeEnvironment.getApplication()
        val features = app.packageManager.getPackageInfo(app.packageName, PackageManager.GET_CONFIGURATIONS).reqFeatures.orEmpty()
        for (name in listOf("android.hardware.camera", "android.hardware.camera.front")) {
            assertEquals(name, 0, features.single { it.name == name }.flags and FeatureInfo.FLAG_REQUIRED)
        }
    }

    @Test
    fun `sr16 F-238 a turn of the phone does not recreate the activity`() {
        val app = RuntimeEnvironment.getApplication()
        val handled = app.packageManager.getActivityInfo(ComponentName(app.packageName, "ph.fslquest.app.MainActivity"), 0).configChanges
        val turn = ActivityInfo.CONFIG_ORIENTATION or ActivityInfo.CONFIG_SCREEN_SIZE or ActivityInfo.CONFIG_KEYBOARD_HIDDEN
        assertEquals(turn, handled and turn)
    }

    private companion object {
        const val L1 = "lesson-alphabet-1"
        const val CH = "challenge-alphabet-1"
        const val FQ = "final-alphabet"
    }
}
