package ph.fslquest.app.real

import android.Manifest
import android.app.Application
import android.content.ContextWrapper
import android.content.res.AssetManager
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import ph.fslquest.signcheck.AndroidChecker
import ph.fslquest.signcheck.CheckerError
import ph.fslquest.signcheck.CheckerFailure

/**
 * The real checker over a checker file of the phone's assets (SC-SMARTER-2c): a broken version 3 file ends its start in
 * LOAD, which CameraRunTest and CameraProblemAndLoadingTest follow to the "can't load" screen with Skip for now.
 */
@RunWith(RobolectricTestRunner::class)
class BrokenCheckerFileTest {
    @get:Rule val folder = TemporaryFolder()
    private val app: Application = RuntimeEnvironment.getApplication()
    private val good = JSONObject(File("../../shared/rules/signcheck/v3/net-synthetic.json").readText()).getJSONObject("checker").toString()

    private fun assetsWith(checker: String): AssetManager {
        val zip = folder.newFile()
        ZipOutputStream(zip.outputStream()).use {
            it.putNextEntry(ZipEntry("assets/models/checker.json"))
            it.write(checker.toByteArray())
        }
        val assets = AssetManager::class.java.getDeclaredConstructor().newInstance()
        AssetManager::class.java.getMethod("addAssetPath", String::class.java).invoke(assets, zip.path)
        return assets
    }

    private fun startWith(checker: String): CheckerFailure {
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        val assets = assetsWith(checker)
        assertEquals(checker, assets.open("models/checker.json").bufferedReader().use { it.readText() })
        val c = AndroidChecker({ object : ContextWrapper(app) { override fun getAssets() = assets } }, testContainer().numbers.signCheck)
        val e = assertThrows(CheckerError::class.java) { runBlocking { c.start() } }
        assertFalse(c.cameraOn)
        return e.failure
    }

    @Test
    fun `a broken version 3 checker file ends the start in LOAD`() {
        assertEquals(CheckerFailure.LOAD, startWith(JSONObject(good).apply { remove("hidden") }.toString())) // does not read
        assertEquals(CheckerFailure.LOAD, startWith(JSONObject(good).put("passLine", 0.4).toString())) // reads, and is refused
        // A good one gets as far as the hand tracker, whose own code this laptop cannot run: the file was not the reason.
        assertEquals(CheckerFailure.TOO_OLD, startWith(good))
    }
}
