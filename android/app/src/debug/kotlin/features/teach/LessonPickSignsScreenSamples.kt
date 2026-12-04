package ph.fslquest.app.features.teach

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples
import ph.fslquest.data.TextKey
import ph.fslquest.data.TextKeys

private val pickLeads = mapOf("onBack" to "scr-73b", "onSearch" to null, "onPick" to null, "onNext" to "scr-79a")

private fun sample(mockup: String, state: LessonPickSignsState, leads: Map<String, String?> = pickLeads) =
    Sample(mockup, leads) { text, on ->
        LessonPickSignsScreen(state, text, onBack = on("onBack"), onSearch = { on("onSearch")() }, onPick = { _, _ -> on("onPick")() }, onNext = on("onNext"))
    }

private fun signs(words: List<TextKey>, locked: Boolean = false) = words.map { PickSign(it, locked) }
private val school = PickCourse(CourseId.SCHOOL, signs(listOf(TextKeys.sg_teacher, TextKeys.sg_book), locked = true))

/** The gallery's sample states of SCR-78 (never in a release build). The search word is a sample. */
val lessonPickSignsScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        sample(mockup = "scr-78a", LessonPickSignsState(
            PickStatus.PICK,
            courses = listOf(
                PickCourse(CourseId.EVERYDAY, signs(listOf(TextKeys.sg_hello, TextKeys.sg_morning, TextKeys.sg_afternoon, TextKeys.s12b_word, TextKeys.sg_bye, TextKeys.sg_sorry))),
                school,
            ),
            picked = listOf(TextKeys.sg_hello, TextKeys.sg_morning, TextKeys.s12b_word, TextKeys.sg_bye),
        )),
        sample(mockup = "scr-78b", LessonPickSignsState(
            PickStatus.FEW,
            courses = listOf(PickCourse(CourseId.EVERYDAY, signs(listOf(TextKeys.sg_hello, TextKeys.sg_morning, TextKeys.sg_afternoon, TextKeys.s12b_word)))),
            picked = listOf(TextKeys.sg_hello, TextKeys.sg_morning),
        ), pickLeads + ("onNext" to null)),
        sample(mockup = "scr-78c", LessonPickSignsState(
            PickStatus.FULL,
            courses = listOf(
                PickCourse(CourseId.EVERYDAY, signs(listOf(TextKeys.sg_hello, TextKeys.sg_morning, TextKeys.sg_afternoon, TextKeys.s12b_word, TextKeys.sg_bye, TextKeys.sg_sorry, TextKeys.sg_please))),
                school,
            ),
            picked = listOf(TextKeys.sg_hello, TextKeys.sg_morning, TextKeys.sg_afternoon, TextKeys.s12b_word, TextKeys.sg_bye, TextKeys.sg_sorry, TextKeys.sg_please, TextKeys.sg_teacher),
        )),
        sample(mockup = "scr-78d", LessonPickSignsState(
            PickStatus.NONE,
            search = "kalabaw",
            picked = listOf(TextKeys.sg_hello, TextKeys.sg_morning, TextKeys.s12b_word, TextKeys.sg_bye),
        )),
    ),
)
