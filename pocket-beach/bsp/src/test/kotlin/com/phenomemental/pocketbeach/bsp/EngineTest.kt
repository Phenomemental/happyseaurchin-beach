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
 * Sundial 0.13.17 (agreed with Matthew on 3 December): Engine blocks says
 * plainly whether his kernel and cook run as his and what each moment runs;
 * the engine's blocks stand apart from his portfolio; and To do takes a card
 * he adds himself.
 */
class EngineTest {
    private val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "../shelf")))
    private val procedures = Shelf(DirShelfSource(File(System.getProperty("pocket.procedures") ?: "../assets/procedures")))
    private val nowMs = LocalDate.of(2026, 12, 3).atTime(9, 40).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val h = Hatch.MATTHEW_HANDLE

    private fun hatched(): Pair<MemoryStorage, Pages> {
        val (storage, pages) = Bench.fixture(shelf, nowMs, Talks.SHELL_RECIPE)
        check(pages.carryOut(pages.planAdd(HelloWorld.SHELL, "", "Matthew calls me Gemma.")).ok)
        val done = Hatch.carryOut(Hatch.plan(h, JsObj.of("_" to str("Matthew Bushell.")), pages, storage, nowMs, "Adopted for the test."), pages, storage)
        check(done.problem == null) { done.problem!! }
        Cook.bringIn(h, pages, storage, procedures).forEach { check(pages.carryOut(it).ok) }
        return storage to pages
    }

    @Test
    fun eachMomentIsSaidPlainlyWithTheRecipeItRunsAndItsSteps() {
        val (storage, _) = hatched()
        val (status, moments) = Engine.read(h, storage, procedures)
        assertTrue(status.own, status.said)
        assertEquals("Your kernel and cook are running as yours.", status.said)
        // Sundial 0.13.23: one number, one moment: kernel n runs cook n.
        val byAt = moments.associateBy { it.at }
        assertEquals(listOf("1", "2", "3", "4"), moments.map { it.at })
        val write = byAt.getValue("2")
        assertEquals("When you write", write.words)
        assertEquals("cook 2", write.place)
        assertEquals("WRITE", write.recipe)
        assertEquals(listOf("2.1" to "Keep THE WORDS whole at THE PLACE.", "2.2" to "ACCOUNT. His words, kept whole where he chose.", "2.3" to "SAY. Kept, as you wrote it."),
            write.steps.map { it.at to it.sentence })
        assertTrue(write.runs)
        val greet = byAt.getValue("3")
        assertEquals("cook 3", greet.place)
        assertEquals("GREET", greet.recipe)
        // Every step of the recipe, the two lines handed her beneath 3.2 too, so each opens his cook at that very line.
        assertEquals(listOf("3.1", "3.2", "3.2.1", "3.2.2", "3.3"), greet.steps.map { it.at })
        assertTrue(greet.steps[3].sentence.startsWith("No: Hand her this line: “The app: He has opened his sundial"))
        assertEquals("cook 4", byAt.getValue("4").place)
        assertEquals("CLOSE", byAt.getValue("4").recipe)
        // The app's own checks, which run no recipe.
        assertEquals("When Sundial opens", byAt.getValue("1").words)
        assertNull(byAt.getValue("1").place)
        assertTrue(moments.all { it.runs })
    }

    @Test
    fun aCookThatCantBeReadIsSaidWithWhere() {
        val (storage, pages) = hatched()
        val mine = parseJson(stringify(procedures.load(Cook.SHIPPED_COOK))!!) as JsObj
        // At 2.4, where the shipped cook has no step to stand in for it (one at 2.3 would run the shipped SAY there alone).
        (jsGet(mine, "2") as JsObj)["4"] = str("Say kept, as you wrote it.")
        check(pages.carryOut(pages.planWhole(Cook.cookOf(h), mine)).ok)
        val (status, moments) = Engine.read(h, storage, procedures)
        assertFalse(status.own)
        assertTrue(status.said.startsWith("Your cook couldn't be read at 2.4"), status.said)
        // What runs instead is the shipped copy, and Engine blocks shows its steps.
        assertEquals(3, moments.single { it.at == "2" }.steps.size)
    }

    @Test
    fun theEngineBlocksStandApartFromHisPortfolio() {
        for (n in listOf(Cook.cookOf(h), Cook.kernelOf(h), Hatch.passportOf(h), Hatch.shellOf(h), Hatch.historyOf(h), Hatch.stashOf(h), "words:sundial", TestRecipes.COOK))
            assertTrue(Engine.isEngine(n, h), n)
        for (n in listOf("story", "garden", Days.NOW, Days.aheadOf(h))) assertFalse(Engine.isEngine(n, h), n)
        assertEquals("the recipes, each step a sentence", Engine.purpose(Cook.cookOf(h), h))
        assertNull(Engine.purpose("story", h))
        assertTrue(Engine.SENTENCES.isNotEmpty())
    }

    @Test
    fun toDoTakesACardHeAddsHimselfOnThePileHePicks() {
        val (storage, pages) = hatched()
        assertNull(Days.addCard(h, 2, "  Ring David about the categories  ", nowMs, pages, storage))
        val ahead = parseJson(storage.read(Days.aheadOf(h))!!) as JsObj
        assertEquals(mapOf("2.1" to "Ring David about the categories"), Days.handOf(ahead))
        assertEquals(isoString(nowMs), jsString(jsGet(jsGet(jsGet(ahead, "2"), "1"), "3")))
        assertNotNull(Days.addCard(h, 2, "   ", nowMs, pages, storage), "nothing written, nothing added")
        for (i in 2..9) assertNull(Days.addCard(h, 2, "Card $i", nowMs, pages, storage))
        assertEquals("your hand's today pile holds nine already", Days.addCard(h, 2, "A tenth", nowMs, pages, storage))
        assertNull(Days.addCard(h, 3, "A tenth, this week", nowMs, pages, storage))
        // Taken off as any card is; the pile closes up, and there is room for one more.
        assertNull(Days.takeOff(h, "2.1", pages, storage))
        assertNull(Days.addCard(h, 2, "In its place", nowMs, pages, storage))
        val today = Days.handOf(parseJson(storage.read(Days.aheadOf(h))!!) as JsObj).filterKeys { it.startsWith("2.") }
        assertEquals(9, today.size)
        assertTrue("In its place" in today.values && "Ring David about the categories" !in today.values)
    }
}
