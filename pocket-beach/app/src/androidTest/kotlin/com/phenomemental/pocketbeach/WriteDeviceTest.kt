package com.phenomemental.pocketbeach

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.phenomemental.pocketbeach.bsp.Days
import com.phenomemental.pocketbeach.bsp.JsObj
import com.phenomemental.pocketbeach.bsp.Keep
import com.phenomemental.pocketbeach.bsp.Region
import com.phenomemental.pocketbeach.bsp.Writing
import com.phenomemental.pocketbeach.bsp.parseJson
import com.phenomemental.pocketbeach.bsp.str
import com.phenomemental.pocketbeach.net.HttpsWire
import com.phenomemental.pocketbeach.ui.Asking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Sundial 0.13.12, Write (agreed with Matthew on 2 December): talk with
 * Gemma, or write into his blocks. What he writes is kept whole, where the
 * chip says, with nothing of hers; the screen follows the chip: in Write, the
 * dial and the page he writes into, no conversation to restart; in Talk, the
 * conversation.
 */
@RunWith(AndroidJUnit4::class)
class WriteDeviceTest {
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

    private fun count(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    private fun write(words: String) {
        compose.waitFor("question")
        compose.onNodeWithTag("question").performTextInput(words)
        compose.tap("ask")
    }

    @Test
    fun hisWritingIsKeptWholeOnTodaysPageAndSheIsNeverAsked() {
        Fresh.hatched()
        app.asking.chooseInto(Writing.Into.Today)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("write-page")
            compose.waitFor("dial")
            compose.waitFor("where", "Today")
            // In Write there is no conversation to restart.
            assertEquals(0, count("new-conversation"))
            assertEquals(0, count("conversation-menu"))
            val words = "I'm going to tidy the house, do the ironing and take the dog for a walk.\n\nThen the gym: I keep saying I'll look at joining one."
            write(words)
            compose.waitFor("write-entry", "Then the gym: I keep saying I'll look at joining one.")
            assertTrue("the box empties", app.asking.question.isEmpty())
            // Kept whole in his now at today, at its minute; nothing placed, no line of hers; her model never asked.
            val today = Keep.dayOf(System.currentTimeMillis())
            val day = Keep.days(app.storage.read(Days.NOW)?.let(::parseJson), null, today).single { it.date == today }
            assertEquals(words, day.moments.single().words)
            assertEquals(null, day.text)
            assertTrue(day.places.isEmpty())
            assertTrue("she was never asked", mind.talkMessages.isEmpty() && mind.sortAsks.isEmpty())
            // Talk: the conversation, her greeting, and the new-conversation bubble back.
            compose.tap("where")
            compose.tap("where-talk")
            compose.waitFor("new-conversation")
            assertEquals(0, count("write-page"))
            assertEquals(Asking.Mode.TALK, app.asking.mode)
        }
    }

    /** A tap on the dial at its place [position], the first of the nine at the top. */
    private fun tapPlace(position: Int) {
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        compose.onNodeWithTag("dial").performScrollTo()
        compose.waitForIdle()
        val size = compose.onNodeWithTag("dial").fetchSemanticsNode().size
        val at = com.phenomemental.pocketbeach.bsp.DialMath.screenPoint(com.phenomemental.pocketbeach.bsp.DialMath.nineAt(1)[position - 1], size.width.toDouble(), size.height.toDouble(), 1.0)
        compose.onNodeWithTag("dial").performTouchInput { click(androidx.compose.ui.geometry.Offset(at.x.toFloat(), at.y.toFloat())) }
    }

