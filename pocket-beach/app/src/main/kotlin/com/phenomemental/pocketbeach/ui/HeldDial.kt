package com.phenomemental.pocketbeach.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.phenomemental.pocketbeach.bsp.BlockDial
import com.phenomemental.pocketbeach.bsp.Keep
import com.phenomemental.pocketbeach.bsp.Writing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.sin

/*
 * Sundial 0.13.13, the block being written (agreed with Matthew on
 * 2 December): held, the dial shows where his words go, its nine places round
 * the centre; beneath it, what it is, a way to Your days and Your blocks, and
 * the place he taps, in his own words. Today is its nine parts of the day,
 * each opening to its nine beats; a block of his opens place by place.
 */

/** What the dial shows first when held: where the chip sends his words; today, unless it is a block that stands. */
fun startOf(into: Writing.Into): String = when (into) {
    // The chip names an address; it is read as a path once the block is (heldView).
    is Writing.Into.Block -> "block:${into.name}\n@${into.address}"
    else -> ""
}

/** The view [showing] names ("" today; "part:4"; "block:<name>\n<address>"), read now; a block that isn't there gives today. */
fun heldView(model: Model, showing: String, nowMs: Long): BlockDial.View {
    val app = model.app
    val today = Keep.dayOf(nowMs)
    if (showing.startsWith("part:")) showing.removePrefix("part:").toIntOrNull()?.takeIf { it in 1..9 }?.let {
        return BlockDial.part(today, it, app.asking.writtenOn(today), nowMs)
    }
    if (showing.startsWith("block:")) {
        val name = showing.removePrefix("block:").substringBefore('\n')
        val rest = showing.substringAfter('\n', "")
        val path = if (rest.startsWith("@")) BlockDial.pathOf(app.pages, name, rest.drop(1)) else rest
        val writingAt = (app.asking.into as? Writing.Into.Block)?.takeIf { it.name == name }?.address
        BlockDial.block(app.pages, name, path, writingAt)?.let { return it }
    }
    return BlockDial.today(today, app.asking.writtenOn(today), nowMs)
}

