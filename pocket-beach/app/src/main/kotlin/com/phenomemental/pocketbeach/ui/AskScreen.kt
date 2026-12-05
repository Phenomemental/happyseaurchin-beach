package com.phenomemental.pocketbeach.ui

import com.phenomemental.pocketbeach.bsp.Chats
import com.phenomemental.pocketbeach.model.ModelState
import android.content.ActivityNotFoundException
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.phenomemental.pocketbeach.bsp.Hatch
import com.phenomemental.pocketbeach.bsp.HelloWorld
import com.phenomemental.pocketbeach.bsp.Planned
import com.phenomemental.pocketbeach.bsp.PoolMessage
import com.phenomemental.pocketbeach.bsp.Posted
import com.phenomemental.pocketbeach.bsp.Proposal
import com.phenomemental.pocketbeach.bsp.Region
import com.phenomemental.pocketbeach.bsp.Talks
import com.phenomemental.pocketbeach.model.FetchService
import com.phenomemental.pocketbeach.model.ModelStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PRINT_SHOWN = "‹its fingerprint, made as it is written›"

/**
 * Ask the companion: Gemma, on this phone, wearing the shell pocket-companion.
 * 0.6.3, a plain chat: the thread of his words and hers, newest at the foot;
 * the box pinned beneath it, with his voice and Ask beside it, empty again
 * when he sends. What waits on his answer waits in the thread, beneath her
 * reply, while he carries on. The workings stay behind Details; saving the
 * conversation and the bench are at the top.
 */
@Composable
fun AskScreen(model: Model, nav: Nav) {
    val ink = LocalInk.current
    val asking = model.app.asking
    val scope = rememberCoroutineScope()
    val shell by produceState<String?>(null, model.version) {
        value = withContext(Dispatchers.IO) { model.pages.position(Region.POCKET, HelloWorld.SHELL)?.text }
    }
    val recipe by produceState<String?>(null, model.version) {
        value = withContext(Dispatchers.IO) { model.pages.position(Region.POCKET, HelloWorld.SHELL, "1")?.text }
    }
    var shellChecked by remember { mutableStateOf(false) }
    LaunchedEffect(shell, model.version) { shellChecked = true }
    // 0.8: whether he has hatched; until he has, the app's own words ask how he comes in.
    val hatching = model.app.hatching
    LaunchedEffect(model.version) { withContext(Dispatchers.IO) { hatching.refresh() } }
    val modelState by produceState<ModelState?>(null) {
        while (true) {
            // Sundial 0.12.1: the state of the model his talk runs on (E4B, if he chose it), not the smaller one's.
            val s = withContext(Dispatchers.IO) { model.app.mind.state(model.app.running(com.phenomemental.pocketbeach.model.Job.TALK).model) }
            value = s
            delay(if (s is ModelState.Fetching) 1000 else 3000)
        }
    }
    // The model stays loaded, and the conversation open, while Ask is.
    val ready = modelState is ModelState.Ready && (shell != null || hatching.hatched != null)
    // Sundial 0.10: the dial opened with nothing said today: her one question (kernel THE DIAL OPENED).
    LaunchedEffect(ready, hatching.hatched) { if (ready && hatching.hatched != null) asking.greet() }
    DisposableEffect(ready) {
        if (ready) asking.opened()
        // Only a visit that opened the conversation lets it go: not the wait for the model and the shell, ended as they come ready.
        onDispose { if (ready) asking.closed() }
    }
    // 0.5: the conversation, and its workings only behind the Details switch.
    val details = model.app.showDetails
    val context = LocalContext.current
    val saveTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = asking.transcript()
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) } }
            }
            outcome.onSuccess { model.say(Screen.Ask, "Saved the conversation as a file.") }
                .onFailure { model.say(Screen.Ask, "The conversation wasn't saved: ${it.message ?: "the file couldn't be written"}.") }
        }
    }
    // The thread keeps its foot in view: her reply as it streams, what comes beneath it.
    val scroll = rememberScrollState()
    val last = asking.history.lastOrNull()
    LaunchedEffect(asking.history.size, asking.live, last?.said, last?.waiting, last?.over, asking.stage) {
        scroll.animateScrollTo(scroll.maxValue)
    }

    // 0.8.1, a standard chat (spine:pocket-beach 1.11117871364): a slim top bar, the thread, one input bar at the foot.
    // Sundial 0.13.11: his older conversations, this one shared out as text, and this one saved as a file with its workings, behind
    // the ⋮ at the top, not as lines across the conversation.
    // Sundial 0.13.12: the screen follows the chip: in Write, the page he writes into; in Talk, the conversation. Before the hatch, talk.
    val writing = hatching.hatched != null && asking.mode == Asking.Mode.WRITE && !hatching.takesTheBox
    ChatFrame(
        model, nav, details = details, talk = !writing,
        onTalks = { nav.go(Screen.Talks) },
        onShare = asking.talkInHand()?.let { t -> { shareText(context, com.phenomemental.pocketbeach.bsp.Chats.asText(t), "A conversation from Sundial") } },
        onSave = if (asking.history.isNotEmpty()) ({ saveTo.launch(asking.fileName()) }) else null,
        input = if (!ready && !hatching.takesTheBox) null else ({ InputBar(model, asking, hatching.takesTheBox, keep = if (hatching.hatched != null) model else null) }),
        scroll = scroll,
    ) {
        // Sundial 0.10.1: the bring-up says one plain line, gone on a tap or a message; the full account is under Show the workings.
        hatching.notice?.let { line ->
            Text(line, style = Type.small, color = ink.soft, modifier = Modifier.fillMaxWidth().clickable { hatching.dismissNotice() }.testTag("brought-up"))
        }
        if (details) hatching.corrected?.let { Done(it, tag = "corrected", detail = hatching.broughtUp.takeIf { it.isNotEmpty() }?.joinToString("\n")) }
        // 0.9.1: a place of his cook he changed, its new sentence shown beside his once.
        hatching.offers.forEach { y -> Offer(model, y) }
        // 0.8: before the hatch, the opening; the hatch is how a new person comes in, so her own shell is no longer offered.
        if (hatching.known && (hatching.hatched == null || hatching.step is Hatching.Step.Done)) HatchCard(model)
        if (false && shell == null && shellChecked) {
            Notice(
                "Its shell, ${HelloWorld.SHELL}, isn't in the pocket yet. Making it writes one new block, which opens " +
                    "${Words.quoted(HelloWorld.SHELL_OPENING, 60)} and holds the line that says how to do the hello world.",
                link = "Make the companion's shell" to {
                    scope.launch {
                        val made = withContext(Dispatchers.IO) { runCatching { HelloWorld.makeShell(model.pages, Talks.SHELL_RECIPE) } }
                        model.changed()
                        made.onSuccess { model.say(Screen.Ask, "Made ${HelloWorld.SHELL}.") }
                            .onFailure { model.say(Screen.Ask, it.message ?: "The shell wasn't made.") }
                    }
                },
                tag = "make-shell",
            )
        }
        if (HelloWorld.recipeIsOlder(recipe, Talks.SHELL_RECIPE)) {
            Notice(
                "The companion's shell has an older hello world line. The new one is in the companion's short actions: she writes " +
                    "only the block, your secret and the post, and the app writes the seal, the fingerprint and the message. " +
                    "Updating it changes that one line of ${HelloWorld.SHELL}.",
                link = "Update the hello world line" to {
                    scope.launch {
                        val done = withContext(Dispatchers.IO) { model.pages.carryOut(model.pages.planChange(HelloWorld.SHELL, "1", Talks.SHELL_RECIPE)) }
                        model.changed()
                        model.say(Screen.Ask, if (done.ok) "Updated the hello world line of ${HelloWorld.SHELL}." else done.problem ?: "It wasn't updated.")
                    }
                },
                tag = "update-shell",
            )
        }

        // Sundial 0.10, Today: the dial, the day before offered first, her one question, the keep card.
        // Sundial 0.13.12: in Write, the dial (his days of writing) and the page he writes into; in Talk, her greeting and the conversation.
        if (writing) {
            TodayDial(model, nav)
            // Sundial 0.13.14: while the held dial shows a block of his, only that block; today's page is back with today.
            if (!model.app.asking.dialShowsBlock) WritePage(model, nav)
        } else if (hatching.hatched != null) Greeting(model)

        ModelPart(model, modelState)
        // Sundial 0.10.1: under Show the workings, when she talks on the smaller model, said plainly, with the way to the larger.
        if (details && ready) SmallerModel(model)

        // The thread: each thing he said, her reply, and what waits on his answer beneath it.
        if (!writing) asking.history.forEach { e -> Turn(model, e, latest = e === asking.history.lastOrNull(), details = details) }
        if (asking.benchRunning) Notice("The bench is running. Ask can be used once it's over.", tag = "ask-bench-running")
        // Sundial 0.10.1: the help line is beneath a reply only when his words show danger (Turn); else it is in About and Your places.
    }
}

