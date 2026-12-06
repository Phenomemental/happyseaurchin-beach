package com.phenomemental.pocketbeach

import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/** Helpers for the screen tests: an empty pocket to start from, and the taps Matthew makes. */
object Fresh {
    val app: PocketApp get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as PocketApp

    /** Clear every block and the last-saved time, then open the app on the Shore. */
    fun open(): ActivityScenario<MainActivity> {
        clear()
        return ActivityScenario.launch(MainActivity::class.java)
    }

    /** Ask's stage and the bench's, in a line, for a wait that times out. */
    fun state(): String {
        val a = app.asking
        val stage = a.stage
        val note = a.history.lastOrNull()?.note?.takeIf { it.isNotEmpty() }?.let { ": $it" }.orEmpty() +
            a.history.lastOrNull()?.waiting?.let { " (waiting: ${it::class.simpleName})" }.orEmpty()
        val bench = app.benching.stage.let { b -> b::class.simpleName + ((b as? com.phenomemental.pocketbeach.ui.Benching.Stage.Failed)?.why?.let { ": $it" }.orEmpty()) }
        return "Ask: ${stage::class.simpleName}$note; its lock ${if (a.lockedForTests) "held" else "free"}; " +
            "the last exchange: ${a.history.lastOrNull()?.let { "${it.question.take(60)} / ${it.note}" }}. The bench: $bench."
    }

    /**
     * Sundial 0.11: the folder tests' own folder, Documents/Sundial-test. No
     * test touches Documents/Sundial: should the tests ever run on his phone,
     * his blocks stay where they are.
     */
    val testFolder: File
        get() = File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS), "Sundial-test")

    /** Empty the tests' own folder, and only that one. */
    fun clearTestFolder() {
        val f = testFolder
        check(f.name == "Sundial-test") { "the tests clear their own folder only" }
        runCatching { f.deleteRecursively() }
    }

    fun clear() {
        // Rockpool: the test before left Ask, and its close may still be writing his history into the pocket about to be cleared.
        app.asking.awaitClosing()
        // Sundial 0.13.20: and the screen last left may still be bringing his cook and kernel up, listing them in his shell.
        app.hatching.awaitSettled()
        // Sundial 0.13.12: the tests talk with her unless they say otherwise; writing goes to today's page.
        app.asking.chooseInto(com.phenomemental.pocketbeach.bsp.Writing.Into.Today)
        app.asking.chooseMode(com.phenomemental.pocketbeach.ui.Asking.Mode.TALK)
        // Sundial 0.13.21: with no shell the app opens on the sundial and its welcome. The tests that begin on Your portfolio with
        // no shell, as every version before did, still do; the welcome's own tests say otherwise.
        app.opensOnPortfolioForTests = true
        // Sundial 0.11: every test begins with the blocks in the app's own files, the tests' own folder in place of his, and emptied.
        app.accessForTests = null
        app.folderForTests = testFolder
        app.ownFilesForTests()
        clearTestFolder()
        File(app.filesDir, "regions").deleteRecursively()
        File(app.filesDir, "copies-before-folder").deleteRecursively()
        // 0.8: the hidden region shut again, the hatch forgotten, and the copies saved before one.
        app.storage.shut()
        app.hatching.reset()
        File(app.filesDir, com.phenomemental.pocketbeach.ui.Hatching.COPIES).deleteRecursively()
        // Sundial 0.13.5: the copies saved before blocks came from the beach.
        File(app.filesDir, com.phenomemental.pocketbeach.PocketApp.BEACH_COPIES).deleteRecursively()
        // 0.9.1: what the app shipped last, and the new sentences shown him beside his: a fresh phone has neither.
        app.filesDir.listFiles()?.filter { it.name.startsWith("shipped-") }?.forEach { it.delete() }
        File(app.filesDir, com.phenomemental.pocketbeach.ui.Hatching.OFFERED).delete()
        // 0.7: the app's copies of what she last saw.
        File(app.filesDir, com.phenomemental.pocketbeach.ui.Asking.COPIES).delete()
        app.lastSavedMs = null
        // Sundial 0.12: Reach the beach off, as on a fresh phone; the conversations kept inside the app forgotten.
        app.reachBeach = false
        File(app.filesDir, com.phenomemental.pocketbeach.ui.Asking.TALKS).deleteRecursively()
        app.asking.reset()
        app.benching.reset()
        app.inbox = null
        app.getSharedPreferences("posts", 0).edit().clear().commit()
        app.unsent.clear()
        app.connectedForTests = null
        // The tests read the workings; the pictures of the new Ask turn them off.
        app.showDetails = true
        // 0.6.4: the ask log is off by default; the tests read it, so it is on here, and off where a test says so.
        app.keepAskLog = true
        for (job in com.phenomemental.pocketbeach.model.Job.values()) app.set(job, com.phenomemental.pocketbeach.model.JobSettings.of(job))
        // A download kept part way, or a failure recorded, but never the model itself.
        File(app.getExternalFilesDir(null), "models/${com.phenomemental.pocketbeach.model.ModelStore.FILE}.part").delete()
        app.getSharedPreferences("model", 0).edit().remove("failed").commit()
        // Sundial 0.10: the app's own files and settings: his words waiting, the notes he sent, where he stands.
        app.waiting.clear()
        app.notesSent.clear()
        app.where.set(null)
        app.where.asked = false
        // The dial asks her its one question once a day as it opens; here today counts as asked, so a test's
        // first words are the first she is given. The greeting's own test clears it (ungreeted).
        app.getSharedPreferences("sundial", 0).edit().clear().putString("day", com.phenomemental.pocketbeach.bsp.Keep.dayOf(System.currentTimeMillis()).toString()).commit()
    }

    /** Sundial 0.10: the dial's question not yet asked today. */
    fun ungreeted() {
        app.getSharedPreferences("sundial", 0).edit().clear().commit()
    }

    /** A pocket hatched as [handle] with [passport] adopted, her shell named Gemma, before the app opens. */
    fun hatched(
        handle: String = com.phenomemental.pocketbeach.bsp.Hatch.MATTHEW_HANDLE,
        passport: com.phenomemental.pocketbeach.bsp.JsObj = com.phenomemental.pocketbeach.bsp.JsObj.of(
            "_" to com.phenomemental.pocketbeach.bsp.str("Matthew Bushell — digital social innovator."),
            "1" to com.phenomemental.pocketbeach.bsp.str("The heart."),
        ),
    ) {
        clear()
        com.phenomemental.pocketbeach.bsp.HelloWorld.makeShell(app.pages, com.phenomemental.pocketbeach.bsp.Talks.SHELL_RECIPE)
        check(app.pages.carryOut(app.pages.planAdd(com.phenomemental.pocketbeach.bsp.HelloWorld.SHELL, "", "Matthew calls me Gemma.")).ok)
        val planned = com.phenomemental.pocketbeach.bsp.Hatch.plan(handle, passport, app.pages, app.storage, System.currentTimeMillis(), "Adopted on this phone for the test.")
        com.phenomemental.pocketbeach.bsp.Hatch.carryOut(planned, app.pages, app.storage).problem?.let { error("The hatch: $it") }
    }
}

