package ph.fslquest.app.features.home

import androidx.compose.runtime.Composable
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.BaoUse
import ph.fslquest.ui.CourseCard
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Island
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.NextStep
import ph.fslquest.ui.OptionGrid
import ph.fslquest.ui.R
import ph.fslquest.ui.StopStatus
import ph.fslquest.ui.TopBar

/** The next step on Home and the quest map: its name, and Start or Continue. */
data class Next(val name: TextKey, val started: Boolean)

/** A course on Home. A locked one says what opens it (FR-23); [current] is the one the user is in. */
data class HomeCourse(val id: CourseId, val status: StopStatus, val current: Boolean = false)

/**
 * @param firstVisit shows the character and says where to begin.
 * @param name the user's first name, logged in: "Welcome back, Ana".
 * @param offline shows the offline chip (SCR-40, FR-125).
 * @param courses in order.
 */
data class HomeState(
    val firstVisit: Boolean,
    val backup: Backup,
    val next: Next,
    val courses: List<HomeCourse>,
    val name: String? = null,
    val offline: Boolean = false,
)

/** The next step's card; it is the screen's instruction, so it stays in view with the character hidden (AF-26). */
@Composable
internal fun NextCard(next: Next, text: Text, onNext: () -> Unit) = NextStep(
    text.t(TextKeys.s09_next),
    text.t(next.name),
    text.t(if (next.started) TextKeys.btn_continue else TextKeys.btn_start),
    onNext,
    instruction = true,
)

/**
 * SCR-09 Home (F-08; FR-22, FR-23, FR-125, FR-126), the twin of the website's HomeScreen: the 4 courses, 3 locked
 * until FSL Alphabet has a star in every lesson, each locked card saying what opens it. The website draws them as a sea
 * chart of islands; Android keeps the course cards until its island map (owner decision 12 of the AF and IM plan). The
 * chips are SCR-40 (offline) and SCR-41 (backup).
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
) {
    // On the first visit Bao and the Start card lead the content, and Start is the only "go"; no side panel (AF-26).
    AppFrame(
        top = { TopBar(text.t(TextKeys.nav_home), chips = text.chips(state.offline, state.backup)) },
        nav = { NavTabs(text.t(TextKeys.nav_label), text.tabs(onPractice, onProgress, onSettings)) },
        side = if (state.firstVisit) null else ({ NextCard(state.next, text, onNext) }),
    ) {
        if (state.firstVisit) {
            Mascot(use = BaoUse.welcome, line = text.t(TextKeys.s09_bubble))
            NextCard(state.next, text, onNext)
        }
        Title(state.name?.let { text.t(TextKeys.s09b_title, Slots.name to it) } ?: text.t(TextKeys.s09_title))
        if (!state.firstVisit) Instruction(R.drawable.ic_map, text.t(TextKeys.s09b_ins))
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
