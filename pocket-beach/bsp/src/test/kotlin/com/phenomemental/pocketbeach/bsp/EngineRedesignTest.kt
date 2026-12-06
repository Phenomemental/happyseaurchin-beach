package com.phenomemental.pocketbeach.bsp

import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Sundial 0.13.23, the engine redesign (the Sundial Engine Redesign page;
 * Matthew, 6 December: "Yes to the decision that is mine", the engine first):
 * one number, one moment. Kernel n runs cook n; everything nothing ran is
 * gone; nothing Gemma is handed changes, word for word; and his own kernel
 * and cook are brought over once, a whole copy kept, his own lines carried
 * to their new numbers.
 */
class EngineRedesignTest {
    private fun jsGet(v: Js?, vararg keys: String): Js? = keys.fold(v) { n, k -> com.phenomemental.pocketbeach.bsp.jsGet(n, k) }
    private val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "../shelf")))
    private val procedures = Shelf(DirShelfSource(File(System.getProperty("pocket.procedures") ?: "../assets/procedures")))
    private val before = Shelf(DirShelfSource(File(javaClass.getResource("/procedures-0.13.22")!!.toURI())))
    private val london = ZoneId.of("Europe/London")
    private val now = ZonedDateTime.of(2026, 12, 6, 19, 30, 0, 0, london)
    private val nowMs = now.toInstant().toEpochMilli()
    private val h = Hatch.MATTHEW_HANDLE

    private fun hatched(): Pair<MemoryStorage, Pages> {
        val (storage, pages) = Bench.fixture(shelf, nowMs, Talks.SHELL_RECIPE)
        storage.standInRoom = null
        val done = Hatch.carryOut(Hatch.plan(h, JsObj.of("_" to str("Matthew")), pages, storage, nowMs, "Adopted for the test."), pages, storage)
        check(done.problem == null) { done.problem!! }
        return storage to pages
    }

    private inner class World(override val storage: MemoryStorage, override val pages: Pages, override val big: Boolean = true) : Cook.World {
        override val handle = h
        override val shelf: Shelf = procedures
        override val now = this@EngineRedesignTest.now
        override val before: List<String> = emptyList()
        override fun moments(): List<Keep.Moment> = emptyList()
        override fun write(card: Cook.Card): String? = CookActs.carryOut(card, h, pages, storage, this@EngineRedesignTest.shelf, nowMs)
    }

    private fun shipped(name: String) = parseJson(stringify(procedures.load(name))!!) as JsObj
    private fun old(name: String) = parseJson(stringify(before.load(name))!!) as JsObj
    private fun text(n: Js?) = (n as? JsStr)?.value ?: collectUnderscore(n)

    @Test
    fun kernelNRunsCookNAndNothingNothingRunsIsShipped() {
        val kernel = Cook.kernel(procedures.load(Cook.SHIPPED_KERNEL))
        assertEquals("2", kernel.writes)
        assertEquals("3", kernel.greet)
        assertEquals("4", kernel.close)
        assertNull(kernel.message)
        assertNull(kernel.keep)
        assertNull(kernel.listen)
        val cook = Cook.parse(procedures.load(Cook.SHIPPED_COOK))
        assertTrue(cook.ok, cook.refused.joinToString())
        assertEquals(listOf("2" to "WRITE", "3" to "GREET", "4" to "CLOSE"), cook.procedures.values.map { it.place to it.name })
        // The page's count: fifteen lines in his cook, four in his kernel and its opening.
        assertEquals(15, Cook.places(procedures.load(Cook.SHIPPED_COOK)).size)
        assertEquals(5, Cook.places(procedures.load(Cook.SHIPPED_KERNEL)).size)
    }

    @Test
    fun theTwoLinesSheIsHandedAreWordForWordWhatTheyWere() {
        val was = Cook.places(before.load(Cook.SHIPPED_COOK))
        val now = Cook.places(procedures.load(Cook.SHIPPED_COOK))
        assertEquals("Yes: " + was.getValue("6.3.2.1.1"), now.getValue("3.2.1"))
        assertEquals("No: " + was.getValue("6.3.2.2.1"), now.getValue("3.2.2"))
        assertEquals(was.getValue("7.1"), now.getValue("4.1"), "the close's history entry, as it was")
        // Walked, with no tomorrow line left: the line handed her is the old one, whole.
        val (storage, pages) = hatched()
        val walk = Cook.Walk(Cook.parse(procedures.load(Cook.SHIPPED_COOK)), World(storage, pages), "").start("3")
        assertTrue(walk.done)
        assertEquals(was.getValue("6.3.2.2.1").substringAfter('“').substringBeforeLast('”'), walk.handed.single().line)
        assertEquals(emptyList(), walk.parts)
    }

    @Test
    fun bothBlocksPassSundialsHealthCheck() {
        for (name in listOf(Cook.SHIPPED_COOK, Cook.SHIPPED_KERNEL)) {
            val report = BlockHealth.read(procedures.load(name), name, emptyList())
            assertTrue(report.sound, "$name: ${report.marks}")
            assertEquals(emptyList(), report.marks, "$name: ${report.marks}")
        }
    }

    @Test
    fun theNumbersInHisSentencesAreRenumbered() {
        assertEquals("Walk 3.1 to 3.3 in order; branch at 3.2.", Cook.renumbered("Walk 6.3.1 to 6.3.3 in order; branch at 6.3.2."))
        assertEquals("the line at 3.22", Cook.renumbered("the line at 6.3221"))
        assertEquals("Run cook 4.", Cook.renumbered("Run cook 7."))
        assertEquals("Run cook 2.", Cook.renumbered("Run cook 6.5."))
        assertEquals("Walk 4.1 and 4.2.", Cook.renumbered("Walk 7.1 and 7.2."))
        assertEquals("Walk 1.1 and 1.2, at 1.1.8.", Cook.renumbered("Walk 1.1 and 1.2, at 1.1.8."))
        assertEquals("cook 1.3", Cook.renumbered("cook 1.3"))
    }

    /** His pocket as 0.13.22 left it on his phone: his cook and kernel in, his SAY added after the keeping, the no-tomorrow line his own. */
    private fun his022(): Triple<MemoryStorage, Pages, String> {
        val (storage, pages) = hatched()
        Cook.bringIn(h, pages, storage, before).forEach { check(pages.carryOut(it).ok) }
        // As on his phone on 3 December: in the editor, on WRITE, Add, "SAY. Kept, as you wrote it." (the beach stamps it).
        check(pages.carryOut(pages.planAdd(Cook.cookOf(h), "6.5", "SAY. Kept, as you wrote it.")).ok)
        val mine = Cook.places(pages.whole(Cook.cookOf(h))).toMutableMap()
        val his = "Hand her this line: “The app: He has opened his sundial. Ask him what is on for him today. One question only.”"
        mine["6.3.2.2.1"] = his
        // A line of his in a recipe that goes (HER NAME), and one in his kernel (an action of his).
        mine["8.1"] = "LIFT. Lift her name from THE MESSAGE. Carry it as THE NAME, mine."
        check(pages.carryOut(pages.planWhole(Cook.cookOf(h), Cook.fromPlaces(mine))).ok)
        val kernel = pages.whole(Cook.kernelOf(h)) as JsObj
        kernel["8"] = str("ACTION: Read me my garden. Run cook:test 2.")
        check(pages.carryOut(pages.planWhole(Cook.kernelOf(h), kernel)).ok)
        return Triple(storage, pages, his)
    }

    @Test
    fun hisCookAndKernelAreBroughtOverOnceHisLinesCarriedToTheirNewNumbers() {
        val (storage, pages, his) = his022()
        val oldCook = pages.whole(Cook.cookOf(h))!!
        val oldKernel = pages.whole(Cook.kernelOf(h))!!
        val ups = Cook.bringUp(h, pages, storage, procedures, { name -> stringify(before.load(name)) })
        val cookUp = ups.single { it.first.shipped == Cook.SHIPPED_COOK }.first
        val kernelUp = ups.single { it.first.shipped == Cook.SHIPPED_KERNEL }.first
        val cookEngine = assertNotNull(cookUp.engine)
        val kernelEngine = assertNotNull(kernelUp.engine)
        ups.mapNotNull { it.second }.forEach { check(pages.carryOut(it).ok) }
        // Each kept whole, as it stood (the app writes these as retired-cook-0.13 and retired-kernel-0.13).
        assertEquals(Cook.places(oldCook).filterKeys { it.isNotEmpty() }, Cook.places(cookEngine.retired).filterKeys { it.isNotEmpty() })
        assertEquals(Cook.places(oldKernel).filterKeys { it.isNotEmpty() }, Cook.places(kernelEngine.retired).filterKeys { it.isNotEmpty() })
        assertTrue(text(cookEngine.retired["_"])!!.startsWith("His cook as it stood before kernel and cook shared their numbers"))
        // His lines at their new numbers: his no-tomorrow line at 3.22, on its answer; his SAY at 2.3, the beach's stamp with it.
        val now = Cook.places(pages.whole(Cook.cookOf(h)))
        assertEquals("No: $his", now.getValue("3.2.2"))
        assertEquals("SAY. Kept, as you wrote it.", now.getValue("2.3"))
        assertTrue(now.getValue("2.3.3").matches(Regex("""^\d{4}-\d{2}-\d{2}T.*""")), now.getValue("2.3.3"))
        assertTrue(("6.3.2.2.1" to "3.2.2") in cookEngine.carried)
        assertTrue(("6.5.3" to "2.3") in cookEngine.carried)
        // His HER NAME line has no number now: it stays only in the copy, and is named.
        assertEquals(listOf("8.1"), cookEngine.kept)
        assertEquals(Cook.places(procedures.load(Cook.SHIPPED_COOK)).keys - setOf(""), now.keys - setOf("", "2.3.3"))
        // His kernel: the shipped one, his action at 5.
        val kernel = Cook.places(pages.whole(Cook.kernelOf(h)))
        assertEquals("ACTION: Read me my garden. Run cook:test 2.", kernel.getValue("5"))
        assertEquals(("8" to "5"), kernelEngine.carried.single())
        assertEquals(emptyList(), kernelEngine.kept)
        // It runs as his: her greeting is handed his own line.
        val loaded = Cook.load(h, storage, procedures)
        assertTrue(loaded.own, loaded.note ?: "")
        assertNull(loaded.note)
        val (parsed, place) = loaded.walkFor(Cook.GREET)!!
        assertEquals("3", place)
        val walk = Cook.Walk(parsed, World(storage, pages), "").start(place)
        assertEquals("The app: He has opened his sundial. Ask him what is on for him today. One question only.", walk.handed.single().line)
        // Once: a second opening brings nothing more.
        assertEquals(emptyList(), Cook.bringUp(h, pages, storage, procedures, { name -> stringify(procedures.load(name)) }).mapNotNull { it.second })
    }

    @Test
    fun aCookFromBeforeSundialComesOverInOneOpening() {
        // A pocket whose cook and kernel are as the shelf's past copies (TELL MY DAY at 6), with no copy of what was shipped.
        val (storage, pages) = hatched()
        check(pages.carryOut(pages.planWhole(Cook.cookOf(h), parseJson(stringify(procedures.load("${Cook.PAST}${Cook.SHIPPED_COOK}"))!!) as JsObj)).ok)
        check(pages.carryOut(pages.planWhole(Cook.kernelOf(h), parseJson(stringify(procedures.load("${Cook.PAST}${Cook.SHIPPED_KERNEL}"))!!) as JsObj)).ok)
        val ups = Cook.bringUp(h, pages, storage, procedures)
        assertNotNull(ups.single { it.first.shipped == Cook.SHIPPED_COOK }.first.sundial, "cook 6 retired first, as Sundial 0.10 does it")
        ups.mapNotNull { it.second }.forEach { check(pages.carryOut(it).ok) }
        val loaded = Cook.load(h, storage, procedures)
        assertTrue(loaded.own, loaded.note ?: "")
        assertEquals(Cook.places(procedures.load(Cook.SHIPPED_COOK)), Cook.places(pages.whole(Cook.cookOf(h))), "nothing of his to carry: the shipped cook")
        assertEquals("3", loaded.walkFor(Cook.GREET)!!.second)
        assertEquals("2", loaded.walkFor(Cook.WRITES)!!.second)
    }

    @Test
    fun aMomentHeTookOutStaysOutAndHisOwnActionRunsARecipeInHisCook() {
        val (storage, pages) = hatched()
        Cook.bringIn(h, pages, storage, before).forEach { check(pages.carryOut(it).ok) }
        val kernel = pages.whole(Cook.kernelOf(h)) as JsObj
        kernel.remove("5")
        check(pages.carryOut(pages.planWhole(Cook.kernelOf(h), kernel)).ok)
        Cook.bringUp(h, pages, storage, procedures, { name -> stringify(before.load(name)) }).mapNotNull { it.second }.forEach { check(pages.carryOut(it).ok) }
        val now = pages.whole(Cook.kernelOf(h)) as JsObj
        assertNull(now["3"], "his greeting stays off")
        val loaded = Cook.load(h, storage, procedures)
        assertTrue(loaded.own)
        assertNull(loaded.walkFor(Cook.GREET), "Talk opens with Sundial's own question")
        assertEquals("2", loaded.kernel.writes)
        // His own action, at a free line, runs a recipe in his own cook.
        now["5"] = str("ACTION: Say hello. Run cook 5.")
        check(pages.carryOut(pages.planWhole(Cook.kernelOf(h), now)).ok)
        val cook = pages.whole(Cook.cookOf(h)) as JsObj
        cook["5"] = JsObj.of("_" to str("HELLO — a recipe of his own."), "1" to str("SAY. Hello from my cook."))
        check(pages.carryOut(pages.planWhole(Cook.cookOf(h), cook)).ok)
        val action = Cook.actions(pages.whole(Cook.kernelOf(h)), Cook.cookOf(h)).single()
        assertEquals("Say hello", action.words)
        assertEquals(Cook.cookOf(h), action.cook)
        assertEquals("5", action.place)
        val started = Cook.startAction(action, World(storage, pages))
        assertEquals(emptyList(), started.refused)
        assertEquals(listOf("Hello from my cook."), started.walk!!.said.map { it.words })
        // Without his cook named, a line running "cook 5" offers nothing.
        assertEquals(emptyList(), Cook.actions(pages.whole(Cook.kernelOf(h))))
        assertFalse(Cook.load(h, storage, procedures).note != null, "his cook still runs as his")
    }
}
