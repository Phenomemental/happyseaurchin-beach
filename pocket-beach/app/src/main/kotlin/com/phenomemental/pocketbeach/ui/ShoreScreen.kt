package com.phenomemental.pocketbeach.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.phenomemental.pocketbeach.bsp.Asks
import com.phenomemental.pocketbeach.bsp.BlockSummary
import com.phenomemental.pocketbeach.bsp.Copies
import com.phenomemental.pocketbeach.bsp.Hatch
import com.phenomemental.pocketbeach.bsp.HelloWorld
import com.phenomemental.pocketbeach.bsp.Plan
import com.phenomemental.pocketbeach.bsp.Region
import com.phenomemental.pocketbeach.bsp.Seen
import com.phenomemental.pocketbeach.bsp.ShoreView
import com.phenomemental.pocketbeach.bsp.Stamps
import com.phenomemental.pocketbeach.bsp.parseIsoMs
import com.phenomemental.pocketbeach.FOLDER
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ShoreScreen(model: Model, nav: Nav) {
    val ink = LocalInk.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shore by produceState<ShoreView?>(null, model.version) { value = withContext(Dispatchers.IO) { model.pages.shore() } }
    val stamps by produceState(Stamps(), model.version) { value = withContext(Dispatchers.IO) { model.pages.stamps() } }
    var naming by rememberSaveable { mutableStateOf(false) }
    // Renaming and removing: the rows show the two, rather than opening their block.
    var tidying by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    var restoring by remember { mutableStateOf<Copies.Copy?>(null) }
    // Sundial 0.12: his blocks found by name or opening line; the text files in his folder beside them.
    var search by rememberSaveable { mutableStateOf("") }
    val texts by produceState(emptyList<java.io.File>(), model.version) {
        value = withContext(Dispatchers.IO) {
            if (model.app.inFolder && model.app.allFilesAccess()) runCatching { com.phenomemental.pocketbeach.bsp.Chats.textFiles(model.app.folderDir) }.getOrDefault(emptyList()) else emptyList()
        }
    }

    val saveTo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val now = System.currentTimeMillis()
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val text = model.pages.saveCopy(model.app.waiting.text())
                    context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    Copies.read(text).blocks.size
                }
            }
            outcome.onSuccess { n ->
                model.saved(now)
                model.say(Screen.Shore, "Saved a copy of ${Words.count(n, "block")}.")
            }.onFailure { model.say(Screen.Shore, "The copy wasn't saved: ${it.message ?: "the file couldn't be written"}.") }
        }
    }
    val openCopy = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                runCatching { Copies.read(context.contentResolver.openInputStream(uri)!!.use { it.readBytes().toString(Charsets.UTF_8) }) }
            }
            outcome.onSuccess { restoring = it }.onFailure { model.say(Screen.Shore, it.message ?: "That file couldn't be read.") }
        }
    }

    // Sundial 0.13.17 (Matthew, 3 December: "There's no back button on the your pocket screen"): Your portfolio, his own blocks,
    // the menu and a way back to Today at its top like every other page; the engine's blocks are on Engine blocks.
    val h = Hatch.hatched(model.app.storage)
    Page(onBack = { nav.toPlace(Screen.Ask) }, backTag = "portfolio-back", top = { Text("Your portfolio", style = Type.name, color = ink.ink) }) {
        CopyLine(model.lastSavedMs, Copies.reminderDue(model.lastSavedMs, stamps, System.currentTimeMillis()), Copies.changedSince(model.lastSavedMs, stamps), model.app.inFolder) {
            saveTo.launch("pocket-beach-copy-${LocalDate.now()}.json")
        }
        Waiting(model)
        FolderOffer(model, nav)
        OldPlaces(model)

        val loaded = shore ?: return@Page
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Label("Your blocks", Modifier.weight(1f))
            // Sundial 0.12: the walker, his blocks and (with Reach the beach on) the beach's.
            TextLink("Walk a block", { nav.go(Screen.Walker(false, "")) }, tag = "open-walker")
            TextLink("Make a new block", { naming = true }, tag = "new-block")
        }
        // Sundial 0.13.20: once he has a roster, his blocks are listed by it, group by group, every block of his in the group he
        // gave it (the engine's among them, where his roster puts them) and any not yet placed under their own heading. Until
        // then, the list is as it was: his own blocks, the engine's on Engine blocks.
        val listing = rosterListing(model)
        val rostered = listing?.view?.stands == true
        if (h != null) listing?.let { RosterLine(model, nav, it) }
        fun engine(name: String) = h != null && com.phenomemental.pocketbeach.bsp.Engine.isEngine(name, h)
        val all = if (rostered) loaded.mine else loaded.mine.filter { !engine(it.name) }
        if (all.size > 1) PaperField(search, { search = it }, "Find a block by its name or its words", singleLine = true, tag = "pocket-search")
        val mine = search.trim().takeIf { it.isNotEmpty() }?.let { q ->
            all.filter { it.name.contains(q, ignoreCase = true) || it.opening?.contains(q, ignoreCase = true) == true }
        } ?: all
        @Composable fun row(b: BlockSummary) {
            // Renaming and removing are for his own blocks; an engine block opens, as ever.
            if (tidying && !engine(b.name)) TidyRow(b, rename = { renaming = b.name }, remove = { removing = b.name })
            // Sundial 0.12: a block of his opens in the editor, in pscale structure.
            else BlockRow(b, file = if (model.app.inFolder) "${b.name}.json" else null, note = h?.let { portfolioNote(b.name, it) }) { nav.go(Screen.Page(b.name)) }
        }
        Sheet {
            when {
                all.isEmpty() -> Text(
                    "Nothing here yet. Make a new block to begin: its name, and its opening line.",
                    style = Type.aside, color = ink.soft, modifier = Modifier.padding(vertical = 10.dp),
                )
                rostered -> RosterGroups(listing!!, search, unplaced = { b -> PlaceInRoster(model, listing, b.name) }, divided = true) { b -> row(b) }
                mine.isEmpty() -> Text("No block's name or opening line has those words.", style = Type.aside, color = ink.soft, modifier = Modifier.padding(vertical = 10.dp).testTag("search-none"))
                else -> mine.forEachIndexed { i, b ->
                    if (i > 0) Rule()
                    row(b)
                }
            }
        }
        if (mine.isNotEmpty()) TextLink(
            if (tidying) "Done renaming and removing" else "Rename or remove a block",
            { tidying = !tidying },
            tag = "tidy",
        )
        // Sundial 0.11: the files in his folder Sundial can't read as blocks, left as they are.
        SetAsideFiles(loaded.setAside)
        // Sundial 0.12: the text files in his folder, opened as plain text.
        if (texts.isNotEmpty()) {
            Label("Text files in your Sundial folder", Modifier.padding(top = 6.dp))
            Sheet {
                texts.forEachIndexed { i, f ->
                    if (i > 0) Rule()
                    Column(Modifier.fillMaxWidth().clickable { nav.go(Screen.TextFile(f.name)) }.padding(vertical = 12.dp).testTag("textfile:${f.name}")) {
                        Text(f.name, style = Type.name, color = ink.ink)
                    }
                }
            }
        }

        if (h != null) TextLink("Your kernel, cook, passport and shell are on Engine blocks ›", { nav.go(Screen.Recipes) }, tag = "portfolio-engine")

        Column(Modifier.padding(top = 4.dp)) {
            TextLink("Save a copy", { saveTo.launch("pocket-beach-copy-${LocalDate.now()}.json") }, tag = "save-copy")
            // 0.8: the whole copy saved before his shell was made, in the app's own files.
            model.app.hatching.copies().firstOrNull()?.let { before ->
                TextLink("Restore the copy saved before your shell was made", {
                    scope.launch {
                        val read = withContext(Dispatchers.IO) { runCatching { Copies.read(before.readText(Charsets.UTF_8)) } }
                        read.onSuccess { restoring = it }.onFailure { model.say(Screen.Shore, it.message ?: "That copy couldn't be read.") }
                    }
                }, tag = "restore-before-hatch")
            }
            // Sundial 0.13.5: the whole copy saved before blocks came from the beach in place of his, or beside them.
            model.app.beachCopies().firstOrNull()?.let { before ->
                TextLink("Restore the copy saved before blocks came from the beach", {
                    scope.launch {
                        val read = withContext(Dispatchers.IO) { runCatching { Copies.read(before.readText(Charsets.UTF_8)) } }
                        read.onSuccess { restoring = it }.onFailure { model.say(Screen.Shore, it.message ?: "That copy couldn't be read.") }
                    }
                }, tag = "restore-before-beach")
            }
            TextLink("Restore a copy", { openCopy.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }, tag = "restore-copy")
            TextLink("Settings", { nav.go(Screen.Settings) }, tag = "settings")
            TextLink("About", { nav.go(Screen.About) }, tag = "about")
        }
    }

    if (naming) NewBlockDialog(model, onDone = { name ->
        naming = false
        if (name != null) {
            model.changed()
            nav.go(Screen.Page(name))
        }
    })

    renaming?.let { name ->
        RenameDialog(model, name, onDone = { to ->
            renaming = null
            if (to != null) {
                model.changed()
                model.say(Screen.Shore, "Renamed $name to $to.")
            }
        })
    }

    removing?.let { name ->
        RemoveDialog(model, name, model.lastSavedMs) { said ->
            removing = null
            if (said != null) {
                model.changed()
                model.say(Screen.Shore, said)
            }
        }
    }

    restoring?.let { copy ->
        RestoreDialog(copy, mine = shore?.mine?.size ?: 0, onCancel = { restoring = null }) {
            restoring = null
            scope.launch {
                val outcome = withContext(Dispatchers.IO) { runCatching { model.pages.restore(copy); copy.waiting?.let { model.app.waiting.restore(it) } } }
                outcome.onSuccess {
                    parseIsoMs(copy.saved)?.let { saved -> if (saved > (model.lastSavedMs ?: 0)) model.saved(saved) }
                    // 0.8: the shell in the copy, or none: the hatch is looked for again.
                    model.app.hatching.reset()
                    model.changed()
                    model.say(Screen.Shore, "Restored ${Words.count(copy.blocks.size, "block")} from the copy saved ${Words.at(copy.saved)}.")
                }.onFailure { model.say(Screen.Shore, "Nothing was restored: ${it.message ?: "the blocks couldn't be written"}.") }
            }
        }
    }
}

/** When a copy was last saved, and, once three days have passed with changes since, the reminder. */
@Composable
private fun CopyLine(lastSavedMs: Long?, due: Boolean, changed: Boolean, inFolder: Boolean, save: () -> Unit) {
    val ink = LocalInk.current
    // Sundial 0.11: in his folder, his blocks may be in step with his laptop too, so "only on this phone" isn't said.
    val said = when {
        lastSavedMs == null && !changed -> "No copy saved yet. There is nothing to save."
        lastSavedMs == null && inFolder -> "No copy saved yet. Your blocks are in Documents/$FOLDER on this phone."
        lastSavedMs == null -> "No copy saved yet. Your blocks are kept only on this phone."
        changed && inFolder -> "Last copy saved ${Words.at(lastSavedMs)}. Changes since then aren't in a copy yet."
        changed -> "Last copy saved ${Words.at(lastSavedMs)}. Changes since then are only on this phone."
        else -> "Last copy saved ${Words.at(lastSavedMs)}. Nothing has changed since."
    }
    if (due) {
        val days = lastSavedMs?.let { Words.days(it) }
        Notice(
            if (days != null) "It's ${Words.count(days, "day")} since the last copy, and blocks have changed. Save a copy to keep them safe."
            else if (inFolder) "No copy of your blocks has been saved yet."
            else "Your blocks are kept only on this phone, and no copy has been saved yet.",
            link = "Save a copy" to save,
            tag = "copy-reminder",
        )
    } else {
        Text(said, style = Type.aside, color = ink.soft, modifier = Modifier.testTag("last-saved"))
    }
}

/** Sundial 0.13.17: what the two blocks of his the app writes into are, on Your portfolio. */
private fun portfolioNote(name: String, handle: String): String? = when (name) {
    com.phenomemental.pocketbeach.bsp.Days.NOW -> "your days, on the clock: what you write on Today"
    com.phenomemental.pocketbeach.bsp.Days.aheadOf(handle) -> "your To do, pile by pile"
    else -> null
}

@Composable
internal fun BlockRow(b: BlockSummary, file: String? = null, note: String? = null, onOpen: () -> Unit) {
    val ink = LocalInk.current
    Column(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = 12.dp).testTag("block:${b.name}")) {
        Text(b.name, style = Type.name, color = ink.ink)
        note?.let { Text(it, style = Type.small, color = ink.crimson) }
        b.opening?.let { Text(it, style = Type.aside, color = ink.soft, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        // Sundial 0.12: in his folder, each block is a file of its own.
        file?.let { Text(it, style = Type.small, color = ink.soft.copy(alpha = 0.6f), modifier = Modifier.testTag("block-file:${b.name}")) }
    }
}

/** A block's row while renaming and removing: its name, and the two. */
@Composable
private fun TidyRow(b: BlockSummary, rename: () -> Unit, remove: () -> Unit) {
    val ink = LocalInk.current
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp).testTag("tidy:${b.name}"), verticalAlignment = Alignment.CenterVertically) {
        Text(b.name, style = Type.name, color = ink.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.padding(start = 16.dp)) {
            TextLink("Rename", rename, tag = "rename:${b.name}")
            TextLink("Remove", remove, tag = "remove:${b.name}")
        }
    }
}

