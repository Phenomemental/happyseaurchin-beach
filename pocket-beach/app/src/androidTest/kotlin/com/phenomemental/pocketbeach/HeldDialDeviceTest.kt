package com.phenomemental.pocketbeach

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.phenomemental.pocketbeach.bsp.BlockDial
import com.phenomemental.pocketbeach.bsp.DialMath
import com.phenomemental.pocketbeach.bsp.JsObj
import com.phenomemental.pocketbeach.bsp.Keep
import com.phenomemental.pocketbeach.bsp.Writing
import com.phenomemental.pocketbeach.bsp.str
import com.phenomemental.pocketbeach.net.HttpsWire
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Sundial 0.13.13, the block being written (agreed with Matthew on
 * 2 December): held, the dial shows where his words go, its nine places round
 * the centre, each the same size, with no words of P6. Today is its nine parts
 * of the day, a part opening to its nine beats; Your blocks puts any block of
 * his on the dial, and it opens place by place.
 */
@RunWith(AndroidJUnit4::class)
class HeldDialDeviceTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = Fresh.app

    @Before
    fun standIns() {
        app.wire = NowhereWire()
        app.mind = StandIn()
    }

    @After
    fun backAsTheyWere() {
        app.wire = HttpsWire
        app.mind = app.gemma
    }

    /** A tap on the held dial at its place [position], the first of the nine at the top being [top]. */
    private fun tapPlace(position: Int, top: Int) {
        // The whole dial in view first: a link tapped beneath it (and the keyboard, after writing) can leave it scrolled part away.
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        compose.onNodeWithTag("dial").performScrollTo()
        compose.waitForIdle()
        val size = compose.onNodeWithTag("dial").fetchSemanticsNode().size
        val at = DialMath.screenPoint(DialMath.nineAt(top)[position - 1], size.width.toDouble(), size.height.toDouble(), 1.0)
        compose.onNodeWithTag("dial").performTouchInput { click(Offset(at.x.toFloat(), at.y.toFloat())) }
    }

    private fun hold() {
        compose.waitFor("dial")
        compose.onNodeWithTag("dial").performTouchInput { longClick(durationMillis = 1200) }
    }

    @Test
    fun todayHeldIsItsNinePartsAndWhatHeWroteOpensToItsBeat() {
        Fresh.hatched()
        app.asking.chooseInto(Writing.Into.Today)
        ActivityScenario.launch(MainActivity::class.java).use {
            val words = "I'm back, writing, and today I'm going to carry the book forward."
            compose.waitFor("question")
            compose.onNodeWithTag("question").performTextInput(words)
            compose.tap("ask")
            compose.waitFor("write-entry", words)
            val atMs = app.asking.momentsOf(Keep.dayOf(System.currentTimeMillis())).last { it.words == words }.atMs
            val part = BlockDial.partOf(atMs)
            val beat = BlockDial.beatOf(atMs)
            hold()
            compose.waitFor("held-said", "today")
            compose.waitFor("held-days")
            // Today's fifth part at the top, so noon is up; the part he wrote in, tapped, shows his words.
            tapPlace(part, 5)
            compose.waitFor("held-card-head", "$part · ")
            compose.waitFor("held-entry", words)
            compose.tap("held-open")
            compose.waitFor("held-said", "today › $part · ")
            tapPlace(beat, 1)
            compose.waitFor("held-card-head", "$part.$beat · ")
            compose.waitFor("held-entry", words)
            compose.tap("held-back")
            compose.waitFor("held-said", "today")
            compose.waitFor("held-blocks")
        }
    }

    @Test
    fun yourBlocksPutsABlockOnTheDialAndItOpensPlaceByPlace() {
        Fresh.hatched()
        check(app.pages.carryOut(app.pages.planKeep("story", JsObj.of(
            "_" to str("A story."),
            "1" to JsObj.of("_" to str("The first chapter."), "1" to str("She walked to the sea.")),
            "2" to str("The second chapter."),
        ))).ok)
        app.asking.chooseInto(Writing.Into.Today)
        ActivityScenario.launch(MainActivity::class.java).use {
            hold()
            compose.tap("held-blocks")
            compose.waitFor("your-blocks")
            compose.tap("your-block:story")
            // Its opening line at the centre, told beneath; its places round it.
            compose.waitFor("held-said", "story")
            compose.waitFor("held-line", "A story.")
            // Only the block he is looking at: today's page stands aside.
            compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasTestTag("write-page"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
            tapPlace(2, 1)
            compose.waitFor("held-line", "The second chapter.")
            tapPlace(1, 1)
            compose.waitFor("held-line", "The first chapter.")
            compose.tap("held-open")
            compose.waitFor("held-said", "story › 1")
            tapPlace(1, 1)
            compose.waitFor("held-line", "She walked to the sea.")
            compose.tap("held-back")
            compose.waitFor("held-blocks")
            compose.tap("held-today")
            compose.waitFor("held-days")
            compose.waitFor("write-page")
        }
    }

    @Test
    fun heldWhileWritingIntoABlockShowsThatBlockWhereHisWordsGo() {
        Fresh.hatched()
        check(app.pages.carryOut(app.pages.planKeep("story", JsObj.of(
            "_" to str("A story."),
            "1" to JsObj.of("_" to str("The first chapter."), "1" to str("She walked to the sea.")),
        ))).ok)
        app.asking.chooseInto(Writing.Into.Block("story", "1"))
        ActivityScenario.launch(MainActivity::class.java).use {
            hold()
            compose.waitFor("held-said", "story › 1")
            compose.waitFor("held-line", "The first chapter.")
        }
    }

    @Test
    fun aBlockThatHasFoldedShowsItsTopAndOpensTheNineInItsCentre() {
        Fresh.hatched()
        check(app.pages.carryOut(app.pages.planKeep("poems", JsObj.of("_" to str("Poems, as they come.")))).ok)
        // Ten lines at its opening: the tenth folds it, the first nine going into its centre.
        for (i in 1..10) check(app.pages.carryOut(app.pages.planAdd("poems", "", "Poem $i")).ok)
        app.asking.chooseInto(Writing.Into.Today)
        ActivityScenario.launch(MainActivity::class.java).use {
            hold()
            compose.tap("held-blocks")
            compose.tap("your-block:poems")
            compose.waitFor("held-line", "Poems, as they come.")
            tapPlace(1, 1)
            compose.tap("held-open")
            tapPlace(1, 1)
            compose.waitFor("held-line", "Poem 10")
            compose.tap("held-back")
            compose.tap("held-folded")
            compose.waitFor("held-said", "poems › its centre")
            tapPlace(3, 1)
            compose.waitFor("held-line", "Poem 3")
        }
    }

    @Test
    fun talkIsNeverShownAsWritingOnTheDial() {
        Fresh.hatched()
        app.asking.chooseInto(Writing.Into.Today)
        // Sundial 0.13.14: words said to her before 0.13.12 still wait in the waiting room; the dial shows only what he wrote.
        val now = System.currentTimeMillis()
        app.waiting.add("hello, said to her", now)
        ActivityScenario.launch(MainActivity::class.java).use {
            hold()
            compose.waitFor("held-said", "today")
            tapPlace(BlockDial.partOf(now), 5)
            compose.waitFor("held-empty")
        }
    }
}