/** Sundial's help line (words:sundial 7.1, sundial.html:2488), centred. */
@Composable
fun HelpLine(model: Model, tag: String = "help-line") {
    val ink = LocalInk.current
    Text(
        helpLine(model), style = Type.small.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), color = ink.soft,
        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().testTag(tag),
    )
}

/** The help line's words: words:sundial 7.1, else Sundial's own. */
fun helpLine(model: Model): String =
    (Words.sundialBlock(model.app)?.let { com.phenomemental.pocketbeach.bsp.jsGet(com.phenomemental.pocketbeach.bsp.jsGet(it, "7"), "1") } as? com.phenomemental.pocketbeach.bsp.JsStr)?.value
        ?: "If you need help now: your local emergency number, or Samaritans on 116 123 (UK and Ireland)."

/**
 * 0.8.1: the input bar at the foot, as a chat app lays it out: a text box
 * that grows with his words, the microphone and a send arrow inside it (a
 * stop square while her reply comes). It empties when he sends.
 */
/**
 * Sundial 0.13.5: how full her conversation is, as a share of her context.
 * Past about four fifths, said plainly: her replies slow and can break down
 * as it fills; a new chat is offered.
 */
@Composable
private fun NearlyFull(asking: Asking, f: Float) {
    val ink = LocalInk.current
    val pct = (f * 100).toInt().coerceIn(0, 100)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "This conversation is $pct% full. As it fills, her replies slow and can break down. A new chat starts her afresh.",
            style = Type.small, color = ink.crimson, modifier = Modifier.testTag("fullness-nearly"),
        )
        TextLink("Start a new chat", { asking.newConversation() }, tag = "fullness-new-chat")
    }
}

