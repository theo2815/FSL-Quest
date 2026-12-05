package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.core.SignId
import ph.fslquest.data.Text
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys

private val pickLeads = mapOf("onBack" to "scr-73b", "onSearch" to null, "onPick" to null, "onNext" to "scr-79a")

private fun sample(mockup: String, state: (Text) -> LessonPickSignsState, leads: Map<String, String?> = pickLeads) =
    Sample(mockup, leads) { text, on ->
        LessonPickSignsScreen(state(text), text, onBack = on("onBack"), onSearch = { on("onSearch")() }, onPick = { _, _ -> on("onPick")() }, onNext = on("onNext"))
    }

/** A sample sign of the teach samples: its ID and its meaning in the text language. */
internal fun Text.sampleSign(id: String, key: TextKey) = SignRef(SignId(id), t(key))

private val hello = "sign-hello" to TextKeys.sg_hello
private val morning = "sign-morning" to TextKeys.sg_morning
private val afternoon = "sign-afternoon" to TextKeys.sg_afternoon
private val thanks = "sign-thanks" to TextKeys.s12b_word
private val bye = "sign-bye" to TextKeys.sg_bye
private val sorry = "sign-sorry" to TextKeys.sg_sorry
private val please = "sign-please" to TextKeys.sg_please
private val teacher = "sign-teacher" to TextKeys.sg_teacher
private val book = "sign-book" to TextKeys.sg_book
private val everyday = listOf(hello, morning, afternoon, thanks, bye, sorry, please)

private fun Text.signs(s: List<Pair<String, TextKey>>, locked: Boolean = false) = s.map { (id, key) -> PickSign(SignId(id), t(key), locked) }
private fun Text.picked(vararg s: Pair<String, TextKey>) = s.map { (id, key) -> sampleSign(id, key) }
private fun Text.school() = PickCourse(CourseId.SCHOOL, signs(listOf(teacher, book), locked = true))

/** The gallery's sample states of SCR-78 (never in a release build). The search word is a sample. */
val lessonPickSignsScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-78a", {
            LessonPickSignsState(
                PickStatus.PICK,
                courses = listOf(PickCourse(CourseId.EVERYDAY, it.signs(everyday.take(6))), it.school()),
                picked = it.picked(hello, morning, thanks, bye),
            )
        }),
        sample(mockup = "scr-78b", {
            LessonPickSignsState(
                PickStatus.FEW,
                courses = listOf(PickCourse(CourseId.EVERYDAY, it.signs(everyday.take(4)))),
                picked = it.picked(hello, morning),
            )
        }, pickLeads + ("onNext" to null)),
        sample(mockup = "scr-78c", {
            LessonPickSignsState(
                PickStatus.FULL,
                courses = listOf(PickCourse(CourseId.EVERYDAY, it.signs(everyday)), it.school()),
                picked = it.picked(hello, morning, afternoon, thanks, bye, sorry, please, teacher),
            )
        }),
        sample(mockup = "scr-78d", {
            LessonPickSignsState(
                PickStatus.NONE,
                search = "kalabaw",
                picked = it.picked(hello, morning, thanks, bye),
            )
        }),
    ),
)
