package ph.fslquest.ui

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens
import kotlinx.coroutines.flow.drop
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * text, search, number, date, time, long (several lines; its hint is the count line), name (a class, lesson or exam
 * name: one line that never takes a line break), code (the class code).
 */
enum class FieldKind { TEXT, SEARCH, NUMBER, DATE, TIME, LONG, NAME, CODE }

/**
 * What a field keeps of what was typed or pasted. Only long text keeps a line break; in any other field a pasted one, or
 * a keyboard's Enter, becomes a space (AF-10). The class code is 6 capital letters or digits; a number keeps its digits.
 */
internal fun fieldText(kind: FieldKind, raw: String, maxLength: Int?): String {
    var text = if (kind == FieldKind.LONG) raw else raw.replace(Regex("\r\n|\r|\n"), " ")
    if (kind == FieldKind.CODE) text = text.uppercase().filter { it.isLetterOrDigit() }.take(6)
    if (kind == FieldKind.NUMBER) text = text.filter { it.isDigit() }
    return if (maxLength != null) text.take(maxLength) else text
}

/** A date field's value (`2026-12-05`, as the website's) as the date picker's millis: midnight UTC, the picker's own day. */
internal fun dateMillis(value: String): Long? =
    runCatching { LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()

internal fun dateValue(millis: Long): String = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()

/**
 * A form field with its label, a hint and its error, the twin of web/src/lib/ui/Field.svelte. The error says what
 * happened and what to do, with no code (NFR-33), and shows only after the user has left the field, never while typing
 * or on first open. The screen decides whether the value is wrong (it hands in [error]); the field decides when to show
 * it. The field keeps what the user types (its own state, as the website's input) and hands each change to [onValueChange]. Every field wraps its words instead
 * of hiding the end, so a long name stays readable at 320 dp and 200% text.
 *
 * A date or a time field opens Material 3's picker (inside :ui only); [done] and [cancel] are its two buttons' words.
 *
 * @param left the user has already left the field, so a sample state shows its error at once.
 * @param words the value in words, under the field, such as "Thu, Dec 10" under a date (AF-16).
 * @param off the field cannot be used now, and why, such as "Creating a class needs internet."
 * @param wide fills its column past the usual 28 times the text size (long text and a name always do).
 * @param interactionSource the gallery hands one that already holds a focus, to show that look standing still.
 * @param name what TalkBack says instead of the label, where two fields share it (the Date of Opens and of Closes):
 *   start it with the label, then say whose it is. The label shows as it is.
 */
@Composable
fun Field(
    label: String,
    modifier: Modifier = Modifier,
    kind: FieldKind = FieldKind.TEXT,
    value: String = "",
    hint: String? = null,
    error: String? = null,
    left: Boolean = false,
    words: String? = null,
    off: String? = null,
    maxLength: Int? = null,
    wide: Boolean = false,
    done: String = "",
    cancel: String = "",
    interactionSource: MutableInteractionSource? = null,
    name: String? = null,
    onValueChange: (String) -> Unit = {},
) {
    // The text field keeps its own source: a focus the gallery holds draws the look but starts no blinking caret.
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val held by (interactionSource ?: source).collectIsFocusedAsState()
    var text by remember(value) { mutableStateOf(value) } // a date or a time: what the picker gave
    var gone by remember { mutableStateOf(false) }
    var had by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val shown = error != null && off == null && (left || gone)
    val picker = kind == FieldKind.DATE || kind == FieldKind.TIME
    val type = LocalType.current
    val shape = RoundedCornerShape(Tokens.radiusMd)
    val fill = wide || kind == FieldKind.LONG || kind == FieldKind.NAME
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val color = if (off != null) Tokens.cOnLocked else Tokens.cText
        // The class code: large and spaced so each letter can be checked (FR-72), sized to the field's own width.
        val style = if (kind == FieldKind.CODE) {
            val fit = with(LocalDensity.current) { (maxWidth * 0.09f).toSp() }
            type.display.copy(fontSize = if (fit.value < Tokens.text2xl.value) fit else Tokens.text2xl, letterSpacing = 0.15.em, color = color)
        } else type.body.copy(fontSize = Tokens.textMd, color = color)
        val box = Modifier.fillMaxWidth().focusRing(focused || held, Tokens.radiusMd)
            .background(if (off != null) Tokens.cLocked else Tokens.cSurface, shape)
            .then(
                when {
                    off != null -> Modifier.dashedBorder(2.dp, Tokens.cLockedEdge, Tokens.radiusMd)
                    shown -> Modifier.border(3.dp, Tokens.cMiss, shape)
                    else -> Modifier.border(2.dp, Tokens.cText2, shape)
                },
            )
            .heightIn(min = Tokens.tapMin).padding(horizontal = Tokens.space3, vertical = Tokens.space2)
        val frame = @Composable { inner: @Composable () -> Unit ->
            Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(Tokens.space1)) {
                BasicText(label, if (name != null) Modifier.semantics { contentDescription = name } else Modifier, style = type.body.copy(fontWeight = Tokens.weightStrong))
                Box(box, contentAlignment = Alignment.CenterStart) { inner() }
                if (words != null) BasicText(words, Modifier.padding(top = Tokens.space1), style = type.body.copy(fontWeight = Tokens.weightStrong))
                if (hint != null) BasicText(hint, Modifier.padding(top = if (words == null) Tokens.space1 else 0.dp), style = type.body.copy(fontSize = Tokens.textSm, color = Tokens.cText2))
                if (shown) InlineStatus(R.drawable.ic_triangle_exclamation_point, error.orEmpty(), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, Tone.MISS, "error")
                if (off != null) InlineStatus(R.drawable.ic_lock, off, status = "off")
            }
        }
        val width = Modifier.widthIn(max = if (fill) Dp.Unspecified else 448.dp).fillMaxWidth()
        if (picker) {
            Box(width.clickable(source, null, off == null, role = Role.Button) { picking = true }) { frame { BasicText(text, style = style) } }
            if (picking) Picker(kind, label, text, done, cancel, { text = it; onValueChange(it); picking = false }) { picking = false; gone = true }
        } else {
            val state = remember(value) { TextFieldState(value) }
            val changed by rememberUpdatedState(onValueChange)
            LaunchedEffect(state) { snapshotFlow { state.text.toString() }.drop(1).collect { changed(it) } }
            BasicTextField(
                state,
                width.onFocusChanged { if (had && !it.isFocused) gone = true; had = it.isFocused },
                enabled = off == null,
                inputTransformation = {
                    val now = asCharSequence().toString()
                    val kept = fieldText(kind, now, maxLength)
                    // Same length for a line break or a small letter, so the cursor stays where it was (AF-10).
                    if (kept != now) { val at = selection.start; replace(0, length, kept); selection = TextRange(at.coerceAtMost(kept.length)) }
                },
                textStyle = style,
                keyboardOptions = keyboard(kind),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = if (kind == FieldKind.LONG) 3 else 1),
                interactionSource = source,
                cursorBrush = SolidColor(Tokens.cText),
                decorator = { inner -> frame(inner) },
            )
        }
    }
}