@Composable
private fun InputBar(model: Model, asking: Asking, welcome: Boolean = false, keep: Model? = null) {
    val ink = LocalInk.current
    val voice = rememberVoice { words -> asking.question = if (asking.question.isBlank()) words else asking.question.trimEnd() + " " + words }
    var attaching by remember { mutableStateOf(false) }
    if (attaching) AttachSheet(model) { attaching = false }
    // Sundial 0.13.10: the pointer: a block of his, or a place in it, pointed at until he lifts it.
    var pointing by remember { mutableStateOf(false) }
    if (pointing) PointSheet(model) { pointing = false }
    // Sundial 0.13.9: the actions a kernel offers, each by its own words; a tap runs its recipe.
    var choosing by remember { mutableStateOf(false) }
    if (choosing) ActionsSheet(
        keepToday = false, keepEnabled = false, actions = asking.actions(),
        onKeep = {}, onPick = { a -> choosing = false; asking.runAction(a) }, onDone = { choosing = false },
    )
    // Sundial 0.13.12: where his words go, from the chip.
    var whereOpen by remember { mutableStateOf(false) }
    if (whereOpen) WhereSheet(model) { whereOpen = false }
    val thinking = asking.stage is Asking.Stage.Thinking
    val writing = keep != null && !welcome && asking.mode == Asking.Mode.WRITE
    val actions = remember(model.version, asking.history.size, choosing) { if (welcome) emptyList() else asking.actions() }
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // Sundial 0.13.5: nearly full, said plainly, with a new chat offered; short of that, a quiet count in the box's row.
        if (!welcome && !writing) asking.fullness?.takeIf { it >= Asking.NEARLY_FULL }?.let { f -> NearlyFull(asking, f) }
        if (voice.heard.isNotEmpty()) Text(voice.heard, style = Type.aside, color = ink.soft, modifier = Modifier.testTag("speech-heard"))
        voice.note?.let { Text(it, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("speech-note")) }
        // Sundial 0.13.11: his words the box's whole width; pointers and files as small chips inside it. Sundial 0.13.12: beneath
        // them one row: + for the extras, the chip for where his words go, then Speak and Send.
        Column(
            Modifier.fillMaxWidth().background(ink.sheet, RoundedCornerShape(22.dp)).border(1.dp, ink.soft.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 2.dp).testTag("input-bar"),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (!welcome && !writing && (asking.pointers.isNotEmpty() || asking.attached.isNotEmpty())) Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PointerChips(asking.pointers.toList(), lift = { asking.lift(it) })
                FileChips(asking.attached.toList(), remove = { asking.attached.remove(it) }, small = true)
            }
            Box(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp, end = 6.dp), contentAlignment = Alignment.CenterStart) {
                // Sundial 0.13.19: in Write the chip says where; the box says nothing more.
                if (asking.question.isEmpty() && !writing) Text(if (welcome) "Write your answer" else "Message", style = Type.body, color = ink.soft)
                androidx.compose.foundation.text.BasicTextField(
                    value = asking.question, onValueChange = { asking.question = it },
                    textStyle = Type.body.copy(color = ink.ink), maxLines = 6,
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(ink.crimson),
                    modifier = Modifier.fillMaxWidth().testTag("question"),
                )
            }
            Row(Modifier.fillMaxWidth().offset(x = (-6).dp), verticalAlignment = Alignment.CenterVertically) {
                // The +: in Talk, point at a block and add a file; the actions, when a kernel offers any. Sundial 0.13.19: not in
                // Write, where picking, starting and copying blocks are in the dial's picker.
                if (!welcome && !writing) Box {
                    var open by remember { mutableStateOf(false) }
                    RoundMark("More", { open = true }, tag = "plus", enabled = !thinking) { c -> drawNew(c) }
                    androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = ink.sheet) {
                        if (!writing) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Point at a block", style = Type.body, color = ink.ink) },
                                leadingIcon = { androidx.compose.foundation.Canvas(Modifier.size(18.dp)) { drawPointer(ink.crimson) } },
                                onClick = { open = false; pointing = true }, modifier = Modifier.testTag("point"),
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Add a file", style = Type.body, color = ink.ink) },
                                leadingIcon = { androidx.compose.foundation.Canvas(Modifier.size(18.dp)) { drawClip(ink.crimson) } },
                                onClick = { open = false; attaching = true }, modifier = Modifier.testTag("paperclip"),
                            )
                        }
                        if (actions.isNotEmpty()) androidx.compose.material3.DropdownMenuItem(
                            text = { Text("Actions", style = Type.body, color = ink.ink) },
                            leadingIcon = { androidx.compose.foundation.Canvas(Modifier.size(18.dp)) { drawDots(ink.crimson) } },
                            onClick = { open = false; choosing = true }, modifier = Modifier.testTag("actions"),
                        )
                    }
                }
                // The chip: where his words go; a tap to change it. Before the hatch, the welcome's answer, no chip.
                if (keep != null && !welcome) {
                    // Sundial 0.13.19: with a written circle picked on the dial, the chip switches beneath and beside; else it opens where.
                    val switches = writing && asking.dialPicked
                    Row(
                        Modifier.padding(start = 6.dp).height(36.dp).background(ink.paper, RoundedCornerShape(18.dp)).border(1.dp, ink.rule, RoundedCornerShape(18.dp))
                            .clickable(enabled = !thinking && !asking.writing, onClickLabel = if (switches) "Switch beneath and beside" else "Change where your words go") {
                                if (switches) asking.beside = !asking.beside else whereOpen = true
                            }
                            .padding(horizontal = 12.dp).widthIn(max = 250.dp).testTag("where"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(whereSaid(asking), style = Type.small, color = ink.ink, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.testTag("where-said"))
                    }
                }
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (!welcome && !writing) asking.fullness?.let { f ->
                        Text("${(f * 100).toInt().coerceIn(0, 100)}% full", style = Type.small, color = if (f >= Asking.NEARLY_FULL) ink.crimson else ink.soft, maxLines = 1, modifier = Modifier.testTag("fullness"))
                    }
                }
                RoundMark(if (voice.listening) "Listening…" else "Speak", { voice.tap() }, tag = "speak", lit = voice.listening) { c -> drawMic(c) }
                if (thinking) RoundMark("Stop", { asking.stop() }, tag = "stop", strong = true) { c -> drawStop(c) }
                else if (writing) RoundMark("Write it", { asking.write() }, tag = "ask", enabled = asking.question.isNotBlank() && !asking.benchRunning && !asking.writing, strong = true) { c -> drawSend(c) }
                else RoundMark(if (welcome) "Answer" else "Send", { asking.ask() }, tag = "ask", enabled = asking.question.isNotBlank() && !asking.benchRunning, strong = true) { c -> drawSend(c) }
            }
        }
    }
}

