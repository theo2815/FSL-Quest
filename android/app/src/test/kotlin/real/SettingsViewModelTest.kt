package ph.fslquest.app.real

import android.content.Intent
import android.os.Looper
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import ph.fslquest.app.FslApplication
import ph.fslquest.app.MainActivity
import ph.fslquest.app.PrivacyRoute
import ph.fslquest.app.SettingsRoute
import ph.fslquest.app.features.account.accountGraph
import ph.fslquest.app.features.onboarding.OnboardingViewModel
import ph.fslquest.app.features.settings.Backup
import ph.fslquest.app.features.settings.SettingsViewModel
import ph.fslquest.app.features.settings.langOf
import ph.fslquest.app.features.settings.settingsGraph
import ph.fslquest.app.gallery.PHONE
import ph.fslquest.core.rules.Best
import ph.fslquest.data.Lang
import ph.fslquest.data.TextKeys

/** A guest's Settings (S2-20; F-027, F-031, F-182, F-185; FR-17, FR-18, FR-19, FR-125), the twin of settings.holder.test.ts. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = PHONE)
class SettingsViewModelTest {
    @get:Rule val compose = createComposeRule()

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test
    fun `a stored language is the one the next start reads`() {
        runBlocking { SettingsViewModel(testContainer()).setLang(Lang.CEB) }
        // The next start (MainActivity) reads the stored row through langOf, with a new container on the same files.
        assertEquals(Lang.CEB, langOf(runBlocking { testContainer().settings.get() }?.lang))
    }

    @Test
    fun `a stored language that is not en, fil or ceb opens in English`() {
        assertEquals(Lang.EN, langOf("xx"))
        assertEquals(Lang.EN, langOf("EN"))
        assertEquals(Lang.EN, langOf(null))
        assertEquals(Lang.FIL, langOf("fil"))
    }

    @Test
    fun `changing the language changes the words of Settings and keeps the stars`() {
        val c = testContainer()
        val best = Best(quiz = 5, stars = 3, points = 50, completed = true, quizPassed = true, signCheckPassed = false)
        val saved = runBlocking { c.best.save(L1, best) }
        compose.host(c, SettingsRoute) { settingsGraph(c, it); accountGraph(c, it) }
        compose.onNodeWithText(c.text.t(TextKeys.lang_fil)).performScrollTo().performClick()
        compose.waitUntil(5_000) { c.text.lang == Lang.FIL }
        compose.onNodeWithText(c.text.inLang(Lang.FIL).t(TextKeys.s38_lang)).assertExists()
        compose.onNodeWithText(c.text.inLang(Lang.EN).t(TextKeys.s38_lang)).assertDoesNotExist()
        assertEquals(saved, runBlocking { c.best.get(L1) })
    }

    @Test
    fun `Pause motion is stored and read back`() {
        val c = testContainer()
        runBlocking { SettingsViewModel(c).setPaused(true) }
        assertTrue(c.paused)
        assertEquals(true, runBlocking { testContainer().settings.get() }?.paused)
        runBlocking { SettingsViewModel(c).setPaused(false) }
        assertFalse(c.paused)
        assertEquals(false, runBlocking { c.settings.get() }?.paused)
    }

    @Test
    fun `an intent extra named lang changes nothing`() {
        val app = RuntimeEnvironment.getApplication() as FslApplication
        val intent = Intent(app, MainActivity::class.java).putExtra("lang", "fil")
        runBlocking { app.container.settings.save(lang = "ceb") }
        Robolectric.buildActivity(MainActivity::class.java, intent).setup()
        assertEquals("the stored language, not the extra", Lang.CEB, app.container.text.lang)
    }

    @Test
    fun `the Settings state of a guest has no name and its backup says on the phone`() {
        val s = SettingsViewModel(testContainer()).state.value
        assertNull(s.name)
        assertEquals(Backup.ON_PHONE, s.backup)
        assertFalse(s.teacher)
        assertFalse("no log in until S4", s.accounts)
    }

    @Test
    fun `the Privacy notice row opens PrivacyRoute`() {
        val c = testContainer()
        val controller = compose.host(c, SettingsRoute) { settingsGraph(c, it); accountGraph(c, it) }
        compose.onNodeWithText(c.text.t(TextKeys.s38_privacy)).performScrollTo().performClick()
        compose.waitFor(controller, PrivacyRoute::class)
    }

    @Test
    fun `the offline chip follows Connectivity`() {
        val c = testContainer(online = flowOf(false))
        val vm = SettingsViewModel(c)
        idle()
        assertTrue(vm.state.value.offline)
        assertFalse("Welcome has no Log in to say needs the internet", OnboardingViewModel(c).state.value.offline)
        assertFalse(SettingsViewModel(testContainer(online = flowOf(true))).also { idle() }.state.value.offline)
    }

    private companion object {
        const val L1 = "lesson-alphabet-1"
    }
}
