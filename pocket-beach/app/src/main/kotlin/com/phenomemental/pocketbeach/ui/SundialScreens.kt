package com.phenomemental.pocketbeach.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextAlign
import com.phenomemental.pocketbeach.bsp.Telling
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.phenomemental.pocketbeach.bsp.Cook
import com.phenomemental.pocketbeach.bsp.Days
import com.phenomemental.pocketbeach.bsp.Engine
import com.phenomemental.pocketbeach.bsp.DialMath
import com.phenomemental.pocketbeach.bsp.Hatch
import com.phenomemental.pocketbeach.bsp.JsObj
import com.phenomemental.pocketbeach.bsp.Keep
import com.phenomemental.pocketbeach.bsp.Mark
import com.phenomemental.pocketbeach.bsp.PoolPost
import com.phenomemental.pocketbeach.bsp.Posted
import com.phenomemental.pocketbeach.bsp.Region
import com.phenomemental.pocketbeach.bsp.collectUnderscore
import com.phenomemental.pocketbeach.bsp.parseJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Sundial 0.10 (spine:pocket-beach 1.1111787197): Sundial's own pages, native.
 * The three lines at the top of every screen open Your places, in Sundial's
 * own form (a name with its line beneath, as drawPlaces makes them); Your
 * days, the strandline and, held, where they have come to rest; Your room, a
 * box and Post; Your hand; Your recipes. And the keep card Keep today sets
 * out on the dial.
 */

private val DAY_SAID = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK)

/** Go to [screen] from Your places: Today and Your pocket are the two at the foot of every way back. */
fun Nav.toPlace(screen: Screen) {
    while (stack.size > 1) stack.removeAt(stack.lastIndex)
    when (screen) {
        Screen.Shore -> {}
        Screen.Ask -> go(Screen.Ask)
        else -> { go(Screen.Ask); go(screen) }
    }
}

/**
 * Your places: Sundial's menu. Sundial 0.13.17 (agreed with Matthew on 3 December, "a lack of design cohesion"): three groups,
 * Write (Today, To do, Your days), Talk (Talk with Gemma, Your conversations, Your room) and Blocks (Your portfolio, Engine
 * blocks); then Settings and About; the workings quietly at the foot.
 */
@Composable
fun PlacesSheet(model: Model, nav: Nav, close: () -> Unit) {
    val ink = LocalInk.current
    val app = model.app
    fun item(at: String, fallback: String) = Words.sundial(app, "3.$at", fallback).split(" — ", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
    class Place(val words: Pair<String, String>, val tag: String, val go: () -> Unit)
    val groups = listOf(
        Words.sundial(app, "3.1", "Write") to listOf(
            Place(item("1.1", "Today — the sundial, and the page you write into"), "places-today") { nav.toPlace(Screen.Ask) },
            Place(item("1.2", "To do — what you mean to do, in piles from within hours to this decade"), "places-hand") { nav.toPlace(Screen.Hand) },
            Place(item("1.3", "Your days — every day you have written, the newest first"), "places-days") { nav.toPlace(Screen.Days) },
        ),
        Words.sundial(app, "3.2", "Talk") to listOf(
            Place(item("2.1", "Talk with Gemma — your companion, on this phone"), "places-talk") { app.asking.chooseMode(Asking.Mode.TALK); nav.toPlace(Screen.Ask) },
            Place(item("2.2", "Your conversations — the talks you have had with her"), "places-talks") { nav.toPlace(Screen.Talks) },
            Place(item("2.3", "Your room — where people leave you a note"), "places-room") { nav.toPlace(Screen.Room) },
        ),
        Words.sundial(app, "3.3", "Blocks") to listOf(
            Place(item("3.1", "Your portfolio — your own blocks"), "menu-blocks") { nav.toPlace(Screen.Shore) },
            Place(item("3.2", "Engine blocks — what Sundial runs on: your kernel, cook, passport and shell"), "places-recipes") { nav.toPlace(Screen.Recipes) },
        ),
    )
    val more = listOf(
        Place(item("4.1", "Settings — her voice, where you are, your name and your room"), "menu-settings") { nav.go(Screen.Settings) },
        Place(item("4.2", "About — what this is, and who made it"), "menu-about") { nav.go(Screen.About) },
    )
    Column(Modifier.fillMaxSize().background(ink.paper).windowInsetsPadding(WindowInsets.safeDrawing).testTag("places")) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 18.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundMark("Close", close, tag = "places-close") { c -> drawNew(c) }
            Spacer(Modifier.weight(1f))
            Text("SUNDIAL", style = Type.label.copy(letterSpacing = 0.5.sp), color = ink.soft)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            groups.forEachIndexed { i, (label, places) ->
                if (i > 0) Rule()
                Label(label)
                for (p in places) PlaceRow(p.words.first, p.words.second, p.tag) { close(); p.go() }
            }
            Rule()
            for (p in more) PlaceRow(p.words.first, p.words.second, p.tag) { close(); p.go() }
            // The workings, quietly at the foot: the bench, and the workings shown (Sundial 0.13.11: saving the conversation is in it).
            Rule()
            Label("The workings")
            val asking = app.asking
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TextLink(if (asking.benchRunning) "See the bench" else "Bench", { close(); nav.go(Screen.Bench) }, tag = "open-bench")
                TextLink(if (app.showDetails) "Show the workings: on" else "Show the workings: off", { app.showDetails = !app.showDetails }, tag = "details")
            }
            // Sundial 0.10.1: the help line lives here and in About; beneath her reply only when his words show danger.
            Rule()
            HelpLine(model, tag = "places-help-line")
        }
    }
}

