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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.foundation.layout.Box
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

/**
 * Beneath the dial while it shows his blocks. Sundial 0.13.19 (Matthew, 4 December: "Write today in the chip. Write in the box.
 * Write in it. Back to today. Back to Sundial. It's too much"): the place as a path, each part above a way back up to it; ▾ to
 * pick another block (today is one); Page for a block's whole text; Done. Then the place picked, or the place shown, with what
 * Sundial's health check found there. The box beneath writes where the dial is looking; its chip says where.
 */
@Composable
fun HeldBeneath(
    model: Model, nav: Nav, v: BlockDial.View, picked: Int?, health: com.phenomemental.pocketbeach.bsp.BlockHealth.Report?,
    open: (String) -> Unit, choose: () -> Unit, done: () -> Unit,
) {
    val ink = LocalInk.current
    val asking = model.app.asking
    // The path: (its words, what opens it); the last is where he is.
    val crumbs: List<Pair<String, String>> = when (v.kind) {
        BlockDial.Kind.TODAY -> listOf("today, in nine parts" to "")
        BlockDial.Kind.PART -> listOf("today" to "") + (v.trail.firstOrNull()?.let { p -> listOf("${p.position} \u00b7 ${hm(p.fromMs ?: 0)} to ${hm(p.toMs ?: 0)}" to "part:${p.position}") } ?: emptyList())
        BlockDial.Kind.BLOCK -> listOf(v.block to "block:${v.block}\n") +
            v.trail.map { t -> (if (t.path.all { it == '0' }) "its centre" else t.address) to "block:${v.block}\n${t.path}" } +
            (if (v.path.isEmpty()) emptyList() else listOf((if (v.path.all { it == '0' }) "its centre" else v.address) to "block:${v.block}\n${v.path}"))
    }
    val said = crumbs.joinToString(" \u203a ") { it.first }
    Row(Modifier.fillMaxWidth().testTag("held"), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).semantics { text = androidx.compose.ui.text.AnnotatedString(said) }.testTag("held-said"),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            crumbs.forEachIndexed { i, (words, opens) ->
                if (i > 0) Text("\u203a", style = Type.aside, color = ink.soft)
                if (i < crumbs.lastIndex) TextLink(words, { open(opens) }, style = Type.aside, tag = "held-up:$i")
                else Text(words, style = Type.aside.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), color = ink.ink, maxLines = 1)
            }
            TextLink("\u25be", choose, style = Type.aside, tag = "held-blocks")
        }
        if (v.kind == BlockDial.Kind.BLOCK) TextLink("Page \u203a", { nav.go(Screen.Page(v.block, (picked?.let { v.places.getOrNull(it - 1)?.takeIf { p -> p.written }?.address }) ?: v.address)) }, tag = "held-page")
        TextLink("Done", done, tag = "held-done")
    }
    val place = picked?.let { v.places.getOrNull(it - 1) }
    when {
        place != null && v.kind != BlockDial.Kind.BLOCK -> {
            val address = if (v.kind == BlockDial.Kind.PART) "${v.address}.${place.position}" else "${place.position}"
            HeldCard("$address \u00b7 ${hm(place.fromMs ?: 0)} to ${hm(place.toMs ?: 0)}") {
                if (place.entries.isEmpty()) Text("Nothing written here yet.", style = Type.aside, color = ink.soft, modifier = Modifier.testTag("held-empty"))
                for (e in place.entries) Text("${hm(e.atMs)}  ${e.words}", style = Type.body, color = ink.ink, modifier = Modifier.testTag("held-entry"))
                if (v.kind == BlockDial.Kind.TODAY && place.written) TextLink("Open its nine beats \u203a", { open("part:${place.position}") }, tag = "held-open")
            }
        }
        place != null -> {
            HeldCard(place.address.ifEmpty { "${place.position}" }) {
                Text(
                    place.text ?: if (place.written) "(no words of its own yet)" else "Nothing written here yet: your next line lands at the first free place.",
                    style = if (place.text != null) Type.body else Type.aside, color = if (place.text != null) ink.ink else ink.soft,
                    modifier = Modifier.testTag(if (place.written) "held-line" else "held-empty"),
                )
                HealthNotes(health?.at(place.path).orEmpty())
                if (place.beneath > 0) TextLink("Open its nine \u203a", { open("block:${v.block}\n${place.path}") }, tag = "held-open")
            }
        }
        v.kind == BlockDial.Kind.BLOCK -> HeldCard(if (v.path.isEmpty()) "0 \u00b7 its opening line" else if (v.path.all { it == '0' }) "its centre \u00b7 the nine it began with" else v.address) {
            Text(v.centre ?: "(no opening line)", style = Type.body, color = ink.ink, modifier = Modifier.testTag("held-line"))
            HealthNotes(health?.at(v.path).orEmpty())
            // A tenth line at a full opening folds the block: the whole of it goes into the centre, and its first nine with it.
            if (v.folded) TextLink("Open the nine folded into its centre \u203a", { open("block:${v.block}\n${v.path}0") }, tag = "held-folded")
        }
    }
    // While a block is on the dial, today's page stands aside: what writing said is said here.
    if (v.kind == BlockDial.Kind.BLOCK) {
        asking.writeNote?.let { Text(it, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("write-note")) }
        asking.writeSaid?.let { Text(it, style = Type.aside, color = ink.soft, modifier = Modifier.testTag("write-said")) }
    }
}

