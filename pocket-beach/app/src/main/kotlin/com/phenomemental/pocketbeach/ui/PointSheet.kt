package com.phenomemental.pocketbeach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.phenomemental.pocketbeach.bsp.Pointing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Sundial 0.13.10, pointing, not naming (spine:pocket-beach
 * 1.1111787199998922): he points at a block of his, or a place in it; the
 * app walks it and hands her the walk beside his words. A pointer stays on
 * until he lifts it, and more than one may be on.
 */

/** The pointer's mark: a ring with a dot at its heart, a place picked out. */
fun DrawScope.drawPointer(color: Color) {
    val c = Offset(size.width / 2, size.height / 2)
    drawCircle(color, radius = size.minDimension * 0.30f, center = c, style = Stroke(width = 2.dp.toPx()))
    drawCircle(color, radius = size.minDimension * 0.09f, center = c)
}

/**
 * What he points at, each a small chip of one line inside the message box: the pointer's mark, the block (and place), and ×
 * to lift it. Sundial 0.13.11: a long name is cut short; what a pointer does is said once, in the point sheet, not on every chip.
 */
@Composable
fun PointerChips(pointers: List<Pointing.Pointer>, lift: ((Pointing.Pointer) -> Unit)? = null) {
    val ink = LocalInk.current
    for (p in pointers) Row(
        Modifier.height(32.dp).widthIn(max = 230.dp).background(ink.paper, RoundedCornerShape(16.dp))
            .border(1.dp, ink.rule, RoundedCornerShape(16.dp)).padding(start = 9.dp, end = if (lift != null) 0.dp else 10.dp).testTag("pointer-chip"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(13.dp)) { drawPointer(ink.crimson) }
        Text(p.chip, style = Type.small.copy(fontSize = 15.sp), color = ink.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).testTag("pointer-chip-name"))
        if (lift != null) Box(
            Modifier.size(32.dp).clickable(onClickLabel = "Lift the pointer at ${p.chip}") { lift(p) }.testTag("pointer-lift"),
            contentAlignment = Alignment.Center,
        ) { Text("×", style = Type.body, color = ink.crimson) }
    }
}

/**
 * The point sheet: his blocks; a block tapped shows its parts, and a part
 * with lines beneath it can be opened further. He points at the block itself
 * or at a place in it; the sheet closes, and the pointer shows above the box.
 * Nothing is read in her conversation until he sends.
 */
