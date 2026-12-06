package com.phenomemental.pocketbeach.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as Pen
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * 0.8.1, a standard chat (spine:pocket-beach 1.11117871364, Matthew, 1
 * November: "I want a standard chat"); Sundial 0.10, Today: Sundial's
 * tokens and type. Laid out as chat apps are:
 * - a slim top bar: the three lines on the left (Your places, Sundial's
 *   menu), SUNDIAL and the date in the middle, a new conversation on the right;
 * - the thread, his words as bubbles on the right and hers plain on the
 *   left, each card beneath the reply it belongs to, notices as cards;
 * - one input bar at the foot.
 */
@Composable
fun ChatFrame(
    model: Model,
    nav: Nav,
    details: Boolean,
    talk: Boolean = true,
    /** Sundial 0.13.21: false on the welcome, where there is nowhere else to go yet. */
    menu: Boolean = true,
    onTalks: () -> Unit = {},
    onShare: (() -> Unit)? = null,
    onSave: (() -> Unit)? = null,
    input: (@Composable () -> Unit)?,
    scroll: ScrollState,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ink = LocalInk.current
    val asking = model.app.asking
    // Sundial 0.10 (spine:pocket-beach 1.1111787191, 1.1111787197): Sundial at the head, the date beneath it; the three lines open Your places.
    val today = java.time.LocalDate.now()
    val openPlaces = LocalPlaces.current
    Column(Modifier.fillMaxSize().background(ink.paper).windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp).testTag("top-bar"), verticalAlignment = Alignment.CenterVertically) {
            if (menu) RoundMark("Your places", { openPlaces?.invoke() }, tag = "menu") { c -> drawMenu(c) }
            else Box(Modifier.size(80.dp))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("SUNDIAL", style = Type.label.copy(letterSpacing = androidx.compose.ui.unit.TextUnit(0.5f, androidx.compose.ui.unit.TextUnitType.Em)), color = ink.soft, maxLines = 1, modifier = Modifier.testTag("wordmark"))
                Text(today.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.UK)), style = Type.small.copy(fontFeatureSettings = "smcp, lnum"), color = ink.soft, maxLines = 1, modifier = Modifier.testTag("today-date"))
            }
            // Sundial 0.13.12: a new conversation, and this conversation's menu, only in Talk: in Write there is a page, never a
            // conversation to restart. The new conversation's mark is a speech bubble with a plus: it means talk, never a new page.
            if (talk) RoundMark("New conversation", { asking.newConversation() }, tag = "new-conversation", enabled = asking.stage !is Asking.Stage.Thinking && !asking.benchRunning) { c -> drawNewTalk(c) }
            else Box(Modifier.size(80.dp))
            // Sundial 0.13.11: this conversation shared or saved as a file, and his others, behind ⋮, never as lines across the thread.
            if (talk) Box {
                var open by remember { mutableStateOf(false) }
                RoundMark("This conversation", { open = true }, tag = "conversation-menu") { c -> drawDotsUpright(c) }
                androidx.compose.material3.DropdownMenu(open, { open = false }, containerColor = ink.sheet, modifier = Modifier.testTag("conversation-menu-open")) {
                    Text("THIS CONVERSATION", style = Type.label, color = ink.soft, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Share it", style = Type.body, color = if (onShare != null) ink.ink else ink.soft) },
                        onClick = { open = false; onShare?.invoke() }, enabled = onShare != null, modifier = Modifier.testTag("share-talk"),
                    )
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Save it as a file, with its workings", style = Type.body, color = if (onSave != null) ink.ink else ink.soft) },
                        onClick = { open = false; onSave?.invoke() }, enabled = onSave != null, modifier = Modifier.testTag("save-conversation"),
                    )
                    androidx.compose.material3.HorizontalDivider(color = ink.rule)
                    androidx.compose.material3.DropdownMenuItem(
                        text = { Text("Your conversations", style = Type.body, color = ink.ink) },
                        onClick = { open = false; onTalks() }, modifier = Modifier.testTag("talks"),
                    )
                }
            }
        }
        Rule()
        LocalSlip.current?.let { Slip(it.text, it.dismiss) }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
        // Sundial 0.13.11: the line above the box that named her and the shell she wore is gone: since 0.12 she is handed no shell.
        if (input != null) input()
    }
}

/** A round mark to tap: drawn, with its words for those who can't see it. */
@Composable
fun RoundMark(words: String, onClick: () -> Unit, tag: String, enabled: Boolean = true, strong: Boolean = false, lit: Boolean = false, draw: DrawScope.(Color) -> Unit) {
    val ink = LocalInk.current
    val fill = if (strong && enabled) ink.crimson else if (lit) ink.wash else ink.paper.copy(alpha = 0f)
    val mark = if (strong && enabled) ink.paper else ink.crimson
    Box(
        Modifier.size(44.dp).alpha(if (enabled) 1f else 0.38f).background(fill, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = words, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = words }.testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(20.dp)) { draw(mark) }
        // Its words, read by the screen reader and the tests, never shown.
        Text(words, modifier = Modifier.alpha(0f).size(1.dp))
    }
}

private fun DrawScope.pen() = Pen(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

/** Three dots, one above another: this conversation's menu. */
fun DrawScope.drawDotsUpright(color: Color) {
    for (y in listOf(0.18f, 0.5f, 0.82f)) drawCircle(color, radius = size.minDimension * 0.085f, center = Offset(size.width / 2, size.height * y))
}

/** Three lines: the menu. */
fun DrawScope.drawMenu(color: Color) {
    for (y in listOf(0.22f, 0.5f, 0.78f)) drawLine(color, Offset(size.width * 0.1f, size.height * y), Offset(size.width * 0.9f, size.height * y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
}

/** A cross: a new conversation. */
fun DrawScope.drawNew(color: Color) {
    drawLine(color, Offset(size.width / 2, size.height * 0.12f), Offset(size.width / 2, size.height * 0.88f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    drawLine(color, Offset(size.width * 0.12f, size.height / 2), Offset(size.width * 0.88f, size.height / 2), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
}

/** A microphone: his voice. */
fun DrawScope.drawMic(color: Color) {
    val w = size.width
    val h = size.height
    drawRoundRect(color, topLeft = Offset(w * 0.35f, h * 0.05f), size = androidx.compose.ui.geometry.Size(w * 0.3f, h * 0.55f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.15f), style = pen())
    val cup = Path().apply {
        moveTo(w * 0.2f, h * 0.45f)
        cubicTo(w * 0.2f, h * 0.85f, w * 0.8f, h * 0.85f, w * 0.8f, h * 0.45f)
    }
    drawPath(cup, color, style = pen())
    drawLine(color, Offset(w / 2, h * 0.8f), Offset(w / 2, h * 0.97f), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
}

/** An arrow up: send. */
fun DrawScope.drawSend(color: Color) {
    val arrow = Path().apply {
        moveTo(size.width * 0.18f, size.height * 0.48f)
        lineTo(size.width / 2, size.height * 0.14f)
        lineTo(size.width * 0.82f, size.height * 0.48f)
        moveTo(size.width / 2, size.height * 0.14f)
        lineTo(size.width / 2, size.height * 0.9f)
    }
    drawPath(arrow, color, style = pen())
}

/** A square: stop. */
fun DrawScope.drawStop(color: Color) {
    drawRect(color, topLeft = Offset(size.width * 0.22f, size.height * 0.22f), size = androidx.compose.ui.geometry.Size(size.width * 0.56f, size.height * 0.56f))
}
