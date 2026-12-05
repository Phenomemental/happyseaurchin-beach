package com.phenomemental.pocketbeach

import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.phenomemental.pocketbeach.bsp.Cook
import com.phenomemental.pocketbeach.bsp.Days
import com.phenomemental.pocketbeach.bsp.Hatch
import com.phenomemental.pocketbeach.bsp.JsObj
import com.phenomemental.pocketbeach.bsp.Keep
import com.phenomemental.pocketbeach.bsp.Landing
import com.phenomemental.pocketbeach.bsp.Roster
import com.phenomemental.pocketbeach.bsp.str
import com.phenomemental.pocketbeach.net.HttpsWire
import com.phenomemental.pocketbeach.ui.Asking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Sundial 0.13.20 (agreed with Matthew on 5 December): his roster, his blocks
 * in his own groups at place 6 of his shell, drafted for his yes; every list
 * of blocks drawn from it (Your portfolio, the dial's picker, the sheet he
 * points Gemma from), a block not yet placed listed so and placed on his tap;
 * and a pointer at his days handing her his day in words, with no address.
 */
@RunWith(AndroidJUnit4::class)
class YourRosterDeviceTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = Fresh.app
    private val mind = StandIn()
    private val h = Hatch.MATTHEW_HANDLE

    @Before
    fun standIns() {
        app.wire = NowhereWire()
        app.mind = mind
    }

    @After
    fun backAsTheyWere() {
        app.wire = HttpsWire
        app.mind = app.gemma
        app.asking.chooseMode(Asking.Mode.WRITE)
    }

    private fun count(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun say(words: String) {
        compose.waitFor("question")
        compose.onNodeWithTag("question").performTextInput(words)
        compose.tap("ask")
    }

    /** A picture of the screen, kept with the screen tour's (files/screens), for him to look at. */
    private fun shot(name: String) {
        runCatching { androidx.test.espresso.Espresso.closeSoftKeyboard() }
        compose.waitForIdle()
        Thread.sleep(400)
        val picture = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val dir = java.io.File(app.filesDir, "screens").apply { mkdirs() }
        java.io.File(dir, "$name.png").outputStream().use { picture.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** His cook and kernel, brought in as the app opens. */
    private fun cookIn() = compose.waitUntil(15_000) { app.storage.read(Cook.cookOf(h)) != null && app.storage.read(Cook.kernelOf(h)) != null }

    @Test
    fun hisRosterIsDraftedForHisYesAndEveryListOfBlocksIsDrawnFromIt() {
        Fresh.hatched()
        app.asking.chooseMode(Asking.Mode.WRITE)
        check(app.pages.carryOut(app.pages.planKeep("story", JsObj.of("_" to str("A story.")))).ok)
        ActivityScenario.launch(MainActivity::class.java).use {
            cookIn()
            compose.menu("menu-blocks")
            // Before a roster: his own blocks by name, as before, and the offer to draft one.
            compose.waitFor("block:story")
            assertEquals("his cook is on Engine blocks until his roster places it", 0, count("block:${Cook.cookOf(h)}"))
            compose.waitFor("roster-draft")
            assertEquals(0, count("roster-open"))
            compose.tap("roster-draft")
            compose.waitFor("roster-draft-sheet")
            compose.waitFor("roster-drafted:1", "Who Matthew is: the passport others read, and the shell that lists these blocks.")
            assertFalse("the draft writes nothing", Roster.view(h, app.pages).stands)
            shot("0.13.20-01-roster-drafted")
            compose.tap("roster-yes")
            compose.waitFor("roster-said", "Your roster is made")
            compose.waitUntil(10_000) { Roster.view(h, app.pages).stands }
            // His portfolio, group by group: each group's sentence, the story in his own writing, his cook where his roster puts it.
            compose.waitFor("roster-open")
            assertEquals(0, count("roster-draft"))
            val view = Roster.view(h, app.pages)
            assertTrue(view.unplaced.toString(), view.unplaced.isEmpty())
            val writing = view.groups.single { "story" in it.blocks }
            val engine = view.groups.single { Cook.cookOf(h) in it.blocks }
            compose.waitFor("roster-sentence:${writing.address}", "Matthew's own writing and working blocks.")
            compose.waitFor("roster-sentence:${engine.address}")
            compose.waitFor("block:story")
            compose.waitFor("block:${Cook.cookOf(h)}")
            assertEquals(0, count("roster-unplaced"))
            shot("0.13.20-02-portfolio-by-roster")
            // A block made after is listed as not yet placed, never left out; he places it in a group on a tap.
            compose.makeBlock("book")
            compose.waitUntil(10_000) { app.storage.read("book") != null }
            compose.menu("menu-blocks")
            compose.waitFor("roster-unplaced")
            compose.waitFor("block:book")
            compose.onNodeWithTag("roster-place:book").performScrollTo()
            shot("0.13.20-03-not-yet-placed")
            compose.tap("roster-place:book")
            compose.waitFor("roster-place-sheet")
            compose.tap("roster-place-group:${writing.address}")
            compose.waitUntil(10_000) { "book" in Roster.view(h, app.pages).groups.single { it.address == writing.address }.blocks }
            compose.waitUntil(10_000) { count("roster-unplaced") == 0 }
            // His roster opens in his shell, at its place 6, as any block's page does.
            compose.tap("roster-open")
            compose.waitFor("page-name", Hatch.shellOf(h))
            compose.waitFor("page-line:${writing.address}", "Matthew's own writing and working blocks.")
            // The dial's picker: the same groups.
            compose.menu("places-today")
            compose.waitFor("dial")
            compose.waitFor("dial-caption", "Tap the dial to see your blocks")
            compose.onNodeWithTag("dial").performTouchInput { click(center) }
            compose.tap("held-blocks")
            compose.waitFor("your-blocks")
            compose.waitFor("roster-sentence:${writing.address}", "Matthew's own writing and working blocks.")
            compose.waitFor("your-block:story")
            compose.waitFor("your-block:book")
            shot("0.13.20-04-dial-picker-by-roster")
            compose.tap("your-blocks-not-now")
            // The sheet he points Gemma from: the same groups.
            compose.menu("places-talk")
            compose.waitUntil(5_000) { app.asking.mode == Asking.Mode.TALK }
            compose.plus("point")
            compose.waitFor("point-sheet")
            compose.waitFor("roster-sentence:${writing.address}", "Matthew's own writing and working blocks.")
            compose.waitFor("point-block:story")
            shot("0.13.20-05-point-sheet-by-roster")
            compose.tap("point-block:book")
            compose.tap("point-here")
            compose.waitFor("pointer-chip-name", "book")
        }
    }

    @Test
    fun pointingAtHisDaysHandsHerHisDayInWordsAndTheLogHoldsItWordForWord() {
        Fresh.hatched()
        val clock = Landing.emptyClock(Days.NOW_OPENING)
        val note = "Good morning. Welcome to another watch."
        Keep.moment(clock, Keep.Moment(note, System.currentTimeMillis() - 1_000))
        check(app.pages.carryOut(app.pages.planWhole(Days.NOW, clock)).ok)
        mind.talkScript += "A good start to the watch."
        // She walks his days herself, with the walker offered as for any block he points at.
        mind.walkArgs = mapOf("block" to Days.NOW)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            compose.plus("point")
            compose.tap("point-block:${Days.NOW}")
            // His days in words: today, then what he wrote today by its time; no address anywhere on the sheet.
            compose.waitFor("point-where", "Your days")
            compose.waitFor("point-here", "Point at today")
            assertTrue("what he wrote today is offered by its time", compose.anyTagged("point-day:today, "))
            assertFalse("no place is listed by its address", compose.anyTagged("point-place:"))
            shot("0.13.20-06-point-at-your-days")
            compose.tap("point-here")
            compose.waitFor("pointer-chip-name", "today")
            say("Here you are. This is a place in a block with a note from me.")
            compose.waitUntil(20_000) { app.asking.settled && mind.talkMessages.isNotEmpty() }
            val turn = mind.talkMessages.last()
            assertTrue(turn, turn.contains("(He is pointing at what he wrote in his days. His own words, each with the time he wrote it:)\nToday, "))
            assertTrue(turn, Regex("""\n  \d\d:\d\d  Good morning\. Welcome to another watch\.""").containsMatchIn(turn))
            assertFalse("no address is handed her: $turn", Regex("""\d{6,}""").containsMatchIn(turn))
            assertFalse(turn, turn.contains("nothing written here"))
            // The walker is offered for his days as for any block; what she walks there is handed her in words too.
            assertEquals(1, mind.toolTurns.size)
            val walked = mind.walkResults.single()
            assertTrue(walked, walked.startsWith("(His days, read by the app at Today, ") && walked.contains("  Good morning. Welcome to another watch."))
            assertFalse("no address is handed her by her own walk: $walked", Regex("""\d{6,}""").containsMatchIn(walked) || walked.contains("nothing written here"))
            compose.waitFor("say", "A good start to the watch.")
            shot("0.13.20-07-pointed-at-today")
            // The log holds her turn as it went to her, word for word.
            val t = app.asking.transcript()
            assertTrue(t, t.contains("  Her turn as it went to her, word for word:\n" + turn.prependIndent("    | ")))
            assertTrue(t, t.contains("He pointed at today: walked by the app, handed beside his words."))
            assertTrue(t, t.contains("The walker offered for ${Days.NOW}; she walked his days at Today, "))
            assertTrue(t, t.contains("word for word:\n" + walked.prependIndent("    | ")))
        }
    }
}
