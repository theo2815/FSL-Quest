package ph.fslquest.ui

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateValue
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import ph.fslquest.ui.theme.LocalCharacterShown
import ph.fslquest.ui.theme.LocalMotion
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens
import java.util.WeakHashMap

/** What a Mascot draws, for the tests (the website's data-mascot and data-face): its body, and its portrait's face right now, Blink included. */
val MascotBody = SemanticsPropertyKey<String>("MascotBody")
val MascotFace = SemanticsPropertyKey<String>("MascotFace")

/** Bao's height: 96 dp, and 48 dp small; two of the sizes the art is drawn for (character note § Still files). */
private val BODY = 96.dp

/**
 * The character's slot: Bao's body and, beside a line of 12 words or fewer, a speech bubble with the use's 32 dp
 * portrait (design-system.md § Components; CH-11C, the twin of the website's Mascot). The words around it always carry
 * the instruction, so the whole slot is hidden from TalkBack, and every screen works with it hidden (NFR-23): it draws
 * nothing when [LocalCharacterShown] is false (the gallery's character switch). Hello, Hooray and Wait play once, and
 * only when the phone's animations are on; with them off the still shows at once (NFR-27).
 *
 * @param pose a still pose of the catalog's bodies, such as standing, rest, look, hooray.
 * @param use a use of the catalog (welcome, check-passed, ...): its body, face and cue. A screen state picks it; it wins over pose.
 * @param small 48 dp instead of 96 dp.
 */
@Composable
fun Mascot(modifier: Modifier = Modifier, pose: String = "standing", use: String? = null, line: String? = null, small: Boolean = false) {
    if (!LocalCharacterShown.current) return
    val bao = bao()
    val chosen = use?.let { bao.catalog.getJSONObject("uses").getJSONObject(it) }
    val body = chosen?.getString("body") ?: pose
    val face = chosen?.getString("face")
    val cue = chosen?.optString("cue")?.ifEmpty { null }
    val blink = cue?.let { bao.catalog.getJSONObject("cues").getJSONObject(it).optString("blink").ifEmpty { null } }
    val reduced = LocalMotion.current.reduced
    val run = remember(cue) { Animatable(if (cue in CUES && !reduced) 0f else 1f) }
    LaunchedEffect(run) { run.animateTo(1f, tween(CUES[cue] ?: 0, easing = LinearEasing)) }
    val blinking by remember(run) { derivedStateOf { move(cue, run.value).blink } }
    val size = if (small) Tokens.space7 else BODY

    BoxWithConstraints(modifier.clearAndSetSemantics {
        testTag = "mascot"
        this[MascotBody] = body
        if (face != null) this[MascotFace] = if (blinking && blink != null) blink else face
    }) {
        // The bubble sits beside Bao while it gets 8 times the text size; below that it wraps under him.
        val beside = maxWidth >= size + Tokens.space2 + Tokens.textMd.value.dp * 8f * LocalDensity.current.fontScale
        val still = @Composable {
            Image(
                bao.body(body), null,
                Modifier.size(size).graphicsLayer {
                    val m = move(cue, run.value)
                    transformOrigin = TransformOrigin(0.5f, 1f) // he turns and hops on his feet
                    rotationZ = m.turn
                    translationY = m.lift.dp.toPx()
                },
                filterQuality = FilterQuality.High,
            )
        }
        val portrait = face?.let {
            // The Blink frame stands in for the open eyes for one brief moment; the still face is always what is left.
            @Composable { Image(bao.face(if (blinking && blink != null) blink else face), null, Modifier.size(Tokens.space6), filterQuality = FilterQuality.High) }
        }
        if (line == null) still()
        else if (beside) Row(horizontalArrangement = Arrangement.spacedBy(Tokens.space2), verticalAlignment = Alignment.Bottom) {
            still()
            Bubble(line, portrait, up = false, at = size / 2, Modifier.weight(1f, fill = false))
        } else Column(verticalArrangement = Arrangement.spacedBy(Tokens.space2)) {
            still()
            Bubble(line, portrait, up = true, at = size / 2)
        }
    }
}

/**
 * One of Bao's travel cycles (walk, swim) from its sheet, at the speed its cycle file gives, for the completion
 * crossing (CH-11G). With the phone's animations off it holds the first frame. Decoration: hidden from TalkBack.
 */
@Composable
internal fun Travel(kind: String, modifier: Modifier = Modifier) {
    if (!LocalCharacterShown.current) return
    val bao = bao()
    val travel = bao.catalog.getJSONObject("assets").getJSONObject("travel").getJSONObject(kind)
    val sheet = bao.picture(travel.getString("sheet"))
    val cycle = remember(bao, kind) { bao.json(travel.getString("cycle")) }
    val frames = cycle.getInt("frames")
    val frame = if (LocalMotion.current.reduced) null
    else rememberInfiniteTransition("travel").animateValue(0, frames, Int.VectorConverter, infiniteRepeatable(tween(frames * 1000 / cycle.getInt("fps"), easing = LinearEasing)), "frame")
    Canvas(modifier.size(BODY).clearAndSetSemantics { testTag = "mascot" }) {
        val w = cycle.getInt("frameWidth")
        val h = cycle.getInt("frameHeight")
        val i = (frame?.value ?: 0) % frames
        drawImage(sheet, IntOffset(i * w, 0), IntSize(w, h), dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High)
    }
}

