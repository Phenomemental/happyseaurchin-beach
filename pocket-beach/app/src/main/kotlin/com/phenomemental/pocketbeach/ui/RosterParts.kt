package com.phenomemental.pocketbeach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.phenomemental.pocketbeach.bsp.BlockSummary
import com.phenomemental.pocketbeach.bsp.Hatch
import com.phenomemental.pocketbeach.bsp.Roster
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Sundial 0.13.20, his roster (agreed with Matthew on 5 December): his blocks
 * in his own groups, each a sentence of his, at place 6 of his shell, where
 * David keeps his own. Every list of blocks is drawn from it: Your portfolio,
 * the dial's picker, and the sheet he points Gemma from. A block no group
 * names is listed as not yet placed, never left out. Until he has made one,
 * each list is as it was.
 */

/** His roster read against his blocks, with each block's summary by its name, for a list to draw from. */
class RosterListing(val view: Roster.View, val blocks: Map<String, BlockSummary>, val handle: String?)

@Composable
fun rosterListing(model: Model): RosterListing? {
    val listing by produceState<RosterListing?>(null, model.version) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val h = Hatch.hatched(model.app.storage)
                val mine = model.app.pages.shore().mine
                RosterListing(Roster.view(h?.let { model.app.pages.whole(Hatch.shellOf(it)) }, mine.map { it.name }), mine.associateBy { it.name }, h)
            }.getOrNull()
        }
    }
    return listing
}

private fun found(b: BlockSummary, q: String) = q.isEmpty() || b.name.contains(q, ignoreCase = true) || b.opening?.contains(q, ignoreCase = true) == true

/**
 * His blocks as his roster has them: each group's sentence, then its blocks;
 * then the blocks no group names, under their own heading. [search] narrows
 * them by name or opening line; a group with none left isn't shown. [row]
 * draws a block; [unplaced] draws one not yet placed (the same, unless given).
 */
@Composable
fun RosterGroups(
    listing: RosterListing, search: String = "",
    unplaced: @Composable (BlockSummary) -> Unit = {},
    divided: Boolean = false,
    row: @Composable (BlockSummary) -> Unit,
) {
    val ink = LocalInk.current
    val q = search.trim()
    var any = false
    for (g in listing.view.groups) {
        val blocks = g.blocks.mapNotNull { listing.blocks[it] }.filter { found(it, q) }
        if (blocks.isEmpty()) continue
        any = true
        Column(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("roster-group:${g.address}")) {
            if (g.sentence.isNotEmpty()) Text(g.sentence, style = Type.small, color = ink.crimson, modifier = Modifier.padding(bottom = 2.dp).testTag("roster-sentence:${g.address}"))
            blocks.forEachIndexed { i, b ->
                if (divided && i > 0) Rule()
                row(b)
            }
        }
    }
    val loose = listing.view.unplaced.mapNotNull { listing.blocks[it] }.filter { found(it, q) }
    if (loose.isNotEmpty()) {
        any = true
        Column(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("roster-unplaced")) {
            Text("Not yet placed in your roster", style = Type.small, color = ink.soft, modifier = Modifier.padding(bottom = 2.dp))
            loose.forEachIndexed { i, b ->
                if (divided && i > 0) Rule()
                row(b)
                unplaced(b)
            }
        }
    }
    if (!any) Text("No block's name or opening line has those words.", style = Type.aside, color = ink.soft, modifier = Modifier.padding(vertical = 10.dp).testTag("search-none"))
}

/**
 * On Your portfolio, the roster's own line: before he has one, the offer to
 * draft it; once he has, a way to open it in his shell, where he changes a
 * group's sentence, moves a block or removes a line as on any block's page.
 */
@Composable
fun RosterLine(model: Model, nav: Nav, listing: RosterListing) {
    val ink = LocalInk.current
    val h = listing.handle ?: return
    var drafting by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().testTag("roster-line"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (listing.view.stands) {
            Text("Listed by your roster: your groups, each with its sentence, kept at place ${Roster.PLACE} of your shell.", style = Type.small, color = ink.soft)
            TextLink("Open your roster, to change a group or move a block ›", { nav.go(Screen.Page(Hatch.shellOf(h), Roster.PLACE)) }, tag = "roster-open")
        } else {
            Text("Your blocks are listed by name. A roster puts them in your own groups, each with a sentence of yours, kept in your shell.", style = Type.small, color = ink.soft)
            TextLink("Draft my roster ›", { drafting = true }, tag = "roster-draft")
        }
        said?.let { Text(it, style = Type.small, color = ink.soft, modifier = Modifier.testTag("roster-said")) }
    }
    if (drafting) RosterDraft(model, h, onDone = { outcome ->
        drafting = false
        said = outcome
        if (outcome != null) model.changed()
    })
}

