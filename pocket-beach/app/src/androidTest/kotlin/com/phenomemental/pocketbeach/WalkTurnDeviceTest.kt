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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Sundial 0.13, the walk (spine:pocket-beach 1.1111787199994): what she
 * walks is handed her as readable text, never JSON; a chip on her reply names
 * it. Sundial 0.13.10, pointing, not naming (1.1111787199998922): she is
 * given the walker while he points at a block, for that block only; a turn
 * with nothing pointed at has no tool, whatever his words name.
 */
@RunWith(AndroidJUnit4::class)
class WalkTurnDeviceTest {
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
        app.walkCheck = null
    }

    private fun membership() = check(app.pages.carryOut(app.pages.planKeep("membership", JsObj.of(
        "_" to str("The membership form, step by step."),
        "1" to str("Agree the categories with David"),
        "2" to JsObj.of("_" to str("ID checks"), "1" to str("Finish the remaining checks"), "2" to str("Log each one in the register")),
    ))).ok)

    private fun pointAtMembership() = app.asking.point(com.phenomemental.pocketbeach.bsp.Pointing.Pointer("membership"))

    private fun say(words: String) {
        compose.waitFor("question")
        compose.onNodeWithTag("question").performTextInput(words)
        compose.tap("ask")
    }

    private fun count(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun aBlockHePointsAtIsWalkedAndHerReplyCarriesAChip() {
        Fresh.hatched()
        membership()
        mind.walkArgs = mapOf("block" to "membership", "spindle" to "2.2")
        mind.talkScript += "At 2.2 it says to log each one in the register."
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            pointAtMembership()
            say("What's at 2.2?")
            compose.waitUntil(20_000) { app.asking.settled && mind.toolTurns.isNotEmpty() }
            assertEquals("offered on this turn", 1, mind.toolTurns.size)
            assertTrue("the walker named for the block he points at", mind.toolJsons.single().contains("he is pointing at membership. Read it,") && mind.toolJsons.single().contains("\"enum\":[\"membership\"]"))
            val handed = mind.walkResults.single()
            assertTrue(handed, handed.contains("(His block membership, walked to 2.2") && handed.contains("    2.2  Log each one in the register"))
            assertTrue("never JSON", !handed.contains("{") && !handed.contains("\"_\""))
            compose.waitFor("say", "log each one in the register")
            compose.waitFor("walked-chip", "walked membership at 2.2")
            // Sundial 0.13.10: the log says what he pointed at, that the app walked it, and what she walked.
            assertTrue(app.asking.transcript(), app.asking.transcript().contains("He pointed at membership: walked by the app, handed beside his words."))
            assertTrue(app.asking.transcript(), app.asking.transcript().contains("The walker offered for membership; she walked membership at 2.2."))
            // Sundial 0.13.11: her call as it came, beside where the app walked.
            assertTrue(app.asking.transcript(), app.asking.transcript().contains("Her calls, as they came: bsp(block “membership”, spindle “2.2”)."))
        }
    }

    @Test
    fun aTurnWithNothingPointedAtHasNoToolWhateverHisWordsName() {
        Fresh.hatched()
        membership()
        mind.walkArgs = mapOf("block" to "membership", "spindle" to "2.2")
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            // His words name the block: nothing is read in, and no walker is offered (no naming in the code).
            say("And what does my membership block say?")
            compose.waitUntil(20_000) { app.asking.settled && mind.talkMessages.isNotEmpty() }
            assertTrue("no tool offered", mind.toolTurns.isEmpty())
            assertFalse(mind.talkMessages[0], mind.talkMessages[0].contains("(He is pointing") || mind.talkMessages[0].contains("(His block"))
            assertEquals(0, count("walked-chip"))
            // Once he points at it, the walker is offered.
            pointAtMembership()
            say("And now?")
            compose.waitUntil(20_000) { app.asking.settled && mind.toolTurns.size == 1 }
            assertEquals(2, mind.talkMessages.size)
        }
    }

    @Test
    fun aPlaceThatIsntThereIsNotWalkedAndSheIsToldPlainly() {
        Fresh.hatched()
        membership()
        mind.walkArgs = mapOf("block" to "membership", "spindle" to "2.9")
        mind.talkScript += "There's no 2.9 in it; it has two ID checks."
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            pointAtMembership()
            say("What's at 2.9?")
            compose.waitUntil(20_000) { app.asking.settled && mind.walkResults.isNotEmpty() }
            assertEquals("There is no place 2.9 in his block membership. Answer him without it.", mind.walkResults.single())
            compose.waitFor("say", "two ID checks")
            compose.waitFor("walked-chip", "looked for 2.9 in membership")
        }
    }

    @Test
    fun whenTheCheckFoundAnAddressAlteredHerWalksStayOnTheGpuAndTheGuardHolds() {
        // Sundial 0.13.2: 19 of 20 on his Pixel, one altered. Her walk isn't moved to the CPU (it swapped engines mid-conversation and
        // was too slow); an address not in the block isn't walked, she is told so, and the chip shows where she looked.
        Fresh.hatched()
        membership()
        app.walkCheck = PocketApp.WalkChecked(19, 20, 1, System.currentTimeMillis(), "Gemma 4 E4B")
        mind.walkArgs = mapOf("block" to "membership", "spindle" to "2.9")
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            pointAtMembership()
            say("What's at 2.9?")
            compose.waitUntil(20_000) { app.asking.settled && mind.walkResults.isNotEmpty() }
            assertEquals(1, mind.toolTurns.size)
            assertTrue("no engine on the CPU asked for", mind.warmed.none { it.processor == "CPU" })
            assertFalse(app.asking.transcript(), app.asking.transcript().contains("on the CPU"))
            assertEquals("There is no place 2.9 in his block membership. Answer him without it.", mind.walkResults.single())
            compose.waitFor("walked-chip", "looked for 2.9 in membership")
        }
    }

    @Test
    fun onAWalkerTurnHerWordsShowAsTheyCome() {
        // Sundial 0.13.4: on his phone a walker turn showed nothing for 107 seconds while she wrote 781 tokens and walked nothing.
        Fresh.hatched()
        membership()
        val hold = java.util.concurrent.CountDownLatch(1)
        mind.toolHold = hold
        // Her first sentence whole before the pause: a sentence still coming is shown once twelve of its words have come, so the
        // filter can catch a copy of his words before any of it shows.
        mind.talkScript += "Three steps stand in it. The second has two checks beneath it, and the third is the agreement to print and sign."
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            pointAtMembership()
            say("What do you make of it?")
            // Half her reply, shown while the turn is still going.
            compose.waitFor("live", "Three steps stand in it.")
            assertTrue("still writing", app.asking.stage is com.phenomemental.pocketbeach.ui.Asking.Stage.Thinking)
            assertEquals("the walker offered on this turn", 1, mind.toolTurns.size)
            hold.countDown()
            compose.waitUntil(20_000) { app.asking.settled }
            compose.waitFor("say", "the agreement to print and sign.")
        }
    }
}
