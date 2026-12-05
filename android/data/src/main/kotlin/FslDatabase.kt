package ph.fslquest.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** DEVICE: rows are kept on the phone. MEMORY: storage could not be opened, so rows last as long as the app (the website's storeMode()). */
enum class StoreMode { DEVICE, MEMORY }

data class Opened(val db: FslDatabase, val mode: StoreMode)

@Database(entities = [BestRow::class, RunRow::class, NoteRow::class, BadgeRow::class], version = 1)
abstract class FslDatabase : RoomDatabase() {
    abstract fun best(): BestDao
    abstract fun runs(): RunDao
    abstract fun notes(): NoteDao
    abstract fun badges(): BadgeDao

    companion object {
        /** Opens the device database at once (Room opens lazily); call it off the main thread. If it cannot be opened, the
         *  run still works on a database in memory (F-012). */
        fun open(context: Context, name: String = "fsl.db"): Opened {
            val file = Room.databaseBuilder(context, FslDatabase::class.java, name).build()
            return try {
                file.openHelper.writableDatabase
                Opened(file, StoreMode.DEVICE)
            } catch (e: Exception) {
                file.close()
                Opened(Room.inMemoryDatabaseBuilder(context, FslDatabase::class.java).build(), StoreMode.MEMORY)
            }
        }
    }
}
