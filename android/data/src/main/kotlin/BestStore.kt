package ph.fslquest.data

import androidx.room.withTransaction
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import ph.fslquest.core.Clock
import ph.fslquest.core.rules.Best
import ph.fslquest.core.rules.mergeBest

/** The device's clock, written as the website's Clock writes it (2026-12-06T09:00:00.000Z). */
internal val systemClock = Clock { DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC).format(Instant.now()) }

/** The best result of each lesson, Challenge and Final Quest (FR-31, FR-56, NFR-39). Tests hand in a clock. */
class BestStore(private val db: FslDatabase, private val clock: Clock = systemClock) {
    suspend fun get(id: String): Best? = db.best().get(id)?.best()

    suspend fun all(): Map<String, Best> = db.best().all().associate { it.id to it.best() }

    /** Writes mergeBest(stored, b) in one transaction and returns it. An equal result writes nothing, so changedAt stays the last change. */
    suspend fun save(id: String, b: Best): Best = db.withTransaction {
        val old = get(id)
        val merged = if (old == null) b else mergeBest(old, b)
        if (merged != old) {
            db.best().put(BestRow(id, merged.quiz, merged.stars, merged.points, merged.completed, merged.quizPassed, merged.signCheckPassed, merged.passedAt, clock.now()))
        }
        merged
    }
}

private fun BestRow.best() = Best(quiz, stars, points, completed, quizPassed, signCheckPassed, passedAt)
