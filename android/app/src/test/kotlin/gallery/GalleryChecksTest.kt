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

/**
 * Every gallery check on every gallery entry, in English, Filipino and Cebuano. A test is named `<entry> (<lang>)`.
 * Every other case runs in [SecondHalf], so Gradle's two test processes (maxParallelForks in build.gradle.kts) share
 * them (owner, 2026-12-08). It sits inside this class, so `--tests '...GalleryChecksTest*'` names both halves; without
 * the `*`, only this one.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = PHONE)
class GalleryChecksTest(entry: Entry, lang: Lang, @Suppress("unused") name: String) : GalleryCase(entry, lang) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{2}")
        fun cases() = half(0)
    }

    @RunWith(ParameterizedRobolectricTestRunner::class)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = PHONE)
    class SecondHalf(entry: Entry, lang: Lang, @Suppress("unused") name: String) : GalleryCase(entry, lang) {
        companion object {
            @JvmStatic
            @ParameterizedRobolectricTestRunner.Parameters(name = "{2}")
            fun cases() = half(1)
        }
    }
}

abstract class GalleryCase(private val entry: Entry, private val lang: Lang) {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun checks() {
        val found = runChecks(rule, entry, lang)
        assertTrue(report(found), found.values.all { it.isEmpty() })
    }
}

private fun half(n: Int) =
    entries.flatMap { e -> Lang.entries.map { arrayOf(e, it, "${e.path} (${it.code})") } }.filterIndexed { i, _ -> i % 2 == n }
