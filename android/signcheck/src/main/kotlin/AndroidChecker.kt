package ph.fslquest.signcheck

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import android.hardware.display.DisplayManager
import android.os.SystemClock
import android.util.Log
import android.util.Size
import android.view.Display
import android.view.Surface
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ph.fslquest.core.Numbers
import ph.fslquest.core.SignId

private const val TAG = "SignCheck"
private const val CLOSE_WAIT_S = 5L

/** Whether the camera is on after [now]. CameraX reopens it for a moment, with no error, when the live picture moves to the
 *  next screen: a try goes on through that. An error, or waiting for another app's camera, is off. */
internal fun cameraOn(was: Boolean, now: CameraState): Boolean = when {
    now.type == CameraState.Type.OPEN -> true
    now.error != null || now.type == CameraState.Type.PENDING_OPEN -> false
    else -> was
}

/** A checker with a live picture to show (FR-50); [rememberCheckerPreview] draws it. */
interface LivePreviewChecker {
    fun attachPreview(previewView: PreviewView)

    /** Does nothing when another view was attached meanwhile: a leaving screen never takes the arriving one's picture. */
    fun detachPreview(previewView: PreviewView)
}

/**
 * The real checker of the phone (S3-28b), the twin of web/src/lib/signcheck/webchecker.ts: the front camera, the hand
 * tracker and the judge behind the one SignChecker plug (AR-4). Making one costs nothing: [start] reads the context, the
 * model and the camera (F-239). Call it on the main thread, as CameraRun does. A frame lives in memory until its hand
 * points are read, and those only in the try that asked: nothing is stored, logged or sent (FR-42).
 * [stats] is told once when a camera step ends, on the checker's own thread: ms from asking for the camera to the first
 * checked frame, and checked frames a second.
 */
