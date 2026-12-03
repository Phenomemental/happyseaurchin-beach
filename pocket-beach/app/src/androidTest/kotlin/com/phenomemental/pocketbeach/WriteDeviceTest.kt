package com.phenomemental.pocketbeach

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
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

    @Test
    fun heCarriesOnABlockAtAPlaceOrStartsANewOne() {
        Fresh.hatched()
        check(app.pages.carryOut(app.pages.planKeep("story", JsObj.of("_" to str("A story."), "1" to str("The first chapter.")))).ok)
        app.asking.chooseInto(Writing.Into.Today)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("write-page")
            // Carry on: all his blocks, then a place in one.
            compose.tap("where")
            compose.waitFor("where-sheet")
            compose.tap("where-all")
            compose.tap("where-place-in:story")
            compose.tap("where-place:1")
            compose.waitFor("where", "story at 1")
            write("She walked to the sea.")
            compose.waitFor("write-entry", "She walked to the sea.")
            assertEquals("The first chapter.", app.pages.position(Region.POCKET, "story", "1")?.text)
            assertEquals("She walked to the sea.", app.pages.position(Region.POCKET, "story", "1.1")?.text)
            // The block he wrote in comes first now.
            compose.tap("where")
            compose.waitFor("where-carry:story")
            // A new block, named, opened by his words, then carried on.
            compose.onNodeWithTag("where-new-name").performTextInput("poems")
            compose.tap("where-new")
            compose.waitFor("where", "new: poems")
            write("Poems, as they come.")
            compose.waitFor("where", "poems")
            compose.waitUntil(10_000) { app.pages.position(Region.POCKET, "poems")?.text == "Poems, as they come." }
            // Sundial 0.13.15: the block lands as his WRITE recipe keeps it; the chip turns to it as the walk comes back.
            compose.waitUntil(10_000) { app.asking.into == Writing.Into.Block("poems") }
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
