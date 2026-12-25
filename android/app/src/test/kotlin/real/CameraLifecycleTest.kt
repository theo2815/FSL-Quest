package ph.fslquest.app.real

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ph.fslquest.app.FslApplication
import ph.fslquest.app.MainActivity
import ph.fslquest.app.gallery.PHONE

/** The app leaving the screen (S3-24a, F-222): Home, the screen off and a turn of the phone all end in ON_STOP. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class CameraLifecycleTest {
    @Test
    fun `FR-54 ON_STOP of the activity emits stopCamera once`() {
        val c = (RuntimeEnvironment.getApplication() as FslApplication).container
        var stops = 0
        val watch = CoroutineScope(Dispatchers.Unconfined)
        watch.launch { c.stopCamera.collect { stops += 1 } }
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        activity.pause()
        assertEquals(0, stops) // a dialog over the app is not leaving it
        activity.stop()
        assertEquals(1, stops)
        watch.cancel()
    }

    @Test
    fun `FR-54 Home emits stopCamera at once, before ON_STOP`() {
        val c = (RuntimeEnvironment.getApplication() as FslApplication).container
        var stops = 0
        val watch = CoroutineScope(Dispatchers.Unconfined)
        watch.launch { c.stopCamera.collect { stops += 1 } }
        val activity = Robolectric.buildActivity(MainActivity::class.java).create().start().resume()
        activity.userLeaving() // Home or recents: Android calls it before the closing animation
        assertEquals(1, stops)
        watch.cancel()
    }
}
