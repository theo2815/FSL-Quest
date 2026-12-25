package ph.fslquest.signcheck

import ph.fslquest.core.SignId

// The plug every feature talks to (AR-4). The picture on the phone is a Compose slot; the real checker comes later.
interface SignChecker {
    val state: CheckState

    // Returns the function that removes the listener.
    fun onState(listener: (CheckState) -> Unit): () -> Unit

    // Whether the camera is, or may be, open now (FR-54). A checker with no camera of its own counts as on once it is ready.
    val cameraOn: Boolean get() = true

    // The picture stays too dark to find a hand (FR-51): known whenever the camera runs, also before a try; no try is used.
    val tooDark: Boolean get() = false

    // Called at each change of cameraOn or tooDark. Returns the function that removes the listener.
    fun onCamera(listener: () -> Unit): () -> Unit = {}

    // Throws a CheckerError.
    suspend fun start()

    // Asks about the one sign given and never names another (FR-41).
    suspend fun tryOnce(sign: SignId, windowMs: Long): CheckAnswer

    // Turns the camera off within a second (FR-54, numbers.signCheck.cameraOffWithinMs).
    fun stop()
}

typealias SignCheckerFactory = () -> SignChecker

// The default checker: a build without one shows "can't load" and "Skip for now", and never fakes a pass.
fun createUnavailableChecker(): SignChecker = object : SignChecker {
    override val state = CheckState.LOADING
    override fun onState(listener: (CheckState) -> Unit): () -> Unit = {}
    override suspend fun start() = throw CheckerError(CheckerFailure.LOAD)
    override suspend fun tryOnce(sign: SignId, windowMs: Long): CheckAnswer = throw CheckerError(CheckerFailure.LOAD)
    override fun stop() {}
}
