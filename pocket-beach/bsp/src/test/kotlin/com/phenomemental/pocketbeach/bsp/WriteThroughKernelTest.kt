package com.phenomemental.pocketbeach.bsp

import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Sundial 0.13.15, Write through the kernel (agreed with Matthew on
 * 2 December: "today talk and write should go through the kernel"): his send
 * is a moment, HE WRITES; his kernel names the recipe it runs, cook 2
 * (6.5 until Sundial 0.13.23 gave kernel and cook one number a moment), WRITE; its step keeps his words whole where the chip says. The keeping
 * stays behind the guard, in code: only his send, only his words as he sent
 * them, once.
 */
class WriteThroughKernelTest {
    private val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "../shelf")))
    private val procedures = Shelf(DirShelfSource(File(System.getProperty("pocket.procedures") ?: "../assets/procedures")))
    private val day = LocalDate.of(2026, 12, 2)
    private val nowMs = day.atTime(10, 5).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val h = "Phenomemental"
    private val words = "I'm back, writing, and today I'm carrying the book forward."

    /** A world whose send is [sent], or none; it keeps his words as the app does (Writing.write) behind the same guard. */
    private inner class World(override val storage: BlockStorage, override val pages: Pages, val sent: String?) : Cook.World {
        override val handle = h
        override val shelf: Shelf = this@WriteThroughKernelTest.shelf
        override val now: ZonedDateTime = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMs), ZoneId.of("Europe/London"))
        override val big = true
        override val before: List<String> = emptyList()
        override fun write(card: Cook.Card): String? = null
        var kept: Writing.Wrote? = null
        override fun keepWhole(words: String): String? {
            val s = sent ?: return super.keepWhole(words)
            if (kept?.ok == true) return "His words are kept already."
            if (words.trim() != s.trim()) return "Only his own words, as he sent them, are kept."
            return Writing.write(pages, storage, h, Writing.Into.Today, s, nowMs).also { kept = it }.let { if (it.ok) null else it.problem }
        }
    }

    private fun walk(w: World, parsed: Cook.Parsed, place: String): Cook.Walk {
        val walk = Cook.Walk(parsed, w, "")
        walk.carried["THE WORDS"] = w.sent ?: ""
        walk.carried["THE PLACE"] = Writing.Into.Today.said
        return walk.start(place)
    }

    private fun todays(storage: BlockStorage) = Keep.days(storage.read(Days.NOW)?.let(::parseJson), null, day).single { it.date == day }.moments.map { it.words }

    @Test
    fun theShippedKernelSendsWhatHeWritesToCook2WhichKeepsItWhole() {
        val (storage, pages) = Bench.fixture(shelf, nowMs)
        val k = Cook.kernel(procedures.load(Cook.SHIPPED_KERNEL))
        assertEquals("2", k.writes)
        assertNull(k.keep, "Keep today is gone from the kernel")
        val loaded = Cook.load(h, storage, procedures)
        val (parsed, place) = loaded.walkFor(Cook.WRITES)!!
        assertEquals("2", place)
        assertEquals("WRITE", parsed.procedures.getValue("2").name)
        val w = World(storage, pages, words)
        val walk = walk(w, parsed, place)
        assertTrue(walk.done)
        assertTrue(w.kept!!.ok)
        assertEquals(listOf(words), todays(storage), "kept whole in his now, at today")
        assertEquals(listOf("2: His words, kept whole where he chose."), walk.accounts)
        // Sundial 0.13.23: the shipped WRITE says his line after the keeping, as he added it on his phone on 3 December.
        assertEquals(listOf("Kept, as you wrote it."), walk.said.map { it.words })
    }

    @Test
    fun withoutHisSendNothingIsKept() {
        val (storage, pages) = Bench.fixture(shelf, nowMs)
        val loaded = Cook.load(h, storage, procedures)
        val (parsed, place) = loaded.walkFor(Cook.WRITES)!!
        // Any other moment that ran cook 2 carries no words of his, and the guard refuses.
        val walk = walk(World(storage, pages, null), parsed, place)
        assertTrue(walk.done)
        assertTrue(walk.said.single().words.startsWith("There was nothing to keep"))
        assertTrue(storage.read(Days.NOW)?.let { todays(storage).isEmpty() } ?: true)
    }

    @Test
    fun aChangedRecipeChangesWhatWritingDoesWithNoRelease() {
        val (storage, pages) = Bench.fixture(shelf, nowMs)
        // His cook, as shipped, with a step of his added after the keeping: the app says it.
        val mine = parseJson(stringify(procedures.load(Cook.SHIPPED_COOK))!!) as JsObj
        val five = jsGet(mine, "2") as JsObj
        five["2"] = str("SAY. Kept, as you wrote it.")
        five["3"] = str("ACCOUNT. His words, kept whole where he chose.")
        check(pages.carryOut(pages.planWhole(Cook.cookOf(h), mine)).ok)
        val loaded = Cook.load(h, storage, procedures)
        assertTrue(loaded.own, loaded.note ?: "")
        val (parsed, place) = loaded.walkFor(Cook.WRITES)!!
        val walk = walk(World(storage, pages, words), parsed, place)
        assertEquals(listOf("Kept, as you wrote it."), walk.said.map { it.words })
        assertEquals(listOf(words), todays(storage))
        // A recipe that never keeps them keeps nothing: the app leaves his words in the box (Asking.write) and says why.
        five.remove("1")
        five["1"] = str("SAY. Not kept.")
        check(pages.carryOut(pages.planWhole(Cook.cookOf(h), mine)).ok)
        val (parsed2, _) = Cook.load(h, storage, procedures).walkFor(Cook.WRITES)!!
        val w2 = World(storage, pages, "Another line.")
        walk(w2, parsed2, place)
        assertNull(w2.kept, "nothing tried to keep them")
    }

    @Test
    fun aLineHeAddsWithTheAppsAddIsReadThoughTheBeachStampsIt() {
        val (storage, pages) = Bench.fixture(shelf, nowMs)
        check(pages.carryOut(pages.planWhole(Cook.cookOf(h), parseJson(stringify(procedures.load(Cook.SHIPPED_COOK))!!) as JsObj)).ok)
        // As on his phone on 3 December: in the editor, on WRITE (now 2, its SAY at 2.3 shipped), Add, a line of his own.
        val add = pages.planAdd(Cook.cookOf(h), "2", "SAY. Kept whole.")
        assertNull(add.refusal, add.refusal)
        assertEquals("2.4", add.landsAt)
        check(pages.carryOut(add).ok)
        // The beach stamps its arrival at 3 beneath it, as every line appended; the editor never shows it.
        val three = jsGet(jsGet(pages.whole(Cook.cookOf(h)), "2"), "4") as JsObj
        assertTrue(Regex("""^\d{4}-\d{2}-\d{2}T""").containsMatchIn((three["3"] as JsStr).value), stringify(three))
        // Read as his own, the stamp passed over; writing says his line.
        val loaded = Cook.load(h, storage, procedures)
        assertTrue(loaded.own, loaded.note ?: "")
        val (parsed, place) = loaded.walkFor(Cook.WRITES)!!
        assertEquals(listOf("2.1", "2.2", "2.3", "2.4"), parsed.procedures.getValue("2").steps.map { it.at })
        assertTrue(parsed.procedures.getValue("2").steps.last().kids.isEmpty(), "the stamp is not a step")
        val w = World(storage, pages, words)
        assertEquals(listOf("Kept, as you wrote it.", "Kept whole."), walk(w, parsed, place).said.map { it.words })
        assertTrue(w.kept!!.ok)
        assertEquals(listOf(words), todays(storage))
    }

    @Test
    fun aStepWordTypedAsAPhoneTypesItIsReadAndALineThatCantBeReadIsSaid() {
        val (storage, pages) = Bench.fixture(shelf, nowMs)
        val mine = parseJson(stringify(procedures.load(Cook.SHIPPED_COOK))!!) as JsObj
        val five = jsGet(mine, "2") as JsObj
        // Sundial 0.13.16: a phone's keyboard capitalises only the first letter: "Say." is read as SAY.
        five["3"] = str("Say. Kept, as you wrote it.")
        check(pages.carryOut(pages.planWhole(Cook.cookOf(h), mine)).ok)
        val loaded = Cook.load(h, storage, procedures)
        assertTrue(loaded.own, loaded.note ?: "")
        val (parsed, place) = loaded.walkFor(Cook.WRITES)!!
        assertEquals(listOf("Kept, as you wrote it."), walk(World(storage, pages, words), parsed, place).said.map { it.words })
        // A line no form fits makes his cook unreadable: the shipped copy runs, and the note says where (Write shows it).
        // At 2.4, where the shipped cook has no step to stand in for it (one at 2.3 would run the shipped SAY there alone).
        five["4"] = str("Say kept, as you wrote it.")
        check(pages.carryOut(pages.planWhole(Cook.cookOf(h), mine)).ok)
        val fell = Cook.load(h, storage, procedures)
        assertTrue(!fell.own)
        assertTrue(fell.note!!.startsWith("Your cook couldn't be read at 2.4"), fell.note)
    }
}