/** Sundial 0.13.19: what Sundial's health check found at a place, each with its reason and the teaching it comes from, in gold. */
@Composable
fun HealthNotes(marks: List<com.phenomemental.pocketbeach.bsp.BlockHealth.Mark>) {
    val ink = LocalInk.current
    for (m in marks) Row(Modifier.fillMaxWidth().padding(top = 4.dp).semantics(mergeDescendants = true) {}.testTag("health-note"), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.padding(top = 6.dp).size(8.dp).background(ink.gold, androidx.compose.foundation.shape.CircleShape))
        Text(m.why, style = Type.small, color = ink.ink, modifier = Modifier.weight(1f))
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

/**
 * Your blocks, from the dial's ▾: today first, then his own blocks, each with a small ring of its nine places, filled where a line
 * stands; one picked is shown on the dial. Sundial 0.13.19: a new block, and copying one from the beach, are here too.
 */
@Composable
fun YourBlocks(model: Model, onPick: (String) -> Unit, onDone: () -> Unit, onNew: () -> Unit = {}, onBeach: () -> Unit = {}) {
    val ink = LocalInk.current
    val app = model.app
    val listing = rosterListing(model)
    var search by remember { mutableStateOf("") }
    // Each block's nine places, filled where a line stands, for a block the roster lists that the list below doesn't.
    val dots by produceState(emptyMap<String, Set<Int>>(), model.version) {
        value = withContext(Dispatchers.IO) { runCatching { app.pages.shore().mine.associate { it.name to BlockDial.filled(app.pages, it.name) } }.getOrDefault(emptyMap()) }
    }
    val blocks by produceState(emptyList<Pair<com.phenomemental.pocketbeach.bsp.BlockSummary, Set<Int>>>(), model.version) {
        value = withContext(Dispatchers.IO) {
            // His portfolio, as Your portfolio lists it; the engine's blocks are on Engine blocks; his now is today, at the top.
            val h = com.phenomemental.pocketbeach.bsp.Hatch.hatched(app.storage)
            runCatching {
                app.pages.shore().mine.filter { it.name != com.phenomemental.pocketbeach.bsp.Days.NOW && (h == null || !com.phenomemental.pocketbeach.bsp.Engine.isEngine(it.name, h)) }
                    .map { it to BlockDial.filled(app.pages, it.name) }
            }.getOrDefault(emptyList())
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
            Text("Pick one to see it on the dial. The box then writes there.", style = Type.aside, color = ink.soft)
            if ((listing?.blocks?.size ?: 0) > 6) PaperField(search, { search = it }, "Find a block by its name or its words", singleLine = true, tag = "your-blocks-search")
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(com.phenomemental.pocketbeach.bsp.Days.NOW) }.padding(vertical = 7.dp).testTag("your-block-today"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    NineDots(emptySet())
                    Column(Modifier.weight(1f)) {
                        Text("today", style = Type.body, color = ink.ink)
                        Text("your days, on the clock: today in nine parts", style = Type.small, color = ink.soft, maxLines = 1)
                    }
                }
                if (blocks.isEmpty()) Text("No blocks of your own yet. Start one below.", style = Type.aside, color = ink.soft)
                @Composable fun row(s: com.phenomemental.pocketbeach.bsp.BlockSummary, filled: Set<Int>) = Row(
                    Modifier.fillMaxWidth().clickable { onPick(s.name) }.padding(vertical = 7.dp).testTag("your-block:${s.name}"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    NineDots(filled)
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = Type.body, color = ink.ink)
                        s.opening?.let { Text(Words.quoted(it, 80), style = Type.small, color = ink.soft, maxLines = 1) }
                    }
                }
                // Sundial 0.13.20: by his roster once he has one, group by group, every block of his; until then, as it was.
                val l = listing
                if (l != null && l.view.stands) RosterGroups(l, search) { s -> row(s, dots[s.name].orEmpty()) }
                else for ((s, filled) in blocks.filter { search.isBlank() || it.first.name.contains(search.trim(), ignoreCase = true) || it.first.opening?.contains(search.trim(), ignoreCase = true) == true }) row(s, filled)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TextLink("New block \u203a", onNew, tag = "your-blocks-new")
                TextLink("Copy a block from the beach \u203a", onBeach, tag = "your-blocks-beach")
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
