package ph.fslquest.ui

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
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

/** Bao's line as the bubble shows it now, and the completion crossing's phase (hop, cross, away): the website's bubble text and data-phase. */
val MascotLine = SemanticsPropertyKey<String>("MascotLine")
val MascotPhase = SemanticsPropertyKey<String>("MascotPhase")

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
 * @param crossing with a use whose cue travels (lesson-completed): the completion crossing to the next island (CH-11G).
 */
@Composable
fun Mascot(modifier: Modifier = Modifier, pose: String = "standing", use: String? = null, line: String? = null, small: Boolean = false, crossing: Crossing? = null) {
    if (!LocalCharacterShown.current) return
    val bao = bao()
    val chosen = use?.let { bao.catalog.getJSONObject("uses").getJSONObject(it) }
    val body = chosen?.getString("body") ?: pose
    val face = chosen?.getString("face")
    if (crossing != null && face != null && line != null) return CrossingScene(bao, body, face, line, crossing, modifier)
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
        if (line != null) this[MascotLine] = line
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
            Bubble(line, portrait, Tail.SIDE, at = size / 2, Modifier.weight(1f, fill = false))
        } else Column(verticalArrangement = Arrangement.spacedBy(Tokens.space2)) {
            still()
            Bubble(line, portrait, Tail.UP, at = size / 2)
        }
    }
}

/**
 * One of Bao's travel cycles (walk, swim) from its sheet, looping at the speed its cycle file gives: the gallery's cells
 * (the crossing steps the same sheets on its own clock). With the phone's animations off it holds the first frame.
 * Decoration: hidden from TalkBack.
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

private enum class Tail { SIDE, UP, DOWN, NONE }

/**
 * The speech bubble, with the portrait before the line; its tail points at Bao: from its side when beside him, from its
 * top once wrapped under him, from its bottom above the lesson island, and not at all while he crosses the sea.
 */
@Composable
private fun Bubble(line: String, portrait: (@Composable () -> Unit)?, tail: Tail, at: Dp, modifier: Modifier = Modifier, max: Dp = 256.dp) {
    val shape = RoundedCornerShape(Tokens.radiusMd)
    Row(
        modifier
            .widthIn(max = max)
            .drawWithContent {
                drawContent()
                if (tail == Tail.NONE) return@drawWithContent
                val half = 6.dp.toPx()
                val reach = 7.dp.toPx()
                val across = tail != Tail.SIDE
                val c = if (across) at.toPx().coerceIn(Tokens.space3.toPx() + half, size.width - Tokens.space3.toPx() - half) else size.height / 2
                val edge = if (tail == Tail.DOWN) size.height else 0f
                val out = if (tail == Tail.DOWN) reach else -reach
                val path = Path().apply {
                    if (across) { moveTo(c - half, edge); lineTo(c, edge + out); lineTo(c + half, edge) }
                    else { moveTo(0f, c - half); lineTo(-reach, c); lineTo(0f, c + half) }
                }
                drawPath(path, Tokens.cSurface)
                drawPath(path, Tokens.cText, style = Stroke(2.dp.toPx()))
                // Cover the bubble's own edge where the tail joins it.
                val inner = if (tail == Tail.DOWN) edge - 1.dp.toPx() else 1.dp.toPx()
                if (across) drawLine(Tokens.cSurface, Offset(c - half + 2.dp.toPx(), inner), Offset(c + half - 2.dp.toPx(), inner), 2.dp.toPx())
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

/** The completion crossing's words, finished by the screen: the welcome on the next island, the Skip control's words,
 *  and whether the crossing already played for this completion (a revisit: Bao is already there). */
data class Crossing(val arrival: String, val skip: String, val arrived: Boolean = false)

/** The approved preview's pacing (_journal/2026-12-01-bao-completion-hop), as the website's: the hop, then the crossing, in ms. */
private const val HOP = 380
private const val CROSS = 2600
private val easeInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f) // CSS ease-in-out, the website's hop

/**
 * The lesson island (CH-11G, the twin of the website's crossing): Bao stands on this island on the left, the next one is
 * on the right, the sea between. A proud hop, then walk, swim, walk to the next island, where the line turns into the
 * welcome with the Happy portrait. Skip crossing, the phone's animations off (also switched off midway) and a revisit land
 * him there at once; leaving the screen stops it all. The bubble and the scene are decoration; Skip is a real button.
 */
@Composable
private fun CrossingScene(bao: Bao, body: String, face: String, line: String, crossing: Crossing, modifier: Modifier) {
    val reduced = LocalMotion.current.reduced
    var landed by remember { mutableStateOf(crossing.arrived || reduced) }
    LaunchedEffect(reduced) { if (reduced) landed = true }
    val clock = remember { Animatable(0f) }
    LaunchedEffect(landed) {
        if (landed) return@LaunchedEffect
        clock.animateTo((HOP + CROSS).toFloat(), tween(HOP + CROSS, easing = LinearEasing))
        landed = true
    }
    // Read once per composition, so the marks, the face and the line always agree.
    val phase = remember { derivedStateOf { if (landed) "away" else if (clock.value < HOP) "hop" else "cross" } }.value
    // Walk on the first beach, swim from 21 % to 80 % of the way, walk up the next beach.
    val wet = remember { derivedStateOf { ((clock.value - HOP) / CROSS).let { it >= 0.21f && it < 0.8f } } }.value
    val leg = if (wet) "swim" else "walk"
    val here = if (phase == "away") bao.catalog.getJSONObject("uses").getJSONObject(BaoUse.lesson_arrival).getString("face") else face
    val words = if (phase == "away") crossing.arrival else line
    val focus = LocalFocusManager.current
    val skip = remember { MutableInteractionSource() }
    val skipFocused by skip.collectIsFocusedAsState()

    Column(
        modifier.widthIn(max = 352.dp).semantics {
            testTag = "mascot"
            this[MascotBody] = if (phase == "cross") leg else body
            this[MascotFace] = here
            this[MascotLine] = words
            this[MascotPhase] = phase
        },
        verticalArrangement = Arrangement.spacedBy(Tokens.space2),
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val w = maxWidth
            val from = maxOf(w * 0.15f, BODY / 2) // Bao's feet: 15 % in from this island's edge, as far in on the next one
            val tail = when (phase) { "hop" -> Tail.DOWN to from; "away" -> Tail.DOWN to w - from; else -> Tail.NONE to from }
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.space2)) {
                Bubble(
                    words, { Image(bao.face(here), null, Modifier.size(Tokens.space6), filterQuality = FilterQuality.High) },
                    tail.first, at = tail.second, Modifier.fillMaxWidth().clearAndSetSemantics { }, max = 352.dp,
                )
                Scene(bao, body, phase, leg, wet, clock, from, w)
            }
        }
        if (phase != "away") Button(
            crossing.skip,
            {
                // The control leaves with the crossing, so keyboard focus goes on to the next control after Bao.
                if (skipFocused) focus.moveFocus(FocusDirection.Next)
                landed = true
            },
            kind = ButtonKind.QUIET,
            interactionSource = skip,
        )
    }
}

