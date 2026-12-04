package ph.fslquest.app.features.classes

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.TextKeys

// The class, the work and its results are samples. The signs are letters, the only sign names the text holds until
// the content files come (S2).
private const val CLASS = "Grade 9 FSL Club"
private val tabs = mapOf("onPractice" to "scr-36", "onProgress" to "scr-35a", "onSettings" to "scr-38a")
private val alphabet = ExamResult("Alphabet Check 1", attempts = 1, result = Count(8, 10), items = listOf(NotedItem(TextKeys.letter_a, Note.TEACHER_PASS, 4)))
private val lettersDk = LessonResult("Letters D to K", items = listOf(NotedItem(TextKeys.letter_k, Note.FLAGGED)))

private fun sample(mockup: String, results: List<WorkResult>, work: String, board: String, redo: String?) =
    Sample(mockup, mapOf("onBack" to "scr-52", "onWork" to work, "onLeaderboard" to board, "onRedo" to redo) + tabs) { text, on ->
        MyResultsScreen(
            MyResultsState(CLASS, results), text, onBack = on("onBack"), onWork = on("onWork"), onLeaderboard = on("onLeaderboard"),
            onRedo = { _, _ -> on("onRedo")() }, onPractice = on("onPractice"), onProgress = on("onProgress"), onSettings = on("onSettings"),
        )
    }

/** The gallery's sample states of SCR-61 (never in a release build). */
val myResultsScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        // The two exams in the other order than the website's sample: in English the website's order put a grey line in
        // the 4 dp sliver above the tabs, which the contrast check reads as a blend with white (a cut, not a colour).
        sample(mockup = "scr-61a", listOf(
            ExamResult("Letters Quiz", attempts = 2, result = Count(9, 9), out = 1, items = listOf(NotedItem(TextKeys.letter_e, Note.EXCUSED, 6))),
            alphabet.copy(items = alphabet.items + NotedItem(TextKeys.letter_c, Note.REDO, 5)),
            lettersDk,
            LessonResult("Numbers 1 to 10", done = Done.MASTERED),
        ), "scr-53a", "scr-59a", "scr-62"),
        // No redo allowed (AF-39): no "Needs you" group and no redo line.
        sample(mockup = "scr-61c", listOf(alphabet, lettersDk), "scr-53a", "scr-59a", null),
        sample(mockup = "scr-61b", emptyList(), "scr-53b", "scr-59b", null),
    ),
)
