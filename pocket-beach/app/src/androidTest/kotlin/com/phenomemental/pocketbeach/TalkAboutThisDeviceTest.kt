package com.phenomemental.pocketbeach

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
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
 * Sundial 0.13.5, talk about this: from the editor and the walker, what he
 * is looking at handed her as readable text beside his next words. Sundial
 * 0.13.10, pointing (spine:pocket-beach 1.1111787199998922): from his pocket,
 * talk about this points at the block, or the place walked to; the app walks
 * it with each message until he lifts it. A walk of the beach, from outside
 * his pocket, is still handed her as a file.
 */
@RunWith(AndroidJUnit4::class)
class TalkAboutThisDeviceTest {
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

    private fun orchard() = check(app.pages.carryOut(app.pages.planKeep("orchard", JsObj.of(
        "_" to str("The orchard, through the year."),
        "1" to JsObj.of("_" to str("Autumn"), "1" to str("pick the apples")),
        "2" to str("Winter: prune the pears"),
    ))).ok)

    private fun send(words: String) {
        compose.waitFor("question")
        compose.onNodeWithTag("question").performTextInput(words)
        compose.tap("ask")
        compose.waitUntil(20_000) { app.asking.settled && mind.talkMessages.isNotEmpty() }
    }

    @Test
    fun fromTheEditorItPointsAtTheBlock() {
        Fresh.hatched()
        orchard()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            compose.menu("menu-blocks")
            compose.tap("block:orchard")
            compose.waitFor("page-line:1.1", "pick the apples")
            compose.tap("page-more")
            compose.tap("talk-about-this")
            compose.waitFor("pointer-chip-name", "orchard")
            send("What do you see in it?")
            val turn = mind.talkMessages.last()
            // Its top lines as bsp() reads them, never the whole block, then its shape; the detail is hers to walk.
            assertTrue(
                turn,
                turn.contains(
                    "What do you see in it?\n\n(He is pointing at his block orchard. The app walked it, as bsp() reads it: the start of its opening line and of each part's, " +
                        "and how many lines stand beneath each part; then its shape, worked out by the app:)\nThe orchard, through the year.\n  1  Autumn  (1 beneath)\n  2  Winter: prune the pears",
                ),
            )
            assertFalse(turn, turn.contains("pick the apples"))
            assertEquals("what she was handed let go after the turn", 1, mind.forgotten.size)
            assertTrue(turn, turn.contains("(The shape of his block orchard, worked out by the app:)\nIt goes 2 levels deep beneath its opening line, with 3 parts in all."))
            assertTrue(turn, turn.contains("It has grown most at 1: 1 part beneath it, 1 level deep."))
            assertEquals("the walker offered for it", 1, mind.toolTurns.size)
        }
    }

    /**
     * 0.13.6, from his phone on 28 November: a block with a long name squeezed the chip's words into a column. Sundial 0.13.11,
     * from his phone on 1 December: two pointer chips of three lines each covered the conversation, and his words had a third of
     * the box. Now a chip is one line inside the box, a long name cut short, and his words have the box's whole width.
     */
    @Test
    fun aLongNameMakesAOneLineChipAndHisWordsKeepTheBoxsWidth() {
        Fresh.hatched()
        val long = "soft-llm-conversations-kept-through-the-year:Phenomemental"
        check(app.pages.carryOut(app.pages.planKeep(long, JsObj.of("_" to str("Conversations with soft LLMs."), "1" to str("The first one.")))).ok)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            compose.menu("menu-blocks")
            compose.tap("block:$long")
            compose.waitFor("page-line:1", "The first one.")
            compose.tap("page-more")
            compose.tap("talk-about-this")
            compose.waitFor("pointer-chip")
            val chip = compose.onNodeWithTag("pointer-chip", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val bar = compose.onNodeWithTag("input-bar", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val words = compose.onNodeWithTag("question", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            val dp = compose.density.density
            assertTrue("one line: $chip", chip.height <= 36 * dp)
            assertTrue("inside the box: $chip in $bar", chip.top >= bar.top && chip.bottom <= bar.bottom && chip.right <= bar.right + 1)
            assertTrue("his words the box's width: $words in $bar", words.width >= bar.width * 0.85f)
        }
    }

    @Test
    fun fromTheWalkerItPointsAtThePlaceWalkedTo() {
        Fresh.hatched()
        orchard()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            compose.menu("menu-blocks")
            compose.tap("open-walker")
            compose.waitFor("walk-block-name")
            compose.onNodeWithTag("walk-block-name").performTextReplacement("orchard")
            compose.onNodeWithTag("walk-spindle").performTextReplacement("1")
            compose.tap("walk-go")
            compose.waitFor("walk-out", "Autumn")
            compose.tap("walker-talk-about")
            compose.waitFor("pointer-chip-name", "orchard at 1")
            send("What patterns do you see?")
            val turn = mind.talkMessages.last()
            assertTrue(
                turn,
                turn.contains(
                    "(He is pointing at 1 in his block orchard. The app walked to it: the path from the block's opening line down to it, then the lines beneath it:)\n" +
                        "The orchard, through the year.\n  1  Autumn\n    1.1  pick the apples",
                ),
            )
        }
    }
}
