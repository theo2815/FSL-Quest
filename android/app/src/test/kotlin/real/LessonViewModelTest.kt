package ph.fslquest.app.real

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ph.fslquest.app.AppContainer
import ph.fslquest.app.features.session.CameraProblem
import ph.fslquest.app.features.session.CameraView
import ph.fslquest.app.features.session.Count
import ph.fslquest.app.features.session.Header
import ph.fslquest.app.features.session.LessonView
import ph.fslquest.app.features.session.LessonViewModel
import ph.fslquest.app.features.session.PairMark
import ph.fslquest.app.features.session.PickMark
import ph.fslquest.app.features.session.PickResult
import ph.fslquest.app.features.session.QuizPassed
import ph.fslquest.app.features.session.isPhoto
import ph.fslquest.app.features.session.photoOf
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.Content
import ph.fslquest.core.LessonId
import ph.fslquest.core.Media
import ph.fslquest.core.QuizItem
import ph.fslquest.core.SignId
import ph.fslquest.core.SignNote
import ph.fslquest.core.TopicId
import ph.fslquest.core.cameraSigns
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.AnswerMark
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.RunEvent
import ph.fslquest.core.engine.SavedRun
import ph.fslquest.core.engine.Step
import ph.fslquest.core.engine.advance
import ph.fslquest.core.engine.buildPlan
import ph.fslquest.core.engine.settleQuiz
import ph.fslquest.core.engine.startRun
import ph.fslquest.core.rules.Best
import ph.fslquest.core.stopUnlocked
import ph.fslquest.data.Lang
import ph.fslquest.data.StoreMode
import ph.fslquest.signcheck.CannotSeeReason
import ph.fslquest.signcheck.CheckAnswer
import ph.fslquest.signcheck.CheckAnswer.CannotSee
import ph.fslquest.signcheck.CheckAnswer.Matched
import ph.fslquest.signcheck.CheckAnswer.NotMatched
import ph.fslquest.signcheck.CheckerFailure
import ph.fslquest.signcheck.MissHint
import ph.fslquest.ui.MatchSide