/** The sea, the two islands and Bao on his way: where he is comes from the crossing's clock, read only to lay out and draw. */
@Composable
private fun Scene(bao: Bao, body: String, phase: String, leg: String, wet: Boolean, clock: Animatable<Float, AnimationVector1D>, from: Dp, w: Dp) {
    val shape = RoundedCornerShape(Tokens.radiusMd)
    val feet = 44.dp // above the scene's bottom
    val height = BODY + 52.dp
    val travel = bao.catalog.getJSONObject("assets").getJSONObject("travel")
    val cycles = remember(bao) { listOf("walk", "swim").associateWith { bao.json(travel.getJSONObject(it).getString("cycle")) } }
    // Along the route: 0 on this island, 1 on the next one.
    val f = { if (phase == "away") 1f else ((clock.value - HOP) / CROSS).coerceIn(0f, 1f) }
    val x = { from + (w - from * 2) * f() - BODY / 2 }
    Box(
        Modifier.fillMaxWidth().height(height).clip(shape).testTag("bao-scene").drawBehind {
            val sea = 36.dp.toPx()
            drawRect(Tokens.cSurface)
            drawRect(Tokens.cSeaDeep, Offset(0f, size.height - sea))
            val island = Size(size.width * 0.32f, 48.dp.toPx())
            for (left in listOf(-size.width * 0.01f, size.width * 0.69f)) {
                // The top half of an oval, as the website's rounded island.
                drawArc(Tokens.cBg2, 180f, 180f, true, Offset(left, size.height - island.height), island.copy(height = island.height * 2))
            }
        },
    ) {
        if (phase == "cross") {
            val cycle = cycles.getValue(leg)
            val sheet = bao.picture(travel.getJSONObject(leg).getString("sheet"))
            val sink = if (wet) 0.58f else 0.09f // the swim frames draw Bao in their middle: the sea reaches his middle
            Canvas(
                Modifier.offset { IntOffset(x().roundToPx(), (height - feet - BODY + BODY * sink).roundToPx()) }.size(BODY).testTag("bao-traveler"),
            ) {
                val frames = cycle.getInt("frames")
                val i = (((clock.value - HOP) / 1000f) * cycle.getInt("fps")).toInt().coerceAtLeast(0) % frames
                val fw = cycle.getInt("frameWidth")
                drawImage(sheet, IntOffset(i * fw, 0), IntSize(fw, cycle.getInt("frameHeight")), dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High)
            }
            if (wet) {
                val line = bao.picture(travel.getJSONObject("swim").getString("waterline"))
                val lh = BODY * line.height.toFloat() / line.width
                Image(
                    line, null,
                    Modifier.offset { IntOffset(x().roundToPx(), (height - feet - lh * 0.3f).roundToPx()) }.size(BODY, lh),
                    filterQuality = FilterQuality.High,
                )
            }
        } else Image(
            bao.body(body), null,
            Modifier
                .offset {
                    // The proud hop: up 16 % of his height at the middle and back, each way eased in and out.
                    val h = if (phase == "hop") (clock.value / HOP).coerceIn(0f, 1f) else 0f
                    val up = if (h < 0.5f) easeInOut.transform(h / 0.5f) else 1f - easeInOut.transform((h - 0.5f) / 0.5f)
                    IntOffset(x().roundToPx(), (height - feet - BODY + BODY * (0.09f - 0.16f * up)).roundToPx())
                }
                .size(BODY).testTag("bao-traveler")
                .graphicsLayer {
                    // He crouches before he rises and as he lands.
                    val h = if (phase == "hop") (clock.value / HOP).coerceIn(0f, 1f) else 0f
                    val s = when { h < 0.15f -> easeInOut.transform(h / 0.15f); h < 0.86f -> 1f; h < 1f -> 1f - easeInOut.transform((h - 0.86f) / 0.14f); else -> 0f }
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    scaleX = 1f + 0.03f * s
                    scaleY = 1f - 0.05f * s
                },
            filterQuality = FilterQuality.High,
        )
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
