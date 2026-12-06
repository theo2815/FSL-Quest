package ph.fslquest.app.gallery

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.data.Lang

/** Proves every gallery check on every run: each passes on the Good fixture and finds its planted mistake on the Bad one. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class GallerySelfTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `self-test - every check passes on Good`() {
        val found = runChecks(rule, good, Lang.EN)
        assertTrue(report(found), found.values.all { it.isEmpty() })
    }

    @Test
    fun `self-test NFR-24 NFR-25 NFR-26 NFR-27 - every check fails on Bad`() {
        val found = runChecks(rule, bad, Lang.EN)
        println(report(found)) // the FAIL lines the journal quotes
        val silent = CHECKS.filter { found[it].isNullOrEmpty() }
        assertTrue("these checks found nothing on Bad: $silent", silent.isEmpty())
    }
}
