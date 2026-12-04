package ph.fslquest.ui.gallery

import androidx.compose.runtime.Composable
import ph.fslquest.ui.OptionState
import ph.fslquest.ui.QuizOption

/**
 * Gallery entry of QuizOption: rest, hover, focus, pressed, chosen, right, miss, the answer, off, and letter answers.
 * The looks stand on letters A to D, so no two options sound the same.
 */
@Composable
fun QuizOptionGallery(t: Lines) = States {
    val word = t("s12b.word")
    Head("before the answer")
    Cell("rest") { QuizOption({}, label = word, letter = t("letter.a")) }
    for ((look, letter) in listOf("hover" to "letter.b", "focus" to "letter.c", "pressed" to "letter.d")) {
        Cell(look) { QuizOption({}, label = word, letter = t(letter), interactionSource = still(look)) }
    }
    Cell("chosen (Match: the first tap)") { QuizOption({}, label = word, letter = t("letter.a"), chosen = true, mark = t("mark.chosen")) }
    Head("after the answer")
    Cell("right") { QuizOption({}, label = word, letter = t("letter.a"), state = OptionState.RIGHT, mark = t("mark.right")) }
    Cell("miss: warm, a cross, words") { QuizOption({}, label = t("s12a.word"), letter = t("letter.b"), state = OptionState.MISS, mark = t("mark.notthis")) }
    Cell("the answer, after a miss") { QuizOption({}, label = word, letter = t("letter.a"), state = OptionState.ANSWER, mark = t("mark.answer")) }
    Cell("off: after the answer") { QuizOption({}, label = t("s12a.word"), letter = t("letter.c"), state = OptionState.OFF) }
    Head("the answer itself")
    Cell("a letter answer (Watch & Pick, Match): centred, big") { QuizOption({}, label = t("letter.a")) }
    Cell("a two-letter answer (NG): right") { QuizOption({}, label = "NG", state = OptionState.RIGHT, mark = t("mark.right")) }
    Cell("Ñ as N and a tilde: miss") { QuizOption({}, label = "Ñ", state = OptionState.MISS, mark = t("mark.notthis")) }
}
