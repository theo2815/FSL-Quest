package ph.fslquest.app.features.home

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.StopStatus

private fun firstVisit(text: Text) = HomeState(
    firstVisit = true,
    backup = Backup.ON_PHONE,
    next = Next("lesson-alphabet-1", text.t(TextKeys.s09_next_name), started = false),
    courses = listOf(
        HomeCourse(CourseId.ALPHABET, StopStatus.NOT_STARTED),
        HomeCourse(CourseId.EVERYDAY, StopStatus.LOCKED),
        HomeCourse(CourseId.SCHOOL, StopStatus.LOCKED),
        HomeCourse(CourseId.HEALTH, StopStatus.LOCKED),
    ),
)

// The name is a sample value.
private fun returning(text: Text) = HomeState(
    firstVisit = false,
    name = "Ana",
    backup = Backup.BACKED_UP,
    next = Next("lesson-everyday-2", text.t(TextKeys.s09b_next_name), started = true),
    courses = listOf(
        HomeCourse(CourseId.ALPHABET, StopStatus.COMPLETED),
        HomeCourse(CourseId.EVERYDAY, StopStatus.IN_PROGRESS, current = true),
        HomeCourse(CourseId.SCHOOL, StopStatus.NOT_STARTED),
        HomeCourse(CourseId.HEALTH, StopStatus.NOT_STARTED),
    ),
)

// SCR-52: logged in with one class. The class, the teacher, the work and the dates are samples.
private fun withClass(text: Text) = returning(text).copy(
    next = Next("lesson-alphabet-1", text.t(TextKeys.cl_l1), started = false, fromClass = "Grade 9 FSL Club"),
    classes = listOf(
        HomeClass(
            "Grade 9 FSL Club", "Ms. Lea Cruz",
            listOf(HomeClassWork("Greetings", ClassWorkStatus.NOT_STARTED, "Dec 5"), HomeClassWork("Alphabet Check 1", ClassWorkStatus.NOT_OPEN, "Dec 8")),
            ready = true,
        ),
    ),
)

// SCR-71: teacher mode on. The teacher, the classes, the counts, the codes, the work and the date are samples.
private fun teacher(text: Text) = returning(text).copy(name = "Lea")
private fun teaching(text: Text) = teacher(text).copy(
    teaching = listOf(
        TeachClass("Grade 9 FSL Club", 5, "HX7RP3", codeOn = true, next = TeachNext("Alphabet Check 1", "Dec 8")),
        TeachClass("Grade 8 Sign Buddies", 12, "KM4TQ9", codeOn = false),
    ),
    classes = emptyList(),
)

// F-067: every Final Quest passed, so there is no next step and Home says what to do instead.
private fun done(text: Text) = HomeState(
    firstVisit = false,
    backup = Backup.ON_PHONE,
    next = null,
    courses = CourseId.entries.map { HomeCourse(it, StopStatus.COMPLETED) },
)

private val tabs = mapOf("onPractice" to "scr-36", "onProgress" to "scr-35a", "onSettings" to "scr-38a")
// A teacher's Settings tab opens Settings with teacher mode on (SCR-70).
private val teachTabs = tabs + ("onSettings" to "scr-70")
private val guestTabs = mapOf("onPractice" to "scr-36b", "onProgress" to "scr-35b", "onSettings" to "scr-38b")

private fun sample(mockup: String, state: (Text) -> HomeState, map: String, tabs: Map<String, String>, more: Map<String, String?> = emptyMap()) =
    Sample(mockup, mapOf("onNext" to map, "onOpenCourse" to map) + tabs + more) { text, on ->
        HomeScreen(
            state(text), text, onNext = on("onNext"), onOpenCourse = { on("onOpenCourse")() },
            onPractice = on("onPractice"), onProgress = on("onProgress"), onSettings = on("onSettings"),
            onOpenClass = { on("onOpenClass")() }, onJoinClass = on("onJoinClass"),
            onOpenTeachClass = { on("onOpenTeachClass")() }, onCopyCode = { on("onCopyCode")() }, onCreateClass = on("onCreateClass"),
        )
    }

/** The gallery's sample states of SCR-09 (with scr-09-done, nothing left to do), of SCR-41, the backup chip in Home's top bar, of SCR-52, a class card, and of
 *  SCR-71, the classes I teach (never in a release build). */
val homeScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-09a", ::firstVisit, "scr-10a", guestTabs),
        sample(mockup = "scr-09b", ::returning, "scr-10b", tabs),
        sample(mockup = "scr-09-done", ::done, "scr-10-done", guestTabs, mapOf("onNext" to null, "onProgress" to "scr-35-done")),
        sample(mockup = "scr-41-on-phone", ::firstVisit, "scr-10a", guestTabs),
        sample(mockup = "scr-41-backed-up", ::returning, "scr-10b", tabs),
        sample(mockup = "scr-41-waiting", { returning(it).copy(backup = Backup.WAITING) }, "scr-10b", tabs),
        sample(mockup = "scr-52", ::withClass, "scr-10b", tabs, mapOf("onNext" to "scr-54a", "onOpenClass" to "scr-53a", "onJoinClass" to "scr-50a")),
        sample(
            mockup = "scr-71a", ::teaching, "scr-10b", teachTabs,
            mapOf("onOpenTeachClass" to "scr-73b", "onCopyCode" to null, "onCreateClass" to "scr-72a", "onJoinClass" to "scr-50a"),
        ),
        sample(mockup = "scr-71b", { teacher(it).copy(teaching = emptyList()) }, "scr-10b", teachTabs, mapOf("onCreateClass" to "scr-72a")),
    ),
)
