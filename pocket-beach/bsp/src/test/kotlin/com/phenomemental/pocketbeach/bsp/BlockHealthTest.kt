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
 * Sundial 0.13.19, block health, Sundial's half: the mechanical checks the
 * teaching says a program decides because the beach already does
 * (well-formed 1 and 3.1), each tested on the teaching's own bad and good
 * cases, and the beach's rule for a summary owed.
 */
class BlockHealthTest {
    private val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "../shelf")))
    private val nowMs = LocalDate.of(2026, 12, 5).atTime(7, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun read(block: JsObj, name: String = "story") = BlockHealth.read(block, name, emptyList())
    private fun kinds(r: BlockHealth.Report, path: String) = r.at(path).map { it.kind }.toSet()

    @Test
    fun theShapeIsReadAsTheBeachGateReadsIt() {
        val good = JsObj.of("_" to str("A story told in three parts, each its own scene."), "1" to str("The first scene."), "2" to str("The second scene."))
        assertTrue(read(good).sound)
        assertNull(validateShape(good))
        // well-formed 1.1.1: a heading-as-key beside the digits; 1.1.2: a literal zero key; 1.1.3: a compound key.
        for (bad in listOf("_synthesis", "0", "11")) {
            val b = JsObj.of("_" to str("A story."), "1" to str("One."), bad to str("Unreachable."))
            val r = read(b)
            assertFalse(r.sound, bad)
            assertEquals(setOf(BlockHealth.Kind.SHAPE), kinds(r, ""), bad)
            assertNotNull(validateShape(b), "the gate refuses it too: $bad")
        }
        // well-formed 1.2.1: JSON of an object written as text, at 2.
        val stringified = JsObj.of("_" to str("A story."), "1" to str("One."), "2" to str("""{"a": 1}"""))
        assertEquals(setOf(BlockHealth.Kind.SHAPE), kinds(read(stringified), "2"))
        assertNotNull(validateShape(stringified))
        // well-formed 1.2.3: prose that opens with a brace but doesn't parse is fine.
        val prose = JsObj.of("_" to str("A story."), "1" to str("{ a brace, then words"))
        assertTrue(read(prose).sound)
        assertNull(validateShape(prose))
    }

    @Test
    fun aLineWithLinesBeneathButNoWordsOfItsOwnIsMarked() {
        val b = JsObj.of(
            "_" to str("A book of nights, each a walk through the town."),
            "1" to JsObj.of("1" to str("The streetlights go out behind each step.")),
            "2" to JsObj.of("_" to str("On the second night, a door is found open."), "1" to str("She has left it open on purpose.")),
        )
        val r = read(b)
        assertEquals(setOf(BlockHealth.Kind.NO_WORDS), kinds(r, "1"))
        assertTrue(r.at("2").isEmpty(), "a standing line with lines beneath it is not marked")
        assertTrue(r.at("").isEmpty())
        assertTrue(r.marks.single().why.contains("well-formed 2.1"))
    }

    @Test
    fun aFullPlaceIsMarkedCountingALinesOwnArrivalTime() {
        val (_, pages) = Bench.fixture(shelf, nowMs)
        check(pages.carryOut(pages.planKeep("list", JsObj.of("_" to str("A list of what the garden needs this year.")))).ok)
        // Added with the app's Add, as on his phone: the beach stamps the line with when it arrived, at 3 beneath it.
        check(pages.carryOut(pages.planAdd("list", "", "The roses want pruning hard in winter.")).ok)
        for (i in 1..8) {
            val room = pages.room("list", "1")!!
            assertNotNull(room.landsAt, "room for line $i")
            check(pages.carryOut(pages.planAdd("list", "1", "Rose bed $i")).ok)
        }
        // Eight lines and its own time take all nine places: full, as the beach finds it.
        val room = pages.room("list", "1")!!
        assertEquals(8, room.used)
        assertNull(room.landsAt)
        val r = pages.health("list")!!
        assertEquals(setOf(BlockHealth.Kind.FULL), kinds(r, "1"))
        assertTrue(r.at("1").single().why.contains("the time it arrived"), r.at("1").single().why)
        assertNotNull(pages.planAdd("list", "1", "One more").refusal, "and the beach refuses one more")
    }

    @Test
    fun aJournalThatFoldsOwesASummaryOfItsFirstNineUntilItIsWritten() {
        val (_, pages) = Bench.fixture(shelf, nowMs)
        check(pages.carryOut(pages.planKeep("pages", JsObj.of("_" to str("Morning pages are written each day before work.")))).ok)
        for (i in 1..9) check(pages.carryOut(pages.planAdd("pages", "", "Morning $i")).ok)
        val beforeFold = pages.health("pages")!!
        assertEquals(setOf(BlockHealth.Kind.FULL), kinds(beforeFold, ""))
        assertTrue(pages.room("pages", "")!!.folds, "the tenth folds it")
        check(pages.carryOut(pages.planAdd("pages", "", "Morning 10")).ok)
        // Folded: the first nine are in the centre, the tenth at 11, and 10 owes the summary of 1 to 9 (block-conventions).
        val r = pages.health("pages")!!
        val owed = r.marks.single { it.kind == BlockHealth.Kind.OWED }
        assertEquals("1", owed.path)
        assertTrue(owed.why.contains("1-9"), owed.why)
        assertTrue(r.at("1").none { it.kind == BlockHealth.Kind.NO_WORDS }, "owed, not merely wordless")
        assertTrue(r.marks.none { it.kind == BlockHealth.Kind.FULL }, "its centre holds its first nine by the fold, not marked full: ${r.marks}")
        // His summary, written at 10, settles it.
        check(pages.carryOut(pages.planChange("pages", "10", "The first nine mornings found the habit again.")).ok)
        assertTrue(pages.health("pages")!!.marks.none { it.kind == BlockHealth.Kind.OWED })
    }

    @Test
    fun writingBesideALineGoesOneStepUpAndRoomSaysWhereALandsBeneath() {
        val (_, pages) = Bench.fixture(shelf, nowMs)
        check(pages.carryOut(pages.planKeep("book", JsObj.of(
            "_" to str("A book of nights."),
            "1" to JsObj.of("_" to str("On the first night, the walk to the harbour goes wrong."), "1" to str("The lights fail.")),
        ))).ok)
        assertEquals("1", pages.parentOf("book", "1.1"))
        assertEquals("", pages.parentOf("book", "1"))
        assertEquals("1.2", pages.room("book", "1")!!.landsAt)
        assertEquals("1.11", pages.room("book", "1.1")!!.landsAt, "beneath a line of words alone")
        assertEquals("2", pages.room("book", "")!!.landsAt)
        // In a folded block, beside a line of its top (10) is the opening, and beneath it is its own first free place.
        check(pages.carryOut(pages.planKeep("j", JsObj.of("_" to str("A journal.")))).ok)
        for (i in 1..10) check(pages.carryOut(pages.planAdd("j", "", "Entry $i")).ok)
        assertEquals("", pages.parentOf("j", "10"))
        assertEquals("10", pages.parentOf("j", "11"))
        assertEquals("12", pages.room("j", "10")!!.landsAt)
        // Writing lands where room says: beneath 10, then beside what was just written (its parent, 10 again).
        val (storage2, _) = Bench.fixture(shelf, nowMs)
        val wrote = Writing.write(pages, storage2, null, Writing.Into.Block("j", "10"), "Entry 11, beneath ten.", nowMs)
        assertTrue(wrote.ok, wrote.problem)
        assertEquals("12", wrote.address)
        val beside = Writing.write(pages, storage2, null, Writing.Into.Block("j", pages.parentOf("j", "12")!!), "Entry 12, beside it.", nowMs)
        assertEquals("13", beside.address)
        // And in the book: beneath 1, then beside 1.2, which is beneath 1 again.
        assertEquals("1.2", Writing.write(pages, storage2, null, Writing.Into.Block("book", "1"), "The harbour wall is the only thing still lit.", nowMs).address)
        assertEquals("1.3", Writing.write(pages, storage2, null, Writing.Into.Block("book", pages.parentOf("book", "1.2")!!), "A boat is tied there with no name.", nowMs).address)
    }

    @Test
    fun hisClockIsReadForItsShapeAlone() {
        val (_, pages) = Bench.fixture(shelf, nowMs)
        val clock = Landing.emptyClock(Days.NOW_OPENING)
        Keep.moment(clock, Keep.Moment("Walked the dog.", nowMs))
        check(pages.carryOut(pages.planWhole(Days.NOW, clock)).ok)
        val r = pages.health(Days.NOW)!!
        assertTrue(r.sound)
        assertTrue(r.marks.isEmpty(), r.marks.toString())
    }
}