@Composable
private fun PlaceRow(name: String, line: String, tag: String, onClick: () -> Unit) {
    val ink = LocalInk.current
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 2.dp).testTag(tag)) {
        Text(name, style = Type.heading.copy(fontStyle = FontStyle.Italic, fontSize = 25.sp), color = ink.ink)
        if (line.isNotEmpty()) Text(line, style = Type.small, color = ink.soft)
    }
}

/**
 * His days kept, read from his now and his P6, up to the beach's today. Sundial 0.13.12: with the days he wrote only in other
 * blocks (from his history), so the dial and Your days count every day he wrote, wherever.
 */
fun keptDays(model: Model): List<Keep.KeptDay> {
    val app = model.app
    val h = Hatch.hatched(app.storage)
    val clock = app.storage.read(Days.NOW)?.let { runCatching { parseJson(it) }.getOrNull() }
    val p6 = h?.let { app.storage.read(Days.p6Of(it)) }?.let { runCatching { parseJson(it) }.getOrNull() }
    val today = Keep.dayOf(System.currentTimeMillis())
    val history = h?.let { app.storage.read(Hatch.historyOf(it)) }?.let { runCatching { parseJson(it) }.getOrNull() }
    return com.phenomemental.pocketbeach.bsp.Writing.withDaysElsewhere(Keep.days(clock, p6, today), history, today)
}

/**
 * Your days: the strandline, newest first. Sundial 0.13.14 (Matthew, 2 December: "there's still remnants of where my days fell
 * via the Your Days link. That doesn't belong now"): no "where your days have come to rest", P6's six places, any more.
 */
@Composable
fun DaysScreen(model: Model, nav: Nav) {
    val ink = LocalInk.current
    val days by produceState<List<Keep.KeptDay>>(emptyList(), model.version) { value = withContext(Dispatchers.IO) { runCatching { keptDays(model) }.getOrDefault(emptyList()) } }
    Page(onBack = { nav.back() }, top = { Text("Your days", style = Type.name, color = ink.ink) }) {
        Text(Words.sundial(model.app, "1.7", "{n} days", "n" to "${days.size}").let { if (days.size == 1) it.replace(" days", " day") else it }.uppercase(), style = Type.label, color = ink.soft, modifier = Modifier.testTag("days-count"))
        if (days.isEmpty()) Text(Words.sundial(model.app, "4.3", "No days written yet."), style = Type.aside, color = ink.soft)
        // Sundial 0.10.1: a tap opens the day's page, the same page its shell opens.
        for (d in days.asReversed()) StrandRow(d, false) { nav.go(Screen.Day(d.address)) }
    }
}

/** One day on the strandline: its shell in its colours, its date, its title, the times he spoke (sundial.html:3212-3254). */
@Composable
private fun StrandRow(d: Keep.KeptDay, open: Boolean, onClick: () -> Unit) {
    val ink = LocalInk.current
    val zone = ZoneId.systemDefault()
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).testTag("strand:${d.address}"), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Coil(d.places, Modifier.size(44.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text((d.date?.format(DAY_SAID) ?: d.address).uppercase(), style = Type.label, color = ink.soft)
            Text(d.title, style = Type.body.copy(fontStyle = FontStyle.Italic, fontSize = 22.sp), color = ink.ink)
            for (m in d.moments.take(if (open) 9 else 3)) {
                val time = m.atMs?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalTime().let { t -> "%02d:%02d".format(t.hour, t.minute) } } ?: ""
                Text("$time  ${Words.quoted(m.words, if (open) 2000 else 80)}", style = Type.small, color = ink.soft)
            }
            if (open) {
                d.text?.let { Text(it, style = Type.body, color = ink.ink, modifier = Modifier.padding(top = 6.dp)) }
                if (d.pieces.isNotEmpty()) Text(d.pieces.joinToString("\n") { (p, w) -> "${Mark.POOLS[p - 1].phrase}: $w" }, style = Type.small, color = ink.soft)
                if (d.places.isNotEmpty()) Text(Mark.placesWords(d.places).replaceFirstChar { it.uppercase() } + ".", style = Type.aside, color = ink.soft)
            }
        }
    }
}

/**
 * Sundial 0.10.1: a kept day as its page: its date, its shell, its title,
 * its lines, Tomorrow, and the places line. The same page from its shell in
 * the conversation and from Your days.
 */
