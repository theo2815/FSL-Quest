package ph.fslquest.app.study

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import ph.fslquest.app.STUDY_ONLY
import ph.fslquest.app.features.accuracytest.AccuracyStoreException
import ph.fslquest.app.features.accuracytest.AccuracyTestStore
import ph.fslquest.core.Intent
import ph.fslquest.core.Outcome
import ph.fslquest.core.TryRow
import ph.fslquest.core.exportText
import ph.fslquest.core.parseRows

private const val DAY = "2026-12-26"

/** Test mode's store on real files (FR-129): the research counts are never lost. The counting rules are in :core's TallyTest. */
class AccuracyTestStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var home: File
    private lateinit var out: File
    private lateinit var counts: File
    private val rows = listOf(TryRow("sign-a", Intent.CORRECT, 4, 1, 0), TryRow("sign-a", Intent.WRONG, 0, 3, 1), TryRow("sign-b", Intent.CORRECT, 2, 0, 1))

    @Before
    fun folders() {
        home = tmp.newFolder("private")
        out = tmp.newFolder("out")
        counts = File(home, "accuracy-counts.json")
    }

    /** The app opened again: nothing is kept in memory. */
    private fun store(counts: File = this.counts, outDir: File? = out) = AccuracyTestStore(counts, outDir)
    private fun has(rows: List<TryRow>) = counts.writeText(exportText(rows, STUDY_ONLY))
    private fun refused(work: () -> Unit) = assertThrows(AccuracyStoreException::class.java) { work() }
    private fun names(dir: File) = dir.list().orEmpty().sorted()

    @Test
    fun `FR-129 the counts per sign and mark are there after the app is closed and opened`() {
        assertEquals(emptyList<TryRow>(), store().read())
        store().add("sign-a", Intent.CORRECT, Outcome.MATCHED)
        store().add("sign-a", Intent.CORRECT, Outcome.MATCHED)
        store().add("sign-a", Intent.WRONG, Outcome.NOT_MATCHED)
        val last = store().add("sign-b", Intent.CORRECT, Outcome.CANT_SEE)
        assertEquals(listOf(TryRow("sign-a", Intent.CORRECT, 2, 0, 0), TryRow("sign-a", Intent.WRONG, 0, 1, 0), TryRow("sign-b", Intent.CORRECT, 0, 0, 1)), last)
        assertEquals(last, store().read())
        assertEquals("no half-written file is left beside them", listOf(counts.name), names(home))
    }

    @Test
    fun `a damaged counts file is told and never written over, and Clear keeps it`() {
        val good = exportText(rows, STUDY_ONLY)
        // Empty, cut short, and far too big to be ours.
        for ((i, damaged) in listOf("", good.dropLast(20), good + " ".repeat(1_000_000)).withIndex()) {
            counts.writeText(damaged)
            refused { store().read() }
            refused { store().add("sign-a", Intent.CORRECT, Outcome.MATCHED) }
            refused { store().saveFile(DAY) }
            assertEquals(damaged, counts.readText())
            assertEquals("no half file passes for a save", i, names(out).size)
            assertEquals("Clear keeps the file as it is", damaged, store().saveAndClear(DAY).readText())
            assertEquals("and is the way back", emptyList<TryRow>(), store().read())
        }
    }

    @Test
    fun `a counts file that cannot be opened is told, and never taken for no counts`() {
        check(counts.mkdirs()) // a folder in its place refuses every read
        refused { store().read() }
        refused { store().add("sign-a", Intent.CORRECT, Outcome.MATCHED) }
    }

    @Test
    fun `a write that cannot start leaves the counts as they were`() {
        has(rows)
        val full = object : File(counts.path) { // no new file can be made beside the counts, as on a full phone
            override fun getParentFile() = File(home, "missing")
        }
        refused { store(full).add("sign-a", Intent.CORRECT, Outcome.MATCHED) }
        assertEquals(rows, store().read())
        refused { store(full).saveAndClear(DAY) }
        assertEquals("not cleared", rows, store().read())
        assertEquals("and the copy is whole", rows, parseRows(out.listFiles()!!.single().readText()))
    }

    @Test
    fun `a write that cannot end is told, and leaves nothing behind`() {
        File(counts, "in the way").mkdirs() // a full folder: the new counts cannot be moved to its place
        val unseen = object : File(counts.path) {
            override fun exists() = false
        }
        refused { store(unseen).add("sign-a", Intent.CORRECT, Outcome.MATCHED) }
        assertEquals(listOf(counts.name), names(home))
    }

    @Test
    fun `every save is a new file of the day, and no older one changes`() {
        has(rows)
        val first = store().saveFile(DAY)
        val kept = first.readBytes()
        store().add("sign-b", Intent.WRONG, Outcome.MATCHED)
        val second = store().saveFile(DAY)
        val third = store().saveAndClear(DAY)
        val fourth = store().saveAndClear(DAY) // a second tap on Clear
        assertEquals(listOf("$DAY.json", "$DAY-2.json", "$DAY-3.json", "$DAY-4.json").map { "accuracy-$it" }, listOf(first, second, third, fourth).map { it.name })
        assertArrayEquals(kept, first.readBytes())
        assertEquals(rows, parseRows(first.readText()))
        for (file in listOf(second, third)) assertEquals(rows + TryRow("sign-b", Intent.WRONG, 1, 0, 0), parseRows(file.readText()))
        assertEquals(emptyList<TryRow>(), parseRows(fourth.readText()))
        assertEquals(emptyList<TryRow>(), store().read())
    }

    @Test
    fun `a save that cannot be written is told, and Clear then clears nothing`() {
        has(rows)
        for (nowhere in listOf(null, File(tmp.root, "missing"))) {
            refused { store(outDir = nowhere).saveFile(DAY) }
            refused { store(outDir = nowhere).saveAndClear(DAY) }
            assertEquals(rows, store().read())
        }
    }
}
