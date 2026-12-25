package ph.fslquest.signcheck

import java.io.File
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import ph.fslquest.core.Numbers

/** The checker costs nothing until a camera step starts it: no model, no camera, not even the app's context (F-239). */
class LoadIsLazyTest {
    private var loadCalls = 0
    private val numbers = Json { ignoreUnknownKeys = true }.decodeFromString<Numbers>(File("../../shared/rules/numbers.json").readText()).signCheck
    private val checker = AndroidChecker(
        contextProvider = { error("context must not be read before start()") },
        numbers = numbers,
        loadHook = { loadCalls++ },
    )

    @Test
    fun `F-239 constructing AndroidChecker does not load the model or open the camera`() {
        assertEquals(0, loadCalls)
        assertEquals(CheckState.LOADING, checker.state)
    }

    @Test
    fun `FR-54 stop before start is safe and leaves state LOADING`() {
        checker.stop()
        checker.stop()
        assertEquals(0, loadCalls)
        assertEquals(CheckState.LOADING, checker.state)
    }
}