/** His roster drafted, set out whole for his yes: each group's sentence and its blocks; what stands at 6 now, if anything; Yes, or Not now. */
@Composable
private fun RosterDraft(model: Model, handle: String, onDone: (String?) -> Unit) {
    val ink = LocalInk.current
    val scope = rememberCoroutineScope()
    val offer by produceState<Roster.Offer?>(null) { value = withContext(Dispatchers.IO) { runCatching { Roster.offer(handle, model.app.pages) }.getOrNull() } }
    var busy by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = { onDone(null) }) {
        Column(
            Modifier.fillMaxWidth().background(ink.paper, RoundedCornerShape(16.dp)).padding(18.dp).testTag("roster-draft-sheet"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Your roster, drafted", style = Type.heading, color = ink.ink)
            val o = offer
            if (o == null) {
                Text("Reading your blocks…", style = Type.aside, color = ink.soft)
                return@Column
            }
            Text(
                "Your blocks in groups, each with a sentence. This is a first draft from what is on your phone. Once it is yours, you change it by editing a line: a group's sentence, or which block is in it.",
                style = Type.small, color = ink.soft,
            )
            Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                o.groups.forEachIndexed { i, g ->
                    Column(Modifier.fillMaxWidth()) {
                        Text(g.sentence, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("roster-drafted:${i + 1}"))
                        Text(g.blocks.joinToString("\n"), style = Type.body, color = ink.ink, modifier = Modifier.testTag("roster-drafted-blocks:${i + 1}"))
                    }
                }
            }
            if (o.replaces.isNotEmpty()) Text(
                "It goes at place ${Roster.PLACE} of your shell. What stands there now is replaced: " + o.replaces.joinToString(" / ") { Words.quoted(it, 60) } +
                    ". Nothing has read it since Sundial 0.12.",
                style = Type.small, color = ink.soft, modifier = Modifier.testTag("roster-replaces"),
            ) else Text("It goes at place ${Roster.PLACE} of your shell, which is free. Nothing else in your shell changes.", style = Type.small, color = ink.soft)
            Action("Yes, make it my roster", {
                if (busy) return@Action
                busy = true
                scope.launch {
                    val problem = withContext(Dispatchers.IO) { runCatching { Roster.make(handle, model.app.pages, o) }.getOrElse { it.message ?: "it couldn't be written" } }
                    onDone(if (problem == null) "Your roster is made: ${Words.count(o.groups.size, "group")}, at place ${Roster.PLACE} of your shell." else "Your roster wasn't made: $problem.")
                }
            }, Modifier.fillMaxWidth(), strong = true, tag = "roster-yes")
            TextLink("Not now", { onDone(null) }, tag = "roster-not-now")
        }
    }
}

/** Beneath a block not yet placed, on Your portfolio: Place it, which asks which group. */
@Composable
fun PlaceInRoster(model: Model, listing: RosterListing, block: String) {
    val ink = LocalInk.current
    val h = listing.handle ?: return
    val scope = rememberCoroutineScope()
    var choosing by remember(block) { mutableStateOf(false) }
    var said by remember(block) { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        TextLink("Place it in a group ›", { choosing = true }, tag = "roster-place:$block")
        said?.let { Text(it, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("roster-place-said")) }
    }
    if (choosing) Dialog(onDismissRequest = { choosing = false }) {
        Column(
            Modifier.fillMaxWidth().background(ink.paper, RoundedCornerShape(16.dp)).padding(18.dp).testTag("roster-place-sheet"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Place $block in", style = Type.heading, color = ink.ink)
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                for (g in listing.view.groups.filter { it.sentence.isNotEmpty() }) Column(
                    Modifier.fillMaxWidth().clickable {
                        choosing = false
                        scope.launch {
                            val problem = withContext(Dispatchers.IO) { runCatching { Roster.place(h, model.app.pages, block, g.address) }.getOrElse { it.message ?: "it couldn't be written" } }
                            said = problem?.let { "It wasn't placed: $it." }
                            model.changed()
                        }
                    }.padding(vertical = 8.dp).testTag("roster-place-group:${g.address}"),
                ) {
                    Text(g.sentence, style = Type.body, color = ink.ink)
                    Text(Words.count(g.blocks.size, "block") + " in it", style = Type.small, color = ink.soft)
                }
            }
            TextLink("Not now", { choosing = false }, tag = "roster-place-not-now")
        }
    }
}