private fun keyboard(kind: FieldKind) = when (kind) {
    FieldKind.NUMBER -> KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done)
    FieldKind.SEARCH -> KeyboardOptions(imeAction = ImeAction.Search)
    FieldKind.CODE -> KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done)
    FieldKind.LONG -> KeyboardOptions(KeyboardCapitalization.Sentences)
    else -> KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done)
}

/** Material 3's date or time picker in our colours (Mobile Design § 3: a Material piece gets our role tokens). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Picker(kind: FieldKind, label: String, value: String, done: String, cancel: String, onPick: (String) -> Unit, onClose: () -> Unit) {
    val colors = lightColorScheme(
        primary = Tokens.cPrimary, onPrimary = Tokens.cOnPrimary, primaryContainer = Tokens.cIsland1, onPrimaryContainer = Tokens.cText,
        secondaryContainer = Tokens.cBg2, onSecondaryContainer = Tokens.cText, tertiaryContainer = Tokens.cBg2, onTertiaryContainer = Tokens.cText,
        surface = Tokens.cSurface, onSurface = Tokens.cText, onSurfaceVariant = Tokens.cText2, surfaceContainerHigh = Tokens.cSurface,
        surfaceContainerHighest = Tokens.cBg2, outline = Tokens.cText2, outlineVariant = Tokens.cLockedEdge,
    )
    MaterialTheme(colorScheme = colors) {
        if (kind == FieldKind.DATE) {
            val state = rememberDatePickerState(initialSelectedDateMillis = dateMillis(value))
            DatePickerDialog(
                onClose,
                confirmButton = { Button(done, { state.selectedDateMillis?.let { onPick(dateValue(it)) } ?: onClose() }, kind = ButtonKind.QUIET) },
                dismissButton = { Button(cancel, onClose, kind = ButtonKind.QUIET) },
            ) { DatePicker(state) }
        } else {
            val (hour, minute) = value.split(":").map { it.toIntOrNull() } + listOf(null, null)
            val state = rememberTimePickerState(hour ?: 9, minute ?: 0, DateFormat.is24HourFormat(LocalContext.current))
            TimePickerDialog(
                onClose,
                confirmButton = { Button(done, { onPick(String.format(java.util.Locale.ROOT, "%02d:%02d", state.hour, state.minute)) }, kind = ButtonKind.QUIET) },
                title = { BasicText(label, style = LocalType.current.body.copy(fontWeight = Tokens.weightStrong)) },
                dismissButton = { Button(cancel, onClose, kind = ButtonKind.QUIET) },
            ) { TimePicker(state) }
        }
    }
}
