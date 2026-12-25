package ph.fslquest.app.real

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ph.fslquest.app.FslApplication
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.signcheck.AndroidChecker
import ph.fslquest.signcheck.CheckState
import ph.fslquest.signcheck.CheckerError
import ph.fslquest.signcheck.CheckerFailure

/** The running app hands out the real checker (S3-28b); a test container keeps the default that never fakes a pass. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class RealCheckerWiringTest {
    private fun checker() = (RuntimeEnvironment.getApplication() as FslApplication).container.checker()

    @Test
    fun `the app's container hands out the real checker, not loaded yet`() {
        val checker = checker()
        assertTrue(checker is AndroidChecker)
        assertEquals(CheckState.LOADING, checker.state)
    }

    @Test
    fun `FR-45 FR-46 the real checker refuses to start without the camera permission and never fakes a pass`() {
        val checker = checker()
        val refused = assertThrows(CheckerError::class.java) { runBlocking { checker.start() } }
        assertEquals(CheckerFailure.REFUSED, refused.failure)
        assertEquals(CheckState.LOADING, checker.state)
    }
}
