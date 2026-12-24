package ph.fslquest.ui

import android.content.res.AssetManager
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens
import java.util.WeakHashMap

enum class SignerKind { VIDEO, PHOTO, DEMO }

/** half: half speed is on (FR-132). missing: the video needs the internet once; the words say what to do. */
enum class SignerState { REST, HALF, LOADING, MISSING }

/**
 * The signer's video, photo or demo (design-system.md § Part B), the twin of web/src/lib/ui/SignerBox.svelte. No sign is
 * ever drawn (FR-21): without a picture it is a grey box that says what it stands for. Half speed is said in words
 * (FR-132).
 *
 * @param text what the box stands for ("Signer video: Thank you"), or the words of a loading or missing state.
 * @param small the box inside a Match option: it fills its cell up to 192 dp.
 * @param retryLabel missing: the words of a "Try again" inside the box, and [onRetry] what it does.
 * @param photoPath the asset of a photo or demo ("media/alphabet/a.webp"); one this build does not hold shows the grey box.
 */
@Composable
fun SignerBox(
    text: String,
    modifier: Modifier = Modifier,
    kind: SignerKind = SignerKind.VIDEO,
    state: SignerState = SignerState.REST,
    small: Boolean = false,
    retryLabel: String? = null,
    onRetry: () -> Unit = {},
    photoPath: String? = null,
) {
    val shape = RoundedCornerShape(Tokens.radiusMd)
    val photo = if (photoPath != null && kind != SignerKind.VIDEO && state == SignerState.REST) photo(photoPath) else null
    if (photo != null) {
        Box(
            // Not minAspect: it would stretch the photo's box in a Match row taller than 4:3.
            modifier.fillMaxWidth().then(if (small) Modifier.widthIn(max = 192.dp) else Modifier)
                .aspectRatio(4f / 3f).clip(shape).background(Tokens.cSurface),
        ) {
            Image(photo, contentDescription = text, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
        return
    }
    val locked = state == SignerState.LOADING || state == SignerState.MISSING
    val ink = if (locked) Tokens.cOnLocked else Tokens.cOnPrimary
    val box = modifier.fillMaxWidth().then(if (small) Modifier.widthIn(max = 192.dp) else Modifier)
        .minAspect(0.75f) // grows taller when the text is large, so nothing is cut
        .clip(shape).background(if (locked) Tokens.cLocked else Tokens.cText2)
        .then(if (state == SignerState.MISSING) Modifier.dashedBorder(3.dp, Tokens.cLockedEdge, Tokens.radiusMd) else Modifier)
        .padding(if (small) Tokens.space1 else Tokens.space3)
    val words = LocalType.current.body.copy(
        color = ink, fontWeight = Tokens.weightStrong, textAlign = TextAlign.Center,
        fontSize = if (small) Tokens.textSm else Tokens.textMd,
    )
    val iconSize = if (small) 24.dp else 40.dp
    when (state) {
        SignerState.LOADING -> Column(box, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Loading(text, color = ink)
        }
        SignerState.MISSING -> Column(box, Arrangement.spacedBy(Tokens.space2, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Column(Modifier.testTag("status=missing").semantics(mergeDescendants = true) {}, Arrangement.spacedBy(Tokens.space2), Alignment.CenterHorizontally) {
                Icon(R.drawable.ic_wifi_off, Modifier.size(iconSize), ink)
                BasicText(text, style = words)
            }
            if (retryLabel != null) Button(retryLabel, onRetry, kind = ButtonKind.SECOND, icon = R.drawable.ic_refresh_cw)
        }
        else -> Column(
            box.then(if (state == SignerState.HALF) Modifier.testTag("status=half-speed") else Modifier)
                .semantics(mergeDescendants = true) { role = Role.Image },
            Arrangement.spacedBy(Tokens.space2, Alignment.CenterVertically),
            Alignment.CenterHorizontally,
        ) {
            val icon = when {
                state == SignerState.HALF -> R.drawable.ic_timer
                kind == SignerKind.PHOTO -> R.drawable.ic_user
                else -> R.drawable.ic_video
            }
            Icon(icon, Modifier.size(iconSize), ink)
            BasicText(text, style = words)
        }
    }
}

private val photos = WeakHashMap<AssetManager, HashMap<String, ImageBitmap?>>()

/** A photo from the app's assets, decoded once; null when the build does not hold it. */
@Composable
private fun photo(path: String): ImageBitmap? {
    val assets = LocalContext.current.assets
    return remember(assets, path) {
        photos.getOrPut(assets) { HashMap() }.getOrPut(path) {
            runCatching { assets.open(path).use(BitmapFactory::decodeStream)?.asImageBitmap() }.getOrNull()
        }
    }
}
