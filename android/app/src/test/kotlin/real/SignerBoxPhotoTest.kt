package ph.fslquest.app.real

import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.ui.SignerBox
import ph.fslquest.ui.SignerKind
import ph.fslquest.ui.theme.FslTheme

/** The signer box's photo (S3-21c; F-420, F-422): it decodes from the app's assets, says its words, and a missing one falls back. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class SignerBoxPhotoTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `asset photo decodes media alphabet a webp and renders with contentDescription`() {
        assertNotNull(RuntimeEnvironment.getApplication().assets.open("media/alphabet/a.webp").use(BitmapFactory::decodeStream))
        rule.setContent {
            FslTheme { SignerBox(text = "Signer photo: Letter A", kind = SignerKind.PHOTO, photoPath = "media/alphabet/a.webp") }
        }
        rule.onNodeWithContentDescription("Signer photo: Letter A").assertIsDisplayed()
    }

    @Test
    fun `missing photo path falls back to placeholder words`() {
        rule.setContent {
            FslTheme { SignerBox(text = "Signer photo: missing", kind = SignerKind.PHOTO, photoPath = "media/alphabet/missing.webp") }
        }
        rule.onNodeWithText("Signer photo: missing", useUnmergedTree = true).assertExists()
    }
}
