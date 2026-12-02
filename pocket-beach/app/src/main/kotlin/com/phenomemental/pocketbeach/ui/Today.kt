@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.phenomemental.pocketbeach.ui

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.phenomemental.pocketbeach.Towns
import com.phenomemental.pocketbeach.WhereHeStands
import com.phenomemental.pocketbeach.bsp.BlockDial
import com.phenomemental.pocketbeach.bsp.Keep
import com.phenomemental.pocketbeach.bsp.Writing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/*
 * Sundial 0.10, Today (spine:pocket-beach 1.1111787192, 1.1111787193 and the
 * decisions at 1.11117871991): the dial, live on the real sun; tap it for
 * your days, hold it for where they rest; the day before offered first
 * when its words still wait; her one question, or Sundial's own while she
 * isn't ready; the keep card. Her conversation follows beneath, in the
 * thread AskScreen draws.
 */

/** The beach's day (UTC): one today, everywhere a day is meant (1.111178719915). */
fun beachToday(): LocalDate = Keep.dayOf(System.currentTimeMillis())

/** Sundial's own question for the part of the day, by the phone's clock: "What’s with you this morning?" (sundial.html:2783-2791). */
fun ownQuestion(model: Model, nowMs: Long = System.currentTimeMillis()): String {
    val t = java.time.Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalTime()
    val part = minOf(8, (t.toSecondOfDay() / 9600))
    val words = listOf("tonight", "this dawn", "this early morning", "this morning", "at midday", "this afternoon", "this late afternoon", "this evening", "tonight")[part]
    return Words.sundial(model.app, "1.2", "What’s with you {part}?", "part" to words)
}

@Composable
fun TodayDial(model: Model, nav: Nav) {
    val ink = LocalInk.current
    val app = model.app
    val asking = app.asking
    val context = LocalContext.current

    // The tick: every 30 s the light and shadow move, eased (sundial.html:2787-2800).
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); tick = System.currentTimeMillis() } }
    val today = Keep.dayOf(tick)
    // (b) A new day: older words let go; yesterday's offered first.
    LaunchedEffect(today) { withContext(Dispatchers.IO) { runCatching { app.waiting.letGo(today) } } }

    val place = app.where.place
    val days by produceState<List<Keep.KeptDay>>(emptyList(), model.version, today, asking.lastKept) {
        value = withContext(Dispatchers.IO) { runCatching { keptDays(model) }.getOrDefault(emptyList()) }
    }
    val moments by produceState<List<Long>>(emptyList(), model.version, today, app.waiting.all) {
        // Sundial 0.13.14: what he wrote today, as his now holds it; talk is talk, never a moment of his day.
        value = withContext(Dispatchers.IO) { runCatching { asking.writtenOn(today).map { it.atMs } }.getOrDefault(emptyList()) }
    }
    val state = DialState(days, moments, place?.lat, place?.lon, ZoneId.systemDefault(), tick, asking.lastKept?.let { Keep.dayAddress(it) })
    // Sundial 0.13.13, held: the block being written (agreed with Matthew on 2 December): where his words go, its nine places round
    // the centre, each the same size; today, its nine parts of the day. [showing]: "" today; "part:4"; "block:<name>\n<address>".
    var held by rememberSaveable { mutableStateOf(false) }
    var showing by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable { mutableStateOf<Int?>(null) }
    var choosing by remember { mutableStateOf(false) }
    val view by produceState<BlockDial.View?>(null, held, showing, model.version, today, tick, asking.into, app.waiting.all) {
        value = if (!held) null else withContext(Dispatchers.IO) { runCatching { heldView(model, showing, tick) }.getOrNull() }
    }
    // Sundial 0.10.1: held, the whole dial comes into view, clear of the bar beneath, so no caption is under it.
    val whole = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    // Sundial 0.13.13: and again whenever another view of it opens (a part, a place, Back up), so its nine are seen as they change.
    LaunchedEffect(held, showing) { if (held) runCatching { whole.bringIntoView() } }

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Dial(
            state, answering = asking.stage is Asking.Stage.Thinking || asking.keeping,
            onTap = { if (held) { held = false; picked = null } else nav.go(Screen.Days) },
            onHold = {
                held = !held
                picked = null
                showing = startOf(asking.into)
            },
            modifier = Modifier.widthIn(max = 380.dp).fillMaxWidth().aspectRatio(1f).bringIntoViewRequester(whole),
            held = view.takeIf { held }, picked = picked, onPick = { picked = if (picked == it) null else it },
        )
    }
    // Sundial 0.13.14: a block of his on the dial, and today's page stands aside until he is back at today.
    LaunchedEffect(held, view?.kind) { asking.dialShowsBlock = held && view?.kind == BlockDial.Kind.BLOCK }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { asking.dialShowsBlock = false } }
    val v = view
    if (held && v != null) HeldBeneath(model, nav, v, picked, open = { showing = it; picked = null }, choose = { choosing = true })
    // His now is his days: picked from Your blocks, it opens at today, its nine parts, not at the clock's first digit.
    if (choosing) YourBlocks(model, onPick = { name -> showing = if (name == com.phenomemental.pocketbeach.bsp.Days.NOW) "" else "block:$name\n"; picked = null; choosing = false }, onDone = { choosing = false })
    // Sundial 0.13.12: no line inviting a tap: the tap and the hold stay, quietly, until they become the way to explore his writing.

    // In summer, between midnight and one, the beach's day hasn't turned: said gently, in summer only.
    // True where summer time is an hour ahead of the beach's clock (Britain, Ireland, Portugal); elsewhere the day turns at another hour, and nothing is said.
    val localToday = LocalDate.now()
    val instant = java.time.Instant.ofEpochMilli(tick)
    val rules = ZoneId.systemDefault().rules
    if (localToday != today && rules.isDaylightSavings(instant) && rules.getOffset(instant).totalSeconds == 3600) {
        Text(Words.sundial(app, "1.3", "Your day turns at 1 am in summer."), style = Type.small, color = ink.soft, modifier = Modifier.testTag("summer"))
    }

    // Where he stands: asked once, the phone's rough location; else a town in Settings.
    WhereAsk(model, nav)

}

