package com.phenomemental.pocketbeach.bsp

import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Sundial 0.13.13, the block being written (agreed with Matthew on
 * 2 December): held, the dial shows a block, its 0 at the centre and its nine
 * places round it. Today is nine parts of the day, each nine beats; any block
 * of his, its nine places at an address.
 */
class BlockDialTest {
    private val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "../shelf")))
    private val day = LocalDate.of(2026, 12, 2)
    private fun at(h: Int, m: Int): Long = day.atTime(h, m).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val entry = "I'm back, writing, and today I'm going very the Wholeless Nights book forward. Using Sundial."

    @Test
    fun todayIsNinePartsOfTheDayAndWhatHeWroteLandsInItsPart() {
        val v = BlockDial.today(day, listOf(Keep.Moment(entry, at(10, 5))), at(10, 10))
        assertEquals(BlockDial.Kind.TODAY, v.kind)
        assertEquals((1..9).toList(), v.places.map { it.position })
        // 10:05 is in the fourth part (08:00 to 10:40), its eighth beat (10:04 to 10:22).
        assertEquals(listOf(4), v.places.filter { it.written }.map { it.position })
        val four = v.places[3]
        assertEquals(entry, four.entries.single().words)
        assertEquals(1, four.beneath)
        assertEquals(at(8, 0) to at(10, 40), four.fromMs!! to four.toMs!!)
        assertEquals(4, v.glow, "the part that is now")
        // Another day's words are not today's; on another day nothing glows.
        assertTrue(BlockDial.today(day.minusDays(1), listOf(Keep.Moment(entry, at(10, 5))), at(10, 10)).let { y -> y.places.none { it.written } && y.glow == null })
    }

    @Test
    fun aPartOpensToItsNineBeats() {
        val v = BlockDial.part(day, 4, listOf(Keep.Moment(entry, at(10, 5)), Keep.Moment("Later.", at(14, 0))), at(10, 10))
        assertEquals(BlockDial.Kind.PART, v.kind)
        assertEquals("4", v.address)
        assertEquals(listOf(8), v.places.filter { it.written }.map { it.position })
        assertEquals("4.8", v.places[7].address)
        val (from, to) = BlockDial.beatSpan(day, 4, 8)
        assertEquals(at(10, 4), from - from % 60_000)
        assertEquals(at(10, 22), to - to % 60_000)
        assertEquals(8, v.glow)
        assertNull(BlockDial.part(day, 5, emptyList(), at(10, 10)).glow, "not the part that is now")
    }

    @Test
    fun aBlockIsItsOpeningAtTheCentreAndItsNinePlacesRoundIt() {
        val (_, pages) = Bench.fixture(shelf, at(10, 10))
        check(pages.carryOut(pages.planKeep("membership", JsObj.of(
            "_" to str("The membership form, step by step."),
            "1" to str("Agree the categories with David"),
            "2" to JsObj.of("_" to str("ID checks"), "1" to str("Finish the remaining checks"), "2" to str("Log each one in the register")),
            "3" to str("Print the agreement for signing"),
        ))).ok)
        val v = BlockDial.block(pages, "membership")!!
        assertEquals("The membership form, step by step.", v.centre)
        assertEquals(listOf(1, 2, 3), v.places.filter { it.written }.map { it.position })
        assertEquals(2, v.places[1].beneath)
        assertEquals("ID checks", v.places[1].text)
        assertNull(v.glow, "nothing glows where he isn't writing")
        assertEquals(4, BlockDial.block(pages, "membership", writingAt = "")!!.glow, "where his next line would land")
        assertEquals(3, BlockDial.block(pages, "membership", "2", writingAt = "2")!!.glow, "beneath 2, its first free place")
        assertNull(BlockDial.block(pages, "membership", writingAt = "2")!!.glow, "his words go beneath 2, not here")
        // Opened at 2: its line at the centre, the two beneath it round it.
        val two = BlockDial.block(pages, "membership", "2")!!
        assertEquals("ID checks", two.centre)
        assertEquals(listOf("Finish the remaining checks", "Log each one in the register"), two.places.filter { it.written }.map { it.text })
        assertEquals("2.1", two.places[0].address)
        assertEquals("21", two.places[0].path)
        assertEquals(listOf("2"), BlockDial.block(pages, "membership", "21")!!.trail.map { it.address })
        assertEquals(setOf(1, 2, 3), BlockDial.filled(pages, "membership"))
        assertNull(BlockDial.block(pages, "nowhere"))
        assertNull(BlockDial.block(pages, "membership", "7"))
    }

    @Test
    fun aBlockWhoseOpeningFoldedShowsItsTopNineAndTheFirstNineInsideTheCentre() {
        val (_, pages) = Bench.fixture(shelf, at(10, 10))
        check(pages.carryOut(pages.planKeep("poems", JsObj.of("_" to str("Poems, as they come.")))).ok)
        for (i in 1..9) check(pages.carryOut(pages.planAdd("poems", "", "Poem $i")).ok)
        assertEquals(setOf(1, 2, 3, 4, 5, 6, 7, 8, 9), BlockDial.filled(pages, "poems"))
        assertNull(BlockDial.block(pages, "poems", writingAt = "")!!.glow, "full: the next line folds it")
        // The tenth: the whole block goes into the centre, its floor rises, and the line lands at 1.1 of the new top.
        val tenth = pages.planAdd("poems", "", "Poem 10")
        assertNull(tenth.refusal, tenth.refusal)
        assertTrue(tenth.wraps, "the tenth wraps the block")
        check(pages.carryOut(tenth).ok)
        val top = BlockDial.block(pages, "poems", writingAt = "")!!
        assertEquals("Poems, as they come.", top.centre)
        assertTrue(top.folded)
        assertEquals(listOf(1), top.places.filter { it.written }.map { it.position }, "one place at the top, not ten lines")
        assertEquals("10", top.places[0].address)
        assertEquals(1, top.places[0].beneath)
        assertEquals(1, top.glow, "his next line lands beneath 1, at 1.2")
        assertEquals("Poem 10", BlockDial.block(pages, "poems", "1")!!.places[0].text)
        assertEquals("11", BlockDial.block(pages, "poems", "1")!!.places[0].address)
        // The nine it began with, inside the centre.
        val first = BlockDial.block(pages, "poems", "0")!!
        assertEquals((1..9).map { "Poem $it" }, first.places.map { it.text })
        assertEquals("03", first.places[2].address)
    }

    @Test
    fun hisNowOnTheClockIsNotFoldedThoughItsOpeningLiesDeep() {
        val (_, pages) = Bench.fixture(shelf, at(10, 10))
        val clock = Landing.emptyClock(Days.NOW_OPENING)
        Keep.moment(clock, Keep.Moment(entry, at(10, 5)))
        check(pages.carryOut(pages.planWhole(Days.NOW, clock)).ok)
        val v = BlockDial.block(pages, Days.NOW)!!
        assertEquals(Days.NOW_OPENING, v.centre)
        // Its top holds the first digit of the year, 2026; its underscore chain leads to its opening line and holds nothing else.
        assertEquals(listOf(2), v.places.filter { it.written }.map { it.position })
        assertTrue(!v.folded, "nothing stands inside its centre")
    }
}