/**
 * 0.8, the hatch: the app's own words ask how he comes in; the welcome's
 * questions; his passport set out whole for his yes, then Make my shell; or
 * his passport from a file, his places in lines with when it was read, then
 * Adopt this as my shell on this phone. A whole copy is saved first.
 */
@Composable
private fun HatchCard(model: Model) {
    val ink = LocalInk.current
    val hatching = model.app.hatching
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            withContext(Dispatchers.IO) {
                val name = runCatching {
                    context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                }.getOrNull() ?: uri.lastPathSegment
                val text = runCatching { context.contentResolver.openInputStream(uri)!!.use { it.readBytes().take(200_001).toByteArray().toString(Charsets.UTF_8) } }
                text.fold({ hatching.read(it, name) }, { hatching.read("", name) })
            }
        }
    }
    fun make() = scope.launch {
        val done = withContext(Dispatchers.IO) { hatching.make() }
        model.changed()
        if (done is Hatching.Step.Done) model.say(Screen.Ask, "Your shell is made: ${Hatch.shellOf(done.handle)}.")
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().testTag("hatch")) {
        when (val s = hatching.step) {
            Hatching.Step.Opening -> {
                Text(Hatching.OPENING, style = Type.body, color = ink.ink, modifier = Modifier.testTag("hatch-opening"))
                Action("I'm new", { hatching.new() }, Modifier.fillMaxWidth(), tag = "hatch-new")
                Action("I have a passport", { pick.launch(arrayOf("application/json", "text/plain", "*/*")) }, Modifier.fillMaxWidth(), tag = "hatch-passport")
                Text(
                    "Either way your shell is four blocks on this phone: your passport, your shell, your history and your stash. Every block you have now is kept, " +
                        "and a whole copy of the pocket is saved before anything changes. A passport by your handle on the beach waits for Reach the beach.",
                    style = Type.small, color = ink.soft,
                )
            }
            is Hatching.Step.Welcome -> {
                Text(Hatching.QUESTIONS[s.asked], style = Type.body, color = ink.ink, modifier = Modifier.testTag("hatch-question"))
                hatching.note?.let { Text(it, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("hatch-note")) }
                s.answers.forEachIndexed { i, a -> Text("${listOf("Handle", "Who you are")[i]}: ${Words.quoted(a, 200)}", style = Type.small, color = ink.soft) }
                Text("Write it in the box below and tap Answer.", style = Type.small, color = ink.soft)
                TextLink("Back", { hatching.back() }, tag = "hatch-back")
            }
            is Hatching.Step.Born -> {
                Label("Your passport, set out whole")
                Places(listOf("" to (com.phenomemental.pocketbeach.bsp.collectUnderscore(s.passport) ?: "")) + com.phenomemental.pocketbeach.bsp.HerWindow.linesOf(s.passport))
                if (!s.yes) Action("Yes, this is my passport", { hatching.yesToPassport() }, Modifier.fillMaxWidth(), strong = true, tag = "hatch-yes-passport")
                else {
                    Text("Make my shell writes four new blocks: ${Hatch.fourOf(s.handle).joinToString(", ")}.", style = Type.small, color = ink.soft)
                    Action("Make my shell", { make() }, Modifier.fillMaxWidth(), strong = true, tag = "hatch-make")
                }
                TextLink("Back", { hatching.back() }, tag = "hatch-back")
            }
            is Hatching.Step.Adopting -> {
                Label("Your passport, as read")
                Text("From ${s.from}, read ${Words.at(s.at)}.", style = Type.small, color = ink.soft, modifier = Modifier.testTag("hatch-read-at"))
                Places(s.read.places)
                PaperField(s.handle, { hatching.handle(it) }, "Your handle", modifier = Modifier.fillMaxWidth(), tag = "hatch-handle")
                hatching.note?.let { Text(it, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("hatch-note")) }
                Text("Adopting writes four new blocks: ${Hatch.fourOf(s.handle.ifBlank { "…" }).joinToString(", ")}.", style = Type.small, color = ink.soft)
                Action("Adopt this as my shell on this phone", { make() }, Modifier.fillMaxWidth(), enabled = Hatch.handleRefusal(s.handle) == null, strong = true, tag = "hatch-adopt")
                TextLink("Back", { hatching.back() }, tag = "hatch-back")
            }
            Hatching.Step.Working -> Text("Making your shell…", style = Type.body, color = ink.soft, modifier = Modifier.testTag("hatch-working"))
            is Hatching.Step.Done -> Done(
                "Your shell is made: ${Hatch.shellOf(s.handle)}.",
                detail = "A whole copy of the pocket was saved first (${s.copy}); the Shore can bring it back." +
                    (if (s.hidden.isEmpty()) "" else " The app's own blocks moved where she never sees them: ${s.hidden.joinToString(", ")}."),
                tag = "hatch-done",
            )
            is Hatching.Step.Failed -> Notice(s.why, link = "Back" to { hatching.again() }, tag = "hatch-failed")
        }
        Stroke()
    }
}

/** His places, as lines: the opening first, a line beneath another set in. */
@Composable
private fun Places(places: List<Pair<String, String>>) {
    val ink = LocalInk.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.semantics(mergeDescendants = true) {}.testTag("hatch-places")) {
        for ((a, t) in places.take(40)) Text(
            Words.quoted(t, 240), style = Type.small, color = ink.ink,
            modifier = Modifier.padding(start = (12 * a.count { it == '.' } + if (a.isEmpty()) 0 else 12).dp),
        )
    }
}

