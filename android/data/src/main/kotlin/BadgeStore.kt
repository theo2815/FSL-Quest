package ph.fslquest.data

/** Badges earned (FR-58). Adding a badge already held keeps its first date. */
class BadgeStore(private val db: FslDatabase) {
    suspend fun all(): List<BadgeRow> = db.badges().all()

    suspend fun add(id: String, at: String) = db.badges().add(BadgeRow(id, at))
}
