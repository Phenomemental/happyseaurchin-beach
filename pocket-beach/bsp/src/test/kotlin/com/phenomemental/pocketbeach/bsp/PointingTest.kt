package com.phenomemental.pocketbeach.bsp

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Sundial 0.13.10, pointing, not naming (spine:pocket-beach
 * 1.1111787199998922): he points at a block, or a place in it; the app walks
 * it and hands her the walk beside his words; the walker is offered for the
 * blocks pointed at, and only those. Nothing is read in because his words
 * matched a block's name.
 */
class PointingTest {
    private val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "../shelf")))
    private val nowMs = 1_795_000_000_000L
    private val h = "Phenomemental"

    private fun pocket(): Pages {
        val (_, pages) = Bench.fixture(shelf, nowMs)
        check(pages.carryOut(pages.planKeep("membership", JsObj.of(
            "_" to str("The membership form, step by step."),
            "1" to str("Agree the categories with David"),
            "2" to JsObj.of("_" to str("ID checks"), "1" to str("Finish the remaining checks"), "2" to str("Log each one in the register")),
            "3" to str("Print the agreement for signing"),
        ))).ok)
        return pages
    }

    @Test
    fun aBlockPointedAtIsHandedAsItsTopLinesBesideHisWords() {
        val pages = pocket()
        val walked = Pointing.walk(pages, Pointing.Pointer("membership"))!!
        assertTrue(walked.pointed && walked.block && walked.at.isEmpty())
        assertEquals("membership", walked.chip)
        val turn = Chats.withFiles("what's left to do?", listOf(walked))
        assertEquals(
            "what's left to do?\n\n" +
                "(He is pointing at his block membership. The app walked it, as bsp() reads it: the start of its opening line and of each part's, and how many lines stand beneath each part; then its shape, worked out by the app:)\n" +
                "The membership form, step by step.\n  1  Agree the categories with David\n  2  ID checks  (2 beneath)\n  3  Print the agreement for signing\n\n" +
                BlockShape.of("membership", pages.whole("membership")!!),
            turn,
        )
        assertTrue(turn.contains("(The shape of his block membership, worked out by the app:)"), turn)
        assertFalse(turn.contains("{") || turn.contains("\"_\""), "never JSON")
    }

    @Test
    fun aPlacePointedAtIsHandedAsThePathDownToItAndTheLinesBeneath() {
        val pages = pocket()
        val walked = Pointing.walk(pages, Pointing.Pointer("membership", "2"))!!
        assertEquals("membership at 2", walked.chip)
        assertEquals(
            "what's this part about?\n\n" +
                "(He is pointing at 2 in his block membership. The app walked to it: the path from the block's opening line down to it, then the lines beneath it:)\n" +
                "The membership form, step by step.\n  2  ID checks\n    2.1  Finish the remaining checks\n    2.2  Log each one in the register",
            Chats.withFiles("what's this part about?", listOf(walked)),
        )
        assertEquals(
            "The membership form, step by step.\n  2  ID checks\n    2.2  Log each one in the register",
            Pointing.walk(pages, Pointing.Pointer("membership", "2.2"))!!.text,
        )
    }

    @Test
    fun aPointerAtWhatNoLongerStandsHandsNothing() {
        val pages = pocket()
        assertNull(Pointing.walk(pages, Pointing.Pointer("garden-that-isnt")))
        assertNull(Pointing.walk(pages, Pointing.Pointer("membership", "7")))
        assertNull(Pointing.walk(pages, Pointing.Pointer("membership", "2.1.1")))
        assertNull(Pointing.walk(pages, Pointing.Pointer("membership", "x")))
    }

    @Test
    fun theWalkerIsOfferedForTheBlocksPointedAtOnly() {
        val pages = pocket()
        val on = listOf(Pointing.Pointer("membership", "2"), Pointing.Pointer("membership"), Pointing.Pointer("passport:$h"))
        assertEquals(listOf("membership", "passport:$h"), Pointing.offered(on))
        // She walks further in a block pointed at; a block not pointed at isn't walked, whatever his words said.
        assertTrue(Walking.walk(pages, mapOf("block" to "membership", "spindle" to "3"), Pointing.offered(on), h).found)
        val other = Walking.walk(pages, mapOf("block" to "garden"), listOf("membership"), h)
        assertFalse(other.found)
        assertTrue(other.text.startsWith("There is no block called garden among those he points at (membership)"), other.text)
    }

    @Test
    fun thePointSheetListsAPlacesPartsWithHowManyBeneath() {
        val pages = pocket()
        assertEquals(listOf("1", "2", "3"), Pointing.places(pages, "membership")!!.map { it.address })
        assertEquals(2, Pointing.places(pages, "membership")!!.single { it.address == "2" }.beneath)
        assertEquals(listOf("2.1", "2.2"), Pointing.places(pages, "membership", "2")!!.map { it.address })
        assertNull(Pointing.places(pages, "no-such-block"))
    }

    @Test
    fun aKeptConversationKeepsWhatHePointedAt() {
        val pages = pocket()
        val walked = Pointing.walk(pages, Pointing.Pointer("membership", "2"))!!
        val kept = Chats.Kept(1L, listOf(Chats.Said("what's this part about?", listOf(walked), "ID checks, two of them.", 2L), Chats.Said("⋯ Hello", emptyList(), "Hello from your cook.", 3L, app = true)))
        val back = Chats.fromJson(Chats.toJson(kept))!!
        assertTrue(back.exchanges[0].files.single().pointed)
        assertEquals("2", back.exchanges[0].files.single().at)
        assertTrue(back.exchanges[1].app)
        assertEquals(
            "Matthew: what's this part about?\n(with pointing at membership at 2)\n\nGemma: ID checks, two of them.\n\nMatthew: ⋯ Hello\n\nSundial: Hello from your cook.",
            Chats.asText(back),
        )
    }

    @Test
    fun noBlockIsReadInBecauseHisWordsNameIt() {
        // Naming is gone from the code: the walker and what's handed come from pointers only.
        val methods = Walking::class.java.declaredMethods.map { it.name }
        assertFalse("named" in methods, "Walking.named is gone")
        assertFalse(Chats::class.java.declaredMethods.any { it.name == "readByApp" }, "Chats.readByApp is gone")
        assertFalse(Talks::class.java.declaredMethods.any { it.name == "keepIn" }, "Talks.keepIn is gone")
    }

    // ── Sundial 0.13.20: a pointer at his days hands her his day in words ──

    private val zone = java.time.ZoneId.of("Europe/London")
    private fun at(hour: Int, minute: Int) = java.time.ZonedDateTime.of(2026, 12, 5, hour, minute, 0, 0, zone).toInstant().toEpochMilli()
    private val note = "Good morning. Welcome to another watch. Today is the first time I'm writing into a block, via the Sundial app."

    /** His now as it stood on his phone on 5 December: nothing on any rung, and his note written at 03:47. */
    private fun hisMorning(): Pair<Pages, JsObj> {
        val (_, pages) = Bench.fixture(shelf, at(5, 36))
        val clock = Landing.emptyClock(Days.NOW_OPENING)
        val landed = Keep.moment(clock, Keep.Moment(note, at(3, 47)))
        assertTrue(landed.address!!.startsWith("2026431524."), landed.address)
        check(pages.carryOut(pages.planWhole(Days.NOW, clock)).ok)
        return pages to clock
    }

    @Test
    fun aPointerAtHisDaysHandsHerHisDayInWordsWithItsTimesAndNoAddress() {
        val (pages, _) = hisMorning()
        // As on his phone that morning: he pointed at the beat his note stands in. She was handed ten addresses, each
        // "(nothing written here)", above it; she copied them back garbled and took 99 seconds.
        val walked = Pointing.walk(pages, Pointing.Pointer(Days.NOW, "2026431524"), at(5, 36), zone)!!
        assertEquals("Today, Saturday 5 December, dawn:\n  03:47  $note", walked.text)
        assertEquals("Today, Saturday 5 December, dawn, from 03:33", walked.chip)
        val turn = Chats.withFiles("Here you are. This is a place in a block with a note from me.", listOf(walked))
        assertEquals(
            "Here you are. This is a place in a block with a note from me.\n\n" +
                "(He is pointing at what he wrote in his days. His own words, each with the time he wrote it:)\n" +
                "Today, Saturday 5 December, dawn:\n  03:47  $note",
            turn,
        )
        assertFalse(turn.contains("nothing written here"))
        assertFalse(Regex("""\d{5,}""").containsMatchIn(turn), "no address is handed her: $turn")
        assertFalse(turn.contains("bsp") || turn.contains("block now") || turn.contains("spine:now"), turn)
        // The block itself pointed at is today.
        val today = Pointing.walk(pages, Pointing.Pointer(Days.NOW), at(5, 36), zone)!!
        assertEquals("Today, Saturday 5 December:\n  03:47  $note", today.text)
        assertEquals("Today, Saturday 5 December", today.chip)
        // The walker stays offered for the block he points at, as for any block; and what she walks in his days is handed her
        // in words too, never the path down: today when she names no place, the place she names when it is one on the clock.
        assertEquals(listOf(Days.NOW), Pointing.offered(listOf(Pointing.Pointer(Days.NOW, "2026431524", "today, 03:47"))))
        for (args in listOf(mapOf("block" to Days.NOW), mapOf("block" to Days.NOW, "spindle" to "03:47"), mapOf("block" to Days.NOW, "spindle" to "2026431524"))) {
            val w = Walking.walk(pages, args, listOf(Days.NOW), h, at(5, 36), zone)
            assertTrue(w.found && w.text.contains("  03:47  $note"), w.text)
            assertFalse(Regex("""\d{5,}""").containsMatchIn(w.text) || w.text.contains("nothing written here") || w.text.contains("bsp"), w.text)
            assertFalse(Regex("""\d{5,}""").containsMatchIn(w.said), w.said)
        }
        assertEquals("walked his days at Today, Saturday 5 December", Walking.walk(pages, mapOf("block" to Days.NOW), listOf(Days.NOW), h, at(5, 36), zone).said)
        assertEquals("today, 03:47", Pointing.Pointer(Days.NOW, "2026431524.7", "today, 03:47").chip)
    }

    @Test
    fun theRungsAboveThatHeHasWrittenComeFirstAndAnEmptyRungIsNotSaidAtAll() {
        val (pages, clock) = hisMorning()
        // What he is about this year and this week, in his own words (the month and the season left unwritten).
        Keep.walk(clock, Pointing.clockKeys("2026000000"))["_"] = str("The year the book finds its shape.")
        Keep.walk(clock, Pointing.clockKeys("2026431000"))["_"] = str("Moving Sundial forward, and The Approach.")
        Keep.dayLine(clock, java.time.LocalDate.of(2026, 12, 5), "A haircut, lunch, and a disco.", at(4, 0))
        check(pages.carryOut(pages.planWhole(Days.NOW, clock)).ok)
        val walked = Pointing.walk(pages, Pointing.Pointer(Days.NOW, "2026431524"), at(5, 36), zone)!!
        assertEquals(
            "2026: The year the book finds its shape.\n" +
                "1 to 7 December: Moving Sundial forward, and The Approach.\n" +
                "Today, Saturday 5 December: A haircut, lunch, and a disco.\n" +
                "Today, Saturday 5 December, dawn:\n  03:47  $note",
            walked.text,
        )
        // Pointed at the week: its line, the year above it, and the days in it he has written, each by its name.
        val week = Pointing.walk(pages, Pointing.Pointer(Days.NOW, "2026431000"), at(5, 36), zone)!!
        assertEquals(
            "2026: The year the book finds its shape.\n1 to 7 December: Moving Sundial forward, and The Approach.\n  Today, Saturday 5 December: A haircut, lunch, and a disco.",
            week.text,
        )
        assertEquals("1 to 7 December", week.chip)
        // What the sheet offers him to point at, in words: today, what he wrote today by its time, then each rung he has written.
        val places = Pointing.clockPlaces(parseJson(stringify(clock)!!) as JsObj, at(5, 36), zone)
        assertEquals(listOf("today", "today, 03:47", "1 to 7 December", "2026"), places.map { it.said })
        assertEquals(listOf("A haircut, lunch, and a disco.", note, "Moving Sundial forward, and The Approach.", "The year the book finds its shape."), places.map { it.words })
        assertEquals("2026431500", places.first().address)
        assertTrue(places[1].address.startsWith("2026431524."))
    }

    @Test
    fun aDayWithNothingWrittenSaysSoInOneLineAndAnAddressThatIsNoPlaceOnTheClockHandsNothing() {
        val (_, pages) = Bench.fixture(shelf, at(5, 36))
        check(pages.carryOut(pages.planWhole(Days.NOW, Landing.emptyClock(Days.NOW_OPENING))).ok)
        assertEquals("Today, Saturday 5 December: he has written nothing here yet.", Pointing.walk(pages, Pointing.Pointer(Days.NOW), at(5, 36), zone)!!.text)
        assertNull(Pointing.walk(pages, Pointing.Pointer(Days.NOW, "2.1"), at(5, 36), zone))
        assertNull(Pointing.walk(pages, Pointing.Pointer(Days.NOW, "x"), at(5, 36), zone))
    }
}
