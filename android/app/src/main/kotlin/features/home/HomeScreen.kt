package ph.fslquest.app.features.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.BigCode
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Mark
import ph.fslquest.ui.CourseCard
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Island
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.NextStep
import ph.fslquest.ui.OptionGrid
import ph.fslquest.ui.R
import ph.fslquest.ui.StopStatus
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** The next step on Home and the quest map: its content ID, its name, and Start or Continue; [fromClass], the class it
 *  comes from, as typed (FR-20, SCR-52). */
data class Next(val id: String, val name: String, val started: Boolean, val fromClass: String? = null)

/** A course on Home. A locked one says what opens it (FR-23); [current] is the one the user is in. */
data class HomeCourse(val id: CourseId, val status: StopStatus, val current: Boolean = false)

/** A piece of a class's work on its card: due, or opening later (FR-81). */
enum class ClassWorkStatus { NOT_STARTED, NOT_OPEN }

/**
 * @param title as the teacher typed it (FR-20). @param date as it is shown.
 *   A sample value until S5: the class screens' state holders fill it with dateTimeWords.
 */
data class HomeClassWork(val title: String, val status: ClassWorkStatus, val date: String)

/** A class the user joined (SCR-52, FR-81): its name as typed (FR-20), its teacher, its work, and whether it is ready offline (FR-124). */
data class HomeClass(val name: String, val teacher: String, val work: List<HomeClassWork>, val ready: Boolean)

/** A class's next work that opens later: its name as typed (FR-20), a date as shown. */
data class TeachNext(val title: String, val date: String)

/**
 * A class the user teaches (SCR-71, FR-71): its name as typed (FR-20), how many students, its next work, and its code
 * (FR-73) and whether it is on (FR-75). Sample values until S5: the class and teach state holders fill them.
 */
data class TeachClass(val name: String, val students: Int, val code: String, val codeOn: Boolean, val next: TeachNext? = null)

/** Whether a class's code lets new students join (FR-75), as its card says it. */
private enum class CodeMark(@DrawableRes val icon: Int, val words: TextKey, val tone: Tone) {
    CODE_ON(R.drawable.ic_lock_open, TextKeys.mark_codeon, Tone.PLAIN),
    CODE_OFF(R.drawable.ic_lock, TextKeys.mark_codeoff, Tone.LOCKED);

    /** Its name for the checks, as the website's: `code-on`. */
    val mark get() = name.lowercase().replace('_', '-')
}

/**
 * @param firstVisit shows the character and says where to begin.
 * @param name the user's first name, logged in: "Welcome back, Ana".
 * @param offline shows the offline chip (SCR-40, FR-125).
 * @param courses in order.
 * @param classes logged in with classes (SCR-52): the classes the user joined, above the courses, with "Join a class".
 *   Null: Home as SCR-09 draws it.
 * @param teaching teacher mode on (SCR-71, FR-13): the classes the user teaches, above the classes they joined. Empty:
 *   "Create your first class". Null: no teacher mode.
 */
data class HomeState(
    val firstVisit: Boolean,
    val backup: Backup,
    val next: Next?,
    val courses: List<HomeCourse>,
    val name: String? = null,
    val offline: Boolean = false,
    val classes: List<HomeClass>? = null,
    val teaching: List<TeachClass>? = null,
)

/** The next step's card; it is the screen's instruction, so it stays in view with the character hidden (AF-26). With
 *  nothing left to do (F-067), [done] says what to do instead. */
@Composable
internal fun NextCard(next: Next?, text: Text, onNext: () -> Unit, done: TextKey) {
    if (next == null) return Instruction(R.drawable.ic_rotate_ccw, text.t(done))
    NextStep(
        next.fromClass?.let { text.t(TextKeys.s52_next, Slots.name to it) } ?: text.t(TextKeys.s09_next),
        next.name,
        text.t(if (next.started) TextKeys.btn_continue else TextKeys.btn_start),
        onNext,
        instruction = true,
    )
}

/**
 * SCR-09 Home (F-08; FR-22, FR-23, FR-125, FR-126), the twin of the website's HomeScreen: the 4 courses, 3 locked
 * until FSL Alphabet has a star in every lesson, each locked card saying what opens it. The website draws them as a sea
 * chart of islands; Android keeps the course cards until its island map (owner decision 12 of the AF and IM plan). The
 * chips are SCR-40 (offline) and SCR-41 (backup). SCR-52: the classes the user joined, above the courses; [onOpenClass]
 * gets a class's place in the list (SCR-53), [onJoinClass] opens SCR-50. SCR-71: the classes the user teaches, above
 * the ones they joined; [onOpenTeachClass] and [onCopyCode] get a class's place in that list (SCR-73, FR-73),
 * [onCreateClass] opens SCR-72.
 */
