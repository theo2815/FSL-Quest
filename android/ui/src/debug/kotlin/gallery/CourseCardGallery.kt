package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.CourseCard
import ph.fslquest.ui.Island
import ph.fslquest.ui.Mark
import ph.fslquest.ui.R
import ph.fslquest.ui.Tone

/**
 * Gallery entry of CourseCard: rest, hover, focus, pressed, "You are here", course progress, locked, loading; the 4
 * islands; a class card and a teacher's class card. The four looks show four courses, so no two cards sound the same.
 */
@Composable
fun CourseCardGallery(t: Lines) = States {
    val notStarted = listOf(Mark(R.drawable.ic_circle, t("mark.notstarted"), status = "not-started"))
    val inProgress = listOf(Mark(R.drawable.ic_circle_dot, t("mark.inprogress"), status = "in-progress"))
    Cell("rest") { CourseCard(t("course.alphabet"), t("course.alphabet.text"), {}, marks = notStarted) }
    for ((look, course) in listOf("hover" to Island.TWO, "focus" to Island.THREE, "pressed" to Island.FOUR)) Cell(look) {
        val key = mapOf(Island.TWO to "course.everyday", Island.THREE to "course.school", Island.FOUR to "course.health").getValue(course)
        CourseCard(t(key), t("$key.text"), {}, marks = notStarted, island = course, interactionSource = still(look))
    }
    Cell("you are here") { CourseCard(t("course.everyday"), t("course.everyday.text"), {}, marks = inProgress, island = Island.TWO, current = true) }
    Cell("course progress") { CourseCard(t("course.everyday"), t("s35.p", "n" to 40), {}, marks = inProgress, progress = 40, island = Island.TWO) }
    Cell("locked: says what opens it") {
        CourseCard(t("course.everyday"), t("course.opens"), {}, marks = listOf(Mark(R.drawable.ic_lock, t("mark.locked"), status = "locked")), island = Island.TWO, locked = true)
    }
    Cell("loading") { CourseCard(t("course.alphabet"), t("course.alphabet.text"), {}, loading = t("signer.loading")) }
    Cell("island 3") {
        CourseCard(t("course.school"), t("course.school.text"), {}, marks = listOf(Mark(R.drawable.ic_circle_check, t("mark.completed"), Tone.RIGHT, "completed")), island = Island.THREE)
    }
    Cell("island 4") {
        CourseCard(t("course.health"), t("course.health.text"), {}, marks = listOf(Mark(R.drawable.ic_star, t("mark.mastered"), Tone.RIGHT, "mastered")), island = Island.FOUR)
    }
    Cell("a class card") {
        CourseCard(
            t("cl.name"), t("s52.by", "name" to "Ms. Lea Cruz"), {}, island = Island.CLASS,
            marks = listOf(
                Mark(R.drawable.ic_book_open, t("s52.l1", "work" to t("cl.l1"), "date" to "Dec 5"), status = "not-started"),
                Mark(R.drawable.ic_lock, t("s52.e1", "work" to t("cl.e1"), "date" to "Dec 8"), status = "not-open"),
                Mark(R.drawable.ic_download, t("s52.ready"), status = "downloaded"),
            ),
        )
    }
    Cell("a teacher's class card") {
        CourseCard(t("cl.name"), t("s71.c1.n"), {}, marks = listOf(Mark(R.drawable.ic_lock_open, t("mark.codeon"), status = "code-on")), island = Island.TEACH)
    }
}