@Composable
fun DayScreen(model: Model, nav: Nav, address: String) {
    val ink = LocalInk.current
    val day by produceState<Keep.KeptDay?>(null, model.version, address) {
        value = withContext(Dispatchers.IO) { runCatching { keptDays(model).firstOrNull { it.address == address } }.getOrNull() }
    }
    Page(onBack = { nav.back() }, top = { Text("Your day", style = Type.name, color = ink.ink) }) {
        val d = day
        if (d == null) {
            Text("This day isn't kept.", style = Type.aside, color = ink.soft, modifier = Modifier.testTag("day-page-none"))
            return@Page
        }
        val read = Mark.read(d.text.orEmpty())
        Column(Modifier.fillMaxWidth().testTag("day-page"), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text((d.date?.format(DAY_SAID) ?: d.address).uppercase(), style = Type.label, color = ink.soft)
            Coil(d.places, Modifier.size(96.dp))
            Text(Telling.unquoted(read.title.ifBlank { d.title }), style = Type.title.copy(fontStyle = FontStyle.Italic), color = ink.ink, textAlign = TextAlign.Center, modifier = Modifier.testTag("day-page-title"))
        }
        for (l in read.lines) Text(Telling.unquoted(l), style = Type.body, color = ink.ink, modifier = Modifier.testTag("day-page-line"))
        if (read.tomorrow.isNotBlank()) Text("Tomorrow: ${Telling.unquoted(read.tomorrow)}", style = Type.aside, color = ink.ink, modifier = Modifier.testTag("day-page-tomorrow"))
        Text(
            if (d.places.isEmpty()) Mark.OWN else Mark.placesWords(d.places).replaceFirstChar { it.uppercase() } + ".",
            style = Type.aside, color = ink.soft, modifier = Modifier.testTag("day-page-places"),
        )
    }
}

/** Sundial 0.10.1: a day just kept, in the conversation: its small shell, its title beneath; a tap opens its page. Nothing of the record is pasted in. */
@Composable
fun KeptShellView(model: Model, nav: Nav, shell: Asking.KeptShell) {
    val ink = LocalInk.current
    Column(
        Modifier.fillMaxWidth().clickable { nav.go(Screen.Day(shell.address)) }.padding(vertical = 6.dp).testTag("kept-shell")
            .semantics(mergeDescendants = true) { contentDescription = "Your day, kept: ${shell.title}. Open it." },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Coil(shell.places, Modifier.size(48.dp))
        Text(Telling.unquoted(shell.title), style = Type.body.copy(fontStyle = FontStyle.Italic), color = ink.ink, textAlign = TextAlign.Center, modifier = Modifier.testTag("kept-shell-title"))
    }
}

/** A day's shell, seen from above: a flat spiral in ink, the stretch of each place it touched banded in its hue (mark.js:943-976). */
@Composable
fun Coil(places: List<Int>, modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    val pts = remember { DialMath.coilPoints() }
    Canvas(modifier.semantics { contentDescription = if (places.isEmpty()) "a day" else "a day of " + Mark.placesSaid(places) }) {
        val s = size.minDimension / 64f
        val c = Offset(size.width / 2, size.height / 2)
        fun path(from: Double, to: Double): Path {
            val p = Path()
            var first = true
            for (q in pts) if (q.at >= from - 1e-9 && q.at <= to + 1e-9) {
                val o = Offset(c.x + q.x.toFloat() * s, c.y + q.y.toFloat() * s)
                if (first) { p.moveTo(o.x, o.y); first = false } else p.lineTo(o.x, o.y)
            }
            return p
        }
        for (b in DialMath.coilBands(places)) drawPath(path(b.from, b.to), Color(Mark.POOLS[b.n - 1].hue.toInt()), alpha = 0.55f, style = Stroke(5f * s, cap = StrokeCap.Round))
        drawPath(path(0.0, 1.0), ink.ink, style = Stroke(1.2f * s, cap = StrokeCap.Round))
        drawCircle(ink.crimson, radius = 1.6f * s, center = c)
    }
}

