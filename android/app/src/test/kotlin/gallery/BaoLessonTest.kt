package ph.fslquest.app.gallery

import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.WindowSize
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.data.Lang
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.MascotBody
import ph.fslquest.ui.MascotFace
import ph.fslquest.ui.MascotLine
import ph.fslquest.ui.MascotPhase
import ph.fslquest.ui.theme.FslTheme
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.motion

/**
 * Bao on Android (CH-11G, CH-11E), the twin of web/tests/bao-lesson.spec.ts and bao-screens.spec.ts: every catalog state
 * draws its body, face and line; outside the lesson he greets only on a first visit, stands beside the certificate, and
 * with him hidden each screen keeps its instruction and a way on. The lesson moments keep him standing and still, and a new completion hops once,
 * crosses walk-swim-walk and welcomes the learner on the next island. Continue, Skip crossing (touch, TalkBack's action and
 * the keyboard), reduced motion (from the start or switched on midway), a revisit and a hidden Bao each work.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class BaoLessonTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val text by lazy { Text.fromAssets(rule.activity.assets, Lang.EN) }
    private val completed by lazy { text.t(TextKeys.bao_lesson_completed) }
    private val welcome = "Welcome to Island 2! Ready to learn F to J?"
    private var path by mutableStateOf("screen/scr-24a")
    private var reduced by mutableStateOf(false)
    private var shown by mutableStateOf(true)
    private val events = mutableListOf<String>()
    private var inputMode: InputModeManager? = null

    /** The gallery entry at [path], its motion setting switchable midway; Continue leaves the screen, as the app does. */
    private fun show(at: String = SUMMARY, reduce: Boolean = false, character: Boolean = true) {
        Settings.Global.putFloat(rule.activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, if (reduce) 0f else 1f)
        path = at
        reduced = reduce
        rule.mainClock.autoAdvance = false
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.WindowSize(DpSize(360.dp, 1600.dp))) {
                FslTheme {
                    inputMode = LocalInputModeManager.current
                    CompositionLocalProvider(LocalMotion provides motion(reduced)) {
                        if (shown) key(path) {
                            EntryView(entries.first { it.path == path }, text, character) { event ->
                                { events += event; if (event == "onContinue") shown = false }
                            }
                        }
                    }
                }
            }
        }
        rule.mainClock.advanceTimeByFrame()
    }

    /** Open another entry in the same window (a test may set its content once): the old one leaves first, so even the
     *  same entry starts afresh. waitForIdle lets Compose see each change; it does not move the paused clock. */
    private fun open(at: String) {
        shown = false
        rule.waitForIdle()
        path = at
        shown = true
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
    }
    private fun picture() = rule.onNodeWithTag("mascot", useUnmergedTree = true).captureToImage().toPixelMap().buffer

    private fun baos() = rule.onAllNodesWithTag("mascot", useUnmergedTree = true).fetchSemanticsNodes()
    private fun bao(): SemanticsNode = baos().single()
    private fun <T> SemanticsNode.get(key: SemanticsPropertyKey<T>) = config.getOrNull(key)
    private fun phase() = baos().singleOrNull()?.get(MascotPhase)
    private fun skip() = rule.onNodeWithText(text.t(TextKeys.bao_lesson_skip))
    private fun skips() = rule.onAllNodes(hasText(text.t(TextKeys.bao_lesson_skip))).fetchSemanticsNodes().size
    private fun next() = rule.onNodeWithText(text.t(TextKeys.btn_continue))
    private fun bounds(tag: String): Rect = rule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot

    /** A line by its key's name, in English, from the text files the build copies in (as the gallery's lines() reads them). */
    private fun line(key: String): String {
        val assets = rule.activity.assets
        val file = assets.list("text").orEmpty().map { JSONObject(assets.open("text/$it").bufferedReader().use { r -> r.readText() }) }.first { it.has(key) }
        return Text.fill(file.getJSONObject(key).getString("en"), emptyMap())
    }

    /** Where Bao stands across the scene: 0 its left edge, 1 its right. */
    private fun along(): Float {
        val scene = bounds("bao-scene")
        return (bounds("bao-traveler").center.x - scene.left) / scene.width
    }

    /** Step the test clock until the crossing reaches [phase]. */
    private fun until(phase: String) {
        val start = rule.mainClock.currentTime
        while (phase() != phase) {
            assertTrue("reached $phase within 4 s (now ${phase()})", rule.mainClock.currentTime - start < 4000)
            rule.mainClock.advanceTimeByFrame()
        }
    }

    private fun expectWelcome() {
        rule.waitForIdle() // a click or a setting change reaches the screen on its next frame
        rule.mainClock.advanceTimeByFrame()
        val b = bao()
        assertEquals("away", b.get(MascotPhase))
        assertEquals("standing", b.get(MascotBody))
        assertEquals("the Happy welcome", "happy", b.get(MascotFace))
        assertEquals(welcome, b.get(MascotLine))
        assertEquals("Skip crossing is gone", 0, skips())
        assertTrue("he stands on the next island (${along()})", along() > 0.7f)
        val at = bounds("bao-traveler")
        repeat(30) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("nothing moves any more", at, bounds("bao-traveler"))
        assertEquals("the welcome shows once", 1, baos().count { it.get(MascotLine) == welcome })
    }

    @Test
    fun `every catalog state draws its body, face and line`() {
        val uses = JSONObject(rule.activity.assets.open("bao/catalog.json").bufferedReader().use { it.readText() }).getJSONObject("uses")
        // scr-24a is the crossing, checked below.
        val crossing = setOf("scr-24a")
        // The empty states draw the use's body without a portrait: Bao stands right beside the card (AF-18).
        val faceless = setOf("scr-35b", "scr-36b")
        // The states the catalog leaves out keep the website's pose (CH-11F, CH-11D).
        val poses = mapOf("scr-15a" to "almost", "scr-15b" to "hooray", "scr-22b" to "look", "scr-23" to "skip", "scr-31b" to "almost")
        val want = mutableMapOf<String, Triple<String, String?, String?>>()
        for (use in uses.keys()) {
            val states = uses.getJSONObject(use).getJSONObject("states")
            for (state in states.keys()) if (state !in crossing) {
                want[state] = Triple(uses.getJSONObject(use).getString("body"), uses.getJSONObject(use).getString("face"), states.getString(state))
            }
        }
        for ((state, pose) in poses) want[state] = Triple(pose, null, null)
        show("screen/scr-11")
        for ((state, w) in want) {
            assertTrue("$state: a gallery sample", entries.any { it.path == "screen/$state" })
            open("screen/$state")
            val b = baos().singleOrNull() ?: error("$state: one Bao, found ${baos().size}")
            assertEquals("$state body", w.first, b.get(MascotBody))
            if (state in faceless) assertNull("$state: no second face beside the card", b.get(MascotFace))
            else if (w.second != null) assertEquals("$state face", w.second, b.get(MascotFace))
            if (w.third != null) assertEquals("$state line", line(w.third!!), b.get(MascotLine))
            assertNull("$state: only the lesson summary crosses", b.get(MascotPhase))
        }
    }

    @Test
    fun `the lesson moments keep Bao standing and still`() {
        show("screen/scr-11")
        for (state in listOf("scr-11", "scr-12a", "scr-13b", "scr-13c")) {
            open("screen/$state")
            val first = picture()
            repeat(60) { rule.mainClock.advanceTimeByFrame() }
            assertEquals("$state: standing", "standing", bao().get(MascotBody))
            assertTrue("$state: Bao keeps his feet planted", first.contentEquals(picture()))
        }
    }

    @Test
    fun `a new completion hops once, crosses walk-swim-walk, and welcomes on the next island`() {
        show()
        assertEquals("hop", phase())
        assertEquals("proud", bao().get(MascotFace))
        assertEquals(completed, bao().get(MascotLine))
        assertTrue("Continue is there at once", next().fetchSemanticsNode().config.getOrNull(SemanticsActions.OnClick) != null)
        val ground = bounds("bao-traveler")
        assertTrue("he starts on this island (${along()})", along() < 0.3f)
        var rise = 0f
        val legs = mutableListOf<String>()
        val start = rule.mainClock.currentTime
        while (phase() != "away") {
            assertTrue("lands within 4 s", rule.mainClock.currentTime - start < 4000)
            if (phase() == "hop") rise = maxOf(rise, ground.top - bounds("bao-traveler").top)
            if (phase() == "cross") {
                assertEquals("the completion line stays readable while he crosses", completed, bao().get(MascotLine))
                val leg = bao().get(MascotBody)!!
                if (legs.lastOrNull() != leg) legs += leg
            }
            rule.mainClock.advanceTimeByFrame()
        }
        assertTrue("the hop rises ($rise px)", rise > 4f)
        assertEquals(listOf("walk", "swim", "walk"), legs)
        val took = rule.mainClock.currentTime - start
        assertTrue("hop and crossing take the preview's 3 s ($took ms)", took in 2900..3100)
        expectWelcome()
    }

    @Test
    fun `Skip crossing lands Bao with the welcome, by touch, by TalkBack and from the keyboard`() {
        show()
        skip().performClick()
        rule.mainClock.advanceTimeByFrame()
        expectWelcome()
        // TalkBack's double tap is the click action, during the crossing.
        open("screen/scr-15b")
        open(SUMMARY)
        until("cross")
        skip().performSemanticsAction(SemanticsActions.OnClick)
        rule.mainClock.advanceTimeByFrame()
        expectWelcome()
        // The keyboard, during the hop: focus goes on to Continue.
        open("screen/scr-15b")
        open(SUMMARY)
        assertEquals("hop", phase())
        // A keyboard user: the phone leaves touch mode, so the buttons take the focus.
        rule.runOnIdle { inputMode!!.requestInputMode(InputMode.Keyboard) }
        skip().requestFocus()
        skip().assertIsFocused()
        skip().performKeyInput { pressKey(Key.Enter) }
        rule.mainClock.advanceTimeByFrame()
        expectWelcome()
        next().assertIsFocused()
    }

    @Test
    fun `Continue works during the hop and the crossing, and Bao goes with the screen`() {
        for (phase in listOf("hop", "cross")) {
            if (phase == "hop") show() else open(SUMMARY)
            until(phase)
            next().performClick()
            rule.mainClock.advanceTimeByFrame()
            assertEquals("Continue in the $phase", "onContinue", events.last())
            assertEquals("Bao left with the screen", 0, baos().size)
            repeat(10) { rule.mainClock.advanceTimeByFrame() }
        }
    }

    @Test
    fun `reduced motion, from the start or switched on midway, shows Bao still on the next island`() {
        show(reduce = true)
        assertEquals("still on the next island at the first paint", "away", phase())
        expectWelcome()
        for (phase in listOf("hop", "cross")) {
            reduced = false
            open("screen/scr-15b")
            open(SUMMARY)
            until(phase)
            reduced = true
            rule.mainClock.advanceTimeByFrame()
            expectWelcome()
        }
    }

    @Test
    fun `a revisit after the crossing shows Bao on the next island, without moving`() {
        show("ui/Mascot")
        val revisit = { baos().single { it.get(MascotPhase) != null } }
        assertEquals("away", revisit().get(MascotPhase))
        repeat(30) { rule.mainClock.advanceTimeByFrame() }
        assertEquals("away", revisit().get(MascotPhase))
        assertEquals(welcome, revisit().get(MascotLine))
    }

    @Test
    fun `with Bao hidden, the result and Continue still work`() {
        show(character = false)
        assertEquals(0, baos().size)
        assertEquals(0, skips())
        rule.onAllNodesWithTag("instruction", useUnmergedTree = true).fetchSemanticsNodes().single()
        next().performClick()
        rule.mainClock.advanceTimeByFrame()
        assertEquals("onContinue", events.last())
    }

    @Test
    fun `outside the lesson he greets only on a first visit and stands beside the certificate, never on it`() {
        show("screen/scr-09b")
        assertEquals("scr-09b: no Bao on a return", 0, baos().size)
        open("screen/scr-10b")
        assertEquals("scr-10b: no Bao on a return", 0, baos().size)
        open("screen/scr-32")
        val top = rule.onNodeWithText(text.t(TextKeys.cert_title)).fetchSemanticsNode().boundsInRoot.top
        val bottom = rule.onNodeWithText(text.t(TextKeys.cert_line)).fetchSemanticsNode().boundsInRoot.bottom
        val b = bounds("mascot")
        assertTrue("Bao beside the certificate paper ($b, paper $top..$bottom)", b.bottom <= top || b.top >= bottom)
    }

    @Test
    fun `with Bao hidden, every screen outside the lesson keeps its instruction and a way on`() {
        show("screen/scr-01", character = false)
        for (state in OUTSIDE) {
            open("screen/$state")
            assertEquals("$state: no Bao", 0, baos().size)
            assertTrue("$state: an instruction", rule.onAllNodesWithTag("instruction", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
            val before = events.size
            rule.onAllNodes(hasClickAction()).onLast().performClick()
            rule.mainClock.advanceTimeByFrame()
            assertTrue("$state: its last control still works", events.size > before)
        }
    }

    // UB-50, as the website's UB-46 check: never on the leaderboard, empty or not, nor on the flag, leave and removed
    // sheets (screens-class: pose none).
    @Test
    fun `no Bao on the class leaderboard, the flag, leaving or being removed`() {
        show("screen/scr-59a")
        for (state in listOf("scr-59a", "scr-59b", "scr-59c", "scr-60a", "scr-60b", "scr-63a", "scr-66")) {
            open("screen/$state")
            assertEquals("$state: no Bao", 0, baos().size)
        }
    }

    // UB-55, as the website's UB-52 check: on the teacher's screens only in an empty state or the first-time tip, never
    // on a form, the work list, the students table or a sheet (screens-class: character on teacher screens).
    @Test
    fun `no Bao on the teacher's forms, lists, table and sheets, one beside each empty state`() {
        show("screen/scr-71a")
        for (state in listOf("scr-71a", "scr-72a", "scr-72b", "scr-72c", "scr-73b", "scr-73c", "scr-74a", "scr-74b", "scr-74c", "scr-74d", "scr-75a", "scr-76a", "scr-76b")) {
            open("screen/$state")
            assertEquals("$state: no Bao", 0, baos().size)
        }
        for (state in listOf("scr-71b", "scr-73a", "scr-75b")) {
            open("screen/$state")
            assertEquals("$state: Bao beside the empty state", 1, baos().size)
        }
    }

    // UB-56, as the website's UB-53 check: no Bao in a builder (screens-class: pose none), nor on its unpublish confirm.
    @Test
    fun `no Bao in the lesson builder, assigning a lesson or the unpublish confirm`() {
        show("screen/scr-78a")
        for (state in listOf("scr-78a", "scr-78b", "scr-78c", "scr-78d", "scr-79a", "scr-79b", "scr-79c", "scr-79d", "scr-81a", "scr-81b", "scr-81c")) {
            open("screen/$state")
            assertEquals("$state: no Bao", 0, baos().size)
        }
    }

    // UB-61, as the website's UB-58 check: never in the exam builder, nor on the pass, cancel and export sheets or the
    // class settings (screens-class: pose none).
    @Test
    fun `no Bao in the exam builder, the teacher's pass, cancelling, class settings or export`() {
        show("screen/scr-82a")
        for (state in listOf(
            "scr-82a", "scr-82b", "scr-82c", "scr-83a", "scr-83b", "scr-83c", "scr-83d", "scr-83e", "scr-84a", "scr-84b",
            "scr-90a", "scr-90b", "scr-90c", "scr-90d", "scr-91a", "scr-91b", "scr-92a", "scr-92b", "scr-92c",
        )) {
            open("screen/$state")
            assertEquals("$state: no Bao", 0, baos().size)
        }
    }

    // UB-62, as the website's UB-59 check: never in a results table or the attempt sheet; only beside an empty state
    // (screens-class).
    @Test
    fun `no Bao in the results tables or the attempt sheet`() {
        show("screen/scr-87a")
        for (state in listOf("scr-87a", "scr-87c", "scr-87d", "scr-88a", "scr-88b", "scr-88c", "scr-89a")) {
            open("screen/$state")
            assertEquals("$state: no Bao", 0, baos().size)
        }
        for (state in listOf("scr-87b", "scr-88d", "scr-89b")) {
            open("screen/$state")
            assertEquals("$state: Bao beside the empty state", 1, baos().size)
        }
    }

    private companion object {
        /** CH-11E: the catalog states outside the lesson, with the ones they share a screen with. */
        val OUTSIDE = listOf("scr-01", "scr-02", "scr-09a", "scr-10a", "scr-40", "scr-26", "scr-29a", "scr-29b", "scr-31a", "scr-31b", "scr-32", "scr-35b", "scr-36b")

        const val SUMMARY = "screen/scr-24a"
    }
}