/** One exchange of the thread: his words, her reply, what waits on his answer beneath it, and how it ended. */
@Composable
private fun Turn(model: Model, e: Asking.Exchange, latest: Boolean, details: Boolean) {
    val ink = LocalInk.current
    val asking = model.app.asking
    val thinking = latest && asking.stage is Asking.Stage.Thinking
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("turn")) {
        // Sundial 0.13.3: the blocks his words named, read by the app before she answered, are chips beside his own files.
        // Sundial 0.13.5: a block given her earlier in this conversation says so on its chip, and wasn't given again.
        FileChips(e.files + e.handed, alignEnd = true)
        His(e.question)
        // Sundial 0.13.9: an action he tapped is answered by the app's own card, never by her.
        e.app?.let { c ->
            AppCardView(asking, e, c)
            return@Column
        }
        when {
            // Sundial 0.13.20 (Matthew, 5 December: "Why does it stay for now?"): her reply as she wrote it, every line. Until now it was
            // checked once more as it was drawn (no line of the app's, no "Kept.", no quote marks round it) and its closing question set
            // in italic; CI's first run of 0.13.20 found that second check still leaving her lines out.
            e.said.isNotEmpty() -> Text(e.said, style = Type.body, color = ink.ink, modifier = Modifier.testTag("say"))
            // Her words as she writes them.
            thinking && asking.live.isNotBlank() -> Text(asking.live, style = Type.body, color = ink.ink, modifier = Modifier.testTag("live"))
        }
        // Sundial 0.13: what she walked to answer, a small chip on her reply.
        if (e.walked.isNotEmpty() && !thinking) for (w in e.walked) Text(
            "↳ $w", style = Type.small, color = ink.soft,
            modifier = Modifier.background(ink.sheet, androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).padding(horizontal = 10.dp, vertical = 4.dp).testTag("walked-chip"),
        )
        // Sundial 0.12: her reply shared out as text.
        if (e.said.isNotBlank() && !thinking) TextLink("Share", { shareText(context, e.said, "From Sundial") }, tag = "share-reply")
        // Sundial 0.10.1: her reply didn't come, or was stopped: said plainly, never a blank.
        e.unfinished?.let { Text(it, style = Type.aside, color = ink.soft, modifier = Modifier.testTag("unfinished")) }
        // Sundial 0.13.3, plain machinery: a tool call written into her reply, or "data received", with nothing read from his blocks.
        if (e.nothingRead && !thinking) Text(com.phenomemental.pocketbeach.bsp.NothingRead.SAID, style = Type.aside, color = ink.crimson, modifier = Modifier.testTag("nothing-read"))
        // Sundial 0.10.5: she ran on the CPU because the GPU couldn't take her: said plainly, with or without the workings.
        e.slower?.let { Text(it, style = Type.aside, color = ink.crimson, modifier = Modifier.testTag("slower")) }
        if (thinking) {
            val since = (asking.stage as Asking.Stage.Thinking).since
            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(since) { while (true) { delay(1000); now = System.currentTimeMillis() } }
            val secs = ((now - since) / 1000).coerceAtLeast(0)
            val line = when {
                asking.live.isNotBlank() -> ""
                !model.app.mind.loaded(model.app.settings(com.phenomemental.pocketbeach.model.Job.TALK)) -> "Loading the companion…"
                else -> "Thinking…"
            } + if (details) " ${secs} s" else ""
            if (line.isNotBlank()) Text(line.trim(), style = Type.aside, color = ink.soft, modifier = Modifier.testTag("thinking"))
        }
        when (val w = e.waiting) {
            is Asking.Stage.Shown -> {
                ProposalParts(w, details)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Action("Not now", { asking.notNow(e) }, Modifier.weight(1f), tag = "not-now")
                    Action("Yes, write it", { asking.yes(e) }, Modifier.weight(1f), strong = true, tag = "yes")
                }
            }
            is Asking.Stage.Declining -> {
                ProposalParts(w.shown, details)
                Label("Why not now?")
                Text("One tap says why, so the log keeps it.", style = Type.small, color = ink.soft)
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Action("Wrong place", { asking.because("wrong place", e) }, Modifier.weight(1f), tag = "wrong-place")
                        Action("Wrong block", { asking.because("wrong block", e) }, Modifier.weight(1f), tag = "wrong-block")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Action("Misunderstood", { asking.because("misunderstood", e) }, Modifier.weight(1f), tag = "misunderstood")
                        Action("Just not now", { asking.because(null, e) }, Modifier.weight(1f), tag = "just-not-now")
                    }
                    TextLink("Back to the proposal", { asking.back(e) }, tag = "back-to-proposal")
                }
            }
            is Asking.Stage.Carrying -> {
                ProposalParts(w.shown, details)
                Text("Writing…", style = Type.aside, color = ink.soft)
            }
            // Sundial 0.11: a block it writes changed since it was shown; nothing was written.
            is Asking.Stage.Held -> {
                ProposalParts(w.shown, details)
                HeldNotice(w.carried.problem ?: "A block it writes has changed since this was set out. Nothing was written.", again = { asking.planAgain(e) }, letGo = { asking.letHeldGo(e) })
            }
            is Asking.Stage.Written -> {
                val postedBefore = w.carried.post?.let(model.app.posts::landed)
                Written(model, w.shown.asked.proposal!!.seal, w.carried, asking.shellOpening())
                w.carried.post?.let { post ->
                    PostCard(post, postedBefore)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Action("Not now", { asking.dontPost(e) }, Modifier.weight(1f), tag = "dont-post")
                        if (postedBefore == null) Action("Post it", { asking.post(e) }, Modifier.weight(1f), strong = true, tag = "post")
                        else Action("Post again?", { asking.post(e) }, Modifier.weight(1f), tag = "post-again")
                    }
                }
            }
            is Asking.Stage.Posting -> {
                Written(model, w.written.shown.asked.proposal!!.seal, w.written.carried, asking.shellOpening())
                PostCard(w.message, null)
                Text("Posting…", style = Type.aside, color = ink.soft)
            }
            else -> {}
        }
        e.over?.let { over -> Ended(model, over, details) }
        // Offered under her reply while it's the last thing said: keeping his words in the block they name.
        // How it ended: in Details always; else only what came of a proposal, or that she couldn't answer.
        if (e.note.isNotEmpty() && (details || e.unfinished == null) && (details || e.outcome != null || e.over?.shown == null)) Text(e.note, style = Type.small, color = ink.soft, modifier = Modifier.testTag("over"))
        // Every answer's time and chip, in Details; a GPU that failed, always.
        if (details) {
            if (e.time.isNotEmpty()) Text(e.time, style = Type.small, color = ink.soft, modifier = Modifier.testTag("took"))
            // The time stamped on his message in her turn, as the beach gives it.
            e.stamp?.let { Text("The time she was given: $it", style = Type.small, color = ink.soft, modifier = Modifier.testTag("stamp")) }
            // Sundial 0.10.1: every step timed.
            if (e.steps.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("steps")) {
                for (st in e.steps) Text(st, style = Type.call, color = ink.soft, modifier = Modifier.testTag("step"))
            }
        } else if ((e.over?.shown?.pace ?: (e.waiting as? Asking.Stage.Shown)?.pace)?.notes?.contains(com.phenomemental.pocketbeach.model.Pace.GPU_FAILED) == true) {
            Text(com.phenomemental.pocketbeach.model.Pace.GPU_FAILED, style = Type.small, color = ink.soft, modifier = Modifier.testTag("gpu-failed"))
        }
    }
}

