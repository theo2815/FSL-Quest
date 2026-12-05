package ph.fslquest.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

// The rows of vault _project/architecture/data-model.md (the device part): IDs, ISO times, counts and flags only.
// A worked-out value (Mastered, a total, a lock) is never stored.

/** One best result per lesson, Challenge or Final Quest. changedAt: the last change, from the clock the store is handed. */
@Entity(tableName = "best")
data class BestRow(
    @PrimaryKey val id: String,
    val quiz: Int,
    val stars: Int,
    val points: Int,
    val completed: Boolean,
    val quizPassed: Boolean,
    val signCheckPassed: Boolean,
    val passedAt: String?,
    val changedAt: String,
)

/** The run in progress, one row per plan: json is the SavedRun (the plan as built and its RunState) as the website writes it. */
@Entity(tableName = "run")
data class RunRow(@PrimaryKey val planId: String, val json: String, val savedAt: String)

@Entity(tableName = "notes")
data class NoteRow(@PrimaryKey val sign: String, val missed: Boolean, val missedAt: String?, val firstTryPass: Boolean)

/** A badge earned; `at` is stored as earnedAt. */
@Entity(tableName = "badges")
data class BadgeRow(@PrimaryKey val id: String, @ColumnInfo(name = "earnedAt") val at: String)