@Composable
fun PointSheet(model: Model, onDone: () -> Unit) {
    val ink = LocalInk.current
    val app = model.app
    var block by remember { mutableStateOf<String?>(null) }
    var at by remember { mutableStateOf("") }
    val blocks by produceState(emptyList<com.phenomemental.pocketbeach.bsp.BlockSummary>(), model.version) {
        value = withContext(Dispatchers.IO) { runCatching { app.pages.shore().mine }.getOrDefault(emptyList()) }
    }
    val places by produceState<List<com.phenomemental.pocketbeach.bsp.Line>?>(null, block, at, model.version) {
        value = block?.let { b -> withContext(Dispatchers.IO) { runCatching { Pointing.places(app.pages, b, at) }.getOrNull() } }
    }
    // Sundial 0.13.20: his blocks by his roster, once he has one; and his days in words, never as addresses.
    val listing = rosterListing(model)
    var search by remember { mutableStateOf("") }
    val zone = remember { java.time.ZoneId.systemDefault() }
    val days by produceState<List<Pointing.ClockPlace>?>(null, block, model.version) {
        value = block?.let { b ->
            withContext(Dispatchers.IO) {
                runCatching {
                    (app.pages.whole(b) as? com.phenomemental.pocketbeach.bsp.JsObj)
                        ?.takeIf { com.phenomemental.pocketbeach.bsp.Clock.isClock(b, com.phenomemental.pocketbeach.bsp.floorDepth(it), com.phenomemental.pocketbeach.bsp.collectUnderscore(it)) }
                        ?.let { Pointing.clockPlaces(it, System.currentTimeMillis(), zone) }
                }.getOrNull()
            }
        }
    }
    fun point(p: Pointing.Pointer) {
        app.asking.point(p)
        onDone()
    }
    Dialog(onDismissRequest = onDone) {
        Column(
            Modifier.fillMaxWidth().background(ink.paper, RoundedCornerShape(16.dp)).padding(18.dp).testTag("point-sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Point at", style = Type.heading, color = ink.ink)
            val b = block
            if (b == null) {
                Text(
                    "A block of yours, or a place in it. Sundial walks it and hands her the walk with each message you send; she can walk further in it herself. It stays pointed at until you lift it with its ×.",
                    style = Type.small, color = ink.soft,
                )
                if (blocks.size > 6) PaperField(search, { search = it }, "Find a block by its name or its words", singleLine = true, tag = "point-search")
                Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (blocks.isEmpty()) Text("No blocks in your pocket yet.", style = Type.aside, color = ink.soft)
                    @Composable fun row(s: com.phenomemental.pocketbeach.bsp.BlockSummary) = Column(Modifier.fillMaxWidth().clickable { block = s.name; at = "" }.padding(vertical = 7.dp).testTag("point-block:${s.name}")) {
                        Text(s.name, style = Type.body, color = ink.ink)
                        s.opening?.let { Text(Words.quoted(it, 90), style = Type.small, color = ink.soft) }
                    }
                    val l = listing
                    val q = search.trim()
                    if (l != null && l.view.stands) RosterGroups(l, search) { s -> row(s) }
                    else for (s in blocks.filter { q.isEmpty() || it.name.contains(q, ignoreCase = true) || it.opening?.contains(q, ignoreCase = true) == true }) row(s)
                }
            } else if (days != null) {
                // Sundial 0.13.20: his days in words: today, each thing he wrote today by its time, then each scale he has written.
                Text("Your days", style = Type.body, color = ink.ink, modifier = Modifier.testTag("point-where"))
                Text("She is handed what you wrote there, in your words, with the time of each. No addresses.", style = Type.small, color = ink.soft)
                val ds = days.orEmpty()
                // Today is pointed at as the block itself, with no address: left on past midnight, it is the new day that is handed her.
                Action("Point at today", { point(Pointing.Pointer(b, "", "today")) }, Modifier.fillMaxWidth(), strong = true, tag = "point-here")
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (ds.size > 1) Label("Or one of these")
                    for (d in ds.drop(1)) Column(Modifier.fillMaxWidth().clickable { point(Pointing.Pointer(b, d.address, d.said)) }.padding(vertical = 5.dp).testTag("point-day:${d.said}")) {
                        Text(d.said, style = Type.small, color = ink.soft)
                        Text(d.words?.let { Words.quoted(it, 90) } ?: "", style = Type.body, color = ink.ink)
                    }
                }
                TextLink("Back to your blocks", { block = null }, tag = "point-back")
            } else {
                Text(if (at.isEmpty()) b else "$b at $at", style = Type.body, color = ink.ink, modifier = Modifier.testTag("point-where"))
                Action(if (at.isEmpty()) "Point at the whole block" else "Point at $at", { point(Pointing.Pointer(b, at)) }, Modifier.fillMaxWidth(), strong = true, tag = "point-here")
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val ps = places.orEmpty()
                    if (ps.isNotEmpty()) Label(if (at.isEmpty()) "Or a part of it" else "Or a place beneath it")
                    for (l in ps) Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { point(Pointing.Pointer(b, l.address)) }.testTag("point-place:${l.address}")) {
                            Text(l.address, style = Type.small, color = ink.soft)
                            Text(l.text?.let { Words.quoted(it, 90) } ?: "(nothing written here)", style = Type.body, color = ink.ink)
                        }
                        if (l.beneath > 0) TextLink("${l.beneath} beneath ›", { at = l.address }, tag = "point-deeper:${l.address}")
                    }
                }
                TextLink(if (at.isEmpty()) "Back to your blocks" else "Back up", {
                    if (at.isEmpty()) block = null else at = at.dropLast(1).trimEnd('.')
                }, tag = "point-back")
            }
            TextLink("Not now", onDone, tag = "point-not-now")
        }
    }
}