/** What a block's name means to the app, for the two blocks it finds by name. */
private fun knownBy(name: String): String? = when (name) {
    HelloWorld.SHELL -> "The companion wears this block by its name. Renamed or removed, it's no longer the companion's shell, and Ask offers to make a new one."
    Asks.LOG -> "The companion's Ask log is kept in this block by its name. Renamed or removed, the next Ask starts a new log."
    else -> null
}

@Composable
private fun RenameDialog(model: Model, name: String, onDone: (String?) -> Unit) {
    val ink = LocalInk.current
    val scope = rememberCoroutineScope()
    var typed by rememberSaveable { mutableStateOf(name) }
    var refusal by remember { mutableStateOf<String?>(null) }
    // Sundial 0.11: the block as it stood when the dialog opened; renamed only while it still stands so.
    var seen by remember { mutableStateOf<Seen?>(null) }
    var held by remember { mutableStateOf(false) }
    var opening by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { seen = withContext(Dispatchers.IO) { model.pages.seen(name) } }
    LaunchedEffect(typed) {
        delay(150)
        refusal = withContext(Dispatchers.IO) { model.pages.renameRefusal(name, typed) }
    }
    PaperDialog(
        "Rename $name",
        onDismiss = { onDone(null) },
        actions = {
            Action("Not now", { onDone(null) })
            Action("Rename it", {
                scope.launch {
                    val done = withContext(Dispatchers.IO) { model.pages.rename(name, typed, seen) }
                    when {
                        done.ok -> onDone(typed.trim())
                        done.held -> held = true
                        else -> refusal = done.problem
                    }
                }
            }, enabled = !held && refusal == null && typed.trim() != name && typed.isNotBlank(), strong = true, tag = "rename-block")
        },
    ) {
        if (held) HeldNotice("$name has changed since this was opened, so it wasn't renamed.", again = {
            scope.launch {
                seen = withContext(Dispatchers.IO) { model.pages.seen(name) }
                opening = withContext(Dispatchers.IO) { model.pages.position(Region.POCKET, name)?.text }
                held = false
            }
        }, letGo = { onDone(null) })
        opening?.let { Text("It opens now: ${Words.quoted(it, 120)}", style = Type.small, color = ink.ink) }
        Text("Only the name changes. Every line stays as it is, its opening line too, which you can change.", style = Type.small, color = ink.soft)
        PaperField(typed, { typed = it }, "a new name", singleLine = true, focus = true, tag = "rename-name")
        refusal?.takeIf { typed.trim() != name }?.let { Text(it, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("refusal")) }
        knownBy(name)?.let { Text(it, style = Type.small, color = ink.crimson) }
    }
}

