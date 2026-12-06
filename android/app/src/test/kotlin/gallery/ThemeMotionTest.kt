package ph.fslquest.app.gallery

import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ph.fslquest.ui.theme.FslTheme
import ph.fslquest.ui.theme.LocalMotion

/** Reduced motion (S2-20; F-028, F-031; FR-10): the phone's "Remove animations" or the app's Pause motion setting. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class ThemeMotionTest {
    @get:Rule val compose = createComposeRule()

    private fun reduced(paused: Boolean = false): Boolean {
        var reduced: Boolean? = null
        compose.setContent { FslTheme(paused = paused) { reduced = LocalMotion.current.reduced } }
        compose.waitForIdle()
        return reduced!!
    }

    @Test
    fun `the phone's animations off give reduced motion`() {
        Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        assertEquals(true, reduced())
    }

    @Test
    fun `the paused setting gives reduced motion`() = assertEquals(true, reduced(paused = true))

    @Test
    fun `neither gives full motion`() = assertEquals(false, reduced())
}
