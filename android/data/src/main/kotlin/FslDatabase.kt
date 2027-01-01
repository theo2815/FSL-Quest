package ph.fslquest.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration

/** DEVICE: rows are kept on the phone. MEMORY: storage could not be opened, so rows last as long as the app (the website's storeMode()). */
enum class StoreMode { DEVICE, MEMORY }

/** Version 2 has the shape of version 1: it proves the way from one version to the next before one adds a table (F-330). */
val MIGRATION_1_2 = Migration(1, 2) { }

data class Opened(val db: FslDatabase, val mode: StoreMode)

@Database(entities = [BestRow::class, RunRow::class, NoteRow::class, BadgeRow::class], version = 2)
abstract class FslDatabase : RoomDatabase() {
    abstract fun best(): BestDao
    abstract fun runs(): RunDao
    abstract fun notes(): NoteDao
    abstract fun badges(): BadgeDao

    companion object {
        /** Opens the device database at once (Room opens lazily); call it off the main thread. If it cannot be opened, the
         *  run still works on a database in memory (F-012). A file that is already there and does not open holds saved
         *  progress, so this throws: an empty database in its place would look like the progress is gone (F-330). */
        fun open(context: Context, name: String = "fsl.db"): Opened {
            val file = Room.databaseBuilder(context, FslDatabase::class.java, name).addMigrations(MIGRATION_1_2).build()
            return try {
                file.openHelper.writableDatabase
                Opened(file, StoreMode.DEVICE)
            } catch (e: Exception) {
                file.close()
                val existing = context.getDatabasePath(name)
                if (existing.exists() && existing.length() > 0L) throw e
                Opened(Room.inMemoryDatabaseBuilder(context, FslDatabase::class.java).build(), StoreMode.MEMORY)
            }
        }
    }
}
