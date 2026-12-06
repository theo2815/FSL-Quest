package ph.fslquest.app.features.progress

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.em
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.AppFrame
import ph.fslquest.ui.Badge
import ph.fslquest.ui.BaoPose
import ph.fslquest.ui.Button
import ph.fslquest.ui.ButtonKind
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.CourseCard
import ph.fslquest.ui.EmptyState
import ph.fslquest.ui.Fact
import ph.fslquest.ui.Facts
import ph.fslquest.ui.Instruction
import ph.fslquest.ui.Island
import ph.fslquest.ui.Mark
import ph.fslquest.ui.Mascot
import ph.fslquest.ui.NavItem
import ph.fslquest.ui.NavTabs
import ph.fslquest.ui.NextStep
import ph.fslquest.ui.OptionGrid
import ph.fslquest.ui.R
import ph.fslquest.ui.StopStatus
import ph.fslquest.ui.Tone
import ph.fslquest.ui.TopBar
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** The 4 public courses (FR-22), as Home names them. */
enum class CourseId(val title: TextKey) {
    ALPHABET(TextKeys.course_alphabet), EVERYDAY(TextKeys.course_everyday), SCHOOL(TextKeys.course_school), HEALTH(TextKeys.course_health),
}

/** The 6 badges (FR-58), each with its name and its rule. */
enum class BadgeId(val title: TextKey, val rule: TextKey) {
    FIRST(TextKeys.badge_first, TextKeys.badge_first_rule),
    ALPHA(TextKeys.badge_alpha, TextKeys.badge_alpha_rule),
    PERFECT(TextKeys.badge_perfect, TextKeys.badge_perfect_rule),
    CAMERA(TextKeys.badge_camera, TextKeys.badge_camera_rule),
    HEALTH(TextKeys.badge_health, TextKeys.badge_health_rule),
    QUEST(TextKeys.badge_quest, TextKeys.badge_quest_rule),
}

/** The backup chip (SCR-41, FR-126): a guest's results stay on this phone; an account's are backed up or wait. */
enum class Backup(val chip: ChipStatus, val words: TextKey) {
    ON_PHONE(ChipStatus.ON_PHONE, TextKeys.chip_onphone),
    BACKED_UP(ChipStatus.BACKED_UP, TextKeys.chip_backedup),
    WAITING(ChipStatus.WAITING, TextKeys.chip_waiting),
}

/** The next step beside the progress: its content ID, its name, and Start or Continue; [fromClass] is Home's, unused here. */
data class Next(val id: String, val name: String, val started: Boolean, val fromClass: String? = null)

/** [percent] is how much of the course is done, never a score for a sign (FR-65, FR-52). [status]: not started, in progress or completed. */
data class CourseProgress(val id: CourseId, val percent: Int, val status: StopStatus)

/** A stars or badges count: [n] of [total]. */
data class Of(val n: Int, val total: Int)

/** The same numbers as the quest maps (FR-65); [points] come from the best tries only. */
data class Done(val stars: Of, val points: Int, val badges: Of, val courses: List<CourseProgress>, val badgeList: List<Pair<BadgeId, Boolean>>)

/**
 * @param offline shows the offline chip (SCR-40, FR-125).
 * @param done null: nothing is done yet, the empty state.
 */
data class ProgressState(val backup: Backup, val next: Next?, val done: Done? = null, val offline: Boolean = false)

/**
 * SCR-35 Progress (F-20, F-17; FR-65), the twin of the website's ProgressScreen: stars, points, badges and how much of
 * each course is done, the same numbers as the quest maps. The percent is course progress, never a score for a sign.
 * Empty: what to do first. A finished course links to its certificate ([onCertificate]: SCR-32, or SCR-33 for a guest).
 */
