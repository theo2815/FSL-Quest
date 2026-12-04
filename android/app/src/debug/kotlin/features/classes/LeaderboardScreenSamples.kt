package ph.fslquest.app.features.classes

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

// The class, the names and the points are samples.
private const val CLASS = "Grade 9 FSL Club"
private val tabs = mapOf("onPractice" to "scr-36", "onProgress" to "scr-35a", "onSettings" to "scr-38a")

private fun sample(mockup: String, board: List<BoardRow>, work: String, results: String) =
    Sample(mockup, mapOf("onBack" to "scr-52", "onWork" to work, "onResults" to results) + tabs) { text, on ->
        LeaderboardScreen(
            LeaderboardState(CLASS, board), text, onBack = on("onBack"), onWork = on("onWork"), onResults = on("onResults"),
            onPractice = on("onPractice"), onProgress = on("onProgress"), onSettings = on("onSettings"),
        )
    }

/** The gallery's sample states of SCR-59 (never in a release build). */
val leaderboardScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-59a", listOf(
            BoardRow("Maria S.", 180), BoardRow("Jun P.", 150), BoardRow("Ana R.", 120, you = true), BoardRow("Leo D.", 90), BoardRow("Bea M.", 60),
        ), "scr-53a", "scr-61a"),
        // A long board (AF-39): the student's own row far down the list, with its points to the next place.
        sample(mockup = "scr-59c", listOf(
            "Maria S.", "Jun P.", "Carlo M.", "Bea M.", "Leo D.", "Rica T.", "Paolo G.", "Joy C.", "Mark V.", "Liza F.",
            "Nico B.", "Ana R.", "Ella Q.", "Ben O.", "Tess L.", "Gab N.", "Kim A.", "Rey E.", "Dina H.", "Sam U.",
        ).mapIndexed { i, name -> BoardRow(name, 300 - 15 * i, you = name == "Ana R.") }, "scr-53a", "scr-61a"),
        sample(mockup = "scr-59b", emptyList(), "scr-53b", "scr-61b"),
    ),
)