    /**
     * Sundial 0.13.19 (agreed with Matthew on 4 December): the box writes where the dial is looking, its chip saying where.
     * A block from the chip's sheet opens the dial's picker; a circle tapped, his words go beneath its line, kept whole, and the
     * dial follows them down; the chip switches to beside; a new block from the picker; Done, and the box writes to Today.
     */
    @Test
    fun heWritesInABlockWhereTheDialIsLooking() {
        Fresh.hatched()
        check(app.pages.carryOut(app.pages.planKeep("story", JsObj.of("_" to str("A story of the sea, told walk by walk."), "1" to str("The first chapter: the walk to the harbour.")))).ok)
        app.asking.chooseInto(Writing.Into.Today)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("write-page")
            compose.waitFor("where-said", "Today")
            compose.tap("where")
            compose.tap("where-block")
            compose.waitFor("your-blocks")
            compose.tap("your-block:story")
            compose.waitFor("held-said", "story")
            compose.waitFor("where-said", "story \u00b7 beneath its opening")
            tapPlace(1)
            compose.waitFor("where-said", "story \u00b7 beneath 1")
            write("She walked to the sea.")
            compose.waitUntil(10_000) { app.pages.position(Region.POCKET, "story", "1.1")?.text == "She walked to the sea." }
            assertEquals("The first chapter: the walk to the harbour.", app.pages.position(Region.POCKET, "story", "1")?.text)
            // The dial follows his words down: the first chapter's nine, what he wrote picked, the box beneath it.
            compose.waitFor("held-said", "story \u203a 1")
            compose.waitFor("held-line", "She walked to the sea.")
            compose.waitFor("where-said", "story \u00b7 beneath 1.1")
            // Beside it: a peer, at the next free place at its level.
            compose.tap("where")
            compose.waitFor("where-said", "story \u00b7 beside 1.1")
            write("The tide was out.")
            compose.waitUntil(10_000) { app.pages.position(Region.POCKET, "story", "1.2")?.text == "The tide was out." }
            compose.waitFor("where-said", "story \u00b7 beside 1.2")
            // A new block, from the picker: made with its opening line, then on the dial.
            compose.tap("held-blocks")
            compose.tap("your-blocks-new")
            compose.waitFor("block-name")
            compose.onNodeWithTag("block-name").performTextInput("poems")
            compose.onNodeWithTag("block-root").performTextInput("Poems are kept here as they come, the newest last.")
            compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("make-block") and androidx.compose.ui.test.isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            compose.tap("make-block")
            compose.waitFor("held-said", "poems")
            compose.waitFor("where-said", "poems \u00b7 beneath its opening")
            // Done: back to the sundial, and the box writes to Today.
            compose.tap("held-done")
            compose.waitFor("dial-caption")
            compose.waitFor("where-said", "Today")
            assertEquals(Writing.Into.Today, app.asking.into)
        }
    }

    @Test
    fun sundialOpensOnTheDialAndAgainAfterHalfAnHourAway() {
        Fresh.hatched()
        app.asking.chooseMode(Asking.Mode.TALK)
        val now = System.currentTimeMillis()
        // A short step away to another app comes back to where he was.
        app.asking.leftAt(now - 5 * 60_000L)
        app.asking.cameBack(now)
        assertEquals(Asking.Mode.TALK, app.asking.mode)
        // Half an hour or more away, Sundial opens on the dial, writing where he last chose.
        app.asking.chooseInto(Writing.Into.Block("story"))
        app.asking.chooseMode(Asking.Mode.TALK)
        app.asking.leftAt(now - Asking.AWAY_MS)
        app.asking.cameBack(now)
        assertEquals(Asking.Mode.WRITE, app.asking.mode)
        assertEquals(Writing.Into.Block("story"), app.asking.into)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("dial")
        }
    }

    /** His cook as shipped, with cook 6.5, WRITE, as [steps] says, written into his pocket. */
    private fun hisWrite(steps: Map<String, String>) {
        val mine = com.phenomemental.pocketbeach.bsp.parseJson(com.phenomemental.pocketbeach.bsp.stringify(app.procedures.load(com.phenomemental.pocketbeach.bsp.Cook.SHIPPED_COOK))!!) as JsObj
        val five = (mine["6"] as JsObj)["5"] as JsObj
        for (k in (1..9).map { "$it" }) five.remove(k)
        for ((k, v) in steps) five[k] = str(v)
        check(app.pages.carryOut(app.pages.planWhole(com.phenomemental.pocketbeach.bsp.Cook.cookOf(com.phenomemental.pocketbeach.bsp.Hatch.MATTHEW_HANDLE), mine)).ok)
    }

    @Test
    fun writingRunsHisWriteRecipeSoAChangedBlockChangesWhatWritingDoes() {
        Fresh.hatched()
        app.asking.chooseInto(Writing.Into.Today)
        // Sundial 0.13.15: his send is HE WRITES in his kernel; his cook's 6.5 is what it does. A step of his added: the app says it.
        hisWrite(mapOf("1" to "Keep THE WORDS whole at THE PLACE.", "2" to "SAY. Kept, as you wrote it.", "3" to "ACCOUNT. His words, kept whole where he chose."))
        ActivityScenario.launch(MainActivity::class.java).use {
            write("A line through the kernel.")
            compose.waitFor("write-entry", "A line through the kernel.")
            compose.waitFor("write-said", "Kept, as you wrote it.")
            assertTrue("the box empties", app.asking.question.isEmpty())
        }
    }

    @Test
    fun aWriteRecipeThatKeepsNothingLeavesHisWordsInTheBox() {
        Fresh.hatched()
        app.asking.chooseInto(Writing.Into.Today)
        hisWrite(mapOf("1" to "SAY. Nothing kept today.", "2" to "ACCOUNT. Nothing kept."))
        ActivityScenario.launch(MainActivity::class.java).use {
            write("Words that must not be lost.")
            compose.waitFor("write-note", "still in the box")
            compose.waitFor("write-said", "Nothing kept today.")
            assertEquals("Words that must not be lost.", app.asking.question)
        }
    }

    @Test
    fun whenHisCookCantBeReadWritingSaysWhereAndKeepsHisWords() {
        Fresh.hatched()
        app.asking.chooseInto(Writing.Into.Today)
        // Sundial 0.13.16: a line of his cook no form fits; the shipped copy runs, his words are kept, and he is told where.
        hisWrite(mapOf("1" to "Keep THE WORDS whole at THE PLACE.", "2" to "ACCOUNT. His words, kept whole where he chose.", "3" to "Say kept, as you wrote it."))
        ActivityScenario.launch(MainActivity::class.java).use {
            write("Kept all the same.")
            compose.waitFor("write-entry", "Kept all the same.")
            compose.waitFor("write-note", "couldn't be read at 6.5.3")
        }
    }

    @Test
    fun aStepWordTypedWithOnlyItsFirstLetterCapitalIsRead() {
        Fresh.hatched()
        app.asking.chooseInto(Writing.Into.Today)
        hisWrite(mapOf("1" to "Keep THE WORDS whole at THE PLACE.", "2" to "ACCOUNT. His words, kept whole where he chose.", "3" to "Say. Kept, as you wrote it."))
        ActivityScenario.launch(MainActivity::class.java).use {
            write("A line, and a word from my recipe.")
            compose.waitFor("write-said", "Kept, as you wrote it.")
        }
    }
}