/** Your room: a box and Post; the notes sent from the phone; and what reaching the beach will add (spine:pocket-beach 1.111178719918). */
@Composable
fun RoomScreen(model: Model, nav: Nav) {
    val ink = LocalInk.current
    val app = model.app
    val scope = rememberCoroutineScope()
    val room by produceState<com.phenomemental.pocketbeach.bsp.Room?>(null, model.version) { value = withContext(Dispatchers.IO) { runCatching { PoolPost.room(app.storage) }.getOrNull() } }
    var words by rememberSaveable { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    var posting by remember { mutableStateOf(false) }
    Page(onBack = { nav.back() }, top = { Text("Your room", style = Type.name, color = ink.ink) }) {
        val r = room
        if (r == null) {
            Text(Words.sundial(app, "5.4", "Your room waits for your shell: once you have a name and a room, the box is here."), style = Type.body, color = ink.ink, modifier = Modifier.testTag("room-waits"))
        } else {
            Text("pool:${r.pool}, as ${r.author}", style = Type.small, color = ink.soft, modifier = Modifier.testTag("room-name"))
            PaperField(words, { words = it }, "A note to your room", modifier = Modifier.fillMaxWidth(), tag = "room-box")
            Action("Post", {
                val text = words.trim()
                if (text.isEmpty() || posting) return@Action
                posting = true
                scope.launch {
                    val posted = withContext(Dispatchers.IO) { runCatching { app.post(PoolPost.prepare(r.pool, text, r)) } }
                    posting = false
                    note = posted.fold({ p ->
                        when (p) {
                            is Posted.Landed -> {
                                app.notesSent.add(text, System.currentTimeMillis(), p.slot)
                                words = ""
                                Words.sundial(app, "5.2", "Posted to your room, entry {n}.", "n" to p.slot)
                            }
                            is Posted.Refused -> p.why
                            is Posted.Unreached -> "${p.why} It's kept, to post when you tap Post now on Your pocket."
                        }
                    }, { it.message ?: "The note couldn't be made ready." })
                }
            }, Modifier.fillMaxWidth(), enabled = words.isNotBlank() && !posting, strong = true, tag = "room-post")
            note?.let { Text(it, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("room-note")) }
            Text(Words.sundial(app, "5.1", "Write a note and tap Post."), style = Type.small, color = ink.soft)
            val sent = app.notesSent.all
            if (sent.isNotEmpty()) {
                Label(Words.sundial(app, "5.5", "Notes you have sent"))
                for (n in sent) Column(Modifier.testTag("sent-note")) {
                    Text(Words.quoted(n.words, 600), style = Type.body, color = ink.ink)
                    Text("${Words.at(n.atMs).replaceFirstChar { it.uppercase() }}, entry ${n.entry}", style = Type.small, color = ink.soft)
                }
            }
        }
        Rule()
        Text(Words.sundial(app, "5.3", "Soon, the notes others leave you will be here too, with a dot when one is new."), style = Type.aside, color = ink.soft)
    }
}

/**
 * To do (Your hand until Sundial 0.13.17; Matthew, 3 December: "my hand is important. It's a to do list. That's very useful.
 * Maybe call it that?"): what he means to do, from his ahead, pile by pile; and a box to add one himself, on the pile he picks.
 */
@Composable
fun HandScreen(model: Model, nav: Nav) {
    val ink = LocalInk.current
    val app = model.app
    val h = Hatch.hatched(model.app.storage)
    val scope = rememberCoroutineScope()
    // Each pile with its cards, by their place on his hand ("3.1"), so a card can be taken off by where it stands.
    // Sundial 0.10.4: a card in "within hours" or "today" from an earlier day shows its day, never as today's.
    val today = Keep.dayOf(System.currentTimeMillis())
    var stale by remember { mutableStateOf<Map<String, java.time.LocalDate>>(emptyMap()) }
    val piles by produceState<List<Pair<String, List<Pair<String, String>>>>>(emptyList(), model.version) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val a = h?.let { model.app.storage.read(Days.aheadOf(it)) }?.let { parseJson(it) as? JsObj } ?: return@runCatching emptyList()
                val hand = Days.handOf(a)
                stale = hand.keys.mapNotNull { at -> Days.staleDay(a, at, today)?.let { at to it } }.toMap()
                (1..9).mapNotNull { k ->
                    val pile = a["$k"] as? JsObj ?: return@mapNotNull null
                    val cards = hand.filterKeys { it.substringBefore('.') == "$k" }.toList()
                    if (cards.isEmpty()) null else (collectUnderscore(pile)?.replaceFirstChar { it.uppercase() } ?: "Pile $k") to cards
                }
            }.getOrDefault(emptyList())
        }
    }
    // Sundial 0.10.3 (spine:pocket-beach 1.111178719929): a card is taken off only on his own tap, asked once more; the app never takes one off for him.
    var asking by remember { mutableStateOf<String?>(null) }
    var taking by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    // Sundial 0.13.17: a card he adds himself, today's pile unless he picks another.
    var typed by rememberSaveable { mutableStateOf("") }
    var pile by rememberSaveable { mutableStateOf(2) }
    var adding by remember { mutableStateOf(false) }
    Page(onBack = { nav.back() }, top = { Text("To do", style = Type.name, color = ink.ink) }) {
        if (h != null) Column(Modifier.fillMaxWidth().testTag("todo-add-part"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PaperField(typed, { typed = it; note = null }, "Something you mean to do", singleLine = true, tag = "todo-words")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Days.PILES.forEachIndexed { i, p ->
                    val on = pile == i + 1
                    Text(
                        p, style = Type.small, color = if (on) ink.paper else ink.ink,
                        modifier = Modifier.background(if (on) ink.crimson else ink.paper, RoundedCornerShape(14.dp))
                            .border(1.dp, if (on) ink.crimson else ink.rule, RoundedCornerShape(14.dp))
                            .clickable { pile = i + 1 }.padding(horizontal = 10.dp, vertical = 6.dp).testTag("todo-pile:${i + 1}"),
                    )
                }
            }
            Action("Add it to ${Days.PILES[pile - 1]}", {
                val words = typed.trim()
                if (words.isNotEmpty() && !adding) {
                    adding = true
                    scope.launch {
                        val why = withContext(Dispatchers.IO) { runCatching { Days.addCard(h, pile, words, System.currentTimeMillis(), app.pages, app.storage) }.getOrElse { it.message ?: "it couldn't be added" } }
                        if (why == null) typed = ""
                        note = why?.let { "It wasn't added: $it." }
                        adding = false
                        model.changed()
                    }
                }
            }, Modifier.fillMaxWidth(), enabled = typed.isNotBlank() && !adding, strong = true, tag = "todo-add")
        }
        if (piles.isEmpty()) Text("Nothing to do yet. Add one above.", style = Type.aside, color = ink.soft, modifier = Modifier.testTag("todo-empty"))
        for ((pile, cards) in piles) {
            Label(pile)
            for ((at, c) in cards) {
                Column(Modifier.fillMaxWidth().testTag("hand-card-row:$at"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(c, style = Type.body, color = ink.ink, modifier = Modifier.testTag("hand-card"))
                    stale[at]?.let { d -> Text("from " + d.format(java.time.format.DateTimeFormatter.ofPattern(if (d.year == today.year) "EEEE d MMMM" else "EEEE d MMMM yyyy", java.util.Locale.UK)), style = Type.small, color = ink.soft, modifier = Modifier.testTag("hand-card-day:$at")) }
                    if (asking == at) {
                        Text(Words.sundial(app, "6.2", "Take this off your hand? Your history keeps a note that you did."), style = Type.small, color = ink.soft)
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Action(Words.sundial(app, "6.4", "Leave it"), { asking = null }, Modifier.weight(1f), tag = "hand-leave")
                            Action(Words.sundial(app, "6.3", "Take it off"), {
                                if (!taking && h != null) {
                                    taking = true
                                    scope.launch {
                                        val why = withContext(Dispatchers.IO) { runCatching { Days.takeOff(h, at, app.pages, app.storage) }.getOrElse { it.message ?: "it couldn't be taken off" } }
                                        note = why?.let { "It couldn't be taken off: $it." }
                                        asking = null
                                        taking = false
                                        model.changed()
                                    }
                                }
                            }, Modifier.weight(1f), strong = true, tag = "hand-take-off")
                        }
                    } else TextLink(Words.sundial(app, "6.1", "Take it off"), { asking = at; note = null }, style = Type.small, tag = "hand-off:$at")
                }
            }
        }
        note?.let { Text(it, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("hand-note")) }
        if (h != null) TextLink("Open it as a block", { nav.go(Screen.Page(Days.aheadOf(h))) }, tag = "hand-open")
    }
}

