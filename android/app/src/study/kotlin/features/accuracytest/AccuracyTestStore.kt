package ph.fslquest.app.features.accuracytest

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import ph.fslquest.app.STUDY_ONLY
import ph.fslquest.app.savedFileName
import ph.fslquest.core.Intent
import ph.fslquest.core.Outcome
import ph.fslquest.core.TryRow
import ph.fslquest.core.addTry
import ph.fslquest.core.exportText
import ph.fslquest.core.parseRows

// Far over what the 26 letters fill (a few kB): a bigger file is not ours, and is not read into memory.
private const val MAX_BYTES = 1_000_000L

/** The counts could not be read or written; they are as they were. */
class AccuracyStoreException(cause: Throwable) : Exception(cause)

/**
 * Test mode's store (S3-30; FR-129, F-231), the twin of the website's data/accuracy.ts: only the study build has it, in
 * its own file and never in the app's database. It holds signs, marks and counts, nothing else ([exportText]).
 *
 * @param counts the running counts, in the app's private folder.
 * @param outDir the app's own folder that a USB cable can read (`adb pull`): the only way a file leaves the phone.
 */
class AccuracyTestStore(private val counts: File, private val outDir: File?) {
    /** A file that cannot be read throws, so a later [add] never writes over it. */
    fun read(): List<TryRow> = safely {
        if (counts.length() > MAX_BYTES) throw IOException()
        if (counts.exists()) parseRows(counts.readText()) else emptyList()
    }

    fun add(sign: String, intent: Intent, outcome: Outcome): List<TryRow> = safely { addTry(read(), sign, intent, outcome).also(::write) }

    /** Writes a new file of [day] and never replaces one: after a clear, a second save on that day must not lose the first. */
    fun saveFile(day: String): File = safely { newFile(day) { it.writeText(exportText(read(), STUDY_ONLY)) } }

    /** Saves first, so one mis-tap never loses the counts. The counts go out as they are, so a damaged file is kept too
     *  and a clear is always the way back to a working one. */
    fun saveAndClear(day: String): File = safely {
        if (!counts.exists()) write(emptyList())
        newFile(day) { counts.copyTo(it, overwrite = true) }.also { write(emptyList()) }
    }

    private fun newFile(day: String, fill: (File) -> Unit): File {
        val dir = outDir ?: throw IOException()
        val file = generateSequence(1) { it + 1 }.map { File(dir, savedFileName(day, it)) }.first { it.createNewFile() }
        var filled = false
        try {
            fill(file)
            filled = true
        } finally {
            if (!filled) file.delete() // half a file never passes for a save
        }
        return file
    }

    /** Written beside the counts and then moved over them, so a phone that dies meanwhile keeps the old ones. */
    private fun write(rows: List<TryRow>) {
        val next = File.createTempFile(counts.name, null, counts.parentFile)
        try {
            next.outputStream().use {
                it.write(exportText(rows, STUDY_ONLY).toByteArray())
                it.fd.sync()
            }
            // The phone's own rename, as renameTo; that one refuses an existing file on Windows, where the tests also run.
            Files.move(next.toPath(), counts.toPath(), StandardCopyOption.ATOMIC_MOVE)
        } finally {
            next.delete() // still there only when a step above failed
        }
    }

    private fun <T> safely(work: () -> T): T = try {
        work()
    } catch (e: IOException) {
        throw AccuracyStoreException(e)
    } catch (e: IllegalArgumentException) { // not a counts file
        throw AccuracyStoreException(e)
    }
}