/**
 * The lesson state holder (S2-15b; F-010, F-012, F-187, F-188; FR-29 to FR-31, FR-56, FR-67, NFR-40) over the real
 * Lesson 1 content, the real numbers and a database in memory: the twin of the website's lesson.holder.test.ts.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class LessonViewModelTest {
    private val main = StandardTestDispatcher()
    private val holders = mutableListOf<ViewModel>()

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() {
        main.end(holders)
        Dispatchers.resetMain()
    }

    /** Runs the holder's work (Room answers on its own thread) until [done] holds. */
    private fun settle(done: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (true) {
            main.scheduler.advanceUntilIdle()
            if (done()) return
            check(System.currentTimeMillis() < end) { "the view did not settle" }
            Thread.sleep(2)
        }
    }

    /** One event, then its saves: every event of a lesson changes the view once its writes are done. */
    private fun LessonViewModel.tap(f: LessonViewModel.() -> Unit) {
        val before = view.value
        f()
        settle { view.value != before }
    }

    private fun started(c: AppContainer, id: String = L1, lang: Lang = Lang.EN) =
        LessonViewModel(c, LessonId(id), c.text.inLang(lang)).also { vm ->
            holders += vm
            settle { vm.view.value !is LessonView.Loading }
        }

    private inline fun <reified V : LessonView> LessonViewModel.at(): V = view.value.let {
        assertTrue("the view is $it", it is V)
        it as V
    }

    private fun saved(c: AppContainer) = runBlocking { c.run.get(L1) }
    private fun best(c: AppContainer) = runBlocking { c.best.get(L1) }
    private fun notes(c: AppContainer) = runBlocking { c.notes.all() }
    private fun label(c: AppContainer, id: SignId) = c.content.signs.getValue(id).meaning.en

    /** The question on screen, from the saved run. */
    private fun item(c: AppContainer): QuizItem = saved(c)!!.let { (it.plan.steps[it.state.index] as Step.Quiz).item }

    /** The note, then the five sign cards: the first question shows. */
    private fun LessonViewModel.toQuiz() {
        at<LessonView.Intro>()
        tap { next() }
        repeat(5) {
            at<LessonView.Learn>()
            tap { next() }
        }
    }

    /** Answers the question on screen. A wrong Match board pairs each sign with the next sign's meaning. */
    private fun LessonViewModel.answer(c: AppContainer, right: Boolean) {
        val q = item(c)
        if (view.value is LessonView.WatchPick) {
            val i = at<LessonView.WatchPick>().state.options.indexOfFirst { (it.label == label(c, q.sign)) == right }
            tap { pick(i) }
            return
        }
        val meanings = q.options.sortedBy { it.v }
        for (s in q.options.indices) {
            tap { pick(MatchSide.SIGN, s) }
            val target = if (right) q.options[s] else q.options[(s + 1) % q.options.size]
            tap { pick(MatchSide.MEANING, meanings.indexOf(target)) }
        }
    }

    /** Answers the questions, each followed by Next; the quiz result shows after the last of five. */
    private fun LessonViewModel.quiz(c: AppContainer, rights: List<Boolean>) {
        for (right in rights) {
            answer(c, right)
            tap { next() }
        }
    }

    /** Continue on the summary: the run is cleared and the holder asks to leave. */
    private fun LessonViewModel.leave() {
        continueAfterSummary()
        settle { left.value }
    }

    private fun toSummary(c: AppContainer, rights: List<Boolean> = ALL) = started(c).apply {
        toQuiz()
        quiz(c, rights)
        at<LessonView.QuizResult>()
        tap { next() }
        at<LessonView.Summary>()
    }

    // Part A

    @Test
    fun `the view is loading until start finishes`() {
        val vm = LessonViewModel(testContainer(), LessonId(L1)).also { holders += it }
        assertEquals(LessonView.Loading, vm.view.value)
        settle { vm.view.value !is LessonView.Loading }
        vm.at<LessonView.Intro>()
    }

    @Test
    fun `FR-33 the first view of lesson one is its intro note`() {
        val c = testContainer()
        val state = started(c).at<LessonView.Intro>().state
        assertEquals(c.content.lessons.getValue(LessonId(L1)).intro!!.note.en, state.note)
        assertEquals(Header(typed = "Lesson 1 · A to E", part = 0, noCamera = true, offline = false), state.header)
    }

    @Test
    fun `the plan is intro learn quiz summary and has no camera step`() {
        val c = testContainer()
        val vm = started(c)
        vm.at<LessonView.Intro>()
        vm.tap { next() }
        val steps = saved(c)!!.plan.steps
        assertEquals(listOf(Step.Note) + listOf("a", "b", "c", "d", "e").map { Step.Sign(SignId("sign-$it")) }, steps.take(6))
        assertEquals(5, steps.drop(6).count { it is Step.Quiz })
        assertEquals(11, steps.size)
        assertTrue(steps.none { it is Step.Camera })
        repeat(5) {
            vm.at<LessonView.Learn>()
            vm.tap { next() }
        }
        vm.quiz(c, ALL.take(4))
        vm.answer(c, true)
        vm.tap { next() }
        vm.at<LessonView.QuizResult>()
        vm.tap { next() }
        vm.at<LessonView.Summary>()
    }

    @Test
    fun `NFR-40 every finished step is saved before the next screen`() {
        val c = testContainer()
        val vm = started(c)
        val seen = mutableListOf<String>()
        val watch = CoroutineScope(main)
        watch.launch {
            vm.view.collect { v -> if (v is LessonView.Learn) seen += "${v.state.sign.id.v} shown with step ${saved(c)?.state?.index} saved" }
        }
        vm.tap { next() }
        vm.tap { next() }
        watch.cancel()
        assertEquals(listOf("sign-a shown with step 1 saved", "sign-b shown with step 2 saved"), seen)
    }

    @Test
    fun `a killed run resumes at the saved step`() {
        val c = testContainer()
        started(c).apply {
            tap { next() }
            tap { next() }
            tap { next() }
        }
        assertEquals(SignId("sign-c"), started(c).at<LessonView.Learn>().state.sign.id)
    }

    @Test
    fun `a killed run resumes with the same questions even when the random numbers would build others`() {
        val db = memoryDb()
        val c = testContainer(rng = ReplayRng(0), opened = db)
        val vm1 = started(c).apply { toQuiz() }
        val first = saved(c)!!.plan
        assertNotEquals(first.steps, buildPlan(Activity.LESSON, L1, c.content, c.numbers, emptySet(), ReplayRng(3, 1, 2)).steps)
        val other = testContainer(rng = ReplayRng(3, 1, 2), opened = db, content = c.content)
        val vm2 = started(other)
        assertEquals(vm1.at<LessonView.WatchPick>().state.options, vm2.at<LessonView.WatchPick>().state.options)
        assertEquals(first, saved(c)!!.plan)
    }

    @Test
    fun `FR-29 a right pick marks the option right and a wrong pick marks it miss with the answer`() {
        val c = testContainer()
        val vm = started(c).apply { toQuiz() }
        val q1 = item(c)
        vm.answer(c, true)
        val right = vm.at<LessonView.WatchPick>().state
        assertEquals(PickMark.RIGHT, right.options.single { it.label == label(c, q1.sign) }.mark)
        assertEquals(1, right.options.count { it.mark != null })
        assertEquals(PickResult(true, label(c, q1.sign)), right.result)
        vm.tap { next() }
        val q2 = item(c)
        vm.answer(c, false)
        val miss = vm.at<LessonView.WatchPick>().state
        assertNotEquals(label(c, q2.sign), miss.options.single { it.mark == PickMark.MISS }.label)
        assertEquals(PickMark.ANSWER, miss.options.single { it.label == label(c, q2.sign) }.mark)
        assertEquals(PickResult(false, label(c, q2.sign)), miss.result)
        assertEquals(listOf(6 to true, 7 to false), saved(c)!!.state.answers.map { it.step to it.right })
    }

    @Test
    fun `FR-28 a match board is one question and is right only when every pair is right first time`() {
        for (pairsRight in listOf(true, false)) {
            val c = testContainer()
            val vm = started(c).apply { toQuiz() }
            vm.quiz(c, listOf(true, true, true, true))
            vm.at<LessonView.Match>()
            val q = item(c)
            val meanings = q.options.sortedBy { it.v }
            fun pair(s: Int, id: SignId) {
                vm.tap { pick(MatchSide.SIGN, s) }
                vm.tap { pick(MatchSide.MEANING, meanings.indexOf(id)) }
            }
            if (pairsRight) {
                for (s in 0..2) pair(s, q.options[s])
            } else {
                pair(0, q.options[1]) // not a pair: both stay marked miss, and the pair is final
                val before = vm.view.value
                vm.pick(MatchSide.SIGN, 0) // a marked item ignores taps
                main.scheduler.advanceUntilIdle()
                assertEquals(before, vm.view.value)
                assertEquals(PairMark.MISS, vm.at<LessonView.Match>().state.signs[0].mark)
                assertFalse(vm.at<LessonView.Match>().state.signs[0].chosen)
                assertTrue(saved(c)!!.state.answers.none { it.step == 10 }) // it settles once, at the end
                pair(1, q.options[0])
                pair(2, q.options[2])
            }
            val board = vm.at<LessonView.Match>().state
            assertTrue(board.signs.all { it.mark != null } && board.meanings.all { it.mark != null })
            assertEquals(PairMark.RIGHT, board.signs[2].mark)
            val answers = saved(c)!!.state.answers
            assertEquals(listOf(pairsRight), answers.filter { it.step == 10 }.map { it.right })
            assertEquals(5, answers.size)
        }
    }

    @Test
    fun `a stand in sign gets a stand in box label`() {
        val real = cameralessContent()
        assertNull(real.signs.getValue(SignId("sign-standin-1")).media)
        val c = testContainer(content = real.copy(signs = real.signs.mapValues { it.value.copy(media = null) }))
        val vm = started(c).apply { toQuiz() }
        assertEquals("Stand-in: ${label(c, item(c).sign)}", vm.at<LessonView.WatchPick>().state.box)
    }

    @Test
    fun `a draft still letter with stand in photos gets neutral boxes and photo true`() {
        val c = testContainer()
        val a = c.content.signs.getValue(SignId("sign-a"))
        assertTrue(a.draft && a.media?.photo == "media/alphabet/a.webp" && a.media?.quizPhoto == "media/alphabet/a-quiz.webp")
        val vm = started(c).apply { tap { next() } }
        val sign = vm.at<LessonView.Learn>().state.sign
        assertEquals(SignId("sign-a"), sign.id)
        assertEquals("Letter A", sign.word)
        assertEquals("Letrang A" to "Letra A", sign.others)
        assertEquals("Signer photo: Letter A", sign.box)
        assertTrue(sign.photo)
        assertEquals(Triple("Draft line 1, not reviewed yet", "Draft line 2, not reviewed yet", "Draft line 3, not reviewed yet"), sign.howTo)
        repeat(5) { vm.tap { next() } }
        val pick = vm.at<LessonView.WatchPick>().state
        assertTrue(pick.photo)
        assertNull(pick.box)
    }

    @Test
    fun `a still letter's Learn card holds its photo path`() {
        val sign = started(testContainer()).apply { tap { next() } }.at<LessonView.Learn>().state.sign
        assertEquals(SignId("sign-a"), sign.id)
        assertEquals("media/alphabet/a.webp", sign.photoPath)
        assertTrue(sign.photo)
    }

    @Test
    fun `a quiz question holds the quiz photo path and no box`() {
        val c = testContainer()
        val pick = started(c).apply { toQuiz() }.at<LessonView.WatchPick>().state
        val s = c.content.signs.getValue(item(c).sign)
        assertTrue(s.media!!.quizPhoto!!.endsWith("-quiz.webp"))
        assertEquals(s.media!!.quizPhoto, pick.photoPath)
        assertTrue(pick.photo)
        assertNull(pick.box)
    }

    @Test
    fun `every Match item holds its own photo and photo path`() {
        val c = testContainer()
        val vm = started(c).apply { toQuiz() }
        vm.quiz(c, listOf(true, true, true, true))
        val signs = vm.at<LessonView.Match>().state.signs
        assertTrue(signs.all { it.photo })
        assertEquals(item(c).options.map { c.content.signs.getValue(it).media!!.quizPhoto }, signs.map { it.photoPath })
    }

    @Test
    fun `a moving letter with a photo and no video is a photo everywhere`() {
        val signs = testContainer().content.signs
        for (id in listOf("sign-j", "sign-z")) {
            val s = signs.getValue(SignId(id))
            val filmed = s.copy(media = Media(video = "media/x.mp4", photo = "media/alphabet/j.webp"))
            for (forQuiz in listOf(true, false)) {
                assertTrue(isPhoto(s, forQuiz))
                assertFalse(isPhoto(filmed, forQuiz)) // FR-132: a video keeps its controls
                assertNull(photoOf(filmed, forQuiz))
            }
            assertEquals(s.media!!.quizPhoto, photoOf(s, forQuiz = true))
            assertEquals(s.media!!.photo, photoOf(s, forQuiz = false))
        }
    }

    @Test
    fun `FR-132 half speed left on at a video card does not reach a photo card`() {
        val real = cameralessContent()
        val b = SignId("sign-b")
        val filmed = real.signs.getValue(b).copy(media = Media(video = "media/x.mp4"))
        val vm = started(testContainer(content = real.copy(signs = real.signs + (b to filmed)))).apply { repeat(2) { tap { next() } } }
        vm.tap { half() }
        assertTrue(vm.at<LessonView.Learn>().state.half)
        vm.tap { next() }
        val card = vm.at<LessonView.Learn>().state
        assertTrue(card.sign.photo)
        assertFalse(card.half)
    }

    @Test
    fun `a sign that is not draft gets no stand in label`() {
        val real = cameralessContent()
        val c = testContainer(content = real.copy(signs = real.signs.mapValues { it.value.copy(draft = false, media = null) }))
        val vm = started(c).apply { toQuiz() }
        assertNull(vm.at<LessonView.WatchPick>().state.box)
        vm.quiz(c, listOf(true, true, true, true))
        assertTrue(vm.at<LessonView.Match>().state.signs.none { it.label.startsWith("Stand-in") })
    }

    @Test
    fun `FR-30 under sixty percent shows the not passed result and retry restarts the quiz only`() {
        val c = testContainer()
        val vm = started(c).apply { toQuiz() }
        vm.quiz(c, listOf(false, false, false, true, true))
        val state = vm.at<LessonView.QuizResult>().state
        assertEquals(listOf(2, 5, 3), listOf(state.right, state.total, state.need))
        assertNull(state.passed)
        assertEquals(false to false, best(c)!!.let { it.quizPassed to it.completed })
        vm.tap { retry() }
        assertEquals(Count(1, 5), vm.at<LessonView.WatchPick>().state.count)
        assertEquals(Triple(6, Phase.QUIZ, 0), saved(c)!!.state.let { Triple(it.index, it.phase, it.answers.size) })
        repeat(4) {
            vm.answer(c, true)
            vm.tap { next() }
        }
        started(c) // closed before the last answer of the retry: not passed until the quiz is settled
        assertEquals(false to false, best(c)!!.let { it.quizPassed to it.completed })
    }

    @Test
    fun `a missed sign joins the notes and leaves when answered right`() {
        val c = testContainer()
        val vm = started(c).apply { toQuiz() }
        val q1 = item(c)
        vm.quiz(c, List(5) { false })
        assertEquals(SignNote(q1.sign, missed = true, missedAt = NOW, firstTryPass = false), notes(c).single { it.sign == q1.sign })
        assertEquals(5, notes(c).size)
        vm.tap { retry() }
        assertEquals(q1.sign, item(c).sign)
        vm.answer(c, true)
        assertEquals(false to null, notes(c).single { it.sign == q1.sign }.let { it.missed to it.missedAt })
    }

    @Test
    fun `a saved note or best row whose id is no longer in content is ignored not an error`() {
        val c = testContainer()
        val gone = SignNote(SignId("sign-gone"), missed = true, missedAt = NOW, firstTryPass = false)
        val goneBest = Best(quiz = 5, stars = 3, points = 50, completed = true, quizPassed = true, signCheckPassed = false)
        runBlocking {
            c.notes.save(gone)
            c.best.save("lesson-gone", goneBest)
        }
        val vm = started(c).apply { toQuiz() }
        vm.quiz(c, ALL)
        assertEquals(QuizPassed(3, 50), vm.at<LessonView.QuizResult>().state.passed)
        assertEquals(gone, notes(c).single { it.sign == gone.sign })
        assertEquals(goneBest, runBlocking { c.best.get("lesson-gone") })
    }

    @Test
    fun `the offline chip follows connectivity`() {
        val online = MutableStateFlow(true)
        val vm = started(testContainer(online = online))
        assertFalse(vm.at<LessonView.Intro>().state.header.offline)
        online.value = false
        settle { (vm.view.value as LessonView.Intro).state.header.offline }
    }

    @Test
    fun `FR-16 the words follow the text language`() {
        val vm = started(testContainer(), lang = Lang.FIL).apply { tap { next() } }
        val state = vm.at<LessonView.Learn>().state
        assertEquals("Aralin 1 · A hanggang E", state.header.typed)
        assertNull(state.header.title)
        assertEquals("Letrang A", state.sign.word)
        assertEquals("Letter A" to "Letra A", state.sign.others)
        assertEquals("Larawan ng signer: Letrang A", state.sign.box)
        assertEquals("Draft na linya 1, hindi pa nasusuri", state.sign.howTo.first)
        val real = cameralessContent()
        val noMedia = testContainer(content = real.copy(signs = real.signs.mapValues { it.value.copy(media = null) }))
        val vmNoMedia = started(noMedia, lang = Lang.FIL).apply { tap { next() } }
        assertEquals("Pamalit: Letrang A", vmNoMedia.at<LessonView.Learn>().state.sign.box)
    }

    @Test
    fun `a lesson not in content is missing`() {
        for (id in listOf("lesson-nope", "", "../lesson-alphabet-1")) {
            val c = testContainer()
            assertEquals(LessonView.Missing, started(c, id).view.value)
            runBlocking {
                assertNull(c.run.latest())
                assertTrue(c.best.all().isEmpty())
                assertTrue(c.notes.all().isEmpty())
            }
        }
    }

    @Test
    fun `with refused storage the run still works in memory`() {
        val c = testContainer()
        assertEquals(StoreMode.MEMORY, c.storeMode)
        val vm = toSummary(c)
        assertEquals(3 to 50, vm.at<LessonView.Summary>().state.let { it.stars to it.points })
        vm.leave()
    }

    @Test
    fun `the header part is zero for note and sign and one for quiz result and summary`() {
        val c = testContainer()
        val vm = started(c)
        assertEquals(0, vm.at<LessonView.Intro>().state.header.part)
        vm.tap { next() }
        assertEquals(0, vm.at<LessonView.Learn>().state.header.part)
        repeat(5) { vm.tap { next() } }
        assertEquals(1, vm.at<LessonView.WatchPick>().state.header.part)
        vm.quiz(c, ALL.take(4))
        assertEquals(1, vm.at<LessonView.Match>().state.header.part)
        vm.quiz(c, listOf(true))
        assertEquals(1, vm.at<LessonView.QuizResult>().state.header.part)
        vm.tap { next() }
        assertEquals(1, vm.at<LessonView.Summary>().state.header.part)
    }

    // Part B

    @Test
    fun `a passed quiz in a lesson with no camera step completes the lesson and the header has no camera`() {
        val c = testContainer()
        val vm = started(c).apply { toQuiz() }
        vm.quiz(c, ALL)
        val result = vm.at<LessonView.QuizResult>().state
        assertEquals(listOf(5, 5, 3), listOf(result.right, result.total, result.need))
        assertEquals(QuizPassed(3, 50), result.passed)
        assertEquals(1 to true, result.header.part to result.header.noCamera)
        vm.tap { next() }
        val summary = vm.at<LessonView.Summary>().state
        assertEquals(listOf(1, 3, 50), listOf(summary.lesson, summary.stars, summary.points))
        assertEquals(listOf(true, true, false), listOf(summary.mastered, summary.opened, summary.again))
        assertEquals(1 to true, summary.header.part to summary.header.noCamera)
        assertEquals(Best(quiz = 5, stars = 3, points = 50, completed = true, quizPassed = true, signCheckPassed = false, passedAt = NOW), best(c))
    }

    @Test
    fun `FR-55 FR-57 FR-59 passing the quiz saves stars and points once`() {
        val c = testContainer()
        val vm = started(c).apply { toQuiz() }
        vm.quiz(c, ALL)
        val first = best(c)
        assertEquals(3 to 50, first!!.stars to first.points)
        vm.tap { next() }
        started(c) // reopened at the summary
        assertEquals(first, best(c))
        assertEquals(50, saved(c)!!.state.result!!.pointsAdded)
    }

    @Test
    fun `FR-31 FR-56 a replay keeps the best result and adds no points`() {
        val c = testContainer()
        toSummary(c).leave()
        val vm = started(c).apply { toQuiz() }
        vm.quiz(c, THREE)
        assertEquals(QuizPassed(1, null), vm.at<LessonView.QuizResult>().state.passed) // this run's stars
        vm.tap { next() }
        assertEquals(3, vm.at<LessonView.Summary>().state.stars) // the best's
        assertEquals(3 to 50, best(c)!!.let { it.stars to it.points })
    }

    @Test
    fun `a replay shows again and no points`() {
        val c = testContainer()
        toSummary(c).leave()
        val summary = toSummary(c).at<LessonView.Summary>().state
        assertTrue(summary.again)
        assertFalse(summary.opened)
        assertNull(summary.points)
        assertEquals(0 to true, saved(c)!!.state.result!!.let { it.pointsAdded to it.again })
        assertEquals(50, best(c)!!.points)
    }

    @Test
    fun `killed between the run save and the best save reopening rebuilds the summary and merges once`() {
        val c = testContainer()
        val vm = started(c).apply { toQuiz() }
        vm.quiz(c, ALL.take(4))
        vm.answer(c, true) // the last answer is saved; the app dies as Next has saved the run and not the best
        val (plan, state) = saved(c)!!
        runBlocking { c.run.save(L1, SavedRun(plan, settleQuiz(plan, state, null, c.numbers, NOW))) }
        assertNull(best(c))
        val vm2 = started(c)
        assertEquals(QuizPassed(3, 50), vm2.at<LessonView.QuizResult>().state.passed)
        assertEquals(Triple(50, 3, true), best(c)!!.let { Triple(it.points, it.stars, it.completed) })
        vm2.tap { next() }
        val summary = vm2.at<LessonView.Summary>().state
        assertEquals(Triple(3, 50, true), Triple(summary.stars, summary.points, summary.opened))
        assertEquals(50, best(c)!!.points)
    }

    @Test
    fun `killed after both saves reopening shows the same summary and the points are not counted twice`() {
        val shown = toSummary(testContainer()).at<LessonView.Summary>().state // the same run, never killed
        val c = testContainer()
        started(c).apply {
            toQuiz()
            quiz(c, ALL) // the run and the best are saved; the app dies on the quiz result
        }
        val before = best(c)
        val vm2 = started(c)
        vm2.tap { next() }
        assertEquals(shown, vm2.at<LessonView.Summary>().state)
        assertEquals(before, best(c))
        assertEquals(50, saved(c)!!.state.result!!.pointsAdded)
    }

    @Test
    fun `a run left at the summary shows the summary again after a reload`() {
        val c = testContainer()
        val shown = toSummary(c, THREE).at<LessonView.Summary>().state
        assertEquals(Phase.DONE, saved(c)!!.state.phase)
        assertEquals(shown, started(c).at<LessonView.Summary>().state)
        assertEquals(1 to 30, shown.stars to shown.points)
    }

    @Test
    fun `continue on the summary clears the run`() {
        val c = testContainer()
        val vm = toSummary(c)
        assertFalse(vm.left.value)
        vm.leave()
        assertNull(saved(c))
    }

    @Test
    fun `next names the topic challenge for the last lesson of the topic and the next lesson otherwise`() {
        assertEquals("Lesson 2 · F to J", toSummary(testContainer()).at<LessonView.Summary>().state.next)
        val real = cameralessContent()
        val topic = real.topics.getValue(TopicId("topic-alphabet-1"))
        val one = real.copy(topics = mapOf(topic.id to topic.copy(lessons = listOf(LessonId(L1)))))
        assertEquals("Next: Challenge, A to O", toSummary(testContainer(content = one)).at<LessonView.Summary>().state.next)
    }

    // S2-24 item 5a: the rewards of a lesson (FR-58, FR-59; F-022, F-061)

    @Test
    fun `FR-59 finishing the last Alphabet lesson with 1 star says the three other courses opened`() {
        val c = testContainer()
        val one = Best(quiz = 3, stars = 1, points = 30, completed = true, quizPassed = true, signCheckPassed = false, passedAt = NOW)
        runBlocking { for (i in 1..5) c.best.save("lesson-alphabet-$i", one) }
        val vm = started(c, L6)
        while (vm.view.value is LessonView.Intro || vm.view.value is LessonView.Learn) vm.tap { next() }
        for (right in THREE) {
            val q = runBlocking { c.run.get(L6) }!!.let { (it.plan.steps[it.state.index] as Step.Quiz).item }
            if (vm.view.value is LessonView.WatchPick) {
                vm.tap { pick(vm.at<LessonView.WatchPick>().state.options.indexOfFirst { (it.label == label(c, q.sign)) == right }) }
            } else {
                val meanings = q.options.sortedBy { it.v }
                for (s in q.options.indices) {
                    vm.tap { pick(MatchSide.SIGN, s) }
                    vm.tap { pick(MatchSide.MEANING, meanings.indexOf(if (right) q.options[s] else q.options[(s + 1) % q.options.size])) }
                }
            }
            vm.tap { next() }
        }
        vm.tap { next() }
        val summary = vm.at<LessonView.Summary>().state
        assertEquals(1, summary.stars)
        assertEquals(listOf("Everyday FSL", "FSL for School", "FSL for Healthcare"), summary.cardsOpened)
    }

    @Test
    fun `FR-58 Perfect Lesson is earned at 3 stars when the lesson has no camera sign`() {
        val c = testContainer()
        val first = toSummary(c)
        val summary = first.at<LessonView.Summary>().state
        assertEquals(listOf("Perfect Lesson"), summary.badges.map { it.name })
        assertEquals(emptyList<String>(), summary.cardsOpened) // other Alphabet lessons have no stars yet
        assertEquals(listOf("perfect"), runBlocking { c.badges.all() }.map { it.id })
        first.leave()
        val again = started(c).apply { toQuiz() } // a replay earns nothing new
        again.quiz(c, ALL)
        again.tap { next() }
        assertEquals(emptyList<String>(), again.at<LessonView.Summary>().state.badges.map { it.name })
    }

    // S3-24a: the camera step (F-191, F-218, F-222, F-418), on a content with one camera sign, sign-a

    private fun cameraContainer(vararg script: CheckAnswer, fake: FakeChecker = FakeChecker(script.toList()), content: Content = contentWithCameraSign("sign-a")) =
        testContainer(checker = { fake }, content = content) to fake

    /** One event, then the view of [V] it leads to. */
    private inline fun <reified V : LessonView> LessonViewModel.to(f: LessonViewModel.() -> Unit): V {
        f()
        settle { view.value is V }
        return at()
    }

    /** The lesson passed, up to the first camera screen. */
    private fun toCamera(c: AppContainer) = started(c).apply {
        toQuiz()
        quiz(c, ALL)
        at<LessonView.QuizResult>()
        to<CameraView.Permission> { next() }
    }

    /** Every view the holder shows while [f] runs. */
    private fun LessonViewModel.shown(f: () -> Unit): List<LessonView> {
        val seen = mutableListOf<LessonView>()
        val watch = CoroutineScope(main)
        watch.launch { view.collect { seen += it } }
        main.scheduler.runCurrent()
        f()
        watch.cancel()
        return seen
    }

    @Test
    fun `the plan with a camera sign is intro learn quiz camera and has one camera step`() {
        val (c) = cameraContainer()
        val vm = started(c)
        assertFalse(vm.at<LessonView.Intro>().state.header.noCamera)
        vm.tap { next() }
        val plan = saved(c)!!.plan
        assertEquals(12, plan.steps.size)
        assertEquals(listOf(Step.Note) + listOf("a", "b", "c", "d", "e").map { Step.Sign(SignId("sign-$it")) }, plan.steps.take(6))
        assertEquals(5, plan.steps.subList(6, 11).count { it is Step.Quiz })
        assertEquals(10, plan.gateAfter)
        assertEquals(Step.Camera(listOf(A)), plan.steps.last())
    }

    @Test
    fun `FR-45 after the quiz result the camera step shows the permission screen with Skip for now, never Loading`() {
        val (c, fake) = cameraContainer()
        val vm = started(c).apply { toQuiz() }
        vm.quiz(c, ALL)
        val seen = vm.shown { vm.to<CameraView.Permission> { next() } }
        assertTrue("$seen", seen.none { it is LessonView.Loading })
        assertEquals(Phase.CAMERA, saved(c)!!.state.phase)
        assertEquals(2 to true, vm.at<CameraView.Permission>().state.header.let { it.part to it.cameraOff })
        val again = started(c) // closed here and opened again: the same screen, the camera still off
        again.at<CameraView.Permission>()
        again.to<LessonView.Skipped> { cameraRun.skip() }
        assertEquals(0, fake.starts)
    }

    @Test
    fun `the checker starts only after Turn on camera, once`() {
        val (c, fake) = cameraContainer()
        val vm = toCamera(c)
        vm.cameraRun.startTry()
        vm.cameraRun.tryAgain()
        main.scheduler.advanceUntilIdle()
        assertEquals(0, fake.starts)
        val ready = vm.to<CameraView.Ready> { cameraRun.allow() }.state
        vm.cameraRun.allow()
        main.scheduler.advanceUntilIdle()
        assertEquals(1 to 0, fake.starts to fake.stops)
        assertEquals("Letter A" to Count(1, 1), ready.sign.word to ready.count)
    }

    @Test
    fun `a matched try shows the passed screen and Next shows the summary`() {
        val (c, fake) = cameraContainer(Matched)
        val vm = toCamera(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        assertEquals("Letter A", vm.to<CameraView.Passed> { cameraRun.startTry() }.state.sign.word)
        assertEquals(AnswerMark(11, right = true, sign = A), saved(c)!!.state.answers.last()) // saved before it shows (NFR-40)
        val seen = vm.shown { vm.to<LessonView.Summary> { cameraRun.next() } }
        assertTrue("$seen", seen.none { it is LessonView.Loading || it is LessonView.Skipped })
        assertEquals(Phase.DONE, saved(c)!!.state.phase)
        assertEquals(1, fake.stops)
    }

    @Test
    fun `a not matched try shows the missed screen with its hint and Try again asks again`() {
        val (c, fake) = cameraContainer(NotMatched(MissHint.MORE_LIGHT), Matched)
        val vm = toCamera(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        val miss = vm.to<CameraView.Missed> { cameraRun.startTry() }.state.miss!!
        assertEquals(MissHint.MORE_LIGHT to Count(2, 3), miss.hint to miss.tries)
        assertEquals(1, saved(c)!!.state.tries)
        vm.to<CameraView.Passed> { cameraRun.tryAgain() }
        assertEquals(listOf(A, A), fake.asked)
    }

    @Test
    fun `FR-51 a cannot-see answer shows the reason and uses no try`() {
        val (c) = cameraContainer(CannotSee(CannotSeeReason.TOO_DARK), Matched)
        val vm = toCamera(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        val seen = vm.shown { vm.to<CameraView.Passed> { cameraRun.startTry() } }
        val signing = seen.filterIsInstance<CameraView.Signing>().last().state
        assertEquals(CannotSeeReason.TOO_DARK to Count(1, 3), signing.reason to signing.tries)
        assertEquals(0 to 6, saved(c)!!.state.let { it.tries to it.answers.size })
    }

    @Test
    fun `a failed start shows the camera problem screen with Skip for now`() {
        val (c) = cameraContainer(fake = FakeChecker(emptyList(), failStart = CheckerFailure.IN_USE))
        val vm = toCamera(c)
        assertEquals(CameraProblem.IN_USE, vm.to<CameraView.Problem> { cameraRun.allow() }.state.problem)
        vm.to<LessonView.Skipped> { cameraRun.skip() }
    }

    @Test
    fun `FR-45 Skip for now on the camera step shows the skipped screen, then the summary, and the run is saved`() {
        val (c) = cameraContainer()
        val vm = toCamera(c)
        val seen = vm.shown { vm.to<LessonView.Skipped> { cameraRun.skip() } }
        assertTrue("$seen", seen.none { it is LessonView.Summary || it is LessonView.Loading })
        assertEquals(1, vm.at<LessonView.Skipped>().state.lesson)
        assertEquals(Phase.DONE to AnswerMark(11, right = false, skipped = true), saved(c)!!.state.let { it.phase to it.answers.last() })
        vm.to<LessonView.Summary> { continueAfterSkipped() }
        main.scheduler.advanceUntilIdle()
        vm.at<LessonView.Summary>()
    }

    @Test
    fun `a start slower than the load limit shows checker loading failed with Skip for now`() {
        val (c, fake) = cameraContainer(fake = FakeChecker(emptyList(), beforeReady = { delay(60_000) }))
        val vm = toCamera(c)
        vm.cameraRun.allow()
        settle { (vm.view.value as? CameraView.CheckerLoading)?.state?.failure == CheckerFailure.LOAD }
        assertEquals(1, fake.stops)
        vm.to<LessonView.Skipped> { cameraRun.skip() }
    }

    @Test
    fun `F-418 camera ready and missed screens receive sign media photo`() {
        val (c) = cameraContainer(NotMatched(MissHint.SIGN_SLOWER))
        val vm = toCamera(c)
        val photo = c.content.signs.getValue(A).media!!.photo!!
        assertEquals(photo, vm.to<CameraView.Ready> { cameraRun.allow() }.state.photoPath)
        assertEquals(photo, vm.to<CameraView.Missed> { cameraRun.startTry() }.state.photoPath)
    }

    @Test
    fun `FR-54 close stops the checker once`() {
        val (c, fake) = cameraContainer(Matched, content = contentWithTwoCameraSigns())
        val vm = toCamera(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        vm.cameraRun.next() // the next item is on its way as the lesson is left: its camera must not start
        vm.close()
        assertTrue(vm.left.value)
        settle { saved(c)!!.state.index == 12 }
        main.scheduler.advanceUntilIdle()
        vm.close()
        assertEquals(1 to 1, fake.starts to fake.stops)
        val (c2, on) = cameraContainer()
        toCamera(c2).apply { to<CameraView.Ready> { cameraRun.allow() } }.close()
        assertEquals(1 to 1, on.starts to on.stops)
    }

    @Test
    fun `FR-54 onCleared stops the checker once`() {
        val (c, fake) = cameraContainer()
        val vm = toCamera(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        ViewModelStore().apply { put("lesson", vm) }.clear()
        assertEquals(1, fake.stops)
        assertFalse(vm.cameraRun.cameraOn)
    }

    @Test
    fun `FR-54 Skip for now on the camera step stops the checker once`() {
        val (c, fake) = cameraContainer()
        val vm = toCamera(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        vm.to<LessonView.Skipped> { cameraRun.skip() }
        vm.close()
        assertEquals(1, fake.stops)
    }

    @Test
    fun `FR-54 a failed start stops the checker once`() {
        val (c, fake) = cameraContainer(fake = FakeChecker(emptyList(), failStart = CheckerFailure.REFUSED))
        val vm = toCamera(c)
        vm.to<CameraView.Problem> { cameraRun.allow() }
        vm.close()
        assertEquals(1, fake.stops)
    }

    @Test
    fun `FR-54 the stop signal parks the run on the permission screen`() {
        val (c, fake) = cameraContainer()
        val vm = toCamera(c)
        vm.to<CameraView.Ready> { cameraRun.allow() }
        vm.to<CameraView.Permission> { c.stopCamera.tryEmit(Unit) }
        main.scheduler.advanceUntilIdle()
        assertEquals(1 to 1, fake.starts to fake.stops)
        assertFalse(vm.left.value)
    }

    @Test
    fun `FR-54 the header says Camera off once the camera stopped`() {
        val (c) = cameraContainer(Matched)
        val vm = toCamera(c)
        assertFalse(vm.to<CameraView.Ready> { cameraRun.allow() }.state.header.cameraOff)
        assertFalse(vm.to<CameraView.Passed> { cameraRun.startTry() }.state.header.cameraOff)
        c.stopCamera.tryEmit(Unit) // the last passed sign keeps its screen, so only the header changes
        settle { vm.at<CameraView.Passed>().state.header.cameraOff }
    }

    // S3-24b: what a camera answer leaves behind (F-216, F-219, F-232, F-234, F-427)

    /** The lesson passed and the camera on: the ready screen. */
    private fun toReady(c: AppContainer) = toCamera(c).apply { to<CameraView.Ready> { cameraRun.allow() } }

    private fun note(c: AppContainer) = notes(c).find { it.sign == A }

    private fun LessonViewModel.skipToSummary(): LessonView.Summary {
        to<LessonView.Skipped> { cameraRun.skip() }
        return to<LessonView.Summary> { continueAfterSkipped() }
    }

    @Test
    fun `FR-32 quiz passed plus Skip for now saves completed, not mastered, and the next lesson opens`() {
        val (c) = cameraContainer()
        val vm = toCamera(c)
        assertFalse(best(c)!!.completed)
        assertFalse(stopUnlocked(L2, runBlocking { c.best.all() }, c.content, c.numbers))
        vm.to<LessonView.Skipped> { cameraRun.skip() }
        assertEquals(Triple(true, true, false), best(c)!!.let { Triple(it.completed, it.quizPassed, it.signCheckPassed) })
        assertTrue(stopUnlocked(L2, runBlocking { c.best.all() }, c.content, c.numbers))
        assertNull(note(c)?.takeIf { it.missed || it.firstTryPass }) // a skip is no miss
    }

    @Test
    fun `FR-32 a camera pass saves signCheckPassed and the summary says Mastered`() {
        val (c) = cameraContainer(Matched)
        val vm = toReady(c)
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        val summary = vm.to<LessonView.Summary> { cameraRun.next() }.state
        assertEquals(Triple(true, true, true), best(c)!!.let { Triple(it.completed, it.quizPassed, it.signCheckPassed) })
        assertTrue(summary.mastered)
        assertEquals(listOf("First Sign", "Perfect Lesson"), summary.badges.map { it.name })
    }

    @Test
    fun `FR-32 the summary after a skip says Completed, not Mastered`() {
        val (c) = cameraContainer()
        val summary = toCamera(c).skipToSummary().state
        assertFalse(summary.mastered)
        main.scheduler.advanceUntilIdle()
        assertEquals(emptyList<String>(), runBlocking { c.badges.all() }.map { it.id }) // Perfect Lesson asks for Mastered
    }

    @Test
    fun `FR-58 a first-try camera pass writes firstTryPass for the sign`() {
        val (c) = cameraContainer(Matched)
        toReady(c).to<CameraView.Passed> { cameraRun.startTry() }
        assertEquals(SignNote(A, missed = false, missedAt = null, firstTryPass = true), note(c))
    }

    @Test
    fun `a camera pass on try 2 writes no firstTryPass`() {
        val (c) = cameraContainer(NotMatched(MissHint.MORE_LIGHT), Matched)
        val vm = toReady(c)
        vm.to<CameraView.Missed> { cameraRun.startTry() }
        vm.to<CameraView.Passed> { cameraRun.tryAgain() }
        assertEquals(SignNote(A, missed = false, missedAt = null, firstTryPass = false), note(c)) // the miss is made good
    }

    @Test
    fun `FR-67 a camera miss writes a missed note for the sign`() {
        val (c) = cameraContainer(NotMatched(MissHint.MORE_LIGHT))
        toReady(c).to<CameraView.Missed> { cameraRun.startTry() }
        assertEquals(SignNote(A, missed = true, missedAt = NOW, firstTryPass = false), note(c))
    }

    @Test
    fun `FR-58 the tenth first-try camera pass earns Camera Pro and the summary names it`() {
        val (c) = cameraContainer(Matched)
        val nine = ('b'..'z').take(c.numbers.badges.cameraProSigns - 1).map { SignId("sign-$it") }
        assertEquals(9, nine.size)
        runBlocking { for (s in nine) c.notes.save(SignNote(s, missed = false, missedAt = null, firstTryPass = true)) }
        val vm = toReady(c)
        assertFalse("camera" in runBlocking { c.badges.all() }.map { it.id })
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        // First Sign came at the quiz result, from the nine notes; the last camera step adds the other two.
        val names = vm.to<LessonView.Summary> { cameraRun.next() }.state.badges.map { it.name }
        assertEquals(listOf("First Sign", "Perfect Lesson", "Camera Pro"), names)
    }

    @Test
    fun `FR-58 FR-59 after a camera pass the summary waits for what the lesson earned`() {
        val clock = HoldingClock()
        val online = MutableStateFlow(true)
        val opened = memoryDb()
        val c = testContainer(clock = clock, online = online, checker = { FakeChecker(listOf(Matched)) }, content = contentWithCameraSign("sign-a"), opened = opened)
        val vm = toReady(c)
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        opened.sql("DELETE FROM best") // so the lesson's end has a best row to write
        clock.hold()
        val early = vm.shown {
            vm.cameraRun.next()
            settle { clock.held } // the run is saved as done; its best row and its badges are not
            online.value = false
            main.scheduler.advanceUntilIdle()
        }
        clock.release()
        assertTrue("$early", early.none { it is LessonView.Summary || it is LessonView.Loading })
        settle { vm.view.value is LessonView.Summary }
        assertEquals(listOf("First Sign", "Perfect Lesson"), vm.at<LessonView.Summary>().state.badges.map { it.name })
    }

    @Test
    fun `a badge that cannot be saved never holds the summary back after a skip`() {
        val opened = memoryDb()
        val vm = toCamera(testContainer(checker = { FakeChecker(emptyList()) }, content = contentWithCameraSign("sign-a"), opened = opened))
        opened.sql("CREATE TRIGGER full BEFORE INSERT ON badges BEGIN SELECT RAISE(ABORT, 'full'); END")
        vm.to<LessonView.Skipped> { cameraRun.skip() }
        settle { vm.continueAfterSkipped(); vm.view.value is LessonView.Summary }
    }

    @Test
    fun `the best row is saved after each camera answer, before the next screen`() {
        val (c) = cameraContainer(Matched, content = contentWithTwoCameraSigns())
        val vm = toReady(c)
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        assertEquals(70 to false, best(c)!!.let { it.points to it.completed }) // one of two items: its points, not the lesson yet
        vm.to<CameraView.Ready> { cameraRun.next() }
        vm.to<LessonView.Skipped> { cameraRun.skip() }
        assertEquals(Triple(70, true, false), best(c)!!.let { Triple(it.points, it.completed, it.signCheckPassed) })
    }

    @Test
    fun `F-234 a run saved at the camera step shows the permission screen after a reopen, with the camera off and the fake never started`() {
        val (c, fake) = cameraContainer()
        toCamera(c).close()
        val vm = started(c)
        assertTrue(vm.at<CameraView.Permission>().state.header.cameraOff)
        assertEquals(0, fake.starts)
        assertFalse(vm.cameraRun.cameraOn)
    }

    @Test
    fun `F-234 a run saved at tries 3 or 6 shows the permission screen after a reopen, and the item's misses count from one`() {
        for (tries in listOf(3, 6)) {
            val (c, fake) = cameraContainer(*Array(tries + 1) { NotMatched(MissHint.MORE_LIGHT) })
            val vm = toReady(c)
            repeat(tries) { i ->
                if (i == 3) vm.to<CameraView.Ready> { cameraRun.tryAgain() } // after the demo replay
                vm.cameraRun.startTry()
                settle { vm.view.value is CameraView.Missed && saved(c)!!.state.tries == i + 1 }
            }
            vm.close()
            val starts = fake.starts
            val again = started(c)
            again.at<CameraView.Permission>()
            assertEquals(starts to false, fake.starts to again.cameraRun.cameraOn)
            assertEquals(Count(1, 3), again.to<CameraView.Ready> { cameraRun.allow() }.state.tries)
            assertEquals(Count(2, 3), again.to<CameraView.Missed> { cameraRun.startTry() }.state.miss!!.tries)
        }
    }

    @Test
    fun `F-234 a run closed on the passed screen of the last sign reopens as done with its best row saved`() {
        val (c) = cameraContainer(Matched)
        toReady(c).apply { to<CameraView.Passed> { cameraRun.startTry() } }.close()
        val closed = saved(c)!!
        assertEquals(Phase.CAMERA, closed.state.phase)
        val summary = started(c).at<LessonView.Summary>().state
        assertTrue(summary.mastered)
        assertEquals(listOf("First Sign", "Perfect Lesson"), summary.badges.map { it.name }) // FR-58: earned only as it reopens
        // The same run, had the app died before its best row was saved (F-188).
        val (c2, fake) = cameraContainer()
        runBlocking { c2.run.save(L1, closed) }
        assertTrue(started(c2).at<LessonView.Summary>().state.mastered)
        assertEquals(best(c), best(c2))
        assertEquals(0, fake.starts)
    }

    @Test
    fun `FR-59 a lesson completed as it reopens names its badges and opened cards once`() {
        val clock = FakeClock()
        val content = contentWithCameraSign(cameralessContent().lessons.getValue(LessonId(L6)).signs.first().v)
        val c = testContainer(clock = clock, content = content)
        val one = Best(quiz = 3, stars = 1, points = 30, completed = true, quizPassed = true, signCheckPassed = false, passedAt = NOW)
        runBlocking { for (i in 1..5) c.best.save("lesson-alphabet-$i", one) }
        val plan = buildPlan(Activity.LESSON, L6, content, c.numbers, cameraSigns(content, c.kind), c.rng)
        // Closed on the passed screen of its only camera sign: the run is still at the camera step.
        val gate = plan.gateAfter!!
        var state = startRun(plan, NOW).copy(index = gate, phase = Phase.QUIZ, answers = plan.steps.indices.filter { plan.steps[it] is Step.Quiz }.map { AnswerMark(it, right = true) })
        state = advance(plan, settleQuiz(plan, state, null, c.numbers, NOW), RunEvent.Next, NOW)
        state = advance(plan, state, RunEvent.Answer(right = true), NOW)
        assertEquals(Phase.CAMERA, state.phase)
        runBlocking { c.run.save(L6, SavedRun(plan, state)) }
        clock.at = "2026-12-06T09:00:00.000Z"
        val first = started(c, L6).at<LessonView.Summary>().state
        assertEquals(3, first.cardsOpened.size)
        assertTrue(first.badges.isNotEmpty())
        clock.at = "2026-12-07T09:00:00.000Z"
        val again = started(c, L6).at<LessonView.Summary>().state
        assertEquals(emptyList<String>() to emptyList<String>(), again.badges.map { it.name } to again.cardsOpened)
    }

    // A lesson left while its end is being saved: its badges are given at once, and its summary names them when it opens again, once.

    private fun badgeIds(c: AppContainer) = runBlocking { c.badges.all() }.map { it.id }

    /** Closed, then cleared: what leaving the lesson does to the holder. */
    private fun LessonViewModel.gone() {
        close()
        ViewModelStore().apply { put("lesson", this@gone) }.clear()
    }

    @Test
    fun `FR-58 closed while the end of its camera step is saved it still gives its badges, and its summary names them once`() {
        val clock = HoldingClock()
        val opened = memoryDb()
        val fake = FakeChecker(listOf(Matched))
        val c = testContainer(clock = clock, checker = { fake }, content = contentWithCameraSign("sign-a"), opened = opened)
        val vm = toReady(c)
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        opened.sql("DELETE FROM best") // so the lesson's end has a best row to write
        clock.hold()
        vm.cameraRun.next()
        settle { clock.held } // the run is saved as done; its best row and its badges are not
        vm.gone()
        assertEquals(1, fake.stops) // the camera went off at once
        clock.release()
        settle { badgeIds(c).size == 2 } // not only at the next result
        assertTrue(best(c)!!.completed)
        assertEquals(listOf("First Sign", "Perfect Lesson"), started(c).at<LessonView.Summary>().state.badges.map { it.name })
        assertEquals(emptyList<String>(), started(c).at<LessonView.Summary>().state.badges.map { it.name })
        assertEquals(2 to 1, badgeIds(c).size to fake.starts)
    }

    @Test
    fun `FR-54 closed while a camera item in the middle is saved starts no camera`() {
        val clock = HoldingClock()
        val opened = memoryDb()
        val fake = FakeChecker(listOf(Matched))
        val c = testContainer(clock = clock, checker = { fake }, content = contentWithTwoCameraSigns(), opened = opened)
        val vm = toReady(c)
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        opened.sql("DELETE FROM best")
        clock.hold()
        vm.cameraRun.next()
        settle { clock.held }
        ViewModelStore().apply { put("lesson", vm) }.clear() // cleared with no Close before it
        clock.release()
        settle { best(c) != null }
        main.end(listOf(vm))
        assertEquals(1 to 1, fake.starts to fake.stops)
        assertFalse(vm.cameraRun.cameraOn)
    }

    @Test
    fun `FR-58 closed while its quiz result is saved, a lesson with no camera step still gets its best row and its badge`() {
        val clock = HoldingClock()
        val c = testContainer(clock = clock)
        val vm = started(c).apply { toQuiz() }
        vm.quiz(c, ALL.take(4))
        vm.answer(c, true)
        clock.hold()
        vm.next()
        settle { clock.held }
        vm.gone()
        clock.release()
        settle { badgeIds(c) == listOf("perfect") }
        assertTrue(best(c)!!.completed)
        val again = started(c)
        again.tap { next() }
        assertEquals(listOf("Perfect Lesson"), again.at<LessonView.Summary>().state.badges.map { it.name })
    }

    @Test
    fun `FR-58 closed as its last Go tap is saved, its summary still names the badge of the quiz result, once`() {
        val clock = FakeClock()
        val c = testContainer(clock = clock)
        val vm = started(c).apply { toQuiz() }
        vm.quiz(c, ALL)
        clock.at = "2026-12-05T09:01:00.000Z" // later than its badge
        vm.next()
        main.scheduler.runCurrent()
        vm.gone()
        settle { saved(c)!!.state.phase == Phase.DONE }
        assertEquals(listOf("Perfect Lesson"), started(c).at<LessonView.Summary>().state.badges.map { it.name })
        assertEquals(emptyList<String>(), started(c).at<LessonView.Summary>().state.badges.map { it.name })
    }

    @Test
    fun `FR-58 a finished lesson whose badges were never saved gives and names them when it opens again, once`() {
        val (c) = cameraContainer(Matched)
        toReady(c).apply { to<CameraView.Passed> { cameraRun.startTry() } }
        val (plan, state) = saved(c)!!
        runBlocking { c.run.save(L1, SavedRun(plan, advance(plan, state, RunEvent.Next, NOW))) } // the app died right after this save
        assertEquals(emptyList<String>(), badgeIds(c))
        assertEquals(listOf("First Sign", "Perfect Lesson"), started(c).at<LessonView.Summary>().state.badges.map { it.name })
        assertEquals(emptyList<String>(), started(c).at<LessonView.Summary>().state.badges.map { it.name })
        assertEquals(2, badgeIds(c).size)
    }

    @Test
    fun `FR-59 closed on the skipped screen its summary names the cards it opened when it opens again, once`() {
        val content = contentWithCameraSign(cameralessContent().lessons.getValue(LessonId(L6)).signs.first().v)
        val c = testContainer(content = content)
        val one = Best(quiz = 3, stars = 1, points = 30, completed = true, quizPassed = true, signCheckPassed = false, passedAt = NOW)
        runBlocking { for (i in 1..5) c.best.save("lesson-alphabet-$i", one) }
        val plan = buildPlan(Activity.LESSON, L6, content, c.numbers, cameraSigns(content, c.kind), c.rng)
        val quiz = plan.steps.indices.filter { plan.steps[it] is Step.Quiz }.map { AnswerMark(it, right = true) }
        val state = settleQuiz(plan, startRun(plan, NOW).copy(index = plan.gateAfter!!, phase = Phase.QUIZ, answers = quiz), null, c.numbers, NOW)
        runBlocking { c.run.save(L6, SavedRun(plan, advance(plan, state, RunEvent.Next, NOW))) }
        val vm = started(c, L6)
        vm.to<LessonView.Skipped> { cameraRun.skip() }
        main.scheduler.advanceUntilIdle()
        vm.gone()
        assertEquals(3, started(c, L6).at<LessonView.Summary>().state.cardsOpened.size)
        // Seen now: a badge earned elsewhere since then never brings its cards back.
        runBlocking { for (i in 1..c.numbers.badges.cameraProSigns) c.notes.save(SignNote(SignId("sign-x$i"), missed = false, missedAt = null, firstTryPass = true)) }
        val again = started(c, L6).at<LessonView.Summary>().state
        assertTrue("Camera Pro" in again.badges.map { it.name })
        assertEquals(emptyList<String>(), again.cardsOpened)
    }

    @Test
    fun `a summary seen before it was closed names nothing when it opens again`() {
        val (c) = cameraContainer(Matched)
        val vm = toReady(c)
        vm.to<CameraView.Passed> { cameraRun.startTry() }
        assertEquals(2, vm.to<LessonView.Summary> { cameraRun.next() }.state.badges.size)
        vm.gone()
        assertEquals(emptyList<String>(), started(c).at<LessonView.Summary>().state.badges.map { it.name })
    }

    private companion object {
        val A = SignId("sign-a")
        const val L6 = "lesson-alphabet-6"
        const val L1 = "lesson-alphabet-1"
        const val L2 = "lesson-alphabet-2"
        val ALL = List(5) { true }
        val THREE = listOf(true, true, true, false, false)
    }
}
