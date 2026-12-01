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
}
