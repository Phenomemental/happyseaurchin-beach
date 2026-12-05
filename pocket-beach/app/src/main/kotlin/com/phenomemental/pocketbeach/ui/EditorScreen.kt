package com.phenomemental.pocketbeach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.phenomemental.pocketbeach.bsp.Chats
import com.phenomemental.pocketbeach.bsp.OutlineLine
import com.phenomemental.pocketbeach.bsp.Plan
import com.phenomemental.pocketbeach.bsp.Region
import com.phenomemental.pocketbeach.bsp.Seen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Sundial 0.12: a text file in his Sundial folder, opened as plain text, read only. */
@Composable
fun TextFileScreen(model: Model, nav: Nav, name: String) {
    val ink = LocalInk.current
    val app = model.app
    val text by produceState<String?>(null, name, model.version) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                Chats.textFiles(app.folderDir).firstOrNull { it.name == name }?.readText()
            }.getOrNull() ?: ""
        }
    }
    Page(onBack = { nav.back() }, top = { Text(name, style = Type.name, color = ink.ink, maxLines = 1) }) {
        val t = text ?: return@Page
        Label("A text file in your Sundial folder, read only")
        if (t.isEmpty()) Text("This file is empty, or it couldn't be read.", style = Type.aside, color = ink.soft)
        else SelectionContainer { Text(t, style = Type.body, color = ink.ink, modifier = Modifier.testTag("text-file")) }
    }
}