/** Remove a block, on his word: [onDone] with what to say, or null when nothing was removed and nothing need be said. */
@Composable
private fun RemoveDialog(model: Model, name: String, lastSavedMs: Long?, onDone: (String?) -> Unit) {
    val ink = LocalInk.current
    val scope = rememberCoroutineScope()
    // Sundial 0.11: the block as it stood when the dialog opened; removed only while it still stands so.
    var seen by remember { mutableStateOf<Seen?>(null) }
    var held by remember { mutableStateOf(false) }
    var opening by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { seen = withContext(Dispatchers.IO) { model.pages.seen(name) } }
    PaperDialog(
        "Remove $name?",
        onDismiss = { onDone(null) },
        actions = {
            Action("Keep it", { onDone(null) })
            Action("Remove it", {
                scope.launch {
                    val done = withContext(Dispatchers.IO) { model.pages.remove(name, seen) }
                    when {
                        done.ok -> onDone("Removed $name.")
                        done.held -> held = true
                        else -> onDone("$name wasn't removed: ${done.problem}")
                    }
                }
            }, enabled = !held, strong = true, tag = "remove-block")
        },
    ) {
        if (held) HeldNotice("$name has changed since this was opened, so it wasn't removed.", again = {
            scope.launch {
                seen = withContext(Dispatchers.IO) { model.pages.seen(name) }
                opening = withContext(Dispatchers.IO) { model.pages.position(Region.POCKET, name)?.text }
                held = false
            }
        }, letGo = { onDone(null) })
        opening?.let { Text("It opens now: ${Words.quoted(it, 120)}", style = Type.small, color = ink.ink) }
        Text(
            if (model.app.inFolder) "It leaves Documents/$FOLDER, every line of it, and any copy your sync keeps in step with that folder."
            else "It leaves this phone, every line of it.",
            style = Type.body, color = ink.ink,
        )
        Text(
            if (lastSavedMs == null) "No copy has been saved, so once it's removed it can't be brought back."
            else "Only a copy saved before now can bring it back (the last was saved ${Words.at(lastSavedMs)}), and restoring a copy replaces every block.",
            style = Type.small, color = ink.crimson,
        )
        knownBy(name)?.let { Text(it, style = Type.small, color = ink.crimson) }
    }
}

