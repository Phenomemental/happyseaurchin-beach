package com.phenomemental.pocketbeach

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.phenomemental.pocketbeach.bsp.NothingRead
import com.phenomemental.pocketbeach.bsp.Pointing
import com.phenomemental.pocketbeach.net.HttpsWire
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Sundial 0.13.3 (spine:pocket-beach 1.1111787199994, revised 23 November),
 * his two turns on his phone at 14:58: she wrote a pretend bsp call and an
 * invented passport as if read. A reply that writes a tool call or "data
 * received" with nothing read is marked so, plainly. Sundial 0.13.10,
 * pointing, not naming (1.1111787199998922): his words naming his passport
 * read nothing in; he points at it, and the app walks it and hands her the
 * walk, turn after turn, until he lifts the pointer.
 */
@RunWith(AndroidJUnit4::class)
class ReadFirstDeviceTest {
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

    private val passport = Pointing.Pointer("passport:Phenomemental")

    @Test
    fun hisWordsNamingHisPassportReadNothingAndAPretendReadIsMarked() {
        Fresh.hatched()
        mind.talkScript += "```tool_code\nprint(bsp(block=\"passport:Phenomemental\"))\n```\nData received. Your passport says you belong to the Temporal Weavers Guild, as a Sovereign Observer."
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            say("what does my passport tell you about how to work with me")
            compose.waitUntil(20_000) { app.asking.settled && mind.talkMessages.size == 1 }
            val first = mind.talkMessages[0]
            assertFalse("nothing read in because his words named it: $first", first.contains("(His block") || first.contains("(He is pointing"))
            assertTrue(first, first.endsWith("\nwhat does my passport tell you about how to work with me"))
            assertEquals("no walker offered", 0, mind.toolTurns.size)
            // She wrote a pretend call and data as if read, with nothing read: marked so, plainly, her words as she wrote them.
            compose.waitFor("nothing-read", NothingRead.SAID)
            compose.waitFor("say", "Temporal Weavers Guild")
            assertTrue(app.asking.transcript(), app.asking.transcript().contains(NothingRead.SAID))
        }
    }

    @Test
    fun aPointerIsWalkedWithEachMessageUntilHeLiftsIt() {
        Fresh.hatched()
        mind.talkScript += "It says short sentences, one thing at a time."
        mind.talkScript += "Kindness first, at its heart."
        mind.talkScript += "Of course."
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            app.asking.point(passport)
            compose.waitFor("pointer-chip-name", "passport:Phenomemental")
            say("how should you work with me?")
            compose.waitUntil(20_000) { app.asking.settled && mind.talkMessages.size == 1 }
            val first = mind.talkMessages[0]
            assertTrue(
                first,
                first.contains(
                    "how should you work with me?\n\n" +
                        "(He is pointing at his block passport:Phenomemental. The app walked it, as bsp() reads it: the start of its opening line and of each part's, and how many lines stand beneath each part; then its shape, worked out by the app:)\n" +
                        "Matthew Bushell — digital social innovator.\n  1  The heart.",
                ),
            )
            assertEquals("the walker offered", 1, mind.toolTurns.size)
            assertTrue(mind.toolJsons[0], mind.toolJsons[0].contains("he is pointing at passport:Phenomemental. Read it,"))
            compose.waitFor("file-chip-pointed", "you pointed here: Sundial walked its top lines")
            // Still pointed at: walked and handed again with his next words, as what she was handed is let go after each turn.
            say("and at its heart?")
            compose.waitUntil(20_000) { app.asking.settled && mind.talkMessages.size == 2 }
            assertTrue(mind.talkMessages[1], mind.talkMessages[1].contains("(He is pointing at his block passport:Phenomemental."))
            assertEquals(2, mind.toolTurns.size)
            assertEquals(2, mind.forgotten.size)
            // Lifted: nothing handed, no walker.
            compose.tap("pointer-lift")
            compose.waitUntil(5_000) { app.asking.pointers.isEmpty() }
            say("thanks")
            compose.waitUntil(20_000) { app.asking.settled && mind.talkMessages.size == 3 }
            assertFalse(mind.talkMessages[2], mind.talkMessages[2].contains("(He is pointing"))
            assertEquals(2, mind.toolTurns.size)
            assertTrue(app.asking.transcript(), app.asking.transcript().contains("He pointed at passport:Phenomemental: walked by the app, handed beside his words."))
        }
    }

    @Test
    fun aRealWalkIsNotMarked() {
        Fresh.hatched()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            app.asking.point(passport)
            mind.walkArgs = mapOf("block" to "passport:Phenomemental", "spindle" to "1")
            mind.talkScript += "Data received: at 1 it says The heart."
            say("what's at 1?")
            compose.waitUntil(20_000) { app.asking.settled && mind.walkResults.isNotEmpty() }
            assertTrue(mind.walkResults.single(), mind.walkResults.single().contains("1  The heart."))
            compose.waitFor("walked-chip", "walked passport:Phenomemental at 1")
            assertEquals("a real walk: nothing to mark", 0, count("nothing-read"))
        }
    }

    @Test
    fun aReplyAnsweringFromAFileHeAddedIsNotMarked() {
        // His phone, 19:21: "Read the attached. Learn it.", with a file added with the paperclip; her summary named the
        // protocol ("BSP (Block-Spindle-Point)") and the mark fired, though she answered from the file he gave her.
        Fresh.hatched()
        mind.talkScript += "I have read and fully learned the content of His file 02-bsp-walker.md. The documentation describes the **BSP (Block-Spindle-Point)** protocol. Data received and understood."
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            app.asking.attach(com.phenomemental.pocketbeach.bsp.Chats.Attached("02-bsp-walker.md", "# The BSP walker\n\nBSP is a pure resolution algorithm for pscale JSON blocks.", block = false))
            say("Read the attached. Learn it.")
            compose.waitUntil(20_000) { app.asking.settled && mind.talkMessages.size == 1 }
            compose.waitFor("say", "Block-Spindle-Point")
            assertEquals("a file he added: nothing to mark", 0, count("nothing-read"))
            assertFalse(app.asking.transcript(), app.asking.transcript().contains(NothingRead.SAID))
        }
    }
}
