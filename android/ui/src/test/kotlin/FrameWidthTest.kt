package ph.fslquest.ui

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/** The three layouts of the frames, from the width they have in "em" (the website's 37.5em and 64em). */
class FrameWidthTest {
    @Test
    fun `NFR-37 a phone under 600 dp, a tablet from 600, a laptop from 1024`() {
        assertEquals(FrameWidth.PHONE, frameWidth(599.dp, 1f))
        assertEquals(FrameWidth.TABLET, frameWidth(600.dp, 1f))
        assertEquals(FrameWidth.TABLET, frameWidth(1023.dp, 1f))
        assertEquals(FrameWidth.LAPTOP, frameWidth(1024.dp, 1f))
    }

    @Test
    fun `bigger text moves a frame to the narrower layout`() {
        assertEquals(FrameWidth.PHONE, frameWidth(1024.dp, 2f))
        assertEquals(FrameWidth.TABLET, frameWidth(1200.dp, 2f))
        assertEquals(FrameWidth.LAPTOP, frameWidth(2048.dp, 2f))
    }
}
