package ph.fslquest.app.gallery

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.data.Lang
import ph.fslquest.data.Text
import ph.fslquest.ui.theme.FslTheme

// The tap-through (UB-65, the website's web/tests/flows.spec.ts): each flow of the vault's app/notes/flows-public.md and
// flows-class.md, tapped in the gallery by the words on its buttons, in English. A step is a tap (the button's words,
// then the state it must open) or a move with no tap (the camera, a loading screen, a sample no tap reaches): those are
// not counted. Three flows have a tap count the notes promise: 5 to the first sign card, 3 to join a class, 4 to a first
// class code. Words in ^...$ are a pattern; others must be the button's whole words. SCR-08 and SCR-42 are website only.
class Flow(val name: String, val start: String, val taps: Int?, val steps: List<Pair<String?, String>>)

val FLOWS = listOf(
    Flow("public 1, first open to the first sign card", "scr-01", 5, listOf(
        "^English.*$" to "scr-02", "Start learning" to "scr-09a", "^FSL Alphabet.*$" to "scr-10a",
        "^.*Lesson 1 ·.*$" to "scr-11", "Start" to "scr-12a")),
    Flow("public 2, a lesson: Learn, Quick Quiz, Sign Check, summary", "scr-12a", null, listOf(
        "Next" to "scr-12b", "Next" to "scr-13a", null to "scr-13b", "Next" to "scr-14", null to "scr-14-settled",
        "Next" to "scr-15b", "Go to Sign Check" to "scr-16", "Turn on the camera" to "scr-18a", null to "scr-19",
        "Start" to "scr-20a", null to "scr-21", "Next" to "scr-24a", "Continue" to "scr-10b")),
    Flow("public 3, the camera fails, and Skip for now", "scr-17a", null, listOf(
        "Try again" to "scr-16", "Skip for now" to "scr-23", "Continue" to "scr-24b")),
    Flow("public 4 and 5, a Challenge, a Final Quest, the certificate", "scr-26", null, listOf(
        "Start" to "scr-27a", null to "scr-27b", "Skip for now" to "scr-28b", "Continue" to "scr-29a",
        "Start" to "scr-30a", "^Skip for now.*$" to "scr-30b", "Next" to "scr-31a", "See my certificate" to "scr-33a")), // a guest: the certificate needs an account (FR-63)
    Flow("public 5, a guest is sent to sign up for the certificate", "scr-33a", null, listOf(
        "Sign up with Google" to "scr-03")),
    Flow("public 6, guest to account", "scr-02", null, listOf(
        "Log in or sign up" to "scr-03", "^I agree.*$" to "scr-04", "Save and go on" to "scr-09b")),
    Flow("public 7, offline", "scr-40", null, listOf("OK, got it" to "scr-09a")),
    Flow("class 1, join a class", "scr-52", 3, listOf(
        "Join a class" to "scr-50a", "Next" to "scr-51", "Join" to "scr-53a")),
    Flow("class 2, class work", "scr-52", null, listOf(
        null to "scr-53a", null to "scr-54a", "Start" to "scr-12a")),
    Flow("class 3, a timed exam", "scr-55a", null, listOf(
        "Start" to "scr-56a", null to "scr-56i", "Next" to "scr-56b", "Start" to "scr-56c", "Next" to "scr-56g",
        "Hand in now" to "scr-56h", "Hand in now" to "scr-57a", null to "scr-55e", "See my answers" to "scr-58a")),
    Flow("class 4, Report a camera miss, and a redo", "scr-57a", null, listOf(
        "Report a camera miss" to "scr-60a", "Send report" to "scr-60b", null to "scr-61a", "Redo item" to "scr-62")),
    Flow("class 5, a teacher's first class", "scr-09b", 4, listOf(
        "Settings" to "scr-38a", "^(?i).*Teacher mode.*$" to "scr-70", "Create your first class" to "scr-72a",
        "Create" to "scr-73a")),
    Flow("class 6, build a lesson, or assign a public one", "scr-73b", null, listOf(
        "New lesson" to "scr-78a", "Next" to "scr-79a", "Publish" to "scr-73b", "Assign a public lesson" to "scr-81a",
        "Assign" to "scr-73b")),
    Flow("class 7, build an exam, then cancel it", "scr-73b", null, listOf(
        // The first Publish opens the recap sheet of what goes live (AF-42); the sheet's own Publish publishes.
        "New exam" to "scr-82a", "Next" to "scr-83a", "Publish" to "scr-83a", "Publish" to "scr-73b", null to "scr-83c",
        "Stop this exam for students" to "scr-84a", "Cancel exam" to "scr-88a")),
    Flow("class 8, 9 and 10, results, the teacher pass, export", "scr-73b", null, listOf(
        "Results" to "scr-87a", "Exam results" to "scr-88a", null to "scr-87a", "Flags and camera items" to "scr-89a",
        "Passed by teacher" to "scr-90a", "Pass" to "scr-89b", null to "scr-73b", "Export grades" to "scr-92a",
        "Download" to "scr-87a")),
    Flow("class, managing a class: the code, a student, the leaderboard, leaving", "scr-73b", null, listOf(
        "Code tools" to "scr-74a", "Reset code" to "scr-74b", null to "scr-75a", "Remove" to "scr-76a",
        null to "scr-91a", "Open leaderboard" to "scr-59a", null to "scr-53a", "Leave class" to "scr-63a",
        "Leave class" to "scr-09b")),
)

