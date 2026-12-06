package com.phenomemental.pocketbeach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.phenomemental.pocketbeach.bsp.BlockDial
import com.phenomemental.pocketbeach.bsp.BlockHealth
import com.phenomemental.pocketbeach.bsp.Clock
import com.phenomemental.pocketbeach.bsp.OutlineLine
import com.phenomemental.pocketbeach.bsp.Plan
import com.phenomemental.pocketbeach.bsp.Pointing
import com.phenomemental.pocketbeach.bsp.Region
import com.phenomemental.pocketbeach.bsp.Seen
import com.phenomemental.pocketbeach.bsp.Writing
import com.phenomemental.pocketbeach.bsp.parseIsoMs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Sundial 0.13.19, the block page (agreed with Matthew on 4 December: "I wanted to open a block to write. Like a word editor"):
 * one of his blocks as one page, in place of the editor, the walk place by place and the Change / Add beneath screen. Its text
 * by depth, each line with its place and the time it arrived; a crimson bar on the line he writes from; a box at the foot that
 * keeps what he sends as one line, whole, beneath that line or beside it, through his kernel's WRITE as the dial's box does.
 * The app never splits his writing (sunstone 8.5, well-formed 2.2). Changing a line's words is kept on Keep; moving or removing
 * one asks Yes, as those change the block's shape or lose words. Health, Sundial's half, with its reasons; On the dial; and,
 * under ⋯, the bsp walker and Talk about this. Every write carries the block as he saw it (0.11's guard).
 */

/** What the line he stands on is doing: shown, its words being changed, or waiting for where to move it. */
private enum class PageDoing { NOTHING, WORDS, MOVE }

/** A change set out for his yes: the plan, and what it does in plain words. */
private class PageSetOut(val plan: Plan, val said: String)

private val DAY_SHORT = DateTimeFormatter.ofPattern("d MMM", Locale.UK)
private val PAGE_HM = DateTimeFormatter.ofPattern("HH:mm")

/** When a line arrived, short: its time today, else its day. */
private fun arrived(stamp: String?): String? {
    val ms = stamp?.let(::parseIsoMs) ?: return null
    val at = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    return if (at.toLocalDate() == java.time.LocalDate.now()) at.toLocalTime().format(PAGE_HM) else at.toLocalDate().format(DAY_SHORT)
}

@Composable
fun BlockPage(model: Model, nav: Nav, screen: Screen.Page) {
    val ink = LocalInk.current
    val app = model.app
    val pages = model.pages
    val name = screen.name
    val scope = rememberCoroutineScope()
    var reload by remember { mutableIntStateOf(0) }
    // The block as he sees it, its floor, and its stored text then, carried with every write he makes from here.
    val loaded by produceState<Triple<List<OutlineLine>, Seen, Int>?>(null, name, model.version, reload) {
        value = withContext(Dispatchers.IO) {
            runCatching { pages.position(Region.POCKET, name)?.let { top -> pages.outline(Region.POCKET, name)?.let { Triple(it, pages.seen(name), top.floor) } } }.getOrNull()
        }
    }
    // A clock (his now, his days) is walked a day at a time, as before.
    val clock by produceState<Boolean?>(null, name) {
        value = withContext(Dispatchers.IO) { runCatching { pages.position(Region.POCKET, name)?.let { Clock.isClock(name, it.floor, it.text) } == true }.getOrDefault(false) }
    }
    LaunchedEffect(clock) { if (clock == true) nav.replace(Screen.Block(Region.POCKET, name, "")) }
    val health by produceState<BlockHealth.Report?>(null, name, model.version, reload) {
        value = withContext(Dispatchers.IO) { runCatching { pages.health(name) }.getOrNull() }
    }

    // The line he writes from (its bar), beneath it or beside it; the line whose actions are open.
    var mark by rememberSaveable(name) { mutableStateOf(screen.address) }
    var beside by rememberSaveable(name) { mutableStateOf(false) }
    var selected by rememberSaveable(name) { mutableStateOf(screen.address.takeIf { it.isNotEmpty() }) }
    // Sundial 0.13.22 (Matthew, 6 December: Engine blocks' "Kernel 5 runs cook 6.3, GREET" opened his cook at its top, and he
    // had to scroll the whole cook to find 6.3): a page opened at a place opens with that place at the top of the screen, once.
    val openedAt = remember(name, screen.address) { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    var broughtToView by rememberSaveable(name, screen.address) { mutableStateOf(screen.address.isEmpty()) }
    val screenHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    val density = androidx.compose.ui.platform.LocalDensity.current
    // The margin as wide as the longest address on the page, so an address is never broken across two lines (6.3221 was shown as
    // "6.322" above "1").
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    var doing by remember { mutableStateOf(PageDoing.NOTHING) }
    var words by remember { mutableStateOf("") }
    var setOut by remember { mutableStateOf<PageSetOut?>(null) }
    // The block as it stood when he began a change (its words, a move, a removal): the change is carried with that, so a block
    // changed meanwhile by another hand (his laptop, through his folder) is never written over; the page shows it fresh instead.
    var seenAt by remember { mutableStateOf<Seen?>(null) }
    // The place with no line of its own whose words he is writing (a summary owed), if any.
    var unplaced by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var healthOpen by rememberSaveable(name) { mutableStateOf(false) }
    var draft by rememberSaveable(name) { mutableStateOf("") }
    var confirmFold by remember { mutableStateOf(false) }
    var more by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    // Spoken words join what is in the box, as beneath the dial.
    val voice = rememberVoice { heard -> draft = if (draft.isBlank()) heard else draft.trimEnd() + " " + heard }
    // The whole block as a file, where he picks, to keep or attach (a share copied from the menu came through cut short: 0.4.1's bench).
    val saveTo = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val text = app.storage.read(name) ?: error("it isn't there any more")
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                }
            }
            outcome.onSuccess { model.say(screen, "Saved $name as a file, whole.") }
                .onFailure { model.say(screen, "$name wasn't saved: ${it.message ?: "the file couldn't be written"}.") }
        }
    }
    // Where what he sends goes: beneath the line he stands on, or beside it (beneath the line above); "" the opening.
    val target by produceState<String?>(null, mark, beside, model.version, reload) {
        value = withContext(Dispatchers.IO) { runCatching { if (beside && mark.isNotEmpty()) pages.parentOf(name, mark) else mark }.getOrNull() }
    }
    val room by produceState<BlockHealth.Room?>(null, target, model.version, reload) {
        value = target?.let { t -> withContext(Dispatchers.IO) { runCatching { pages.room(name, t) }.getOrNull() } }
    }

    /** Carry out [plan] with the block as he saw it; held, the block is shown again as it now stands. */
    fun carry(plan: Plan, seen: Seen, done: String) {
        scope.launch {
            val d = withContext(Dispatchers.IO) { runCatching { pages.carryOut(plan, seen) }.getOrNull() }
            note = when {
                d == null -> "Nothing was written: the block couldn't be read."
                d.ok -> done
                d.held -> "The block changed while it was open here, so nothing was written. It's shown as it stands now."
                else -> "Nothing was written: ${d.problem ?: "the write didn't land as shown"}."
            }
            if (d?.ok == true) model.changed() else reload++
            doing = PageDoing.NOTHING
            setOut = null
            seenAt = null
        }
    }

    fun quoted(text: String?) = text?.let { Words.quoted(it, 60) } ?: "an empty place"

    /** What he wrote, sent: kept whole where the box says, through his WRITE, the bar then on what he wrote. */
    fun send(confirmed: Boolean = false) {
        val t = target ?: return
        val r = room
        if (r != null && r.landsAt == null && !r.folds) { note = "That place is full. Tap one of its lines to write beneath it."; return }
        if (r?.folds == true && !confirmed) { confirmFold = true; return }
        confirmFold = false
        app.asking.writeAt(Writing.Into.Block(name, t), draft) { wrote, said ->
            if (wrote.ok) {
                draft = ""
                wrote.address?.let { mark = it }
                selected = null
                note = "Kept, whole, at ${wrote.address ?: "its place"}." + (said?.let { " $it" } ?: "")
            } else note = "Not written: ${wrote.problem}." + (said?.let { " $it" } ?: "")
        }
    }

    val floor = loaded?.third ?: 1
    val marksAt = health?.marks.orEmpty().groupBy { if (it.path.isEmpty()) "" else BlockDial.addressOf(it.path, floor) }
    val whereSaid = when {
        mark.isEmpty() -> "Beneath its opening line"
        beside -> "Beside $mark"
        else -> "Beneath $mark"
    }

    Page(
        onBack = { nav.back() },
        top = { Text(name, style = Type.name, color = ink.ink, maxLines = 1, modifier = Modifier.testTag("page-name")) },
        bottom = {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                room?.let { r ->
                    Text(
                        when {
                            r.landsAt != null && (target?.isNotEmpty() == true || floor == 1) -> "${r.used} of 9 places used there; your line lands at ${r.landsAt}."
                            r.landsAt != null -> "Your line lands at ${r.landsAt}, the next free place."
                            r.folds -> "The opening is full: your next line folds the block one level deeper."
                            else -> "That place is full. Tap one of its lines to write beneath it."
                        },
                        style = Type.small, color = if (r.landsAt == null && !r.folds) ink.crimson else ink.soft, modifier = Modifier.testTag("page-room"),
                    )
                }
                if (confirmFold) Column(Modifier.fillMaxWidth().testTag("page-fold"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Your line would fold the block: its nine lines go into its centre, one level deeper, as pscale does, and a summary of them falls due. Write it?",
                        style = Type.body, color = ink.ink,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Action("Yes, write it", { send(confirmed = true) }, Modifier.weight(1f), strong = true, tag = "page-fold-yes")
                        Action("Not now", { confirmFold = false }, Modifier.weight(1f), tag = "page-fold-not-now")
                    }
                }
                if (voice.heard.isNotEmpty()) Text(voice.heard, style = Type.aside, color = ink.soft, modifier = Modifier.testTag("speech-heard"))
                voice.note?.let { Text(it, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("speech-note")) }
                PaperField(draft, { draft = it; note = null }, "", minLines = 1, maxLines = 5, tag = "page-words")
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    // Where it goes; with a line stood on, a tap switches beneath and beside.
                    Box(
                        Modifier.height(36.dp).background(ink.paper, RoundedCornerShape(18.dp)).border(1.dp, ink.rule, RoundedCornerShape(18.dp))
                            .clickable(enabled = mark.isNotEmpty(), onClickLabel = "Switch beneath and beside") { beside = !beside }
                            .padding(horizontal = 12.dp).widthIn(max = 260.dp).testTag("page-where"),
                        contentAlignment = Alignment.CenterStart,
                    ) { Text(whereSaid, style = Type.small, color = ink.ink, maxLines = 1) }
                    Box(Modifier.weight(1f))
                    RoundMark(if (voice.listening) "Listening\u2026" else "Speak", { voice.tap() }, tag = "speak", lit = voice.listening) { c -> drawMic(c) }
                    RoundMark(
                        "Write it", { send() }, tag = "page-send", strong = true,
                        enabled = draft.isNotBlank() && !app.asking.writing && (room?.let { it.landsAt != null || it.folds } ?: false),
                    ) { c -> drawSend(c) }
                }
            }
        },
    ) {
        if (clock != false) return@Page
        val (lines, seen, _) = loaded ?: return@Page
        val longest = remember(lines) { lines.maxByOrNull { it.address.length }?.address?.ifEmpty { "0" } ?: "0" }
        val margin = with(density) { measurer.measure(longest, Type.address).size.width.toDp() } + 12.dp
        LaunchedEffect(lines.isNotEmpty()) {
            if (broughtToView || lines.none { it.address == screen.address }) return@LaunchedEffect
            androidx.compose.runtime.withFrameNanos { }
            runCatching {
                // The line and a screen's height beneath it asked into view: the line comes to the top.
                openedAt.bringIntoView(androidx.compose.ui.geometry.Rect(0f, 0f, 1f, with(density) { (screenHeight * 0.8f).dp.toPx() }))
            }
            broughtToView = true
        }
        // On the dial, Health, and the rest under ⋯.
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            TextLink("On the dial", {
                app.asking.chooseMode(Asking.Mode.WRITE)
                app.asking.toDial = name to mark
                nav.toPlace(Screen.Ask)
            }, tag = "page-dial")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextLink("Health", { healthOpen = !healthOpen }, tag = "page-health")
                if (health?.marks?.isNotEmpty() == true) Box(Modifier.size(8.dp).background(ink.gold, CircleShape))
            }
            Box {
                TextLink("⋯", { more = true }, tag = "page-more")
                androidx.compose.material3.DropdownMenu(more, { more = false }, containerColor = ink.sheet) {
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Walk it with bsp", style = Type.body, color = ink.ink) },
                        onClick = { more = false; nav.go(Screen.Walker(false, name)) }, modifier = Modifier.testTag("walk-bsp"),
                    )
                    // Sundial 0.13.10, pointing: the block is pointed at; Sundial walks it with each of his messages until he lifts it.
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Talk about this with Gemma", style = Type.body, color = ink.ink) },
                        onClick = {
                            more = false
                            model.app.asking.point(Pointing.Pointer(name))
                            nav.toPlace(Screen.Ask)
                        },
                        modifier = Modifier.testTag("talk-about-this"),
                    )
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Save it as a file", style = Type.body, color = ink.ink) },
                        onClick = { more = false; saveTo.launch("$name.json") }, modifier = Modifier.testTag("save-file"),
                    )
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Share it", style = Type.body, color = ink.ink) },
                        onClick = {
                            more = false
                            // Decision 19: out through Android's share menu, by his tap, to whichever app he picks.
                            val text = app.storage.read(name)
                            if (text != null) try {
                                context.startActivity(android.content.Intent.createChooser(
                                    android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                                        .putExtra(android.content.Intent.EXTRA_TEXT, text).putExtra(android.content.Intent.EXTRA_SUBJECT, name).putExtra(android.content.Intent.EXTRA_TITLE, name),
                                    "Share $name",
                                ))
                            } catch (_: android.content.ActivityNotFoundException) {
                                model.say(screen, "There's no app on this phone to share it with.")
                            }
                        },
                        modifier = Modifier.testTag("share"),
                    )
                }
            }
        }
        if (healthOpen) health?.let { h -> HealthPanel(h, floor) }
        // A mark at a place with no line of its own on the page (a folded block's 10, where a summary is owed): shown here, gold,
        // with a way to write its words.
        val placed = lines.map { it.address }.toSet()
        for ((address, ms) in marksAt.filterKeys { it.isNotEmpty() && it !in placed }) Column(
            Modifier.fillMaxWidth().border(1.dp, ink.gold, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 10.dp).testTag("page-owed:$address"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("At $address", style = Type.small, color = ink.soft)
            HealthNotes(ms)
            if (unplaced == address) {
                PaperField(words, { words = it }, "A full sentence: what they add up to", focus = true, tag = "owed-field")
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Action("Keep", {
                        val p = pages.planChange(name, address, words.trim())
                        if (p.refusal != null) note = p.refusal else { unplaced = null; carry(p, seenAt ?: seen, "Kept its words at $address.") }
                    }, Modifier.weight(1f), enabled = words.isNotBlank(), strong = true, tag = "owed-keep")
                    Action("Not now", { unplaced = null; seenAt = null }, Modifier.weight(1f), tag = "owed-not-now")
                }
            } else TextLink("Write it", { words = ""; seenAt = seen; unplaced = address }, tag = "owed-write:$address")
        }
        note?.let { Text(it, style = Type.small, color = if (it.startsWith("Kept") || it == "Done." || it.startsWith("Changed")) ink.soft else ink.crimson, modifier = Modifier.testTag("page-note")) }
        if (doing == PageDoing.MOVE) {
            Text("Tap the line it should stand beneath.", style = Type.aside, color = ink.crimson, modifier = Modifier.testTag("move-ask"))
            TextLink("Not now", { doing = PageDoing.NOTHING }, tag = "move-not-now")
        }
        Sheet(Modifier.testTag("outline")) {
            for (l in lines) {
                val here = mark == l.address
                val open = selected == l.address || (l.address.isEmpty() && selected == "")
                Row(
                    Modifier.fillMaxWidth().clickable {
                        if (doing == PageDoing.MOVE) {
                            val from = selected ?: return@clickable
                            val p = pages.planMove(name, from, l.address)
                            if (p.refusal != null) note = p.refusal else seenAt = seenAt ?: seen
                            if (p.refusal == null) setOut = PageSetOut(p, "Move $from, ${quoted(lines.firstOrNull { it.address == from }?.text)}, " +
                                "with ${Words.count(pages.linesBeneath(name, from), "line")} beneath it, to stand beneath ${l.address.ifEmpty { "the opening line" }}, at ${pages.moveLandsAt(name, from, l.address)}.")
                            doing = PageDoing.NOTHING
                        } else {
                            note = null
                            setOut = null
                            doing = PageDoing.NOTHING
                            // Sundial 0.13.20: a line newly stood on is written beneath; "beside" was for the line before it.
                            if (mark != l.address) beside = false
                            mark = l.address
                            selected = if (open) null else l.address
                        }
                    }.padding(vertical = 8.dp).then(if (l.address == screen.address && l.address.isNotEmpty()) Modifier.bringIntoViewRequester(openedAt) else Modifier).testTag("page-line:${l.address}"),
                    verticalAlignment = Alignment.Top,
                ) {
                    // The bar on the line he writes from; its place, faint in the margin; the line indented by its depth; when it arrived.
                    Box(Modifier.width(3.dp).height(if (l.depth == 0) 30.dp else 22.dp).background(if (here) ink.crimson else androidx.compose.ui.graphics.Color.Transparent))
                    Text(
                        l.address.ifEmpty { "0" }, style = Type.address, color = ink.soft.copy(alpha = 0.55f), maxLines = 1, softWrap = false,
                        modifier = Modifier.width(maxOf(48.dp, margin)).padding(start = 6.dp).testTag("page-address:${l.address}"),
                    )
                    Row(Modifier.weight(1f).padding(start = (maxOf(0, l.depth - 1) * 16).dp), verticalAlignment = Alignment.Top) {
                        Text(
                            l.text ?: "(no words of its own yet)",
                            style = when {
                                l.text == null -> Type.aside
                                l.depth == 0 -> Type.heading
                                else -> Type.body
                            },
                            color = if (l.text == null) ink.soft else ink.ink,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (marksAt[l.address].orEmpty().isNotEmpty()) Box(Modifier.padding(start = 6.dp, top = 9.dp).size(8.dp).background(ink.gold, CircleShape).testTag("page-mark:${l.address}"))
                    }
                    arrived(l.stamp)?.let { Text(it, style = Type.small, color = ink.soft, modifier = Modifier.padding(start = 8.dp, top = 4.dp)) }
                }
                if (open && setOut == null) Column(Modifier.padding(start = 54.dp, top = 2.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HealthNotes(marksAt[l.address].orEmpty())
                    if (doing == PageDoing.WORDS) {
                        PaperField(words, { words = it }, if (l.text == null) "A full sentence that stands alone" else "Its words", focus = true, tag = "edit-field")
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Action("Keep", {
                                val p = pages.planChange(name, l.address, words.trim())
                                if (p.refusal != null) note = p.refusal else carry(p, seenAt ?: seen, if (l.text == null) "Kept its words." else "Changed. It keeps the time it first arrived.")
                            }, Modifier.weight(1f), enabled = words.isNotBlank(), strong = true, tag = "keep-words")
                            Action("Not now", { doing = PageDoing.NOTHING; seenAt = null }, Modifier.weight(1f), tag = "words-not-now")
                        }
                    } else Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        TextLink(if (l.text == null) "Write its words" else "Change its words", { words = l.text.orEmpty(); seenAt = seen; doing = PageDoing.WORDS }, tag = "change-words")
                        if (l.address.isNotEmpty()) {
                            TextLink("Move", { note = null; seenAt = seen; doing = PageDoing.MOVE }, tag = "move-part")
                            TextLink("Remove", {
                                val p = pages.planRemove(name, l.address)
                                if (p.refusal != null) note = p.refusal
                                else seenAt = seen
                                if (p.refusal == null) setOut = PageSetOut(p, "Remove ${l.address}, ${quoted(l.text)}" +
                                    pages.linesBeneath(name, l.address).let { n -> if (n == 0) "." else ", and the ${Words.count(n, "line")} beneath it." })
                            }, tag = "remove-part")
                        }
                    }
                }
                if (open) setOut?.let { s ->
                    Column(Modifier.fillMaxWidth().padding(start = 54.dp, top = 6.dp, bottom = 10.dp).testTag("change-card"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SelectionContainer { Text(s.said, style = Type.body, color = ink.ink, modifier = Modifier.testTag("change-said")) }
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Action("Yes", { carry(s.plan, seenAt ?: seen, "Done.") }, Modifier.weight(1f), strong = true, tag = "change-yes")
                            Action("Not now", { setOut = null; seenAt = null }, Modifier.weight(1f), tag = "change-not-now")
                        }
                    }
                }
            }
        }
        if (lines.size >= 600) Text("Only the first 600 lines are shown here. Walk it with bsp to reach the rest.", style = Type.small, color = ink.soft)
    }
}