/** What saying yes wrote and posted, or the proposal that couldn't go ahead. */
@Composable
private fun Ended(model: Model, over: Asking.Stage.Over, details: Boolean) {
    val context = LocalContext.current
    if (over.carried == null) over.shown?.asked?.proposal?.let { if (it.refusal != null) Writes(it, details) }
    when (val p = over.posted) {
        is Posted.Landed -> {
            Done("Posted to your pool at entry ${p.slot}.", detail = "pool:${p.pool} on beach.happyseaurchin.com", tag = "posted")
            TextLink("Open the beach", {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BEACH_URL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: ActivityNotFoundException) {
                    model.say(Screen.Ask, "There's no browser on this phone to open $BEACH_URL.")
                }
            }, tag = "open-beach")
        }
        is Posted.Refused -> Notice(p.why, tag = "not-posted")
        is Posted.Unreached -> {
            Notice("${p.why} It's kept below, and on the Shore, to post when you tap Post now.", tag = "not-posted")
            Waiting(model)
        }
        null -> {}
    }
    over.carried?.let { c -> Written(model, over.shown?.asked?.proposal?.seal ?: "", c, model.app.asking.shellOpening()) }
}

/** What Matthew said, set to the right in a softer hand, as in a conversation. */
@Composable
private fun His(words: String) {
    val ink = LocalInk.current
    // 0.8.1: his words as a bubble on the right, hers plain text on the left, as a chat app has them.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Text(
            words, style = Type.body, color = ink.ink,
            modifier = Modifier.widthIn(max = 300.dp).background(ink.wash, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp))
                .padding(horizontal = 14.dp, vertical = 9.dp).testTag("his"),
        )
    }
}

/** What is set out beneath her reply, before anything is written: what was read, the writes, the post it offers. */
@Composable
private fun ProposalParts(shown: Asking.Stage.Shown, details: Boolean) {
    val ink = LocalInk.current
    if (shown.asked.found.isNotEmpty()) {
        Label("What it read")
        SelectionContainer { Text(shown.asked.found.joinToString("\n\n"), style = Type.call, color = ink.soft) }
    }
    val p = shown.asked.proposal ?: return
    Writes(p, details)
    p.post?.let { post ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Label("Then it offers to post")
            Text(Words.quoted(masked(post.message, p.writes), 1000), style = Type.body, color = ink.ink, modifier = Modifier.testTag("offered-post"))
            Text("to pool:${post.pool} on the beach, as ${post.author}. You'll be asked again before it goes.", style = Type.small, color = ink.soft)
        }
    }
    p.postRefusal?.let { Notice("It offered a post the pocket can't send: $it", tag = "post-refusal") }
    Text("Nothing is written until you say yes.", style = Type.small, color = ink.soft)
}

@Composable
private fun Writes(p: Proposal, details: Boolean) {
    val ink = LocalInk.current
    if (p.writes.isEmpty() && p.refusal == null) return
    Label(if (p.refusal == null) "What it proposes" else "What it proposed")
    Sheet(Modifier.testTag("writes")) {
        p.writes.forEachIndexed { i, w ->
            if (i > 0) Rule()
            WriteRow(w, details)
        }
        if (p.writes.isEmpty()) Text("Nothing could be planned.", style = Type.aside, color = ink.soft)
    }
    p.refusal?.let { Notice("It can't go ahead. $it", tag = "refusal") }
}

@Composable
private fun WriteRow(w: Planned, details: Boolean) {
    val ink = LocalInk.current
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("write"), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(Words.landing(w.plan.kind, w.plan.block, w.plan.address, w.plan.landsAt, w.plan.wraps, w.standing), style = Type.small, color = ink.ink)
        if (w.step.byApp) Text(byApp(w), style = Type.small, color = ink.crimson, modifier = Modifier.testTag("by-app"))
        w.shown?.let { Text(Words.quoted(it.replace("{{fingerprint}}", PRINT_SHOWN), 400), style = Type.body, color = ink.ink) }
        // 0.6.3: the bsp call, with Details on.
        if (details) SelectionContainer { Text(Words.call(w.plan).let { c -> w.print?.let { c.replace(it, "{{fingerprint}}") } ?: c }, style = Type.call, color = ink.soft, modifier = Modifier.testTag("call")) }
    }
}

/** Why the app adds a write of its own to the companion's. */
private fun byApp(w: Planned): String = when {
    w.step.text?.startsWith("Seal: ") == true -> "The app's own write: a new seal, made for this Ask."
    w.step.text?.startsWith("Fingerprint: ") == true -> "The app's own write: the block's fingerprint, made as this line is written, after every other."
    w.step.text == HelloWorld.SHELL_LINES.first() -> "The app's own write: the shell's opening line, which a hello world begins with."
    else -> "The app's own write."
}

