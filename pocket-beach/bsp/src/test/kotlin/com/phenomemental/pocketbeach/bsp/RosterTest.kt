package com.phenomemental.pocketbeach.bsp

import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Sundial 0.13.20, his roster (agreed with Matthew on 5 December): his blocks
 * in his own groups at place 6 of his shell, where David keeps his; drafted
 * once for his yes, then read and never drafted again; a block no group names
 * listed as not yet placed, never left out.
 */
class RosterTest {
    private val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "../shelf")))
    private val procedures = Shelf(DirShelfSource(File(System.getProperty("pocket.procedures") ?: "../assets/procedures")))
    private val nowMs = LocalDate.of(2026, 12, 5).atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val h = Hatch.MATTHEW_HANDLE

    private fun hatched(): Pair<MemoryStorage, Pages> {
        val (storage, pages) = Bench.fixture(shelf, nowMs, Talks.SHELL_RECIPE)
        val done = Hatch.carryOut(Hatch.plan(h, JsObj.of("_" to str("Matthew Bushell.")), pages, storage, nowMs, "Adopted for the test."), pages, storage)
        check(done.problem == null) { done.problem!! }
        Cook.bringIn(h, pages, storage, procedures).forEach { check(pages.carryOut(it).ok) }
        check(pages.carryOut(pages.planWhole(Days.NOW, Landing.emptyClock(Days.NOW_OPENING))).ok)
        return storage to pages
    }

    private fun names(pages: Pages) = pages.shore().mine.map { it.name }
    private fun shell(storage: BlockStorage) = parseJson(storage.read(Hatch.shellOf(h))!!) as JsObj
    private fun isClock(pages: Pages): (String) -> Boolean = { n -> (pages.whole(n) as? JsObj)?.let { Clock.isClock(n, floorDepth(it), collectUnderscore(it)) } == true }

    @Test
    fun theDraftPlacesEveryBlockOnceInGroupsOfAtMostNineEachASentence() {
        val (_, pages) = hatched()
        val all = names(pages)
        val drafted = Roster.draft(all, h, "Matthew", isClock(pages))
        val placed = drafted.flatMap { it.blocks }
        assertEquals(all.toSet(), placed.toSet(), "every block he has is in the draft")
        assertEquals(placed.size, placed.toSet().size, "and once only")
        assertTrue(drafted.size <= 9 && drafted.all { it.blocks.size in 1..9 })
        // Each group's line is a full sentence that stands alone (well-formed 2.1), never a bare heading.
        assertTrue(drafted.all { it.sentence.endsWith(".") && it.sentence.split(' ').size >= 4 }, drafted.joinToString { it.sentence })
        fun groupOf(block: String) = drafted.single { block in it.blocks }.sentence
        assertTrue(groupOf(Hatch.passportOf(h)).startsWith("Who Matthew is"))
        assertEquals(groupOf(Hatch.passportOf(h)), groupOf(Hatch.shellOf(h)))
        assertTrue(groupOf(Hatch.historyOf(h)).startsWith("What is kept over time"))
        assertTrue(groupOf(Days.NOW).startsWith("The days and the hand"))
        assertTrue(groupOf(Cook.cookOf(h)).startsWith("The engine"))
        assertEquals(groupOf(Cook.cookOf(h)), groupOf(Cook.kernelOf(h)))
        assertEquals("Matthew's own writing and working blocks.", groupOf("garden"))
        assertEquals(groupOf("garden"), groupOf("notes"))
    }

    @Test
    fun moreThanNineOfAKindGoBesideInAnotherGroupAndPastEightyOneStayUnplaced() {
        val own = (1..23).map { "story-%02d".format(it) }
        val drafted = Roster.draft(own, h, "Matthew") { false }
        assertEquals(listOf(9, 9, 5), drafted.map { it.blocks.size })
        assertEquals(listOf("Matthew's own writing and working blocks.", "More of Matthew's own blocks.", "More of Matthew's own blocks."), drafted.map { it.sentence })
        val many = (1..100).map { "story-%03d".format(it) }
        val most = Roster.draft(many, h, "Matthew") { false }
        assertEquals(9, most.size)
        val shell = Roster.withDraft(JsObj.of("_" to str("A shell.")), "Matthew", most)
        assertNull(validateShape(shell))
        val view = Roster.view(shell, many)
        assertEquals(81, view.groups.sumOf { it.blocks.size })
        assertEquals(19, view.unplaced.size, "what nine groups of nine can't hold is listed as not yet placed")
    }

    @Test
    fun writtenOnHisYesItIsReadBackGroupByGroupAndABlockMadeAfterIsNotYetPlaced() {
        val (storage, pages) = hatched()
        val before = Roster.view(shell(storage), names(pages))
        assertFalse(before.stands, "no roster stands at the hatch")
        assertEquals(names(pages), before.unplaced)
        assertTrue(Roster.standing(shell(storage), names(pages)).isEmpty())
        val drafted = Roster.draft(names(pages), h, "Matthew", isClock(pages))
        val seen = pages.seen(Hatch.shellOf(h))
        val done = pages.carryOut(pages.planWhole(Hatch.shellOf(h), Roster.withDraft(shell(storage), "Matthew", drafted)), seen)
        assertTrue(done.ok, done.problem)
        val view = Roster.view(shell(storage), names(pages))
        assertTrue(view.stands)
        assertEquals(drafted.map { it.sentence to it.blocks }, view.groups.map { it.sentence to it.blocks })
        assertEquals((1..drafted.size).map { "6.$it" }, view.groups.map { it.address })
        assertTrue(view.unplaced.isEmpty())
        // The rest of his shell stands as it was: its manifest at 3, her place at 7.
        assertNotNull(pages.position(Region.POCKET, Hatch.shellOf(h), Hatch.MANIFEST))
        assertNotNull(pages.position(Region.POCKET, Hatch.shellOf(h), Hatch.HER))
        assertTrue(pages.position(Region.POCKET, Hatch.shellOf(h), Roster.PLACE)!!.text!!.startsWith("The roster: every block Matthew keeps"))
        // A block made after is not yet placed, and is listed so: never left out.
        check(pages.carryOut(pages.planKeep("book", JsObj.of("_" to str("A book of nights.")))).ok)
        val after = Roster.view(shell(storage), names(pages))
        assertEquals(listOf("book"), after.unplaced)
        // He places it in a group: a line added beneath the group, as any line is added (the beach stamps when it arrived).
        val writing = after.groups.single { it.sentence == "Matthew's own writing and working blocks." }
        assertTrue(pages.carryOut(pages.planAdd(Hatch.shellOf(h), writing.address, "book")).ok)
        val placed = Roster.view(shell(storage), names(pages))
        assertTrue(placed.unplaced.isEmpty())
        assertEquals("book", placed.groups.single { it.address == writing.address }.blocks.last())
    }

    @Test
    fun theRosterIsReadAsHeHasItNotAsTheAppWouldDraftIt() {
        // His own groups and his own sentences; a note after a name; a block named at the roster's own level; a block named twice;
        // a line that names no block he has.
        val shell = JsObj.of(
            "_" to str("A shell."),
            "6" to JsObj.of(
                "_" to str("My roster."),
                "1" to JsObj.of("_" to str("The book, and what feeds it."), "1" to str("book — the manuscript"), "2" to str("language-engine:Phenomemental"), "3" to str("a-block-since-removed")),
                "2" to str("garden"),
                "3" to JsObj.of("_" to str("Where the day goes."), "1" to str("now"), "2" to str("book")),
                "4" to JsObj.of("_" to str("A group he has not filled yet.")),
            ),
        )
        val have = listOf("now", "book", "garden", "language-engine:Phenomemental", "cook:Phenomemental")
        val view = Roster.view(shell, have)
        assertTrue(view.stands)
        assertEquals(
            listOf(
                Triple("6.1", "The book, and what feeds it.", listOf("book", "language-engine:Phenomemental")),
                Triple("6.2", "", listOf("garden")),
                Triple("6.3", "Where the day goes.", listOf("now")),
                Triple("6.4", "A group he has not filled yet.", emptyList()),
            ),
            view.groups.map { Triple(it.address, it.sentence, it.blocks) },
        )
        // His cook is in no group of his: the app does not place it for him, and does not hide it.
        assertEquals(listOf("cook:Phenomemental"), view.unplaced)
    }

    @Test
    fun hisOldThreeLinesAtSixAreNoRosterAndAreShownBeforeADraftReplacesThem() {
        // A shell hatched before 0.12 keeps his three lines at 6; nothing has read them since.
        val shell = JsObj.of(
            "_" to str("A shell."),
            "6" to JsObj.of("_" to str("His places in her window."), "1" to str("Managing the environment so gifts can flow."), "2" to str("Family first."), "3" to str("The book.")),
        )
        val have = listOf("now", "book")
        val view = Roster.view(shell, have)
        assertFalse(view.stands)
        assertEquals(have, view.unplaced)
        assertEquals(listOf("His places in her window.", "Managing the environment so gifts can flow.", "Family first.", "The book."), Roster.standing(shell, have))
        val drafted = Roster.draft(have, h, "Matthew") { it == "now" }
        val made = Roster.withDraft(shell, "Matthew", drafted)
        assertNull(validateShape(made))
        assertTrue(Roster.view(made, have).stands)
        assertTrue(Roster.standing(made, have).isEmpty())
        assertEquals("A shell.", collectUnderscore(made))
        assertEquals("His places in her window.", collectUnderscore(shell["6"] as JsObj), "the shell he was shown is not changed until his yes writes the new one")
    }

    @Test
    fun onHisYesTheOfferIsWrittenWithItsEntryInHisHistoryAndABlockIsPlacedOnHisTap() {
        val (storage, pages) = hatched()
        val offer = Roster.offer(h, pages)!!
        assertEquals("Matthew", offer.who)
        assertTrue(offer.replaces.isEmpty())
        assertFalse(Roster.view(h, pages).stands, "an offer writes nothing")
        assertNull(Roster.make(h, pages, offer))
        val view = Roster.view(h, pages)
        assertTrue(view.stands && view.unplaced.isEmpty())
        val history = pages.outline(Region.POCKET, Hatch.historyOf(h))!!.joinToString("\n") { it.text.orEmpty() }
        assertTrue(history.contains("his roster made, at 6 of his shell"), history)
        // A block made after, placed in a group on his tap.
        check(pages.carryOut(pages.planKeep("book", JsObj.of("_" to str("A book of nights.")))).ok)
        val days = Roster.view(h, pages).groups.single { it.sentence.startsWith("The days and the hand") }
        assertNull(Roster.place(h, pages, "book", days.address))
        assertEquals("book", Roster.view(h, pages).groups.single { it.address == days.address }.blocks.last())
        // A group holds nine, as any place does: the tenth is refused in plain words, and nothing is written.
        for (i in 1..9) check(pages.carryOut(pages.planKeep("extra-$i", JsObj.of("_" to str("Extra $i.")))).ok)
        val results = (1..9).map { Roster.place(h, pages, "extra-$it", days.address) }
        val refused = results.filterNotNull()
        assertTrue(refused.isNotEmpty() && refused.all { it.contains("holds nine already") }, results.toString())
        assertEquals(refused.size, Roster.view(h, pages).unplaced.size)
        assertNull(validateShape(parseJson(storage.read(Hatch.shellOf(h))!!)))
    }
}