@Composable
fun ProgressScreen(
    state: ProgressState,
    text: Text,
    onOpenCourse: (CourseId) -> Unit,
    onCertificate: (CourseId) -> Unit,
    onNext: () -> Unit,
    onHome: () -> Unit,
    onPractice: () -> Unit,
    onSettings: () -> Unit,
) {
    val done = state.done
    val chips = (if (state.offline) listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline)) else emptyList()) +
        (state.backup.chip to text.t(state.backup.words))
    AppFrame(
        top = { TopBar(text.t(TextKeys.nav_progress), chips = chips) },
        nav = {
            NavTabs(text.t(TextKeys.nav_label), listOf(
                NavItem(text.t(TextKeys.nav_home), R.drawable.ic_house, onSelect = onHome),
                NavItem(text.t(TextKeys.nav_practice), R.drawable.ic_rotate_ccw, onSelect = onPractice),
                NavItem(text.t(TextKeys.nav_progress), R.drawable.ic_trophy, current = true),
                NavItem(text.t(TextKeys.nav_settings), R.drawable.ic_settings, onSelect = onSettings),
            ))
        },
        // The side panel only when there is progress: the empty state holds its own way forward.
        side = done?.let {
            {
                val next = state.next
                // Nothing left to do (F-067): what to do instead.
                if (next == null) Instruction(R.drawable.ic_trophy, text.t(TextKeys.s35c_ins))
                else NextStep(text.t(TextKeys.s09_next), next.name, text.t(if (next.started) TextKeys.btn_continue else TextKeys.btn_start), onNext)
            }
        },
    ) {
        // No page heading: the top bar's title already says Progress (AF-32).
        if (done == null) {
            // Bao beside the empty card, not inside it: the empty-progress body without a second face in the bubble (AF-18).
            Mascot(pose = BaoPose.rest, line = text.t(TextKeys.s35b_bubble))
            EmptyState(
                text.t(TextKeys.s35b_title), R.drawable.ic_star, text.t(TextKeys.s35b_ins),
                action = { Button(text.t(TextKeys.btn_start), onNext, kind = ButtonKind.GO, icon = R.drawable.ic_play) },
            )
            return@AppFrame
        }
        Instruction(R.drawable.ic_map, text.t(TextKeys.s35_ins))
        Facts(
            listOf(
                Fact(R.drawable.ic_star, text.t(TextKeys.s35_stars_of, Slots.total to done.stars.total), text.t(TextKeys.s35_stars, Slots.n to done.stars.n)),
                Fact(R.drawable.ic_trophy, text.t(TextKeys.s35_points_best), text.t(TextKeys.s35_points, Slots.n to done.points)),
                Fact(R.drawable.ic_award, text.t(TextKeys.s35_badges_of, Slots.total to done.badges.total), text.t(TextKeys.s35_badges, Slots.n to done.badges.n)),
            ),
            tiles = true,
        )
        Heading(text.t(TextKeys.s35_courses))
        // One column on a phone, two from 600 dp of the frame, as the website's course list.
        OptionGrid(done.courses.map { course ->
            @Composable {
                Column(verticalArrangement = Arrangement.spacedBy(Tokens.space2)) {
                    CourseCard(
                        text.t(course.id.title),
                        text.t(TextKeys.s35_p, Slots.n to course.percent),
                        { onOpenCourse(course.id) },
                        marks = listOf(text.mark(course.status)),
                        progress = course.percent,
                        island = Island.entries[course.id.ordinal],
                    )
                    // A finished course links to its certificate (AF-32; FR-60, FR-63).
                    if (course.status == StopStatus.COMPLETED) {
                        Button(text.t(TextKeys.s31a_see), { onCertificate(course.id) }, kind = ButtonKind.QUIET, icon = R.drawable.ic_graduation_cap)
                    }
                }
            }
        })
        Heading(text.t(TextKeys.s35_badgehead))
        OptionGrid(done.badgeList.map { (badge, earned) ->
            @Composable {
                Badge(earned, text.t(badge.title), text.t(badge.rule), text.t(if (earned) TextKeys.badge_earned else TextKeys.badge_notyet))
            }
        })
    }
}

/** A course's mark: its icon and its words (FR-24, NFR-26). */
private fun Text.mark(status: StopStatus) = when (status) {
    StopStatus.COMPLETED -> Mark(status.icon, t(TextKeys.mark_completed), Tone.RIGHT, status.mark)
    StopStatus.IN_PROGRESS -> Mark(status.icon, t(TextKeys.mark_inprogress), Tone.PLAIN, status.mark)
    else -> Mark(StopStatus.NOT_STARTED.icon, t(TextKeys.mark_notstarted), Tone.PLAIN, StopStatus.NOT_STARTED.mark)
}

/** A section heading, as the website's h2. */
@Composable
private fun Heading(words: String) = BasicText(
    words,
    Modifier.semantics { heading() },
    style = LocalType.current.body.copy(fontSize = Tokens.textLg, fontWeight = Tokens.weightStrong, lineHeight = Tokens.leadingTight.em),
)