private fun masked(message: String, writes: List<Planned>): String =
    writes.mapNotNull { it.print }.fold(message) { m, print -> m.replace(print, PRINT_SHOWN) }

/** What saying yes wrote, and whether the hello world checks out. */
@Composable
private fun Written(model: Model, seal: String, carried: com.phenomemental.pocketbeach.bsp.Carried, shellOpening: String) {
    val ink = LocalInk.current
    Label("Written")
    Sheet {
        carried.landed.forEachIndexed { i, w ->
            if (i > 0) Rule()
            Text(
                w.plan.block + ": " + Words.quoted(w.text ?: w.plan.text, 200),
                style = Type.small, color = ink.ink, modifier = Modifier.padding(vertical = 6.dp),
            )
        }
        if (carried.landed.isEmpty()) Text("Nothing.", style = Type.aside, color = ink.soft)
    }
    carried.problem?.let { Notice(it, tag = "problem") }
    if (carried.landed.any { it.step.block == HelloWorld.BLOCK }) {
        val problems by produceState<List<String>?>(null, carried) {
            value = withContext(Dispatchers.IO) { HelloWorld.check(model.app.storage.read(HelloWorld.BLOCK), shellOpening, seal) }
        }
        problems?.let { list ->
            if (list.isEmpty()) Text(
                "The hello world checks out: it holds the shell's opening line, your secret, the seal the app made, and a fingerprint that matches the block.",
                style = Type.small, color = ink.ink, modifier = Modifier.testTag("hello-checks"),
            ) else Notice("The hello world doesn't check out: " + list.joinToString(" "), tag = "hello-checks")
        }
    }
}

@Composable
private fun PostCard(message: PoolMessage, postedBefore: String?) {
    val ink = LocalInk.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Label("Post to the beach?")
        if (postedBefore != null) Text(
            "This message was posted already, at entry $postedBefore. Posting it again adds a second, identical entry.",
            style = Type.body, color = ink.crimson, modifier = Modifier.testTag("posted-before"),
        )
        Sheet(Modifier.testTag("post-card")) {
            SelectionContainer { Text(message.message, style = Type.body, color = ink.ink, modifier = Modifier.testTag("post-message")) }
        }
        Text(
            "It goes to pool:${message.pool} at beach.happyseaurchin.com, under the name ${message.author}, and can't be taken back. " +
                "It is the only thing the pocket sends.",
            style = Type.small, color = ink.soft,
        )
    }
}

/** The model: offered only when the phone can run it, fetched once over Wi-Fi, checked before it is used. */
@Composable
private fun ModelPart(model: Model, state: ModelState?) {
    val ink = LocalInk.current
    val context = LocalContext.current
    val models = model.app.models
    val scope = rememberCoroutineScope()
    fun act(block: () -> Unit) { scope.launch(Dispatchers.IO) { block() } }
    // The download shows in a notification while Matthew is away; Android asks once whether it may.
    val asked = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { FetchService.start(context) }
    fun fetch() {
        if (Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            asked.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            FetchService.start(context)
        }
    }
    val size = ModelStore.gb(ModelStore.SIZE)
    when (state) {
        null, ModelState.Ready -> {}
        is ModelState.TooLittleMemory -> Notice(
            "This phone has ${ModelStore.gb(state.has)} of memory. The companion's model needs a phone with 8 GB, so it isn't offered here. " +
                "The hello world can still be done by hand, under About, Try a call by hand.",
            tag = "too-little-memory",
        )
        is ModelState.TooLittleRoom -> Notice(
            "The companion's model needs ${ModelStore.gb(state.needs)} of room and this phone has ${ModelStore.gb(state.free)} free. Free some room, then come back.",
            tag = "too-little-room",
        )
        ModelState.Absent -> {
            Text(
                "The companion is ${model.app.running(com.phenomemental.pocketbeach.model.Job.TALK).model}, a model that runs on this phone. It comes as one download of $size from Hugging Face, " +
                    "over Wi-Fi only, checked byte for byte before it is used. After that it needs no connection.",
                style = Type.body, color = ink.ink,
            )
            Action("Get the model, $size over Wi-Fi", { fetch() }, Modifier.fillMaxWidth(), tag = "get-model")
        }
        is ModelState.Fetching -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label("Fetching the model")
            Text(
                "${ModelStore.gb(state.done)} of $size (${state.done * 100 / ModelStore.SIZE}%)" +
                    if (state.bytesPerSecond > 0) ", at %.1f MB/s".format(state.bytesPerSecond / 1e6) else "",
                style = Type.body, color = ink.ink, modifier = Modifier.testTag("fetching"),
            )
            Bar(state.done.toFloat() / ModelStore.SIZE)
            state.note?.let { Text(it, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("fetch-note")) }
            Text("It carries on while you're away from this screen, and shows in a notification.", style = Type.small, color = ink.soft)
            TextLink("Stop fetching", { act { models.stop() } }, tag = "stop-fetching")
        }
        is ModelState.Paused -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Paused at ${ModelStore.gb(state.done)} of $size. It carries on from there.",
                style = Type.body, color = ink.ink, modifier = Modifier.testTag("paused"),
            )
            Bar(state.done.toFloat() / ModelStore.SIZE)
            Action("Carry on", { fetch() }, Modifier.fillMaxWidth(), strong = true, tag = "carry-on")
            TextLink("Discard what has come, and begin again", { act { models.discard() } }, tag = "discard")
        }
        ModelState.Checking -> Text("Checking the download, byte for byte…", style = Type.aside, color = ink.soft, modifier = Modifier.testTag("checking"))
        is ModelState.Failed -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Notice(state.why, tag = "model-failed")
            if (state.done > 0) Text("${ModelStore.gb(state.done)} of $size is kept, to carry on from.", style = Type.small, color = ink.soft)
            Action(
                if (state.done > 0) "Carry on from ${ModelStore.gb(state.done)}" else "Try again",
                { act { models.dismissFailure() }; fetch() },
                Modifier.fillMaxWidth(), strong = true, tag = "try-again",
            )
            if (state.done > 0) TextLink("Discard what has come, and begin again", { act { models.discard() } }, tag = "discard")
        }
    }
}