/**
 * Engine blocks (Your recipes until Sundial 0.13.17; Matthew, 3 December: "it's kernel, cook and recipes that we need to be clear
 * about what's being read", and "engine blocks for Kernel, Cook, recipes, passport, shell ... and for the others, my portfolio"):
 * whether his kernel and cook run as his; what each moment of Sundial runs, in plain words, with the recipe's steps; the sentences
 * a recipe can use; and his engine blocks, each with what it is for. The teaching blocks and the app's own are here too.
 */
@Composable
fun RecipesScreen(model: Model, nav: Nav) {
    val ink = LocalInk.current
    val app = model.app
    val h = Hatch.hatched(app.storage)
    val engine by produceState<Pair<Engine.Status, List<Engine.Moment>>?>(null, model.version) {
        value = withContext(Dispatchers.IO) { h?.let { runCatching { Engine.read(it, app.storage, app.procedures) }.getOrNull() } }
    }
    val shore by produceState<com.phenomemental.pocketbeach.bsp.ShoreView?>(null, model.version) { value = withContext(Dispatchers.IO) { runCatching { app.pages.shore() }.getOrNull() } }
    var sentences by rememberSaveable { mutableStateOf(false) }
    Page(onBack = { nav.back() }, top = { Text("Engine blocks", style = Type.name, color = ink.ink) }) {
        Text(
            "What Sundial runs on. Your kernel says what each moment runs; your cook holds the recipes, each step a sentence. Change a line, and Sundial does what it now says.",
            style = Type.body, color = ink.ink,
        )
        if (h == null) Text("They come with your shell.", style = Type.aside, color = ink.soft)
        engine?.let { (status, moments) ->
            Text((if (status.own) "✓ " else "✕ ") + status.said, style = Type.body, color = if (status.own) ink.ink else ink.crimson, modifier = Modifier.testTag("engine-status"))
            for (n in status.notes) Text(n, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("engine-note"))
            Label("What each moment runs")
            for (m in moments) Column(Modifier.fillMaxWidth().testTag("moment:${m.at}"), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(m.words, style = Type.body.copy(fontStyle = FontStyle.Italic), color = if (m.runs) ink.ink else ink.soft, modifier = Modifier.testTag("moment-words:${m.at}"))
                when {
                    !m.runs -> Text("Kernel ${m.at}, not used: ${m.why}", style = Type.small, color = ink.soft, modifier = Modifier.testTag("moment-unused:${m.at}"))
                    m.place != null && m.recipe != null -> {
                        val at = m.place.orEmpty().removePrefix("cook ")
                        TextLink("Kernel ${m.at} runs ${m.place}, ${m.recipe} ›", { nav.go(Screen.Page(Cook.cookOf(h!!), at)) }, tag = "moment-recipe:${m.at}")
                        // Sundial 0.13.22: each step numbered as his cook's page numbers it (6.31, not 6.3.1), so the number here is the one he finds there.
                        // Sundial 0.13.23 (the Engine Redesign page): each step opens his cook at that very line.
                        for (st in m.steps) Text("${pageAddress(st.at)}  ${st.sentence}", style = Type.small, color = ink.soft,
                            modifier = Modifier.fillMaxWidth().clickable { nav.go(Screen.Page(Cook.cookOf(h!!), pageAddress(st.at))) }.padding(vertical = 2.dp).testTag("moment-step:${pageAddress(st.at)}"))
                    }
                    m.place != null -> Text("Kernel ${m.at} runs ${m.place}.", style = Type.small, color = ink.soft)
                    else -> Text("Kernel ${m.at}: " + m.line.substringAfter(". ", m.line), style = Type.small, color = ink.soft)
                }
            }
            TextLink(if (sentences) "Hide the sentences a recipe can use" else "The sentences a recipe can use ›", { sentences = !sentences }, tag = "engine-sentences")
            if (sentences) for (x in Engine.SENTENCES) Column(Modifier.fillMaxWidth().testTag("engine-sentence"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(x.does, style = Type.small, color = ink.ink)
                Text(x.example, style = Type.small.copy(fontStyle = FontStyle.Italic), color = ink.soft)
            }
        }
        if (h != null) {
            Label("Your engine blocks")
            val named = listOf(Cook.kernelOf(h) to "recipes-kernel", Cook.cookOf(h) to "recipes-cook", Hatch.passportOf(h) to "engine-passport",
                Hatch.shellOf(h) to "engine-shell", Hatch.historyOf(h) to "engine-history", Hatch.stashOf(h) to "engine-stash", Days.p6Of(h) to "engine-p6")
            val mine = shore?.mine.orEmpty()
            val others = mine.filter { b -> Engine.isEngine(b.name, h) && named.none { it.first == b.name } }.map { it.name }
            Sheet {
                (named.filter { (n, _) -> app.pages.exists(n) } + others.map { it to "engine:$it" }).forEachIndexed { i, (n, tag) ->
                    if (i > 0) Rule()
                    Column(Modifier.fillMaxWidth().clickable { nav.go(Screen.Page(n)) }.padding(vertical = 10.dp).testTag(tag)) {
                        Text(n, style = Type.name, color = ink.ink)
                        Engine.purpose(n, h)?.let { Text(it, style = Type.aside, color = ink.soft) }
                    }
                }
            }
            TestRecipesPart(model, nav)
        }
        shore?.let { loaded ->
            Label("Teaching blocks, to read")
            Sheet {
                loaded.teaching.forEachIndexed { i, b ->
                    if (i > 0) Rule()
                    BlockRow(b) { nav.go(Screen.Block(Region.TEACHING, b.name, "")) }
                }
            }
            // 0.8: once he has hatched, the app's own blocks are in a region of their own, which she never sees; his to look at here.
            if (loaded.hidden.isNotEmpty()) {
                Label("The app's own, which she never sees")
                Sheet {
                    loaded.hidden.forEachIndexed { i, b ->
                        if (i > 0) Rule()
                        BlockRow(b) { nav.go(Screen.Block(Region.POCKET, b.name, "")) }
                    }
                }
            }
        }
    }
}

/**
 * Sundial 0.13.9, part A (the app alone): three small blocks that show your
 * blocks driving the app, your own kernel and cook untouched: a test kernel
 * listing five actions, a test cook of their recipes, and a test block they
 * read, walk and add to. Made on his yes; each opens in the editor.
 */
@Composable
private fun TestRecipesPart(model: Model, nav: Nav) {
    val ink = LocalInk.current
    val app = model.app
    var asking by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    val names = com.phenomemental.pocketbeach.bsp.TestRecipes.all().map { it.first }
    val standing = remember(model.version) { names.filter { app.pages.exists(it) } }
    // Sundial 0.13.10: test recipes made before part B lack its actions; brought up to date on his yes, his own changes kept.
    var updating by remember { mutableStateOf(false) }
    fun had(n: String) = runCatching { app.storage.read(n)?.let { com.phenomemental.pocketbeach.bsp.parseJson(it) as? com.phenomemental.pocketbeach.bsp.JsObj } }.getOrNull()
    val behind = remember(model.version) { if (standing.size == names.size) runCatching { com.phenomemental.pocketbeach.bsp.TestRecipes.upToDate(::had) }.getOrDefault(emptyList()) else emptyList() }
    Column(Modifier.fillMaxWidth().testTag("test-recipes"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Rule()
        Text("Test recipes", style = Type.heading, color = ink.ink)
        Text(
            "Three small blocks that show your blocks driving the app: a test kernel listing its actions, a test cook of the recipes they run, " +
                "and a test block for them to read, walk and add to. Your own kernel and cook aren't touched. The actions appear in Talk, beside the paperclip.",
            style = Type.small, color = ink.soft,
        )
        if (standing.size == names.size) {
            for (n in names) TextLink(n, { nav.go(Screen.Page(n)) }, style = Type.body, tag = "open-test:$n")
            if (behind.isNotEmpty() && !updating) Action("Bring the test recipes up to date", { updating = true; note = null }, Modifier.fillMaxWidth(), tag = "update-test-recipes")
            else if (behind.isNotEmpty()) {
                Text(
                    "Add what ${behind.joinToString(", ") { it.first }} ${if (behind.size == 1) "lacks" else "lack"} from this version of Sundial? Anything you've changed in them stays as you have it.",
                    style = Type.body, color = ink.ink, modifier = Modifier.testTag("update-test-said"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Action("Yes, bring them up to date", {
                        val problems = com.phenomemental.pocketbeach.bsp.TestRecipes.upToDate(::had).mapNotNull { (n, b) ->
                            runCatching { app.pages.carryOut(app.pages.planWhole(n, b)) }.fold({ if (it.ok) null else "$n: ${it.problem}" }, { "$n: ${it.message}" })
                        }
                        updating = false
                        note = if (problems.isEmpty()) "Brought up to date. The new actions are in Talk." else problems.joinToString("; ")
                        model.changed()
                    }, Modifier.weight(1f), strong = true, tag = "update-test-yes")
                    Action("Not now", { updating = false }, Modifier.weight(1f), tag = "update-test-not-now")
                }
            }
        } else if (!asking) Action("Make the test recipes", { asking = true; note = null }, Modifier.fillMaxWidth(), tag = "make-test-recipes")
        else {
            Text("Make ${names.filter { it !in standing }.joinToString(", ")} in your pocket? Nothing of yours changes.", style = Type.body, color = ink.ink, modifier = Modifier.testTag("make-test-said"))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Action("Yes, make them", {
                    val problems = com.phenomemental.pocketbeach.bsp.TestRecipes.all().filter { (n, _) -> !app.pages.exists(n) }.mapNotNull { (n, b) ->
                        runCatching { app.pages.carryOut(app.pages.planKeep(n, b)) }.fold({ if (it.ok) null else "$n: ${it.problem}" }, { "$n: ${it.message}" })
                    }
                    asking = false
                    note = if (problems.isEmpty()) "Made. Their actions are in Talk, beside the paperclip." else problems.joinToString("; ")
                    model.changed()
                }, Modifier.weight(1f), strong = true, tag = "make-test-yes")
                Action("Not now", { asking = false }, Modifier.weight(1f), tag = "make-test-not-now")
            }
        }
        note?.let { Text(it, style = Type.small, color = ink.soft, modifier = Modifier.testTag("make-test-note")) }
    }
}

/**
 * The keep card (spine:pocket-beach 1.1111787197, sundial.html:2309-2325): a
 * short title from his words, two to four lines in the second person, tomorrow
 * if he voiced one, the places as coloured dots he can tap off or on, his
 * moments kept whole, and his hand. Only Keep it writes it.
 */
@Composable
fun KeepCardView(
    model: Model,
    card: Days.DayCard,
    writing: Boolean,
    onPlace: (Int) -> Unit,
    onTick: (Int) -> Unit,
    onKeep: () -> Unit,
    onNotNow: () -> Unit,
    onPlaceMoment: (Int, Int) -> Unit = { _, _ -> },
) {
    val ink = LocalInk.current
    val app = model.app
    val today = Keep.dayOf(System.currentTimeMillis())
    Column(Modifier.fillMaxWidth().testTag("keep-card"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (card.yesterday) Text(Words.sundial(app, "2.5", "You spoke yesterday and didn't keep it."), style = Type.aside, color = ink.crimson, modifier = Modifier.testTag("keep-card-yesterday"))
        Text(((if (card.day == today) "Today, " else if (card.day == today.minusDays(1)) "Yesterday, " else "") + card.day.format(DAY_SAID)).uppercase(), style = Type.label, color = ink.soft)
        card.sheet?.let { s ->
            if (card.his == null) {
                Text(s.title, style = Type.title.copy(fontSize = 30.sp), color = ink.ink, modifier = Modifier.testTag("keep-title"))
                for (l in s.lines) Text(l, style = Type.body, color = ink.ink, modifier = Modifier.testTag("keep-line"))
                if (s.tomorrow.isNotBlank()) Text("Tomorrow: ${s.tomorrow}", style = Type.aside, color = ink.ink)
            }
        }
        card.his?.let { Text(Words.sundial(app, "2.4", "Today already holds your own words; Keep it adds your moments."), style = Type.aside, color = ink.soft, modifier = Modifier.testTag("keep-his")) }
        // Sundial 0.10.3 (spine:pocket-beach 1.111178719927): every moment with the places she marked for it; he taps only to change one.
        // The day's places are all of theirs, and the places line, last in the day's line, says them; with none, there is no places line.
        if (card.his == null && card.sheet != null) {
            if (card.moments.isNotEmpty()) {
                Text(Words.sundial(app, "2.9", "She's marked where each moment sits. Tap a colour only to change it."), style = Type.small, color = ink.soft, modifier = Modifier.testTag("keep-marked"))
                card.moments.forEachIndexed { i, m ->
                    Column(Modifier.fillMaxWidth().testTag("keep-moment:$i"), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(com.phenomemental.pocketbeach.bsp.Cook.shortly(m.words), style = Type.body, color = ink.ink, modifier = Modifier.testTag("keep-moment-words:$i"))
                        PlaceDots(m.places, writing, tag = "keep-moment-place:$i:") { n -> onPlaceMoment(i, n) }
                    }
                }
            } else {
                PlaceDots(card.places, writing, tag = "keep-place:") { n -> onPlace(n) }
                Text(Words.sundial(app, "2.7", "Tap a colour to take it off, or on."), style = Type.small, color = ink.soft)
            }
            Text(
                if (card.places.isEmpty()) "No place is marked, so the day's line ends with no places line."
                else Mark.placesWords(card.places).replaceFirstChar { it.uppercase() } + ".",
                style = Type.aside, color = ink.soft, modifier = Modifier.testTag("keep-places"),
            )
        }
        if (card.moments.isNotEmpty()) Text(
            "${if (card.moments.size == 1) "One moment" else "${Words.number(card.moments.size).replaceFirstChar { it.uppercase() }} moments"} in your own words, each kept at its minute.",
            style = Type.small, color = ink.soft, modifier = Modifier.testTag("keep-moments"),
        )
        if (card.lines.isNotEmpty()) {
            Label("Your hand, and what's booked")
            card.lines.forEachIndexed { i, l ->
                Row(Modifier.fillMaxWidth().testTag("day-line"), verticalAlignment = Alignment.Top) {
                    Checkbox(checked = l.ticked, onCheckedChange = { onTick(i) }, enabled = !writing && !l.already, colors = CheckboxDefaults.colors(checkedColor = ink.crimson, uncheckedColor = ink.soft), modifier = Modifier.testTag("day-tick:$i"))
                    Column(Modifier.weight(1f).padding(top = 10.dp, start = 4.dp)) {
                        Text(Telling.unquoted(l.words), style = Type.body, color = if (l.ticked) ink.ink else ink.soft, modifier = Modifier.testTag("day-words:$i"))
                        // Sundial 0.10.3: a card on his hand already is said so, and skipped; never a failure.
                        if (l.already) Text(Words.sundial(app, "6.5", "already on your hand").replaceFirstChar { it.uppercase() } + ", so it isn't written again.", style = Type.small, color = ink.soft, modifier = Modifier.testTag("day-already:$i"))
                        else Text(Days.name(l.where), style = Type.small, color = ink.soft)
                    }
                }
            }
        }
        Text(Words.sundial(app, "2.8", "Nothing is kept until you tap Keep it."), style = Type.small, color = ink.soft)
        if (writing) Text("Keeping your day…", style = Type.aside, color = ink.soft)
        else Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Action(Words.sundial(app, "2.3", "Not now"), onNotNow, Modifier.weight(1f), tag = "day-not-now")
            Action(Words.sundial(app, "2.2", "Keep it"), onKeep, Modifier.weight(1f), strong = true, tag = "day-yes")
        }
    }
}

/** The six places as coloured dots, [on] filled; a tap of one ([onTap]) turns it off or on. */
@Composable
private fun PlaceDots(on: List<Int>, writing: Boolean, tag: String, onTap: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        for (n in Mark.P6) {
            val lit = n in on
            val hue = Color(Mark.POOLS[n - 1].hue.toInt())
            Box(
                Modifier.size(30.dp).clickable(enabled = !writing) { onTap(n) }.testTag("$tag$n")
                    .semantics { contentDescription = Mark.POOLS[n - 1].phrase + if (lit) ", on" else ", off" },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(16.dp).then(if (lit) Modifier.background(hue, CircleShape) else Modifier.border(1.5.dp, hue.copy(alpha = 0.6f), CircleShape)))
            }
        }
    }
}