@Composable
internal fun NewBlockDialog(model: Model, onDone: (String?) -> Unit) {
    val ink = LocalInk.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf("") }
    // Sundial 0.12: a new block starts as its opening line, his own; with none written, the beach's ("garden at pocket.").
    var root by rememberSaveable { mutableStateOf("") }
    var plan by remember { mutableStateOf<Plan?>(null) }
    var problem by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(name, root) {
        problem = null
        if (name.isBlank()) { plan = null; return@LaunchedEffect }
        delay(150)
        plan = withContext(Dispatchers.IO) {
            if (root.isBlank()) model.pages.planNewBlock(name)
            else model.pages.planKeep(name, com.phenomemental.pocketbeach.bsp.JsObj.of("_" to com.phenomemental.pocketbeach.bsp.str(root.trim())))
        }
    }
    PaperDialog(
        "A new block",
        onDismiss = { onDone(null) },
        actions = {
            Action("Not now", { onDone(null) })
            Action("Make it", {
                val p = plan ?: return@Action
                scope.launch {
                    val done = withContext(Dispatchers.IO) { model.pages.carryOut(p) }
                    if (done.ok) onDone(p.block) else problem = done.problem
                }
            }, enabled = plan?.call != null, strong = true, tag = "make-block")
        },
    ) {
        // Sundial 0.13.19: the opening line frames every line beneath it, so it is a sentence that stands alone (well-formed 2.1).
        Text("Give it a name, and its opening line: a full sentence saying what the block is for. It frames every line beneath it, so it stands alone, not as a title.", style = Type.small, color = ink.soft)
        PaperField(name, { name = it }, "garden, letters, the year…", singleLine = true, focus = true, tag = "block-name")
        PaperField(root, { root = it }, "Its opening line", minLines = 1, tag = "block-root")
        val p = plan
        when {
            problem != null -> Text(problem!!, style = Type.small, color = ink.crimson)
            p?.refusal != null -> Text(p.refusal!!, style = Type.small, color = ink.crimson, modifier = Modifier.testTag("refusal"))
            p != null -> Text("Its opening line will be ${Words.quoted(p.text)}", style = Type.small, color = ink.soft)
        }
    }
}