class AndroidChecker(
    private val contextProvider: () -> Context,
    private val numbers: Numbers.SignCheck,
    private val checkerAsset: String = "models/checker.json",
    private val modelAsset: String = "models/hand_landmarker.task",
    private val loadHook: (() -> Unit)? = null,
    private val stats: ((readyMs: Long, fps: Double) -> Unit)? = null,
) : SignChecker, LivePreviewChecker {
    private companion object {
        var holder: Session? = null // whose camera CameraX has now; main thread only
    }

    /**
     * What one [start] opened. The tracker is made, used and closed on [thread] alone, in that order: a close never meets
     * a detect, and a stop during the load closes the tracker as soon as it is made.
     */
    private class Session(began: Long, tooDarkBelow: Double) : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this).apply { currentState = Lifecycle.State.CREATED }
        val thread = Executors.newSingleThreadExecutor()
        var eyes: HandLandmarker? = null
        var lastTs = 0L
        val speed = StepSpeed(began)
        var file: CheckerFile? = null
        var turnOff: () -> Future<*>? = { null } // done when the camera is closed
        var preview: Preview? = null
        val trying = CopyOnWriteArrayList<TryRunner>()
        val room = RoomLight(tooDarkBelow)
        val hands = SteadyHands()
        val opened = CompletableDeferred<Boolean>() // true: the camera is open; false: it cannot, or was stopped first

        @Volatile var cameraOn = false
        @Volatile var broken = false // the tracker threw: no later frame can be trusted
    }

    override var state = CheckState.LOADING
        private set
    private val listeners = linkedSetOf<(CheckState) -> Unit>()

    /** True from the moment CameraX may open the camera until it is lost or stopped. */
    override var cameraOn = false
        private set(next) {
            if (field == next) return
            field = next
            for (l in cameraListeners.toList()) l()
        }
    override var tooDark = false
        private set(next) {
            if (field == next) return
            field = next
            for (l in cameraListeners.toList()) l()
        }
    private val cameraListeners = linkedSetOf<() -> Unit>()
    private var session: Session? = null
    private var attachedPreview: PreviewView? = null

    override fun onState(listener: (CheckState) -> Unit): () -> Unit {
        listeners += listener
        return { listeners -= listener }
    }

    override fun onCamera(listener: () -> Unit): () -> Unit {
        cameraListeners += listener
        return { cameraListeners -= listener }
    }

    private fun set(next: CheckState) {
        if (state == next) return
        state = next
        for (l in listeners.toList()) l(next)
    }

    override suspend fun start() {
        stop() // a second start never leaves the first camera on
        val context = contextProvider()
        if (context.checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) throw CheckerError(CheckerFailure.REFUSED)
        val began = SystemClock.elapsedRealtime()
        val s = Session(began, numbers.tooDarkBelow)
        session = s
        try {
            withContext(s.thread.asCoroutineDispatcher()) { load(context, s) }
            stillWanted(s)
            openCamera(context, s)
            stillWanted(s)
        } catch (e: Exception) {
            if (session === s) stop() // else a stop() came meanwhile: it ended everything, and it is the reason
            else if (e !is CancellationException) throw CheckerError(CheckerFailure.STOPPED)
            throw e
        }
        set(CheckState.READY)
        Log.d(TAG, "ready in ${SystemClock.elapsedRealtime() - began}ms")
    }

    private fun stillWanted(s: Session) {
        if (session !== s) throw CheckerError(CheckerFailure.STOPPED)
    }

    private fun load(context: Context, s: Session) {
        loadHook?.invoke()
        try {
            val file = Judge.checkerFrom(context.assets.open(checkerAsset).bufferedReader().use { it.readText() })
            if (!wellFormed(file)) throw CheckerError(CheckerFailure.LOAD)
            s.file = file
            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(BaseOptions.builder().setModelAssetPath(modelAsset).build())
                .setRunningMode(RunningMode.VIDEO)
                .setNumHands(1)
                .build()
            s.eyes = HandLandmarker.createFromOptions(context, options)
        } catch (_: LinkageError) { // this phone cannot run the tracker's own code
            throw CheckerError(CheckerFailure.TOO_OLD)
        } catch (_: Exception) {
            throw CheckerError(CheckerFailure.LOAD)
        }
    }

    /** Returns once the camera is open, or throws the CheckerError that says why not. */
    private suspend fun openCamera(context: Context, s: Session) {
        try {
            val provider = ProcessCameraProvider.awaitInstance(context)
            stillWanted(s) // never bind after a stop
            val front = CameraSelector.DEFAULT_FRONT_CAMERA
            if (!provider.hasCamera(front)) throw CheckerError(CheckerFailure.MISSING)
            val preview = Preview.Builder().build()
            val analysis = ImageAnalysis.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setResolutionStrategy(ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
                        .build(),
                )
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
            s.preview = preview
            s.turnOff = {
                analysis.clearAnalyzer()
                // Not only unbind: CameraX then holds the camera open for one more second, too late for FR-54. The next
                // start sets CameraX up again. CameraX is one for the whole app, so a late stop ends only its own part.
                if (holder === s) {
                    holder = null
                    provider.shutdownAsync()
                } else {
                    provider.unbind(preview, analysis)
                    null
                }
            }
            preview.surfaceProvider = attachedPreview?.surfaceProvider
            holder = s
            val camera = provider.bindToLifecycle(s, front, preview, analysis)
            val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
            analysis.setAnalyzer(s.thread) { image ->
                // Asked for each frame: a turn of the phone does not bind the camera again (F-238).
                analyze(context, s, image, camera.cameraInfo.getSensorRotationDegrees(display?.rotation ?: Surface.ROTATION_0))
            }
            camera.cameraInfo.cameraState.observe(s) { now ->
                s.cameraOn = cameraOn(s.cameraOn, now)
                val error = now.error
                if (s.cameraOn) s.opened.complete(true)
                else if (error != null && error.code != CameraState.ERROR_OTHER_RECOVERABLE_ERROR) s.opened.complete(false)
                if (s.opened.isCompleted) cameraOn = s.cameraOn // until then it may open at any moment
            }
            cameraOn = true
            s.lifecycle.currentState = Lifecycle.State.RESUMED
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw e as? CheckerError ?: CheckerError(CheckerFailure.IN_USE)
        }
        if (!s.opened.await()) throw CheckerError(CheckerFailure.IN_USE)
    }

    private fun analyze(context: Context, s: Session, image: ImageProxy, turn: Int) {
        try {
            val eyes = s.eyes
            if (eyes == null || s.broken) return
            s.lastTs = maxOf(s.lastTs + 1L, SystemClock.uptimeMillis())
            // Turned upright here and not by the tracker's own rotation option, which gives the points in the picture as it
            // came: the judge reads an upright hand. Never flipped (Features.kt).
            val raw = image.toBitmap()
            val upright = if (turn == 0) raw else Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(turn.toFloat()) }, false)
            if (upright !== raw) raw.recycle()
            val light = lightOf(upright)
            val aspect = upright.width.toDouble() / upright.height
            val found = BitmapImageBuilder(upright).build().use { eyes.detectForVideo(it, s.lastTs) } // closing it frees the picture
            val hands = found.landmarks().mapIndexed { i, points ->
                Hand(
                    side = found.handedness().getOrNull(i)?.firstOrNull()?.categoryName().orEmpty().lowercase(),
                    points = points.map { listOf(it.x().toDouble(), it.y().toDouble(), it.z().toDouble()) },
                )
            }
            val frame = HandFrame(s.lastTs.toDouble(), light, aspect, hands)
            for (r in s.trying) r.offer(frame)
            s.speed.frame(SystemClock.elapsedRealtime())
            val dark = s.room.frame(light, frame.t)
            val seen = s.hands.frame(hands.isNotEmpty(), frame.t)
            context.mainExecutor.execute {
                if (session === s) tooDark = dark
                if (session === s && state != CheckState.LOADING) set(if (seen) CheckState.HANDS_SEEN else CheckState.READY)
            }
        } catch (_: Throwable) { // out of memory too, on a cheap phone: it must not end the app
            s.broken = true // the try ends in STOPPED, never a pass
        } finally {
            image.close()
        }
    }

    override fun attachPreview(previewView: PreviewView) {
        attachedPreview = previewView
        session?.preview?.surfaceProvider = previewView.surfaceProvider
    }

    override fun detachPreview(previewView: PreviewView) {
        if (attachedPreview !== previewView) return
        attachedPreview = null
        session?.preview?.surfaceProvider = null
    }

    override suspend fun tryOnce(sign: SignId, windowMs: Long): CheckAnswer {
        val s = session
        val file = s?.file
        if (s == null || file == null || state == CheckState.LOADING) throw CheckerError(CheckerFailure.LOAD)
        val runner = TryRunner(file.signs, numbers, ::delay)
        s.trying += runner
        try {
            return runner.run(sign.v, windowMs, cameraOn = { s.cameraOn && !s.broken }, stopped = { session !== s })
        } finally {
            s.trying -= runner
        }
    }

    override fun stop() {
        val s = session ?: return
        session = null
        attachedPreview = null
        s.opened.complete(false)
        val began = SystemClock.elapsedRealtime()
        var closing: Future<*>? = null
        try {
            closing = s.turnOff()
        } finally {
            s.lifecycle.currentState = Lifecycle.State.DESTROYED // ends the camera too, should turnOff throw
            s.thread.execute {
                stats?.let { s.speed.tell(SystemClock.elapsedRealtime(), it) } // here, after the last frame
                try {
                    s.eyes?.close()
                    closing?.get(CLOSE_WAIT_S, TimeUnit.SECONDS) // for the line below only
                } catch (_: Throwable) { // a tracker or a camera that closes badly never ends the app
                }
                Log.d(TAG, "stopped in ${SystemClock.elapsedRealtime() - began}ms")
            }
            s.thread.shutdown()
            cameraOn = false
            tooDark = false
            set(CheckState.LOADING)
        }
    }
}

/** The mean brightness 0 to 1, read from 16 by 16 points spread over the picture, as lightOf in tracker.worker.ts. */
private fun lightOf(picture: Bitmap): Double {
    var sum = 0.0
    for (row in 0 until 16) for (col in 0 until 16) {
        val p = picture.getPixel((2 * col + 1) * picture.width / 32, (2 * row + 1) * picture.height / 32)
        sum += 0.299 * (p shr 16 and 0xFF) + 0.587 * (p shr 8 and 0xFF) + 0.114 * (p and 0xFF)
    }
    return sum / 256 / 255
}
