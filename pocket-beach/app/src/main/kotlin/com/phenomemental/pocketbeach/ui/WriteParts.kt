package com.phenomemental.pocketbeach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.phenomemental.pocketbeach.bsp.Days
import com.phenomemental.pocketbeach.bsp.Hatch
import com.phenomemental.pocketbeach.bsp.Keep
import com.phenomemental.pocketbeach.bsp.Pointing
import com.phenomemental.pocketbeach.bsp.Region
import com.phenomemental.pocketbeach.bsp.Writing
import com.phenomemental.pocketbeach.bsp.parseJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * Sundial 0.13.12, Write (agreed with Matthew on 2 December): talk with Gemma,
 * or write into his blocks. What he writes is kept whole, where he chooses;
 * the screen follows the chip: in Write, the page he writes into; in Talk,
 * the conversation.
 */

/** A speech bubble with a plus: a new conversation with her, never a new page. */
fun DrawScope.drawNewTalk(color: Color) {
    val w = size.width
    val h = size.height
    val bubble = Path().apply {
        moveTo(w * 0.18f, h * 0.16f)
        lineTo(w * 0.82f, h * 0.16f)
        quadraticTo(w * 0.94f, h * 0.16f, w * 0.94f, h * 0.28f)
        lineTo(w * 0.94f, h * 0.62f)
        quadraticTo(w * 0.94f, h * 0.74f, w * 0.82f, h * 0.74f)
        lineTo(w * 0.46f, h * 0.74f)
        lineTo(w * 0.26f, h * 0.92f)
        lineTo(w * 0.26f, h * 0.74f)
        lineTo(w * 0.18f, h * 0.74f)
        quadraticTo(w * 0.06f, h * 0.74f, w * 0.06f, h * 0.62f)
        lineTo(w * 0.06f, h * 0.28f)
        quadraticTo(w * 0.06f, h * 0.16f, w * 0.18f, h * 0.16f)
        close()
    }
    drawPath(bubble, color, style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawLine(color, Offset(w * 0.5f, h * 0.31f), Offset(w * 0.5f, h * 0.59f), strokeWidth = 1.7.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, Offset(w * 0.36f, h * 0.45f), Offset(w * 0.64f, h * 0.45f), strokeWidth = 1.7.dp.toPx(), cap = StrokeCap.Round)
}

/** The chip's words: where his words go now. */
fun whereSaid(asking: Asking): Pair<String, String> = when (asking.mode) {
    Asking.Mode.TALK -> "Talk" to "Gemma"
    Asking.Mode.WRITE -> "Write" to when (val i = asking.into) {
        Writing.Into.Today -> "Today"
        is Writing.Into.Block -> i.said
        is Writing.Into.New -> "new: ${i.name}"
    }
}

/**
 * The page he writes into, in Write: today's page (each entry whole, at its minute), the place in the block he carries on
 * (its lines, his last at the foot), or the new block his writing will open.
 */
@Composable
fun WritePage(model: Model, nav: Nav) {
    val ink = LocalInk.current
    val app = model.app
    val asking = app.asking
    val into = asking.into
    val today = Keep.dayOf(System.currentTimeMillis())
    val entries by produceState<List<Pair<String, String>>>(emptyList(), model.version, into, today) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                when (into) {
                    Writing.Into.Today -> {
                        val clock = app.storage.read(Days.NOW)?.let { parseJson(it) }
                        val time = java.time.format.DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.UK)
                        Keep.days(clock, null, today).lastOrNull { it.date == today }?.moments.orEmpty()
                            .map { k -> (k.atMs?.let { time.format(java.time.Instant.ofEpochMilli(it).atZone(java.time.ZoneId.systemDefault())) } ?: "") to k.words }
                    }
                    is Writing.Into.Block -> app.pages.position(Region.POCKET, into.name, into.address)?.lines.orEmpty().map { l -> l.address to (l.text ?: "") }
                    is Writing.Into.New -> emptyList()
                }
            }.getOrDefault(emptyList())
        }
    }
    Column(Modifier.fillMaxWidth().testTag("write-page"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            when (into) {
                Writing.Into.Today -> "TODAY'S PAGE"
                is Writing.Into.Block -> "CARRYING ON"
                is Writing.Into.New -> "A NEW BLOCK"
            },
            style = Type.label, color = ink.soft,
        )
        Text(
            when (into) {
                Writing.Into.Today -> today.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.UK))
                is Writing.Into.Block -> into.said
                is Writing.Into.New -> into.name
            },
            style = Type.name, color = ink.ink, modifier = Modifier.testTag("write-into-said"),
        )
        Rule()
        if (entries.isEmpty()) Text(
            when (into) {
                Writing.Into.Today -> "Nothing written today yet. What you write is kept whole, at its minute."
                is Writing.Into.Block -> "Nothing beneath it yet. What you write goes beneath it, whole."
                is Writing.Into.New -> "What you write becomes its opening line."
            },
            style = Type.aside, color = ink.soft, modifier = Modifier.testTag("write-page-empty"),
        )
        for ((at, words) in entries) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(at, style = Type.small, color = ink.soft, modifier = Modifier.width(48.dp).padding(top = 3.dp))
            Text(words, style = Type.body, color = ink.ink, modifier = Modifier.weight(1f).testTag("write-entry"))
        }
        asking.writeNote?.let { Text(it, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("write-note")) }
        // Sundial 0.13.15: what his WRITE recipe said, in the app's own voice, never hers.
        asking.writeSaid?.let { Text(it, style = Type.aside, color = ink.soft, modifier = Modifier.testTag("write-said")) }
        // Sundial 0.13.17 (Matthew, 3 December: be clear about what's being read): the recipe his writing just ran, a tap from here.
        val h = Hatch.hatched(app.storage)
        asking.wroteVia?.let { (place, name) ->
            if (h != null) TextLink("via your recipe $name ›", { nav.go(Screen.Block(Region.POCKET, com.phenomemental.pocketbeach.bsp.Cook.cookOf(h), place)) }, style = Type.small, tag = "write-via")
        }
    }
}