@Composable
private fun RestoreDialog(copy: Copies.Copy, mine: Int, onCancel: () -> Unit, onRestore: () -> Unit) {
    val ink = LocalInk.current
    PaperDialog(
        "Restore this copy?",
        onDismiss = onCancel,
        actions = {
            Action("Keep my blocks", onCancel)
            Action("Replace my blocks", onRestore, strong = true, tag = "replace-blocks")
        },
    ) {
        Text(
            "The copy was saved ${Words.at(copy.saved)} and holds ${Words.count(copy.blocks.size, "block")}.",
            style = Type.body, color = ink.ink,
        )
        Text(
            "Restoring puts it in place of every block on this phone. The ${Words.count(mine, "block")} here now will be replaced, " +
                "and anything made or changed since the copy was saved will be lost. This can't be undone.",
            style = Type.small, color = ink.crimson,
        )
    }
}

/**
 * Sundial 0.12 (spine:pocket-beach 1.111178719992): a shell made before
 * still holds his three lines (its place 6) and the friend line (7.2), which
 * nothing reads now. Shown here, and removed only on his yes, written whole
 * through the guard: held if his shell changed since this was shown.
 */
@Composable
private fun OldPlaces(model: Model) {
    val ink = LocalInk.current
    val app = model.app
    val scope = rememberCoroutineScope()
    val places by produceState(emptyList<String>(), model.version) { value = withContext(Dispatchers.IO) { runCatching { Hatch.oldPlaces(app.storage) }.getOrDefault(emptyList()) } }
    var asking by remember { mutableStateOf(false) }
    var said by remember { mutableStateOf<String?>(null) }
    if (places.isEmpty() && said == null) return
    Column(Modifier.fillMaxWidth().testTag("old-places"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        said?.let { Text(it, style = Type.small, color = ink.soft, modifier = Modifier.testTag("old-places-said")) }
        if (places.isEmpty()) return@Column
        Text(
            "Your shell still holds " + listOfNotNull(
                "your three lines (its place ${Hatch.PLACES})".takeIf { Hatch.PLACES in places },
                "the line on how she talks (${Hatch.HER}.2)".takeIf { "${Hatch.HER}.2" in places },
            ).joinToString(" and ") + ". Nothing reads them since Sundial 0.12.",
            style = Type.small, color = ink.soft,
        )
        if (!asking) TextLink("Remove them from your shell", { asking = true }, tag = "old-places-remove")
        else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Action("Yes, remove them", {
                scope.launch {
                    val done = withContext(Dispatchers.IO) {
                        val h = Hatch.hatched(app.storage) ?: return@withContext null
                        val seen = app.pages.seen(Hatch.shellOf(h))
                        val whole = Hatch.withoutOldPlaces(app.storage) ?: return@withContext null
                        app.pages.carryOut(app.pages.planWhole(Hatch.shellOf(h), whole), seen)
                    }
                    asking = false
                    said = when {
                        done == null -> "There was nothing to remove."
                        done.ok -> "Removed from your shell."
                        done.held -> "Your shell changed since this was shown, so nothing was written."
                        else -> "They weren't removed: ${done.problem}"
                    }
                    model.changed()
                }
            }, Modifier.weight(1f), strong = true, tag = "old-places-yes")
            Action("Not now", { asking = false }, Modifier.weight(1f), tag = "old-places-not-now")
        }
    }
}
