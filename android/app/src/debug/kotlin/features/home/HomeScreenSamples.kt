package ph.fslquest.app.features.home

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.StopStatus

private val firstVisit = HomeState(
    firstVisit = true,
    backup = Backup.ON_PHONE,
    next = Next(TextKeys.s09_next_name, started = false),
    courses = listOf(
        HomeCourse(CourseId.ALPHABET, StopStatus.NOT_STARTED),
        HomeCourse(CourseId.EVERYDAY, StopStatus.LOCKED),
        HomeCourse(CourseId.SCHOOL, StopStatus.LOCKED),
        HomeCourse(CourseId.HEALTH, StopStatus.LOCKED),
    ),
)

// The name is a sample value.
private val returning = HomeState(
    firstVisit = false,
    name = "Ana",
    backup = Backup.BACKED_UP,
    next = Next(TextKeys.s09b_next_name, started = true),
    courses = listOf(
        HomeCourse(CourseId.ALPHABET, StopStatus.COMPLETED),
        HomeCourse(CourseId.EVERYDAY, StopStatus.IN_PROGRESS, current = true),
        HomeCourse(CourseId.SCHOOL, StopStatus.NOT_STARTED),
        HomeCourse(CourseId.HEALTH, StopStatus.NOT_STARTED),
    ),
)

// SCR-52: logged in with one class. The class, the teacher, the work and the dates are samples.
private val withClass = returning.copy(
    next = Next(TextKeys.cl_l1, started = false, fromClass = "Grade 9 FSL Club"),
    classes = listOf(
        HomeClass(
            "Grade 9 FSL Club", "Ms. Lea Cruz",
            listOf(HomeClassWork("Greetings", ClassWorkStatus.NOT_STARTED, "Dec 5"), HomeClassWork("Alphabet Check 1", ClassWorkStatus.NOT_OPEN, "Dec 8")),
            ready = true,
        ),
    ),
)

private val tabs = mapOf("onPractice" to "scr-36", "onProgress" to "scr-35a", "onSettings" to "scr-38a")
private val guestTabs = mapOf("onPractice" to "scr-36b", "onProgress" to "scr-35b", "onSettings" to "scr-38b")

private fun sample(mockup: String, state: HomeState, map: String, tabs: Map<String, String>, more: Map<String, String> = emptyMap()) =
    Sample(mockup, mapOf("onNext" to map, "onOpenCourse" to map) + tabs + more) { text, on ->
        HomeScreen(
            state, text, onNext = on("onNext"), onOpenCourse = { on("onOpenCourse")() },
            onPractice = on("onPractice"), onProgress = on("onProgress"), onSettings = on("onSettings"),
            onOpenClass = { on("onOpenClass")() }, onJoinClass = on("onJoinClass"),
        )
    }

/** The gallery's sample states of SCR-09, of SCR-41, the backup chip in Home's top bar, and of SCR-52, a class card (never in a release build). */
val homeScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-09a", firstVisit, "scr-10a", guestTabs),
        sample(mockup = "scr-09b", returning, "scr-10b", tabs),
        sample(mockup = "scr-41-on-phone", firstVisit, "scr-10a", guestTabs),
        sample(mockup = "scr-41-backed-up", returning, "scr-10b", tabs),
        sample(mockup = "scr-41-waiting", returning.copy(backup = Backup.WAITING), "scr-10b", tabs),
        sample(mockup = "scr-52", withClass, "scr-10b", tabs, mapOf("onNext" to "scr-54a", "onOpenClass" to "scr-53a", "onJoinClass" to "scr-50a")),
    ),
)