/** Sundial's small heart, as on Keep today and the mark (sundial.html:2321): ring and line stroked in ink, the crimson centre. */
@Composable
fun SmallHeart(modifier: Modifier = Modifier, ink: Color = LocalInk.current.ink, crimson: Color = LocalInk.current.crimson) {
    val ring = remember { androidx.compose.ui.graphics.vector.PathParser().parsePathString(Heart.SMALL_RING).toPath() }
    val line = remember { androidx.compose.ui.graphics.vector.PathParser().parsePathString(Heart.SMALL_LINE).toPath() }
    Canvas(modifier) {
        val s = minOf(size.width / 390f, size.height / 325f)
        val ox = (size.width - 390f * s) / 2f
        val oy = (size.height - 325f * s) / 2f - 10f * s
        drawContext.transform.translate(ox, oy)
        drawContext.transform.scale(s, s, Offset.Zero)
        drawPath(ring, ink, style = Stroke(24f, cap = StrokeCap.Round))
        drawPath(line, ink, style = Stroke(16f, cap = StrokeCap.Round))
        drawContext.transform.rotate(Heart.CENTRE_TURN, Offset(Heart.CENTRE_X, Heart.CENTRE_Y))
        drawOval(crimson, topLeft = Offset(Heart.CENTRE_X - Heart.CENTRE_RX, Heart.CENTRE_Y - Heart.CENTRE_RY), size = androidx.compose.ui.geometry.Size(2 * Heart.CENTRE_RX, 2 * Heart.CENTRE_RY))
    }
}