@Composable
fun HomeScreen(
    state: HomeState,
    text: Text,
    onNext: () -> Unit,
    onOpenCourse: (CourseId) -> Unit,
    onPractice: () -> Unit,
    onProgress: () -> Unit,
    onSettings: () -> Unit,
    onOpenClass: (index: Int) -> Unit = {},
    onJoinClass: () -> Unit = {},
    onOpenTeachClass: (index: Int) -> Unit = {},
    onCopyCode: (index: Int) -> Unit = {},
    onCreateClass: () -> Unit = {},
) {
    // On the first visit Bao and the Start card lead the content, and Start is the only "go"; no side panel (AF-26).
    AppFrame(
        top = { TopBar(text.t(TextKeys.nav_home), chips = text.chips(state.offline, state.backup)) },
        nav = { NavTabs(text.t(TextKeys.nav_label), text.tabs(onPractice, onProgress, onSettings)) },
        side = if (state.firstVisit) null else ({ NextCard(state.next, text, onNext, TextKeys.s09c_ins) }),
    ) {
        if (state.firstVisit) {
            Mascot(use = BaoUse.welcome, line = text.t(TextKeys.s09_bubble))
            NextCard(state.next, text, onNext, TextKeys.s09c_ins)
        }
        Title(state.name?.let { text.t(TextKeys.s09b_title, Slots.name to it) } ?: text.t(TextKeys.s09_title))
        state.teaching?.let { Teaching(it, text, onOpenTeachClass, onCopyCode, onCreateClass) }
        state.classes?.let { Classes(it, text, onOpenClass, onJoinClass, teacher = state.teaching != null) }
        if (state.classes != null || state.teaching != null) Subtitle(text.t(TextKeys.s35_courses))
        else if (!state.firstVisit) Instruction(R.drawable.ic_map, text.t(TextKeys.s09b_ins))
        // One column on a phone, two from 600 dp of the frame, as the website's course list.
        OptionGrid(state.courses.map { course ->
            @Composable {
                val locked = course.status == StopStatus.LOCKED
                CourseCard(
                    text.t(course.id.title),
                    text.t(if (locked) TextKeys.course_opens else course.id.line),
                    { onOpenCourse(course.id) },
                    marks = listOf(text.mark(course.status)),
                    island = Island.entries[course.id.ordinal],
                    current = course.current,
                    locked = locked,
                )
            }
        })
    }
}

/**
 * SCR-52: the classes the user joined, each a card of its own island colour. Its work is an icon and words each (FR-81,
 * NFR-26): the due work is bold; what opens later and "Ready offline" are quiet, so the most urgent stands out (AF-36).
 */
@Composable
private fun Classes(classes: List<HomeClass>, text: Text, onOpenClass: (Int) -> Unit, onJoinClass: () -> Unit, teacher: Boolean) {
    if (!teacher) Instruction(R.drawable.ic_users, text.t(TextKeys.s52_ins))
    Subtitle(text.t(if (teacher) TextKeys.s71_joined else TextKeys.s52_classes))
    if (classes.isEmpty()) BasicText(text.t(TextKeys.s71_nojoin), style = LocalType.current.body) else OptionGrid(classes.mapIndexed { i, c ->
        @Composable {
            val work = c.work.map { w ->
                val due = w.status == ClassWorkStatus.NOT_STARTED
                Mark(
                    if (due) R.drawable.ic_book_open else R.drawable.ic_lock,
                    text.t(if (due) TextKeys.s52_l1 else TextKeys.s52_e1, Slots.work to w.title, Slots.date to w.date),
                    status = w.status.name.lowercase().replace('_', '-'),
                    quiet = !due,
                )
            }
            val ready = if (c.ready) listOf(Mark(R.drawable.ic_download, text.t(TextKeys.s52_ready), status = ChipStatus.READY_OFFLINE.mark, quiet = true)) else emptyList()
            CourseCard(c.name, text.t(TextKeys.s52_by, Slots.name to c.teacher), { onOpenClass(i) }, marks = work + ready, island = Island.CLASS)
        }
    })
    // Beside the classes a user teaches, joining one is the quieter way.
    Button(text.t(TextKeys.btn_join), onJoinClass, kind = if (teacher) ButtonKind.QUIET else ButtonKind.SECOND, icon = R.drawable.ic_plus)
}

/**
 * SCR-71: the classes the user teaches, calm sand cards; the character only when there are none. Each card says its
 * students, its next work and whether its code is on; a class whose code is on shows the code with "Copy code" under
 * its card, the second kind of button, so Home keeps one main button: the next step's (AF-40). One card per row at
 * every width: OptionGrid's two columns size a row by asking each card its height, which BigCode cannot answer.
 */
@Composable
private fun Teaching(classes: List<TeachClass>, text: Text, onOpen: (Int) -> Unit, onCopy: (Int) -> Unit, onCreate: () -> Unit) {
    if (classes.isNotEmpty()) Instruction(R.drawable.ic_graduation_cap, text.t(TextKeys.s71_ins))
    Subtitle(text.t(TextKeys.s71_teach))
    if (classes.isEmpty()) {
        // The key, not a "+": a "+" here read as a bullet above the button's own "+" (AF-40).
        EmptyState(
            text.t(TextKeys.s71b_title), R.drawable.ic_key_round, text.t(TextKeys.s71b_ins),
            mascotPose = BaoPose.rest, mascotLine = text.t(TextKeys.s71b_bubble),
        ) { Button(text.t(TextKeys.btn_create), onCreate, icon = R.drawable.ic_plus) }
        return
    }
    classes.forEachIndexed { i, c ->
        val next = c.next?.let {
            Mark(R.drawable.ic_clipboard_list, text.t(TextKeys.s52_e1, Slots.work to it.title, Slots.date to it.date), status = ClassWorkStatus.NOT_OPEN.name.lowercase().replace('_', '-'), quiet = true)
        }
        val code = (if (c.codeOn) CodeMark.CODE_ON else CodeMark.CODE_OFF).let { Mark(it.icon, text.t(it.words), it.tone, it.mark) }
        Column(verticalArrangement = Arrangement.spacedBy(Tokens.space2)) {
            CourseCard(c.name, text.t(TextKeys.s71_n, Slots.n to c.students), { onOpen(i) }, marks = listOfNotNull(next, code), island = Island.TEACH)
            if (c.codeOn) BigCode(c.code) { Button(text.t(TextKeys.btn_copy), { onCopy(i) }, kind = ButtonKind.SECOND, icon = R.drawable.ic_copy) }
        }
    }
    Button(text.t(TextKeys.btn_create), onCreate, kind = ButtonKind.SECOND, icon = R.drawable.ic_plus)
}