/** A control (anything with a click action) whose words (its text, or its spoken name) are `words`, or match it when it
 *  is a ^...$ pattern. A row's button says "Remove" and is named "Remove, Ana Reyes": either one counts. */
fun control(words: String): SemanticsMatcher {
    val pattern = if (words.startsWith("^")) Regex(words) else null
    return hasClickAction() and SemanticsMatcher("words $words") { node ->
        (listOf(said(node)) + node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).any { pattern?.matches(it) ?: (it == words) }
    }
}

/** A node's words: its text and its spoken name. */
fun said(node: SemanticsNode) = (node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } +
    node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()).joinToString(" ").trim()

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class FlowsTest(private val flow: Flow, @Suppress("unused") private val name: String) {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun flows() {
        val text = Text.fromAssets(rule.activity.assets, Lang.EN)
        var path by mutableStateOf("screen/${flow.start}")
        rule.setContent {
            val entry = entries.find { it.path == path }
            // As the gallery's tap-through (Gallery.kt): an event opens the state its sample's `leads` names.
            if (entry != null) FslTheme { EntryView(entry, text, true) { event -> { entry.leads.getValue(event)?.let { path = "screen/$it" } } } }
        }
        assertNotNull("${flow.start} is not in the gallery", entries.find { it.path == path })
        var taps = 0
        for ((words, to) in flow.steps) {
            if (words == null) path = "screen/$to"
            else {
                // An open sheet (its panel has a pane title, set only by the ui Sheet) sits on top: only its controls count.
                val inSheet = control(words) and hasAnyAncestor(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle))
                val sheetOpen = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.PaneTitle)).fetchSemanticsNodes().isNotEmpty()
                val all = rule.onAllNodes(if (sheetOpen) inSheet else control(words))
                check(all.fetchSemanticsNodes().isNotEmpty()) {
                    "no control \"$words\" on $path; its controls: " + rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().map(::said)
                }
                val node = all[0]
                runCatching { node.performScrollTo() }
                node.performClick()
                taps++
            }
            rule.waitForIdle()
            assertEquals("${words ?: "(no tap)"} must open $to", "screen/$to", path)
            assertNotNull("$to is not in the gallery", entries.find { it.path == path })
        }
        if (flow.taps != null) assertEquals("taps", flow.taps, taps)
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{1}")
        fun cases() = FLOWS.map { arrayOf(it, it.name) }
    }
}