/** How far a download has come, as a ruled line filling with crimson. */
@Composable
private fun Bar(fraction: Float) {
    val ink = LocalInk.current
    Box(Modifier.fillMaxWidth().height(6.dp).background(ink.rule)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).background(ink.crimson))
    }
}

/**
 * 0.9.1 (spine:pocket-beach 1.1111787162): a place of his cook he changed,
 * kept his; this version's sentence for it shown beside his, once, with Use
 * the new one and Keep mine.
 */
@Composable
private fun Offer(model: Model, y: com.phenomemental.pocketbeach.bsp.Cook.Yours) {
    val ink = LocalInk.current
    val scope = rememberCoroutineScope()
    var why by remember(y) { mutableStateOf<String?>(null) }
    val which = if (y.block.startsWith("kernel:")) "kernel" else "cook"
    Sheet(Modifier.testTag("offer-${y.at}")) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Your $which's ${y.at} is yours, as you changed it, and is kept:", style = Type.small, color = ink.soft)
            Text(Words.quoted(y.his ?: "(taken out)", 400), style = Type.body, color = ink.ink, modifier = Modifier.testTag("offer-his-${y.at}"))
            Text("This version's ${y.at}:", style = Type.small, color = ink.soft)
            Text(Words.quoted(y.shipped ?: "", 400), style = Type.body, color = ink.ink, modifier = Modifier.testTag("offer-new-${y.at}"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Action("Use the new one", {
                    scope.launch {
                        why = withContext(Dispatchers.IO) { runCatching { model.app.hatching.useTheNewOne(y) }.getOrElse { it.message ?: "It couldn't be written." } }
                        model.changed()
                    }
                }, tag = "use-new-${y.at}")
                Action("Keep mine", { model.app.hatching.keepMine(y) }, tag = "keep-mine-${y.at}")
            }
            why?.let { Text(it, style = Type.small, color = ink.crimson) }
        }
    }
}

/** Sundial 0.13.9: three dots, the actions his kernel offers. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawDots(color: androidx.compose.ui.graphics.Color) {
    for (x in listOf(0.22f, 0.5f, 0.78f)) drawCircle(color, radius = size.minDimension * 0.08f, center = androidx.compose.ui.geometry.Offset(size.width * x, size.height / 2))
}

/** Sundial 0.13.9: the actions his test kernel offers, by their own words; a tap runs one. */
@Composable
private fun ActionsSheet(
    keepToday: Boolean, keepEnabled: Boolean, actions: List<com.phenomemental.pocketbeach.bsp.Cook.Action>,
    onKeep: () -> Unit, onPick: (com.phenomemental.pocketbeach.bsp.Cook.Action) -> Unit, onDone: () -> Unit,
) {
    val ink = LocalInk.current
    androidx.compose.ui.window.Dialog(onDismissRequest = onDone) {
        Column(
            Modifier.fillMaxWidth().background(ink.paper, RoundedCornerShape(12.dp)).padding(20.dp).testTag("actions-sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Actions", style = Type.heading, color = ink.ink)
            Text("Each is a line of a kernel, and runs a recipe in its cook. Change the line in your pocket, and the action changes.", style = Type.small, color = ink.soft)
            // Sundial 0.13.11: Keep today, his kernel's KEEP TODAY line, the one way a day is kept; no button of its own beneath the box.
            if (keepToday) TextLink("Keep today", onKeep.takeIf { keepEnabled } ?: {}, style = Type.body.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), tag = "action-keep-today")
            if (actions.isNotEmpty()) {
                if (keepToday) Rule()
                Label("Test recipes")
                for (a in actions) TextLink(a.words, { onPick(a) }, style = Type.body, tag = "action:${a.words}")
            }
            TextLink("Not now", onDone, tag = "actions-not-now")
        }
    }
}

/** Sundial 0.13.9: the app's own card: what it said, a line set out for his yes, and how it ended. Never dressed as her. */
@Composable
private fun AppCardView(asking: Asking, e: Asking.Exchange, c: Asking.AppCard) {
    val ink = LocalInk.current
    Column(
        Modifier.fillMaxWidth().border(1.dp, ink.rule, RoundedCornerShape(10.dp)).padding(12.dp).testTag("app-card"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("Sundial", style = Type.small, color = ink.soft)
        // Sundial 0.13.10: her words, where a step gave her a small job, shown as hers, never as the app's.
        for (line in c.lines) if (line.hers) Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.testTag("app-hers")) {
            Text("Gemma, asked by the recipe", style = Type.small, color = ink.soft)
            Text(line.words, style = Type.body, color = ink.ink, modifier = Modifier.testTag("app-her-words"))
        } else Text(line.words, style = Type.body, color = ink.ink, modifier = Modifier.testTag("app-line"))
        if (c.herNow) Text("She's answering…", style = Type.small, color = ink.soft, modifier = Modifier.testTag("app-her-now"))
        c.setOut?.let { l ->
            Text("Add “${l.words}” beneath ${l.address} of ${l.block}?", style = Type.body, color = ink.ink, modifier = Modifier.testTag("app-set-out"))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Action("Not now", { asking.actionNotNow(e) }, Modifier.weight(1f), tag = "app-not-now")
                Action("Yes, write it", { asking.actionYes(e) }, Modifier.weight(1f), strong = true, tag = "app-yes")
            }
        }
        c.outcome?.let { Text(it, style = Type.small, color = ink.soft, modifier = Modifier.testTag("app-outcome")) }
    }
}
