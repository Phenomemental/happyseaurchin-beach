package com.phenomemental.pocketbeach

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.phenomemental.pocketbeach.bsp.Cook
import com.phenomemental.pocketbeach.bsp.Days
import com.phenomemental.pocketbeach.bsp.Hatch
import com.phenomemental.pocketbeach.bsp.JsObj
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
 * Sundial 0.13.17 (agreed with Matthew on 3 December: "a lack of design
 * cohesion"): the menu in three groups, Write, Talk and Blocks; To do, which
 * takes a card he adds; Your portfolio, his own blocks, with a way back to
 * Today; Engine blocks, which says what each moment runs; and beneath Today's
 * page, the recipe his writing ran.
 */
@RunWith(AndroidJUnit4::class)
class CohesionDeviceTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = Fresh.app
    private val h = Hatch.MATTHEW_HANDLE

    @Before
    fun standIns() {
        app.wire = NowhereWire()
        app.mind = StandIn()
    }

    @After
    fun backAsTheyWere() {
        app.wire = HttpsWire
        app.mind = app.gemma
        app.asking.chooseMode(Asking.Mode.WRITE)
    }

    private fun count(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().size

    /** His cook and kernel, brought in as the app opens. */
    private fun cookIn() = compose.waitUntil(15_000) { app.storage.read(Cook.cookOf(h)) != null && app.storage.read(Cook.kernelOf(h)) != null }

    @Test
    fun theMenuIsInThreeGroupsAndTalkWithGemmaOpensTalk() {
        Fresh.hatched()
        app.asking.chooseMode(Asking.Mode.WRITE)
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("question")
            compose.tap("menu")
            for (tag in listOf("places-today", "places-hand", "places-days", "places-talk", "places-talks", "places-room", "menu-blocks", "places-recipes", "menu-settings", "menu-about"))
                compose.waitFor(tag)
            assertEquals("the teaching blocks are on Engine blocks", 0, count("menu-teaching"))
            compose.tap("places-talk")
            compose.waitUntil(5_000) { app.asking.mode == Asking.Mode.TALK }
        }
    }

    @Test
    fun toDoTakesACardHeAddsOnThePileHePicks() {
        Fresh.hatched()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.menu("places-hand")
            compose.waitFor("todo-empty")
            compose.onNodeWithTag("todo-words").performTextInput("Print the agreement for signing")
            compose.tap("todo-pile:3")
            compose.tap("todo-add")
            compose.waitFor("hand-card", "Print the agreement for signing")
            val ahead = parseJson(app.storage.read(Days.aheadOf(h))!!) as JsObj
            assertEquals(mapOf("3.1" to "Print the agreement for signing"), Days.handOf(ahead))
        }
    }

    @Test
    fun yourPortfolioHoldsHisOwnBlocksAndEngineBlocksSaysWhatEachMomentRuns() {
        Fresh.hatched()
        // Fresh begins the tests in Talk; Sundial opens in Write, on the dial, as it does on his phone.
        app.asking.chooseMode(Asking.Mode.WRITE)
        check(app.pages.carryOut(app.pages.planKeep("story", JsObj.of("_" to str("A story.")))).ok)
        ActivityScenario.launch(MainActivity::class.java).use {
            cookIn()
            compose.menu("menu-blocks")
            compose.waitFor("block:story")
            assertEquals("his cook is an engine block, not his portfolio's", 0, count("block:${Cook.cookOf(h)}"))
            assertEquals(0, count("block:passport:$h"))
            compose.tap("portfolio-engine")
            compose.waitFor("engine-status", "Your kernel and cook are running as yours.")
            // Sundial 0.13.23: one number, one moment: kernel 2 runs cook 2.
            compose.waitFor("moment-words:2", "When you write")
            compose.waitFor("moment-recipe:2", "Kernel 2 runs cook 2, WRITE")
            compose.waitFor("moment-recipe:3", "Kernel 3 runs cook 3, GREET")
            compose.waitFor("moment-words:1", "When Sundial opens")
            assertEquals("every moment runs", 0, count("moment-unused:1"))
            compose.waitFor("recipes-cook")
            compose.waitFor("engine-passport")
            compose.tap("moment-recipe:2")
            compose.waitFor("page-line:2", "WRITE")
            // Sundial 0.13.22: the cook opens with the recipe at the top of the screen, not at the cook's top.
            compose.waitUntil(10_000) { runCatching { compose.onNodeWithTag("page-line:2", useUnmergedTree = true).assertIsDisplayed() }.isSuccess }
            // And every address in the margin stands on one line: the greeting's line handed her, 3.22, too.
            for (a in listOf("2", "3.22")) {
                val layout = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                compose.onNodeWithTag("page-address:$a", useUnmergedTree = true).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult) { it(layout) }
                assertEquals("the address $a on one line", 1, layout.single().lineCount)
            }
            // Sundial 0.13.23: each step of a recipe on Engine blocks opens his cook at that very line: the greeting's 3.22.
            compose.menu("menu-blocks")
            compose.tap("portfolio-engine")
            compose.waitFor("moment-step:3.22", "3.22  No: Hand her this line")
            compose.tap("moment-step:3.22")
            compose.waitFor("page-line:3.22")
            compose.waitUntil(10_000) { runCatching { compose.onNodeWithTag("page-line:3.22", useUnmergedTree = true).assertIsDisplayed() }.isSuccess }
            // Back on a block walks up its addresses first; the menu goes straight to Your portfolio.
            compose.menu("menu-blocks")
            // Your portfolio's way back goes to Today.
            compose.waitFor("portfolio-back")
            compose.tap("portfolio-back")
            // Today: its box first, then the dial; if the dial doesn't come, what is on the screen instead.
            compose.waitFor("question")
            try {
                compose.waitUntil(10_000) { count("dial") > 0 }
            } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
                throw AssertionError(
                    "No dial on Today after Your portfolio's back arrow: mode ${app.asking.mode}, hatched ${app.hatching.hatched}, " +
                        "welcome ${app.hatching.step::class.simpleName}, write-page ${count("write-page")}, greeting ${count("greeting")}, " +
                        "portfolio-back ${count("portfolio-back")}, standing ${count("standing")}, places ${count("places")}", e,
                )
            }
        }
    }

    @Test
    fun beneathTodaysPageTheRecipeHisWritingRanIsATapAway() {
        Fresh.hatched()
        app.asking.chooseMode(Asking.Mode.WRITE)
        app.asking.chooseInto(Writing.Into.Today)
        ActivityScenario.launch(MainActivity::class.java).use {
            cookIn()
            compose.waitFor("question")
            compose.onNodeWithTag("question").performTextInput("Carried the book forward this morning.")
            compose.tap("ask")
            compose.waitFor("write-entry", "Carried the book forward this morning.")
            compose.waitFor("write-via", "via your recipe WRITE")
            compose.tap("write-via")
            compose.waitFor("page-line:2", "WRITE")
            assertTrue(count("write-via") == 0)
        }
    }
}
