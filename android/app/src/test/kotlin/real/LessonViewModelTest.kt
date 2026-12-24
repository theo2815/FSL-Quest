package ph.fslquest.app.real

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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
import ph.fslquest.core.LessonId
import ph.fslquest.core.Media
import ph.fslquest.core.QuizItem
import ph.fslquest.core.SignId
import ph.fslquest.core.SignNote
import ph.fslquest.core.TopicId
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.SavedRun
import ph.fslquest.core.engine.Step
import ph.fslquest.core.engine.buildPlan
import ph.fslquest.core.engine.settleQuiz
import ph.fslquest.core.rules.Best
import ph.fslquest.data.Lang
import ph.fslquest.data.StoreMode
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

    @Before fun setUp() = Dispatchers.setMain(main)

    @After fun tearDown() = Dispatchers.resetMain()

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
        LessonViewModel(c, LessonId(id), c.text.inLang(lang)).also { vm -> settle { vm.view.value !is LessonView.Loading } }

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
        val vm = LessonViewModel(testContainer(), LessonId(L1))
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
        val vm = LessonViewModel(c, LessonId(L6), c.text.inLang(Lang.EN)).also { vm -> settle { vm.view.value !is LessonView.Loading } }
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

    private companion object {
        const val L6 = "lesson-alphabet-6"
        const val L1 = "lesson-alphabet-1"
        val ALL = List(5) { true }
        val THREE = listOf(true, true, true, false, false)
    }
}
