package ph.fslquest.app.real

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ph.fslquest.app.App
import ph.fslquest.app.CertificateRoute
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.rules.Best
import ph.fslquest.data.TextKeys

/** The certificate door for a guest (S2-24; F-025, F-182, FR-63), the website's routes/certificate, through the real App. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class CertificateRouteTest {
    @get:Rule val compose = createComposeRule()

    private fun shown(text: String) = compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    @Test
    fun `a guest sees the certificate needs an account and no sign-up button`() {
        val c = testContainer()
        runBlocking { c.best.save("final-alphabet", PASSED) }
        compose.setContent { App(c, start = CertificateRoute("alphabet")) }
        compose.waitUntil(5_000) { shown(c.text.t(TextKeys.s33_title)) }
        assertEquals(false, shown(c.text.t(TextKeys.btn_signup)))
        assertEquals(true, shown(c.text.t(TextKeys.btn_notnow)))
    }

    @Test
    fun `with no Final Quest passed the certificate address goes to Home`() {
        val c = testContainer()
        compose.setContent { App(c, start = CertificateRoute()) }
        compose.waitUntil(5_000) { shown(c.text.t(TextKeys.s09_title)) }
        assertEquals(false, shown(c.text.t(TextKeys.s33_title)))
    }

    private companion object {
        val PASSED = Best(quiz = 16, stars = 2, points = 160, completed = true, quizPassed = true, signCheckPassed = false, passedAt = "2026-12-01T09:00:00.000Z")
    }
}
