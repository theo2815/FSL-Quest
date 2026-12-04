package ph.fslquest.app.screens

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import ph.fslquest.app.features.home.Backup
import ph.fslquest.app.features.home.chips
import ph.fslquest.app.features.home.mark
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.ui.ChipStatus
import ph.fslquest.ui.Mark
import ph.fslquest.ui.StopStatus
import ph.fslquest.ui.Tone

/** What Home and the quest map share, the same as the website's home/main.ts: the top bar's chips (SCR-40, SCR-41) and
 *  the 5 marks of FR-24. */
class HomeTest {
    private val text = Text.load(File("../../shared/text").listFiles()!!.filter { it.extension == "json" }.map { it.readText() })

    @Test
    fun `the backup chip is always there, and offline puts its own chip first`() {
        assertEquals(listOf(ChipStatus.ON_PHONE to text.t(TextKeys.chip_onphone)), text.chips(offline = false, Backup.ON_PHONE))
        assertEquals(listOf(ChipStatus.BACKED_UP to text.t(TextKeys.chip_backedup)), text.chips(offline = false, Backup.BACKED_UP))
        assertEquals(
            listOf(ChipStatus.OFFLINE to text.t(TextKeys.chip_offline), ChipStatus.WAITING to text.t(TextKeys.chip_waiting)),
            text.chips(offline = true, Backup.WAITING),
        )
    }

    @Test
    fun `each mark has its icon and words, done is right and locked is locked`() {
        for ((status, key, tone) in listOf(
            Triple(StopStatus.LOCKED, TextKeys.mark_locked, Tone.LOCKED),
            Triple(StopStatus.NOT_STARTED, TextKeys.mark_notstarted, Tone.PLAIN),
            Triple(StopStatus.IN_PROGRESS, TextKeys.mark_inprogress, Tone.PLAIN),
            Triple(StopStatus.COMPLETED, TextKeys.mark_completed, Tone.RIGHT),
            Triple(StopStatus.MASTERED, TextKeys.mark_mastered, Tone.RIGHT),
        )) assertEquals("$status", Mark(status.icon, text.t(key), tone, status.mark), text.mark(status))
    }
}