/**
 * Sundial 0.13.19: Sundial's half of a block's health, each mark at its place with its reason (BlockHealth). Gemma's half, the
 * reading by well-formed 2, is a recipe in his cook, in the next version.
 */
@Composable
private fun HealthPanel(h: BlockHealth.Report, floor: Int) {
    val ink = LocalInk.current
    Column(
        Modifier.fillMaxWidth().border(1.dp, ink.rule, RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 12.dp).testTag("page-health-panel"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Sundial's checks", style = Type.body, color = ink.ink)
        Text(
            if (h.sound) "Shape: sound. The beach would accept every place in it (well-formed 1.1, 1.2)." else "Shape: the beach would refuse some of it, marked below.",
            style = Type.small, color = ink.soft, modifier = Modifier.testTag("page-health-shape"),
        )
        if (h.marks.none { it.kind != BlockHealth.Kind.SHAPE }) Text("No summary owed, no line without words of its own, and no place full.", style = Type.small, color = ink.soft)
        for (m in h.marks) {
            Text("At " + (if (m.path.isEmpty()) "its opening" else BlockDial.addressOf(m.path, floor)), style = Type.small, color = ink.soft)
            HealthNotes(listOf(m))
        }
        // Sundial 0.13.20: these are Sundial's own checks, the half a program decides. The reading half (well-formed 2) is a reader's; Gemma isn't asked for it.
        Text("These are the checks a program can decide. How well it reads (well-formed 2: headings, framing, voice) is a reader's to judge, and Sundial doesn't ask Gemma for it.", style = Type.small, color = ink.soft)
    }
}
