package com.phenomemental.pocketbeach

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.phenomemental.pocketbeach.bsp.JsObj
import com.phenomemental.pocketbeach.bsp.str
import com.phenomemental.pocketbeach.net.HttpsWire
import com.phenomemental.pocketbeach.ui.Received
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Sundial 0.12, the plain chat (spine:pocket-beach 1.111178719993): a block
 * added with the paperclip is read into her turn as text in pscale structure
 * and shown as a chip on his message; nothing beneath her reply but her words;
 * the conversation kept and listed; text shared in lands as a file added.
 */
@RunWith(AndroidJUnit4::class)
class ChatDeviceTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = Fresh.app
    private val mind = StandIn()

    @Before
    fun standIns() {
        app.wire = NowhereWire()
        app.mind = mind
    }

    @After
    fun backAsTheyWere() {
        app.wire = HttpsWire
        app.mind = app.gemma
    }

    private fun say(words: String) {
        compose.waitFor("question")
        compose.onNodeWithTag("question").performTextInput(words)
        compose.tap("ask")
    }

    private fun count(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun aBlockPointedAtIsWalkedIntoHisTurnAndShownAsAChip() {
        // Sundial 0.13.10: his own blocks are pointed at, not attached; the paperclip is for files from outside his pocket.
        Fresh.hatched()
        check(app.pages.carryOut(app.pages.planKeep("orchard", JsObj.of("_" to str("The orchard."), "1" to str("Prune the apples")))).ok)
        mind.talkScript += "An orchard with apples to prune. When will you start?"
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            compose.plus("paperclip")
            compose.waitFor("attach-said", "Your own blocks you point at instead")
            assertEquals("the paperclip lists none of his blocks", 0, compose.onAllNodes(androidx.compose.ui.test.hasTestTag("attach-block:orchard"), useUnmergedTree = true).fetchSemanticsNodes().size)
            compose.tap("attach-done")
            compose.plus("point")
            compose.waitFor("point-sheet")
            compose.tap("point-block:orchard")
            compose.tap("point-here")
            compose.waitUntil(10_000) { app.asking.pointers.any { it.block == "orchard" } }
            say("What do you make of this?")
            compose.waitUntil(20_000) { app.asking.settled && mind.talkMessages.isNotEmpty() }
            val turn = mind.talkMessages.last()
            assertTrue(turn, turn.contains("What do you make of this?\n\n(He is pointing at his block orchard. The app walked it, as bsp() reads it:"))
            assertTrue(turn, turn.contains(":)\nThe orchard.\n  1  Prune the apples"))
            assertTrue(turn, turn.startsWith("(It is "))
            compose.waitFor("say", "An orchard with apples to prune.")
            assertEquals("the chip on his message", 1, count("file-chip"))
            assertTrue("the pointer stays on for his next message", app.asking.pointers.isNotEmpty())
            // Nothing set out beneath her reply: the plain chat walks no recipe.
            assertEquals(0, count("yes"))
            // Kept, and listed.
            val kept = app.asking.keptTalks()
            assertTrue(kept.isNotEmpty())
            assertEquals("What do you make of this?", kept.first().exchanges.last().his)
            assertEquals("orchard", kept.first().exchanges.last().files.single().name)
            compose.conversationMenu("talks")
            compose.waitFor("talk:${kept.first().startedMs}")
        }
    }

    /** A big block pointed at is handed her as its top lines as bsp() reads them, never whole; a place in it, by the point sheet. */
    @Test
    fun aBigBlockPointedAtIsGivenAsItsTopLinesAndAPlaceInItByThePointSheet() {
        Fresh.hatched()
        val long = "words ".repeat(60).trim()
        val big = JsObj.of("_" to str("The book, chapter by chapter."))
        for (i in 1..9) big["$i"] = JsObj.of("_" to str("Chapter $i"), *(1..9).map { j -> "$j" to str("Scene $i.$j: $long") }.toTypedArray())
        check(app.pages.carryOut(app.pages.planKeep("book", big)).ok)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            compose.plus("point")
            compose.tap("point-block:book")
            compose.tap("point-here")
            compose.waitFor("pointer-chip-name", "book")
            say("What do you make of it?")
            compose.waitUntil(20_000) { app.asking.settled && mind.talkMessages.isNotEmpty() }
            val turn = mind.talkMessages.last()
            assertTrue(turn, turn.contains("(He is pointing at his block book. The app walked it, as bsp() reads it: the start of its opening line and of each part's, and how many lines stand beneath each part; then its shape, worked out by the app:)\nThe book, chapter by chapter.\n  1  Chapter 1  (9 beneath)"))
            assertTrue("no scene, and never JSON", !turn.contains("Scene") && !turn.contains("{"))
            // A second pointer, at a place three deep in the sheet: chapter 3, then its second scene.
            compose.plus("point")
            compose.tap("point-block:book")
            compose.tap("point-deeper:3")
            compose.waitFor("point-where", "book at 3")
            compose.tap("point-place:3.2")
            compose.waitUntil(10_000) { app.asking.pointers.size == 2 }
            say("And this scene?")
            compose.waitUntil(20_000) { app.asking.settled && mind.talkMessages.size == 2 }
            val second = mind.talkMessages.last()
            assertTrue(second, second.contains("(He is pointing at his block book."))
            assertTrue(second, second.contains("(He is pointing at 3.2 in his block book. The app walked to it:"))
            assertTrue(second, second.contains("3.2  Scene 3.2:"))
            assertFalse(second, second.contains("Scene 3.3"))
            // A new chat starts with nothing pointed at.
            app.asking.newConversation()
            compose.waitUntil(5_000) { app.asking.pointers.isEmpty() }
        }
    }

    @Test
    fun textSharedInLandsAsAFileAdded() {
        Fresh.hatched()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            app.inbox = Received("Bring the seeds and the twine.", "list.txt")
            compose.waitUntil(10_000) { app.asking.attached.any { it.name == "list.txt" } }
            compose.waitFor("file-chip")
            assertTrue(app.asking.attached.single().text.contains("Bring the seeds"))
            assertTrue("the inbox is emptied", app.inbox == null)
        }
    }
}
