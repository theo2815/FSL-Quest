package ph.fslquest.data

import ph.fslquest.core.SignId
import ph.fslquest.core.SignNote

/** Per-sign notes (FR-58, FR-67). The caller makes each note with applyNote, as the website's store.notes does. */
class NoteStore(private val db: FslDatabase) {
    suspend fun all(): List<SignNote> = db.notes().all().map { SignNote(SignId(it.sign), it.missed, it.missedAt, it.firstTryPass) }

    suspend fun save(n: SignNote) = db.notes().put(NoteRow(n.sign.v, n.missed, n.missedAt, n.firstTryPass))
}