/**
 * Where his words go, from the chip: talk with Gemma; or write into today's page, a block he carries on (those he wrote in last
 * first, or a place in one), or a new block he names. The app never guesses where writing belongs: it asks, and offers the latest.
 */
@Composable
fun WhereSheet(model: Model, onDone: () -> Unit) {
    val ink = LocalInk.current
    val app = model.app
    val asking = app.asking
    var all by remember { mutableStateOf(false) }
    var placeIn by remember { mutableStateOf<String?>(null) }
    var at by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    val recent by produceState(emptyList<String>(), model.version) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val h = Hatch.hatched(app.storage)
                val history = h?.let { app.storage.read(Hatch.historyOf(it)) }?.let { parseJson(it) }
                Writing.recent(history) { app.pages.exists(it) }.take(5)
            }.getOrDefault(emptyList())
        }
    }
    val blocks by produceState(emptyList<com.phenomemental.pocketbeach.bsp.BlockSummary>(), model.version) {
        value = withContext(Dispatchers.IO) { runCatching { app.pages.shore().mine }.getOrDefault(emptyList()) }
    }
    val places by produceState<List<com.phenomemental.pocketbeach.bsp.Line>?>(null, placeIn, at, model.version) {
        value = placeIn?.let { b -> withContext(Dispatchers.IO) { runCatching { Pointing.places(app.pages, b, at) }.getOrNull() } }
    }
    fun pick(i: Writing.Into) { asking.chooseInto(i); onDone() }
    Dialog(onDismissRequest = onDone) {
        Column(
            Modifier.fillMaxWidth().background(ink.paper, RoundedCornerShape(16.dp)).padding(18.dp).testTag("where-sheet"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val b = placeIn
            if (b != null) {
                // A place in a block he carries on, as the point sheet opens one.
                Text("Where in $b", style = Type.heading, color = ink.ink)
                Action(if (at.isEmpty()) "Beneath its opening line" else "Beneath $at", { pick(Writing.Into.Block(b, at)) }, Modifier.fillMaxWidth(), strong = true, tag = "where-here")
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (l in places.orEmpty()) Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { pick(Writing.Into.Block(b, l.address)) }.testTag("where-place:${l.address}")) {
                            Text(l.address, style = Type.small, color = ink.soft)
                            Text(l.text?.let { Words.quoted(it, 90) } ?: "(nothing written here)", style = Type.body, color = ink.ink)
                        }
                        if (l.beneath > 0) TextLink("${l.beneath} beneath ›", { at = l.address }, tag = "where-deeper:${l.address}")
                    }
                }
                TextLink(if (at.isEmpty()) "Back" else "Back up", { if (at.isEmpty()) placeIn = null else at = at.dropLast(1).trimEnd('.') }, tag = "where-back")
                return@Column
            }
            Text("Where your words go", style = Type.heading, color = ink.ink)
            Label("Talk")
            Column(Modifier.fillMaxWidth().clickable { asking.chooseMode(Asking.Mode.TALK); onDone() }.padding(vertical = 4.dp).testTag("where-talk")) {
                Text("Talk with Gemma", style = Type.body, color = ink.ink)
                Text("to her, kept in your conversation", style = Type.small, color = ink.soft)
            }
            Rule()
            Label("Write · kept whole, at its minute")
            Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Column(Modifier.fillMaxWidth().clickable { pick(Writing.Into.Today) }.padding(vertical = 4.dp).testTag("where-today")) {
                    Text("Today's page", style = Type.body, color = ink.ink)
                    Text(Keep.dayOf(System.currentTimeMillis()).format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.UK)), style = Type.small, color = ink.soft)
                }
                val listed = if (all) blocks.map { it.name } else recent
                if (listed.isNotEmpty()) Label(if (all) "Carry on · all your blocks" else "Carry on · last written first")
                for (n in listed) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(n, style = Type.body, color = ink.ink, modifier = Modifier.weight(1f).clickable { pick(Writing.Into.Block(n)) }.padding(vertical = 6.dp).testTag("where-carry:$n"))
                    TextLink("a place in it ›", { placeIn = n; at = "" }, tag = "where-place-in:$n")
                }
                if (!all) TextLink("All your blocks", { all = true }, tag = "where-all")
                Rule()
                Label("Start a new block")
                PaperField(newName, { newName = it }, "Name it", singleLine = true, tag = "where-new-name")
                Text("What you write becomes its opening line.", style = Type.small, color = ink.soft)
                Action("Start it", { pick(Writing.Into.New(newName.trim())) }, Modifier.fillMaxWidth(), enabled = newName.isNotBlank() && blocks.none { it.name == newName.trim() }, tag = "where-new")
            }
            TextLink("Not now", onDone, tag = "where-not-now")
        }
    }
}
