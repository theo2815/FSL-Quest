package ph.fslquest.data

import android.content.Context
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ph.fslquest.core.rules.Best

/** An app update keeps what the phone has saved (F-330): the exported shapes in schemas/ are the older versions. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [37]) // as in StoreTest
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), FslDatabase::class.java)

    private val context: Context = RuntimeEnvironment.getApplication()
    private val saved = Best(quiz = 4, stars = 2, points = 40, completed = true, quizPassed = true, signCheckPassed = false, passedAt = "2026-12-06T09:00:00.000Z")

    /** The full path: given a bare name, Room's helper fails on Windows, where it looks for a "/" in the path. */
    private fun db(name: String) = context.getDatabasePath(name).path

    private fun SupportSQLiteDatabase.saveBest() = execSQL(
        "INSERT INTO best (id, quiz, stars, points, completed, quizPassed, signCheckPassed, passedAt, changedAt) " +
            "VALUES ('lesson-alphabet-1', 4, 2, 40, 1, 1, 0, '2026-12-06T09:00:00.000Z', '2026-12-06T09:00:00.000Z')",
    )

    @Test
    fun `migration 1 to 2 preserves existing best rows`() = runBlocking {
        helper.createDatabase(db("migrate"), 1).use { it.saveBest() }
        helper.runMigrationsAndValidate(db("migrate"), 2, true, MIGRATION_1_2).close()
        helper.createDatabase(db("open"), 1).use { it.saveBest() }
        val o = FslDatabase.open(context, db("open")) // the app's own way in knows the migration too
        assertEquals(StoreMode.DEVICE, o.mode)
        assertEquals(mapOf("lesson-alphabet-1" to saved), BestStore(o.db) { "2026-12-06T10:00:00.000Z" }.all())
        o.db.close()
    }

    @Test
    fun `open throws instead of falling back to memory when an existing database file fails to migrate`() {
        // No migration leads from a version this app has never heard of.
        helper.createDatabase(db("newer"), 1).use { it.saveBest(); it.version = 99 }
        assertThrows(IllegalStateException::class.java) { FslDatabase.open(context, db("newer")) }
        // The saved row is still there for an app that can read it.
        context.openOrCreateDatabase(db("newer"), Context.MODE_PRIVATE, null).use { file ->
            file.rawQuery("SELECT points FROM best", null).use { c -> c.moveToFirst(); assertEquals(40, c.getInt(0)) }
        }
    }
}