/** The speech bubble, with the portrait before the line; its tail points at Bao: from its side when beside him, from its top once wrapped under him. */
@Composable
private fun Bubble(line: String, portrait: (@Composable () -> Unit)?, up: Boolean, at: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(Tokens.radiusMd)
    Row(
        modifier
            .widthIn(max = 256.dp)
            .drawWithContent {
                drawContent()
                val half = 6.dp.toPx()
                val reach = 7.dp.toPx()
                val c = if (up) at.toPx().coerceIn(Tokens.space3.toPx() + half, size.width - Tokens.space3.toPx() - half) else size.height / 2
                val tail = Path().apply {
                    if (up) { moveTo(c - half, 0f); lineTo(c, -reach); lineTo(c + half, 0f) }
                    else { moveTo(0f, c - half); lineTo(-reach, c); lineTo(0f, c + half) }
                }
                drawPath(tail, Tokens.cSurface)
                drawPath(tail, Tokens.cText, style = Stroke(2.dp.toPx()))
                // Cover the bubble's own edge where the tail joins it.
                if (up) drawLine(Tokens.cSurface, Offset(c - half + 2.dp.toPx(), 1.dp.toPx()), Offset(c + half - 2.dp.toPx(), 1.dp.toPx()), 2.dp.toPx())
                else drawLine(Tokens.cSurface, Offset(1.dp.toPx(), c - half + 2.dp.toPx()), Offset(1.dp.toPx(), c + half - 2.dp.toPx()), 2.dp.toPx())
            }
            .background(Tokens.cSurface, shape)
            .border(2.dp, Tokens.cText, shape)
            .padding(horizontal = Tokens.space3, vertical = Tokens.space2),
        horizontalArrangement = Arrangement.spacedBy(Tokens.space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        portrait?.invoke()
        BasicText(line, Modifier.weight(1f, fill = false), style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong))
    }
}

/** The first three cues (CH-11 plan) and how long each plays, in ms: the same moves and times as the website's Mascot. */
private val CUES = mapOf("hello-tilt" to 900, "hooray-hop" to 700, "wait-glance" to 1200)

private class Move(val turn: Float = 0f, val lift: Float = 0f, val blink: Boolean = false)

/** Where [cue] has Bao at [f] (0 to 1 of its run): his turn in degrees, his lift in dp, and whether Blink shows. At 0 and 1 he is still. */
private fun move(cue: String?, f: Float) = when (cue) {
    "hello-tilt" -> Move(turn = peak(f, 0.4f, 0.4f, -6f), blink = f >= 0.45f && f < 0.6f) // he tilts his head toward the learner
    "hooray-hop" -> Move(lift = peak(f, 0.45f, 0.45f, -12f)) // he hops and lands on both feet
    "wait-glance" -> Move(turn = peak(f, 0.3f, 0.6f, 2f), lift = peak(f, 0.3f, 0.6f, -4f)) // he glances up and settles
    else -> Move()
}

/** Out to [top] by [up], held until [down], back by 1, each way with the ease-out curve (a CSS keyframe with var(--ease-out)). */
private fun peak(f: Float, up: Float, down: Float, top: Float) = top * when {
    f < up -> Tokens.easeOut.transform(f / up)
    f < down -> 1f
    else -> 1f - Tokens.easeOut.transform((f - down) / (1f - down))
}

/** Bao's catalog and pictures, read from the assets the build copies out of shared/animations/bao/ (ui/build.gradle.kts). */
internal class Bao(private val assets: AssetManager) {
    val catalog = json("catalog.json")
    private val pictures = HashMap<String, ImageBitmap>()

    fun json(path: String) = JSONObject(assets.open("bao/$path").bufferedReader().use { it.readText() })

    /** A catalog path: an SVG still is drawn from its raster in android/ (tools/bao_raster.py), a PNG sheet as it is. */
    fun picture(path: String) = pictures.getOrPut(path) {
        val file = if (path.endsWith(".svg")) "android/${path.removeSuffix(".svg")}.png" else path
        assets.open("bao/$file").use(BitmapFactory::decodeStream).asImageBitmap()
    }

    fun body(key: String) = picture(catalog.getJSONObject("assets").getJSONObject("bodies").getString(key))
    fun face(key: String) = picture(catalog.getJSONObject("assets").getJSONObject("faces").getString(key))
}

private val baos = WeakHashMap<AssetManager, Bao>()

/** Read once per app, so a screen with many Baos decodes each picture once. */
@Composable
internal fun bao(): Bao {
    val assets = LocalContext.current.assets
    return remember(assets) { baos.getOrPut(assets) { Bao(assets) } }
}