/** Sundial's mark (spine:pocket-beach 1.1111787191, 1.111178719913): the small heart with nine ink stones round it, on paper. */
@Composable
fun SundialMark(modifier: Modifier = Modifier) {
    val ink = LocalInk.current
    val w = listOf(4.4f, 3.8f, 5.0f, 4.1f, 3.6f, 4.7f, 3.9f, 4.5f, 4.2f)
    val h = listOf(3.2f, 2.9f, 3.6f, 3.0f, 2.8f, 3.4f, 3.1f, 3.5f, 2.95f)
    Box(modifier.background(Color(0xFFEEE7D5), androidx.compose.foundation.shape.RoundedCornerShape(22)), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val u = size.minDimension / 108f
            val c = Offset(54 * u, 54 * u)
            for (k in 0 until 9) {
                val th = Math.toRadians(-90.0 + 40 * k)
                val at = Offset(c.x + 29.5f * u * Math.cos(th).toFloat(), c.y + 29.5f * u * Math.sin(th).toFloat())
                drawContext.canvas.save()
                drawContext.transform.rotate((Math.toDegrees(th) + 90).toFloat(), at)
                drawOval(Color(0xFF1D1A17), topLeft = Offset(at.x - w[k] * 1.15f / 2 * u, at.y - h[k] * 1.15f / 2 * u), size = androidx.compose.ui.geometry.Size(w[k] * 1.15f * u, h[k] * 1.15f * u))
                drawContext.canvas.restore()
            }
        }
        SmallHeart(Modifier.fillMaxSize(0.38f), ink = Color(0xFF1D1A17), crimson = Color(0xFFC21D4E))
    }
}

/** A place written step by step ("6.3.1") as a block's page writes it, one point after the first step ("6.31"); unchanged when a step isn't one digit. */
fun pageAddress(at: String): String {
    val parts = at.split('.')
    if (parts.size < 3 || parts.any { it.length != 1 || !it[0].isDigit() }) return at
    return parts[0] + "." + parts.drop(1).joinToString("")
}
