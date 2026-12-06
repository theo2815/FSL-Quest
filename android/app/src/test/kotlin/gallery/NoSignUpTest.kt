package ph.fslquest.app.gallery

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.data.Lang
import ph.fslquest.data.Text
import ph.fslquest.ui.theme.FslTheme

/** A screen handed no sign-up event never asks the user to sign up (s2-19-fix, OS-4), the twin of the website's
 *  `no-signup` test in tests/gallery.spec.ts: every `*-no-signup` sample, in English, Filipino and Cebuano. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class NoSignUpTest(private val entry: Entry, private val lang: Lang, @Suppress("unused") private val name: String) {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `no sign-up words`() {
        val text = Text.fromAssets(rule.activity.assets, lang)
        rule.setContent { FslTheme(paused = true) { entry.draw(text) { { } } } }
        val words = rule.onRoot(useUnmergedTree = true).fetchSemanticsNode().words()
        assertTrue("${entry.path} (${lang.code}) shows no words", words.isNotBlank())
        assertEquals("${entry.path} (${lang.code}): $words", null, SIGN_UP.find(words)?.value)
    }

    companion object {
        /** "Sign up", "Mag-sign up", "Sign-up", "pag-sign up" in the three languages. */
        val SIGN_UP = Regex("""sign[ -]?up""", RegexOption.IGNORE_CASE)

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{2}")
        fun cases() = entries.filter { it.path.endsWith("-no-signup") }
            .also { check(it.size == 2) { "the no-signup samples: ${it.map(Entry::path)}" } }
            .flatMap { e -> Lang.entries.map { arrayOf(e, it, "${e.path} (${it.code})") } }
    }
}
