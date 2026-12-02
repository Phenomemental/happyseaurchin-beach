package com.phenomemental.pocketbeach

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.phenomemental.pocketbeach.bsp.DialMath
import com.phenomemental.pocketbeach.bsp.Days
import com.phenomemental.pocketbeach.bsp.Keep
import com.phenomemental.pocketbeach.bsp.Landing
import com.phenomemental.pocketbeach.bsp.Mark
import com.phenomemental.pocketbeach.net.HttpsWire
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Sundial 0.13.8, the rings (spine:pocket-beach 1.1111787199998912): nine
 * rings of nine days kept, the view eased back so the heart stays at the
 * centre and the outer ring on the screen; at Hold, a tap on a small pool
 * still picks it where it is drawn.
 */
@RunWith(AndroidJUnit4::class)
class RingsDeviceTest {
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

    @Test
    fun eightyOneDaysOnNineRingsAndASmallPoolIsPickedWhereItIsDrawn() {
        Fresh.hatched()
        // Sundial 0.13.12: the dial stands in Write, above the page he writes into.
        app.asking.chooseInto(com.phenomemental.pocketbeach.bsp.Writing.Into.Today)
        val today = Keep.dayOf(System.currentTimeMillis())
        val clock = Landing.emptyClock(Days.NOW_OPENING)
        // Eighty-one days kept, each touching what happened; every thirteenth what you felt instead, so its pool is small.
        for (i in 1..81) {
            val places = if (i % 13 == 0) listOf(2) else listOf(1)
            Keep.dayLine(clock, today.minusDays(i.toLong()), Mark.write(Mark.Sheet("Day $i", listOf("You kept day $i."), "", places)), System.currentTimeMillis() - i * 86_400_000L)
        }
        check(app.pages.carryOut(app.pages.planWhole(Days.NOW, clock)).ok)
        val days = Keep.days(clock, null, today)
        assertEquals(81, days.size)
        assertEquals(8, DialMath.ringOf(days.size))
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("dial")
            compose.onNodeWithTag("dial").performTouchInput { longClick(durationMillis = 1200) }
            compose.waitFor("pools-said")
            // What you felt: six days of eighty-one, a small pool, drawn nearer the heart now the view has eased back.
            val pools = DialMath.poolsAt(Keep.counts(days))
            val felt = pools[1]
            assertTrue("a small pool: ${felt.r}", felt.r < 30)
            val zoom = DialMath.viewOf(days.size)
            assertTrue("the view eased back: $zoom", zoom < 0.7)
            val size = compose.onNodeWithTag("dial").fetchSemanticsNode().size
            val at = DialMath.screenPoint(DialMath.Pt(felt.x, felt.y), size.width.toDouble(), size.height.toDouble(), zoom)
            // Where it was before the view eased back: a tap there would miss it now.
            val unzoomed = DialMath.dialPoint(at.x, at.y, size.width.toDouble(), size.height.toDouble(), 1.0)
            assertTrue("drawn well inside where it stood", kotlin.math.hypot(unzoomed.x - felt.x, unzoomed.y - felt.y) > felt.r)
            compose.onNodeWithTag("dial").performTouchInput { click(Offset(at.x.toFloat(), at.y.toFloat())) }
            compose.waitFor("pool-phrase", "what you felt")
            // A tap away from the pools gathers them back, as before.
            compose.onNodeWithTag("dial").performTouchInput { click(Offset(4f, 4f)) }
            compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("pool-phrase"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
            compose.waitFor("dial")
        }
    }
}