private val HM = DateTimeFormatter.ofPattern("HH:mm")
private fun hm(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalTime().format(HM)

/** Beneath the held dial: what it shows, the ways on, and the place picked, or a block's own line. */
@Composable
fun HeldBeneath(model: Model, nav: Nav, v: BlockDial.View, picked: Int?, open: (String) -> Unit, choose: () -> Unit) {
    val ink = LocalInk.current
    val said = when (v.kind) {
        BlockDial.Kind.TODAY -> "today"
        BlockDial.Kind.PART -> v.trail.firstOrNull()?.let { p -> "today › ${p.position} · ${hm(p.fromMs ?: 0)} to ${hm(p.toMs ?: 0)}" } ?: "today"
        // Inside a folded block's centre, the nine it began with: said so, not as a row of zeros.
        BlockDial.Kind.BLOCK -> if (v.path.isNotEmpty() && v.path.all { it == '0' }) "${v.block} › its centre"
            else (listOf(v.block) + v.trail.map { it.address } + listOfNotNull(v.address.takeIf { it.isNotEmpty() })).joinToString(" › ")
    }
    Row(Modifier.fillMaxWidth().testTag("held"), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(said, style = Type.aside, color = ink.soft, modifier = Modifier.weight(1f).testTag("held-said"))
        when {
            v.kind == BlockDial.Kind.PART -> TextLink("Back up", { open("") }, tag = "held-back")
            v.kind == BlockDial.Kind.BLOCK && v.path.isNotEmpty() -> TextLink("Back up", { open("block:${v.block}\n${v.path.dropLast(1)}") }, tag = "held-back")
            v.kind == BlockDial.Kind.BLOCK -> {
                TextLink("Your blocks", choose, tag = "held-blocks")
                TextLink("Back to today", { open("") }, tag = "held-today")
            }
            else -> {
                TextLink("Your days", { nav.go(Screen.Days) }, tag = "held-days")
                TextLink("Your blocks", choose, tag = "held-blocks")
            }
        }
    }
    val place = picked?.let { v.places.getOrNull(it - 1) }
    when {
        place != null && v.kind != BlockDial.Kind.BLOCK -> {
            val address = if (v.kind == BlockDial.Kind.PART) "${v.address}.${place.position}" else "${place.position}"
            HeldCard("$address · ${hm(place.fromMs ?: 0)} to ${hm(place.toMs ?: 0)}") {
                if (place.entries.isEmpty()) Text("Nothing written here yet.", style = Type.aside, color = ink.soft, modifier = Modifier.testTag("held-empty"))
                for (e in place.entries) Text("${hm(e.atMs)}  ${e.words}", style = Type.body, color = ink.ink, modifier = Modifier.testTag("held-entry"))
                if (v.kind == BlockDial.Kind.TODAY && place.written) TextLink("Open its nine beats ›", { open("part:${place.position}") }, tag = "held-open")
            }
        }
        place != null -> {
            HeldCard(place.address) {
                Text(
                    place.text ?: if (place.written) "(nothing written here)" else "Nothing written here yet.",
                    style = if (place.text != null) Type.body else Type.aside, color = if (place.text != null) ink.ink else ink.soft,
                    modifier = Modifier.testTag(if (place.written) "held-line" else "held-empty"),
                )
                if (place.beneath > 0) TextLink("Open what's beneath ›", { open("block:${v.block}\n${place.path}") }, tag = "held-open")
            }
        }
        v.kind == BlockDial.Kind.BLOCK -> HeldCard(if (v.path.isEmpty()) "0 · its opening line" else if (v.path.all { it == '0' }) "its centre · the nine it began with" else v.address) {
            Text(v.centre ?: "(no opening line)", style = Type.body, color = ink.ink, modifier = Modifier.testTag("held-line"))
            // A tenth line at a full opening folds the block: the whole of it goes into the centre, and its first nine with it.
            if (v.folded) TextLink("Open the nine folded into its centre ›", { open("block:${v.block}\n${v.path}0") }, tag = "held-folded")
        }
    }
}

/** A place's card: its address, then what stands there. */
@Composable
private fun HeldCard(head: String, content: @Composable () -> Unit) {
    val ink = LocalInk.current
    Column(
        Modifier.fillMaxWidth().border(1.dp, ink.rule, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 12.dp).testTag("held-card"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(head, style = Type.small, color = ink.soft, modifier = Modifier.testTag("held-card-head"))
        content()
    }
}

/** Your blocks, from the held dial: each with a small ring of its nine places, filled where a line stands; one picked is drawn on the dial. */
@Composable
fun YourBlocks(model: Model, onPick: (String) -> Unit, onDone: () -> Unit) {
    val ink = LocalInk.current
    val app = model.app
    val blocks by produceState(emptyList<Pair<com.phenomemental.pocketbeach.bsp.BlockSummary, Set<Int>>>(), model.version) {
        value = withContext(Dispatchers.IO) {
            // Sundial 0.13.17: his portfolio, as Your portfolio lists it; the engine's blocks are on Engine blocks.
            val h = com.phenomemental.pocketbeach.bsp.Hatch.hatched(app.storage)
            runCatching { app.pages.shore().mine.filter { h == null || !com.phenomemental.pocketbeach.bsp.Engine.isEngine(it.name, h) }.map { it to BlockDial.filled(app.pages, it.name) } }.getOrDefault(emptyList())
        }
    }
    Dialog(onDismissRequest = onDone) {
        Column(
            Modifier.fillMaxWidth().background(ink.paper, RoundedCornerShape(16.dp)).padding(18.dp).testTag("your-blocks"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Your blocks", style = Type.heading, color = ink.ink, modifier = Modifier.weight(1f))
                TextLink("Not now", onDone, tag = "your-blocks-not-now")
            }
            Text("Pick one to see it on the dial.", style = Type.aside, color = ink.soft)
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (blocks.isEmpty()) Text("No blocks in your pocket yet.", style = Type.aside, color = ink.soft)
                for ((s, filled) in blocks) Row(
                    Modifier.fillMaxWidth().clickable { onPick(s.name) }.padding(vertical = 7.dp).testTag("your-block:${s.name}"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    NineDots(filled)
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = Type.body, color = ink.ink)
                        s.opening?.let { Text(Words.quoted(it, 80), style = Type.small, color = ink.soft, maxLines = 1) }
                    }
                }
            }
        }
    }
}

/** A block's nine places in small: a dot for each, filled where a line stands, round its crimson centre. */
@Composable
private fun NineDots(filled: Set<Int>) {
    val ink = LocalInk.current
    Canvas(Modifier.size(34.dp)) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension * 0.36f
        drawCircle(ink.rule, radius = r, center = c, style = Stroke(1.2f))
        for (k in 1..9) {
            val a = Math.toRadians(-90.0 + 40 * (k - 1))
            val p = Offset(c.x + r * cos(a).toFloat(), c.y + r * sin(a).toFloat())
            if (k in filled) drawCircle(ink.ink, radius = size.minDimension * 0.09f, center = p)
            else {
                drawCircle(ink.paper, radius = size.minDimension * 0.08f, center = p)
                drawCircle(ink.soft, radius = size.minDimension * 0.08f, center = p, style = Stroke(1f))
            }
        }
        drawCircle(ink.crimson, radius = size.minDimension * 0.1f, center = c)
    }
}
