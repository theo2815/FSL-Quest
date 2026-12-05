package ph.fslquest.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface BestDao {
    @Query("SELECT * FROM best WHERE id = :id")
    suspend fun get(id: String): BestRow?

    @Query("SELECT * FROM best")
    suspend fun all(): List<BestRow>

    @Upsert
    suspend fun put(row: BestRow)
}

@Dao
interface RunDao {
    @Query("SELECT * FROM run WHERE planId = :planId")
    suspend fun get(planId: String): RunRow?

    @Query("SELECT * FROM run")
    suspend fun all(): List<RunRow>

    @Upsert
    suspend fun put(row: RunRow)

    @Query("DELETE FROM run WHERE planId = :planId")
    suspend fun clear(planId: String)
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes")
    suspend fun all(): List<NoteRow>

    @Upsert
    suspend fun put(row: NoteRow)
}

@Dao
interface BadgeDao {
    @Query("SELECT * FROM badges")
    suspend fun all(): List<BadgeRow>

    /** A badge already held keeps its first date. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(row: BadgeRow)
}
