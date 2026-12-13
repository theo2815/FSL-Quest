package ph.fslquest.signcheck

import ph.fslquest.core.SignId

// A made-up camera result (the website's createStandInChecker, web/src/lib/signcheck/standin.ts). It may exist only in
// this source set (src/debug: no release variant compiles it), in tests and in debug samples. It holds the string
// FSLQ-STANDIN so a release file that took it in can be found (tools/no_samples.py reads that mark).
const val STANDIN_MARK = "FSLQ-STANDIN"

// beforeReady is the website's loadMs: a test passes { delay(10_000) } under runTest's virtual time, so no real wait.
class ScriptedChecker(
    script: List<CheckAnswer>,
    private val failStart: CheckerFailure? = null,
    private val beforeReady: (suspend () -> Unit)? = null,
) : SignChecker {
    private val steps = script.toList()
    private val listeners = mutableSetOf<(CheckState) -> Unit>()
    private val askedSigns = mutableListOf<SignId>()
    private var nextStep = 0
    private var epoch = 0

    override var state = CheckState.LOADING
        private set
    var starts = 0
        private set
    var stops = 0
        private set
    val asked: List<SignId> get() = askedSigns.toList()

    private fun setState(next: CheckState) {
        if (state == next) return
        state = next
        for (l in listeners.toList()) l(next)
    }

    override fun onState(listener: (CheckState) -> Unit): () -> Unit {
        listeners += listener
        return { listeners -= listener }
    }

    override suspend fun start() {
        starts += 1
        val mine = ++epoch
        beforeReady?.invoke()
        if (mine != epoch) throw CheckerError(CheckerFailure.STOPPED)
        failStart?.let { throw CheckerError(it) }
        setState(CheckState.READY)
    }

    override suspend fun tryOnce(sign: SignId, windowMs: Long): CheckAnswer {
        askedSigns += sign
        check(nextStep < steps.size) { "$STANDIN_MARK: the script is used up" }
        return steps[nextStep++]
    }

    override fun stop() {
        stops += 1
        epoch += 1
        setState(CheckState.LOADING)
    }

    fun handsSeen(on: Boolean) {
        if (on && state == CheckState.READY) setState(CheckState.HANDS_SEEN)
        else if (!on && state == CheckState.HANDS_SEEN) setState(CheckState.READY)
    }
}
