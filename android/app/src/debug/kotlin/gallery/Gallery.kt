package ph.fslquest.app.gallery

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import ph.fslquest.app.LocalNumbers
import ph.fslquest.data.Lang
import ph.fslquest.data.RulesLoader
import ph.fslquest.data.Text
import ph.fslquest.ui.theme.FslTheme
import ph.fslquest.ui.theme.LocalCharacterShown
import ph.fslquest.ui.theme.LocalType
import ph.fslquest.ui.theme.Tokens

/** The gallery's mark: tools/no_samples.py fails on a release file that holds it. */
const val GALLERY_MARK = "gallery=FSLQ-GALLERY"

/**
 * One entry as the gallery and its checks show it: tagged `entry` (and `screen=SCR-nn` for a screen), the character
 * on or off for every Mascot at once. A piece scrolls inside the page; a screen fills it and scrolls itself.
 */
@Composable
fun EntryView(entry: Entry, text: Text, character: Boolean, on: On) {
    val assets = LocalContext.current.assets
    val numbers = remember(assets) { RulesLoader.numbersFromAssets(assets) }
    CompositionLocalProvider(LocalCharacterShown provides character, LocalNumbers provides numbers) {
        Box(Modifier.fillMaxSize().testTag("entry")) {
            if (entry.kind == Kind.SCREEN) {
                Box(Modifier.fillMaxSize().testTag("screen=${entry.screen}")) { entry.draw(text, on) }
            } else {
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Tokens.space4)) { entry.draw(text, on) }
            }
        }
    }
}

/** The gallery app (the debug build's "FSL QUEST Gallery"): every ui piece and every screen sample, in the 3 languages,
 *  with the character on or off, and the tap-through. A tool, not the app: its own words are typed in English. */
@Composable
fun Gallery(text: Text) {
    var lang by rememberSaveable { mutableStateOf(Lang.EN) }
    var character by rememberSaveable { mutableStateOf(true) }
    val opened = remember { mutableStateListOf<String>() } // the entries opened, so back returns along the tap-through
    val path = opened.lastOrNull()
    BackHandler(path != null) { opened.removeAt(opened.lastIndex) }

    FslTheme {
        Column(Modifier.fillMaxSize().safeDrawingPadding().testTag(GALLERY_MARK)) {
            FlowRow(
                Modifier.fillMaxWidth().background(Tokens.cBg2).padding(horizontal = Tokens.space4),
                horizontalArrangement = Arrangement.spacedBy(Tokens.space3),
            ) {
                Link("All entries") { opened.clear() }
                for (l in Lang.entries) Link(l.code.uppercase(), chosen = l == lang) { lang = l }
                Link(if (character) "Character on" else "Character off") { character = !character }
            }
            val entry = entries.find { it.path == path }
            when {
                path == null -> Index { opened.add(it) }
                entry == null -> Heading("Not in the gallery: $path", Modifier.padding(horizontal = Tokens.space4))
                else -> {
                    if (entry.kind != Kind.SCREEN) Heading(entry.title, Modifier.padding(horizontal = Tokens.space4))
                    // The tap-through: each event of a sample opens the mockup state its `leads` names.
                    EntryView(entry, text.inLang(lang), character) { event ->
                        { entry.leads.getValue(event)?.let { opened.add("screen/$it") } }
                    }
                }
            }
        }
    }
}

@Composable
private fun Index(open: (path: String) -> Unit) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(Tokens.space4)) {
        Heading("FSL QUEST gallery")
        Heading("Pieces")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Tokens.space4)) {
            for (e in entries.filter { it.kind == Kind.UI }) Link(e.title) { open(e.path) }
        }
        Heading("Screens")
        val screens = entries.filter { it.kind == Kind.SCREEN }.groupBy { it.screen!! }
        if (screens.isEmpty()) BasicText("No screen has a sample yet.", style = LocalType.current.body)
        for ((screen, samples) in screens) {
            Heading(screen)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Tokens.space4)) {
                for (e in samples) Link(e.path.removePrefix("screen/")) { open(e.path) }
            }
        }
    }
}

@Composable
private fun Heading(words: String, modifier: Modifier = Modifier) {
    BasicText(
        words,
        modifier.padding(vertical = Tokens.space2).semantics { heading() },
        style = LocalType.current.display.copy(fontSize = Tokens.textXl),
    )
}

@Composable
private fun Link(words: String, chosen: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = Tokens.tapMin).widthIn(min = Tokens.tapMin)
            .semantics { selected = chosen }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        BasicText(words, style = LocalType.current.body.copy(color = Tokens.cLink, fontWeight = if (chosen) FontWeight.Bold else null))
    }
}
