package com.phenomemental.pocketbeach.bsp

import java.io.File
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Sundial 0.13.12, Write (agreed with Matthew on 2 December): what he writes
 * is kept whole, where he chooses (today's page, a place in a block, or a new
 * block), and nothing else is done to it; the days he wrote anywhere are the
 * days the dial counts.
 */
class WritingTest {
    private val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "../shelf")))
    private val h = Hatch.MATTHEW_HANDLE
    private val dayMs = 1_796_000_000_000L // 2026-11-30, 00:53 UTC

    private fun hatched(): Pair<BlockStorage, Pages> {
        val (storage, pages) = Bench.fixture(shelf, dayMs)
        val planned = Hatch.plan(h, JsObj.of("_" to str("Matthew."), "1" to str("The heart.")), pages, storage, dayMs, "the test")
        check(Hatch.carryOut(planned, pages, storage).problem == null)
        return storage to pages
    }

    private fun history(storage: BlockStorage) = storage.read(Hatch.historyOf(h))?.let(::parseJson)

    @Test
    fun todaysPageKeepsHisWordsWholeAtTheirMinuteAndNothingElse() {
        val (storage, pages) = hatched()
        val words = "I'm going to tidy the house, do the ironing and take the dog for a walk.\n\nThen the gym: I keep saying I'll look at joining one."
        val at = dayMs + 7 * 3_600_000L
        val w = Writing.write(pages, storage, h, Writing.Into.Today, words, at)
        assertTrue(w.ok, w.problem)
        val clock = storage.read(Days.NOW)?.let(::parseJson)
        val day = Keep.days(clock, null, Keep.dayOf(at)).single()
        assertEquals(Keep.dayOf(at), day.date)
        assertEquals(words, day.moments.single().words, "kept whole, as he wrote it")
        assertNull(day.text, "no line of hers written for the day")
        assertTrue(day.places.isEmpty(), "not placed")
        assertEquals(Writing.Into.Today, w.into)
        // Today's page leaves no history entry; nothing elsewhere.
        assertTrue(Writing.written(history(storage)).isEmpty())
        // Written again at the same minute, the same words: not written twice.
        assertTrue(Writing.write(pages, storage, h, Writing.Into.Today, words, at).ok)
        assertEquals(1, Keep.days(storage.read(Days.NOW)?.let(::parseJson), null, Keep.dayOf(at)).single().moments.size)
    }

    @Test
    fun carryingOnWritesALineBeneathThePlaceAndTheHistorySaysWhere() {
        val (storage, pages) = hatched()
        check(pages.carryOut(pages.planKeep("story", JsObj.of("_" to str("A story."), "1" to str("The first chapter.")))).ok)
        val w = Writing.write(pages, storage, h, Writing.Into.Block("story", "1"), "She walked to the sea.", dayMs + 1000)
        assertTrue(w.ok, w.problem)
        assertEquals("She walked to the sea.", pages.position(Region.POCKET, "story", "1.1")?.text)
        val written = Writing.written(history(storage)).single()
        assertEquals("in story at 1", written.where)
        assertEquals(mapOf(Keep.dayOf(dayMs) to listOf("in story at 1")), Writing.daysElsewhere(history(storage)))
        // Beneath its opening line.
        assertTrue(Writing.write(pages, storage, h, Writing.Into.Block("story"), "A second chapter.", dayMs + 2000).ok)
        assertEquals("A second chapter.", pages.position(Region.POCKET, "story", "2")?.text)
        // Nothing written: nothing lands, and nothing is recorded.
        assertFalse(Writing.write(pages, storage, h, Writing.Into.Block("story"), "   ", dayMs + 3000).ok)
        assertEquals(2, Writing.written(history(storage)).size)
    }

    @Test
    fun aNewBlockOpensWithHisWordsAndCarryOnOffersTheLatestFirst() {
        val (storage, pages) = hatched()
        check(pages.carryOut(pages.planKeep("story", JsObj.of("_" to str("A story.")))).ok)
        assertTrue(Writing.write(pages, storage, h, Writing.Into.Block("story"), "Chapter one.", dayMs + 1000).ok)
        val w = Writing.write(pages, storage, h, Writing.Into.New("poems"), "Poems, as they come.", dayMs + 2000)
        assertTrue(w.ok, w.problem)
        assertEquals("Poems, as they come.", pages.position(Region.POCKET, "poems")?.text)
        assertEquals(listOf("poems", "story"), Writing.recent(history(storage)) { pages.exists(it) })
        // A name that stands already is refused, and nothing is recorded for it.
        assertFalse(Writing.write(pages, storage, h, Writing.Into.New("poems"), "Again.", dayMs + 3000).ok)
        assertEquals(2, Writing.written(history(storage)).size)
    }

    @Test
    fun theDaysHeWroteAnywhereAreTheDaysCounted() {
        val (storage, pages) = hatched()
        val day1 = dayMs
        assertTrue(Writing.write(pages, storage, h, Writing.Into.Today, "A page of today.", day1).ok)
        val today = LocalDate.of(2026, 12, 2)
        val kept = Keep.days(storage.read(Days.NOW)?.let(::parseJson), null, today)
        assertEquals(1, kept.size)
        // His history, as entries land there by their stamps: a write elsewhere on 1 December, one on 30 November (counted once
        // with today's page), a yes that wasn't a write, and a write ahead of today, which isn't counted.
        fun entry(line: String, at: String) = JsObj.of("_" to str(line), "3" to str(at))
        val history = JsObj.of(
            "_" to str("His history."),
            "1" to entry("On his yes: wrote in story.", "2026-11-30T09:00:00.000Z"),
            "2" to entry("On his yes: wrote in story at 1.", "2026-12-01T09:00:00.000Z"),
            "3" to entry("On his yes: what was set out beneath her reply.", "2026-12-01T10:00:00.000Z"),
            "4" to entry("On his yes: wrote a new block, poems.", "2026-12-03T09:00:00.000Z"),
        )
        val all = Writing.withDaysElsewhere(kept, history, today)
        assertEquals(listOf(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 1)), all.map { it.date })
        assertEquals("Wrote in story at 1", all.last().title)
        assertEquals(listOf("poems", "story"), Writing.recent(history) { true })
        assertEquals(LocalDate.of(2026, 11, 30), Keep.dayOf(day1))
    }

    @Test
    fun writingBeneathAPlaceThatIsOneLineMakesItANodeAndKeepsItsWords() {
        val (storage, pages) = hatched()
        check(pages.carryOut(pages.planKeep("story", JsObj.of("_" to str("A story."), "1" to str("The first chapter.")))).ok)
        val w = Writing.write(pages, storage, h, Writing.Into.Block("story", "1"), "She walked to the sea.", dayMs + 1000)
        assertTrue(w.ok, w.problem)
        assertEquals("The first chapter.", pages.position(Region.POCKET, "story", "1")?.text, "its words kept as its own line")
        assertEquals("She walked to the sea.", pages.position(Region.POCKET, "story", "1.1")?.text)
    }
}
