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
            assertEquals("no actions before the test recipes stand", 0, count("actions"))
            // Made on his yes, his own kernel and cook untouched.
            val hisCook = app.storage.read(com.phenomemental.pocketbeach.bsp.Cook.cookOf(com.phenomemental.pocketbeach.bsp.Hatch.MATTHEW_HANDLE))
            compose.menu("places-recipes")
            compose.tap("make-test-recipes")
            compose.waitFor("make-test-said")
            compose.tap("make-test-yes")
            compose.waitFor("make-test-note", "Made.")
            assertTrue(TestRecipes.all().all { (n, _) -> app.pages.exists(n) })
            assertEquals(hisCook, app.storage.read(com.phenomemental.pocketbeach.bsp.Cook.cookOf(com.phenomemental.pocketbeach.bsp.Hatch.MATTHEW_HANDLE)))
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
        }
    }
}
