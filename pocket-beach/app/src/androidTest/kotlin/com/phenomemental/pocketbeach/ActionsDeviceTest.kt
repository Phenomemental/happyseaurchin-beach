package com.phenomemental.pocketbeach

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.phenomemental.pocketbeach.bsp.Region
import com.phenomemental.pocketbeach.bsp.TestRecipes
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
 * Sundial 0.13.9, part A, the app alone (A1 to A6): the test recipes made
 * on his yes; their actions in Talk, by the test kernel's own words; each
 * answered by the app's own card, never by her; a changed line in a block
 * changing what the app does, with no release; nothing written without his
 * yes; a step the app can't read stopping the action, said plainly.
 */
@RunWith(AndroidJUnit4::class)
class ActionsDeviceTest {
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

    private fun act(words: String) {
        compose.tap("actions")
        compose.tap("action:$words")
    }

    @Test
    fun theTestRecipesDriveTheAppAndNothingIsWrittenWithoutHisYes() {
        Fresh.hatched()
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("dial")
            // Sundial 0.13.11: the actions control stands once he has hatched, Keep today among its actions; no test action before the test recipes stand.
            compose.tap("actions")
            compose.waitFor("action-keep-today")
            assertEquals("no test action before the test recipes stand", 0, count("action:Hello"))
            compose.tap("actions-not-now")
            // Made on his yes, his own kernel and cook untouched. As the app opens it brings his cook into his pocket, off the main
            // thread; read it once that has landed (the 0.13.10 release run read it before, and saw it appear after).
            val cookName = com.phenomemental.pocketbeach.bsp.Cook.cookOf(com.phenomemental.pocketbeach.bsp.Hatch.MATTHEW_HANDLE)
            runCatching { compose.waitUntil(15_000) { app.storage.read(cookName) != null } }
            val hisCook = app.storage.read(cookName)
            compose.menu("places-recipes")
            compose.tap("make-test-recipes")
            compose.waitFor("make-test-said")
            compose.tap("make-test-yes")
            compose.waitFor("make-test-note", "Made.")
            assertTrue(TestRecipes.all().all { (n, _) -> app.pages.exists(n) })
            assertEquals(hisCook, app.storage.read(cookName))
            compose.menu("places-today")
            compose.waitFor("actions")

            // A1 and A2: the kernel's action, the cook's sentence, the app's own card; nothing handed her.
            act("Hello")
            compose.waitFor("app-line", "Hello from your cook.")
            assertTrue("nothing of it handed her", mind.talkMessages.isEmpty())
            check(app.pages.carryOut(app.pages.planChange(TestRecipes.COOK, "1.1", "SAY. Good morning from your cook.")).ok)
            act("Hello")
            compose.waitFor("app-line", "Good morning from your cook.")

            // A3: the app reads a block's opening line.
            act("Read the test block")
            compose.waitFor("app-line", "The test block: a few parts to read, walk and add to.")

            // A4: the app walks to a place, as bsp() walks it.
            act("Walk to 2.1")
            compose.waitFor("app-line", "The place at 2.1.")

            // A5: nothing written without his yes.
            val before = app.storage.read(TestRecipes.BLOCK)
            act("Add a line")
            compose.waitFor("app-set-out", "Add “A line added by the test cook.” beneath 3 of test:block?")
            compose.tap("app-not-now")
            compose.waitFor("app-outcome", "Nothing was written.")
            assertEquals(before, app.storage.read(TestRecipes.BLOCK))
            act("Add a line")
            compose.waitFor("app-set-out")
            compose.tap("app-yes")
            compose.waitFor("app-outcome", "Wrote “A line added by the test cook.” beneath 3 of test:block")
            assertEquals("A line added by the test cook.", app.pages.position(Region.POCKET, TestRecipes.BLOCK, "3.1")?.text)

            // A6: a step the app can't read stops the action, and the app says why.
            act("A bad step")
            compose.waitFor("app-line", "“A bad step” didn't run: step 5.2 couldn't be read")
            assertEquals("its first step never ran", 0, compose.onAllNodes(hasTestTag("app-line") and androidx.compose.ui.test.hasText("This comes first."), useUnmergedTree = true).fetchSemanticsNodes().size)

            // A1 again: a changed line in the kernel changes what the app offers.
            check(app.pages.carryOut(app.pages.planChange(TestRecipes.KERNEL, "1", "ACTION: Say hello. Run cook:test 1.")).ok)
            compose.tap("actions")
            compose.waitFor("action:Say hello")
            compose.tap("actions-not-now")

            // The ask log says what the app said, never as hers.
            val log = app.asking.transcript()
            assertTrue(log, log.contains("The app: Good morning from your cook."))
            assertTrue("nothing of any of it handed her", mind.talkMessages.isEmpty())
            // Sundial 0.13.10: the line set out kept with his answer, and what his yes wrote said once.
            assertTrue(log, log.contains("Set out for his yes: “A line added by the test cook.” beneath 3 of test:block; he said not now."))
            assertTrue(log, log.contains("Set out for his yes: “A line added by the test cook.” beneath 3 of test:block; he said yes."))
            assertTrue(log, log.contains("How it ended: Wrote “A line added by the test cook.” beneath 3 of test:block\n"))
            assertFalse("the recipe's ACCOUNT line not said again", log.contains("A line added beneath 3 of test:block, on his yes"))
            // Shared, the conversation has the actions in it, as the app answered them.
            val shared = com.phenomemental.pocketbeach.bsp.Chats.asText(app.asking.talkInHand()!!)
            assertTrue(shared, shared.contains("Matthew: ⋯ Hello\n\nSundial: Good morning from your cook."))
        }
    }

    /**
     * Sundial 0.13.10, part B: a recipe's step gives her one small job with
     * the material it names; her words are shown as hers, on the app's card,
     * never as the app's. Old test recipes are brought up to date, his own
     * changes kept.
     */
    @Test
    fun aStepGivesHerASmallJobAndHerWordsShowAsHers() {
        Fresh.hatched()
        // The test recipes as 0.13.9 made them, his hello changed.
        val oldKernel = TestRecipes.kernel().also { it.remove("6"); it.remove("7") }
        val oldCook = TestRecipes.cook().also { it.remove("6"); it.remove("7"); (it["1"] as com.phenomemental.pocketbeach.bsp.JsObj)["1"] = com.phenomemental.pocketbeach.bsp.str("SAY. Hello from Matthew's cook.") }
        val oldBlock = TestRecipes.block().also { it.remove("4") }
        for ((n, b) in listOf(TestRecipes.KERNEL to oldKernel, TestRecipes.COOK to oldCook, TestRecipes.BLOCK to oldBlock)) check(app.pages.carryOut(app.pages.planKeep(n, b)).ok)
        mind.jobScript += "The test block has a few parts to read, walk and add to."
        mind.jobScript += "What did you make or mend with your hands today?"
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("dial")
            compose.menu("places-recipes")
            compose.tap("update-test-recipes")
            compose.waitFor("update-test-said")
            compose.tap("update-test-yes")
            compose.waitFor("make-test-note", "Brought up to date.")
            assertEquals("SAY. Hello from Matthew's cook.", app.pages.position(Region.POCKET, TestRecipes.COOK, "1.1")?.text)
            assertEquals(TestRecipes.QUESTION, app.pages.position(Region.POCKET, TestRecipes.BLOCK, "4")?.text)
            compose.menu("places-today")
            act("Her sentence about a line")
            compose.waitFor("app-her-words", "The test block has a few parts to read, walk and add to.")
            assertTrue(mind.jobTurns[0], mind.jobTurns[0].endsWith("(What the app hands you:)\nThe test block: a few parts to read, walk and add to."))
            act("Her question for today")
            compose.waitFor("app-her-words", "What did you make or mend with your hands today?")
            assertTrue(mind.jobTurns[1], mind.jobTurns[1].endsWith("(What the app hands you:)\n" + TestRecipes.QUESTION))
            assertTrue("never in her conversation", mind.talkMessages.isEmpty())
            val log = app.asking.transcript()
            assertTrue(log, log.contains("Gemma, asked by the recipe: What did you make or mend with your hands today?"))
        }
    }
}