/**
 * Tap what carries [tag], scrolling it into view first when it stands on a
 * scrolling page (the foot of a page and a dialog don't scroll). The page
 * resizes as the keyboard comes or goes, so the tap waits until what it
 * taps has stopped moving, and lands on it.
 */
fun ComposeTestRule.tap(tag: String) {
    waitUntil(10_000) { onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
    val node = onNodeWithTag(tag, useUnmergedTree = true)
    fun scroll() = try {
        node.performScrollTo()
    } catch (_: AssertionError) {
    }
    scroll()
    var last: androidx.compose.ui.geometry.Rect? = null
    var still = 0
    val until = System.currentTimeMillis() + 5_000
    while (still < 3 && System.currentTimeMillis() < until) {
        Thread.sleep(100)
        waitForIdle()
        val now = node.fetchSemanticsNode().boundsInRoot
        if (now == last) still++ else {
            still = 0
            last = now
        }
    }
    scroll()
    node.performClick()
}

fun ComposeTestRule.waitFor(tag: String, text: String? = null, timeoutMs: Long = 10_000) {
    val matcher = if (text == null) hasTestTag(tag) else hasTestTag(tag) and hasText(text, substring = true)
    try {
        waitUntil(timeoutMs) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
        // What the app was doing, so a wait that never ends says why.
        throw AssertionError("No \"$tag\"${text?.let { " saying \"$it\"" }.orEmpty()} after $timeoutMs ms. ${Fresh.state()}", e)
    }
}

/** Sundial 0.13.12: the + in the message box: open it, then tap [item] ("point", "paperclip", "actions"). */
fun ComposeTestRule.plus(item: String) {
    tap("plus")
    tap(item)
}

/** Sundial 0.13.11: this conversation's menu, ⋮ at the top right: open it, then tap [item] ("talks", "share-talk", "save-conversation"). */
fun ComposeTestRule.conversationMenu(item: String) {
    tap("conversation-menu")
    tap(item)
}

/** 0.8.1: Ask's menu, top left in the chat's bar: open it, then tap [item]. */
fun ComposeTestRule.menu(item: String) {
    tap("menu")
    tap(item)
}

/** Make a block by tapping "Make a new block" and typing its name. */
fun ComposeTestRule.makeBlock(name: String) {
    tap("new-block")
    waitFor("block-name")
    onNodeWithTag("block-name").performTextInput(name)
    waitUntil(10_000) { onAllNodes(hasTestTag("make-block") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
    onNodeWithTag("make-block").performClick()
    // Sundial 0.13.19: a new block opens on its page, as its opening line.
    waitFor("page-line:", "$name at pocket.")
}

/** Sundial 0.13.19: on a block's page, send [words] from its box, one line kept whole; waits until it is kept, at [at] when given. */
fun ComposeTestRule.sendLine(words: String, at: String? = null) {
    waitFor("page-words")
    onNodeWithTag("page-words").performTextInput(words)
    waitUntil(10_000) { onAllNodes(hasTestTag("page-send") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
    tap("page-send")
    waitFor("page-note", if (at != null) "Kept, whole, at $at." else "Kept")
    waitUntil(10_000) { onNodeWithTag("page-words").fetchSemanticsNode().config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.EditableText)?.text.isNullOrEmpty() }
}

/** Sundial 0.13.19: whether anything on screen carries a test tag beginning [prefix]. */
fun ComposeTestRule.anyTagged(prefix: String): Boolean = onAllNodes(
    androidx.compose.ui.test.SemanticsMatcher("tag starts $prefix") { it.config.getOrNull(androidx.compose.ui.semantics.SemanticsProperties.TestTag)?.startsWith(prefix) == true },
    useUnmergedTree = true,
).fetchSemanticsNodes().isNotEmpty()