/**
 * Sundial 0.10, her one question as the dial opens, with his tomorrow line before it; Sundial's own while she isn't ready.
 * Sundial 0.13.12: in Talk, at the head of the conversation, while nothing has been said today; no day waits to be kept, so no
 * Keep yesterday and no keep card.
 */
@Composable
fun Greeting(model: Model) {
    val ink = LocalInk.current
    val asking = model.app.asking
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(30_000); tick = System.currentTimeMillis() } }
    val today = Keep.dayOf(tick)
    if (asking.history.none { Keep.dayOf(it.at) == today }) {
        val g = asking.greeting?.takeIf { it.day == today }
        g?.tomorrow?.let { Text("You said: “Tomorrow, $it.”", style = Type.body.copy(fontStyle = FontStyle.Italic), color = ink.ink, modifier = Modifier.testTag("greet-said")) }
        Text(g?.question ?: ownQuestion(model, tick), style = if (g?.question != null) Type.body.copy(fontSize = Type.heading.fontSize) else Type.heading.copy(fontStyle = FontStyle.Italic), color = ink.ink, modifier = Modifier.testTag(if (g?.question != null) "greet-question" else "own-question"))
    }
}

/**
 * Her reply in Sundial's shape: the reflection upright, the question in
 * italic beneath (sundial.html:2294-2301). Sundial 0.10.2: her words as she
 * wrote them, once checked: a closing sentence ending in "?" is the question,
 * in italic, and what comes before it part one; with no closing question,
 * plain words (HerReply.split).
 */
fun replyShaped(said: String): androidx.compose.ui.text.AnnotatedString = buildAnnotatedString {
    // Sundial 0.10.1 (item 10): checked once more as it is shown: no app line, no keep status, no quote marks wrapping it.
    // Sundial 0.10.2: of what is shown, a closing sentence ending in "?" is her question, in italic, and what comes before it part one; no closing question, plain words.
    val (reflection, question) = com.phenomemental.pocketbeach.bsp.HerReply.split(com.phenomemental.pocketbeach.bsp.Talking.hers(said))
    if (reflection.isNotBlank()) append(reflection.trim())
    if (question.isNotBlank()) {
        if (reflection.isNotBlank()) append("\n")
        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(question.trim()) }
    }
}

/** Where he stands, for the sun: asked once with his permission; declined or unknown, a town chosen in Settings. */
@Composable
private fun WhereAsk(model: Model, nav: Nav) {
    val ink = LocalInk.current
    val app = model.app
    val context = LocalContext.current
    var note by remember { mutableStateOf<String?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        app.where.asked = true
        if (granted && !roughly(context, app.where)) note = "The phone hasn't a fix yet. Choose your town in Settings, or come back in a moment."
    }
    if (app.where.place != null) return
    Column(Modifier.fillMaxWidth().testTag("where-ask"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("The dial follows the real sun where you are. Roughly where is enough: a town.", style = Type.small, color = ink.soft)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (!app.where.asked) TextLink("Use this phone's rough location", {
                if (context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    app.where.asked = true
                    if (!roughly(context, app.where)) note = "The phone hasn't a fix yet. Choose your town in Settings."
                } else ask.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
            }, tag = "where-phone")
            TextLink("Choose a town", { nav.go(Screen.Settings) }, tag = "where-town")
        }
        note?.let { Text(it, style = Type.small, color = ink.crimson) }
    }
}

/**
 * The phone's last known rough fix, rounded to a tenth of a degree, named by
 * the nearest town on the list; kept on the phone, never sent. False when the
 * phone has none to give.
 */
fun roughly(context: android.content.Context, where: WhereHeStands): Boolean {
    if (context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return false
    val lm = context.getSystemService(LocationManager::class.java) ?: return false
    val fix: Location = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER, LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER)
        .mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }.maxByOrNull { it.time } ?: return false
    val (lat, lon) = WhereHeStands.rounded(fix.latitude, fix.longitude)
    val near = runCatching { Towns.all(context).take(20_000).minByOrNull { t -> (t.lat - lat) * (t.lat - lat) + (t.lon - lon) * (t.lon - lon) * Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(lat)) } }.getOrNull()
    where.set(WhereHeStands.Place(near?.let { "near ${it.name}" } ?: "where the phone said", lat, lon, "phone"))
    return true
}
