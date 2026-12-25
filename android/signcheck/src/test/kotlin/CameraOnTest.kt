package ph.fslquest.signcheck

import androidx.camera.core.CameraState
import androidx.camera.core.CameraState.StateError
import androidx.camera.core.CameraState.Type
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What each word from CameraX does to a try that runs: only a lost camera ends it (FR-54). */
class CameraOnTest {
    private val taken = StateError.create(CameraState.ERROR_CAMERA_IN_USE)
    private val retrying = StateError.create(CameraState.ERROR_OTHER_RECOVERABLE_ERROR)

    @Test
    fun `the short reopen when the live picture moves to the next screen keeps the camera on`() {
        for (type in listOf(Type.CLOSING, Type.CLOSED, Type.OPENING)) assertTrue("$type", cameraOn(true, CameraState.create(type)))
    }

    @Test
    fun `a camera that is not open yet stays off until it opens`() {
        assertFalse(cameraOn(false, CameraState.create(Type.OPENING)))
        assertTrue(cameraOn(false, CameraState.create(Type.OPEN)))
    }

    @Test
    fun `a camera another app takes, or that fails, is off`() {
        assertFalse(cameraOn(true, CameraState.create(Type.PENDING_OPEN)))
        for (error in listOf(taken, retrying)) for (type in listOf(Type.OPENING, Type.CLOSING, Type.CLOSED)) {
            assertFalse("$type $error", cameraOn(true, CameraState.create(type, error)))
        }
    }

    @Test
    fun `a lost camera stays off through the steps after it, until it opens again`() {
        val steps = listOf(CameraState.create(Type.CLOSING, taken), CameraState.create(Type.CLOSED), CameraState.create(Type.OPENING))
        assertFalse(steps.fold(true, ::cameraOn))
        assertTrue((steps + CameraState.create(Type.OPEN)).fold(true, ::cameraOn))
    }
}
