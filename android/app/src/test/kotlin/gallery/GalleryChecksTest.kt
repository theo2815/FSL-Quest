package ph.fslquest.app.gallery

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.data.Lang

/** Every gallery check on every gallery entry, in English, Filipino and Cebuano. A test is named `<entry> (<lang>)`. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class GalleryChecksTest(private val entry: Entry, private val lang: Lang, @Suppress("unused") private val name: String) {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun checks() {
        val found = runChecks(rule, entry, lang)
        assertTrue(report(found), found.values.all { it.isEmpty() })
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{2}")
        fun cases() = entries.flatMap { e -> Lang.entries.map { arrayOf(e, it, "${e.path} (${it.code})") } }
    }
}
