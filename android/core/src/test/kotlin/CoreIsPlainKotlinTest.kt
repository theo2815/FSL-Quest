package ph.fslquest.core

import org.junit.Assert.assertThrows
import org.junit.Test

// core is plain Kotlin (code-structure § 3): no Android class may reach it.
class CoreIsPlainKotlinTest {
    @Test
    fun androidIsNotOnTheClasspath() {
        assertThrows(ClassNotFoundException::class.java) {
            Class.forName("android.app.Activity")
        }
    }
}
