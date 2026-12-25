package ph.fslquest.signcheck

// The website's values (LIVE_DARK_MS, LIVE_LIGHT_MS, LIVE_LIGHT_OVER and LIVE_STEADY_MS in web/src/lib/signcheck/live.ts), suggested there.
private const val DARK_MS = 700
private const val LIGHT_MS = 200
private const val LIGHT_OVER = 1.2
private const val STEADY_MS = 300

/**
 * Whether to say that the room is too dark (dark-room-message-2; FR-51), the twin of room() and steady() in the website's
 * live.ts: about a second after the picture turned too dark and stayed so, until about half a second after the light is
 * clearly over the line, so a picture that moves around the line never makes the message blink. It keeps no frame (FR-42).
 */
class RoomLight(private val tooDarkBelow: Double) {
    private var dark = false
    private var turning: Double? = null // since when the light is over on the other side
    private var shown = false
    private var pending: Double? = null // since when [dark] differs from what is shown

    /** Every frame's mean light, at [t] ms, in a try or not. True while the message shows. */
    fun frame(light: Double, t: Double): Boolean {
        if ((light < tooDarkBelow * (if (dark) LIGHT_OVER else 1.0)) == dark) turning = null
        else {
            val since = turning ?: t.also { turning = it }
            if (t - since >= (if (dark) LIGHT_MS else DARK_MS)) {
                dark = !dark
                turning = null
            }
        }
        if (dark == shown) pending = null
        else {
            val since = pending ?: t.also { pending = it }
            if (t - since >= STEADY_MS) {
                shown = dark
                pending = null
            }
        }
        return shown
    }
}
