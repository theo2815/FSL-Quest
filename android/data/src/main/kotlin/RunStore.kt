package ph.fslquest.data

import kotlinx.serialization.json.Json
import ph.fslquest.core.engine.SavedRun
import ph.fslquest.core.engine.isSaved
import ph.fslquest.core.engine.latestRun

/** The run in progress, one row per plan, saved after every step (NFR-40, F-187). A practice set is never saved. */
class RunStore(private val db: FslDatabase) {
    suspend fun get(planId: String): SavedRun? = db.runs().get(planId)?.let(::decode)

    suspend fun save(planId: String, r: SavedRun) {
        if (isSaved(r.plan.activity)) db.runs().put(RunRow(planId, Json.encodeToString(SavedRun.serializer(), r), r.state.savedAt))
    }

    suspend fun clear(planId: String) = db.runs().clear(planId)

    /** Home's "Continue": the saved run with the newest savedAt. */
    suspend fun latest(): SavedRun? = latestRun(db.runs().all().mapNotNull(::decode))
}

/** A row that does not decode or does not fit its plan (an unknown phase or step, a missing field, a step or count out of
 *  range) is ignored: the run starts over, as the website's runOf. */
private fun decode(row: RunRow): SavedRun? = try {
    Json.decodeFromString(SavedRun.serializer(), row.json).takeIf { (plan, s) ->
        s.v == 1 && s.index in 0..plan.steps.size && s.tries >= 0 && s.matched >= 0 && s.answers.all { it.step in plan.steps.indices }
    }
} catch (e: Exception) { // SerializationException, and the step decoder's own NoSuchElementException or IllegalArgumentException
    null
}
