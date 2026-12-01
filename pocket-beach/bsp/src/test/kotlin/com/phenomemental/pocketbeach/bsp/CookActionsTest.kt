package com.phenomemental.pocketbeach.bsp

import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Sundial 0.13.9, part A, the app alone: a kernel's actions run recipes in a
 * cook, each step a sentence the cook's walker carries out, his own kernel
 * and cook untouched (TestRecipes). A1 to A6 of the ladder; Sundial
 * 0.13.10, part B, a step that gives her a small job (B1, B5), her words
 * shown as hers, and the test recipes brought up to date with his edits kept.
 */
class CookActionsTest {
    private val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "../shelf")))
    private val nowMs = 1_795_000_000_000L
    private val h = "Phenomemental"

    private inner class World(override val storage: BlockStorage, override val pages: Pages) : Cook.World {
        override val handle = h
        override val shelf: Shelf = this@CookActionsTest.shelf
        override val now: ZonedDateTime = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMs), ZoneId.of("Europe/London"))
        override val big = true
        override val before: List<String> = emptyList()
        override fun write(card: Cook.Card): String? = CookActs.carryOut(card, h, pages, storage, this@CookActionsTest.shelf, nowMs)
    }

    private fun world(): World {
        val (storage, pages) = Bench.fixture(shelf, nowMs)
        for ((name, block) in TestRecipes.all()) check(pages.carryOut(pages.planKeep(name, block)).ok) { "$name couldn't be kept" }
        return World(storage, pages)
    }

    private fun actions(w: World) = Cook.actions(w.storage.read(TestRecipes.KERNEL)?.let(::parseJson))
    private fun run(w: World, words: String): Cook.Started = Cook.startAction(actions(w).first { it.words == words }, w)

    @Test
    fun a1TheKernelDecidesWhatTheAppOffers() {
        val w = world()
        assertEquals(listOf("Hello", "Read the test block", "Walk to 2.1", "Add a line", "A bad step", "Her sentence about a line", "Her question for today"), actions(w).map { it.words })
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7"), actions(w).map { it.place })
        assertTrue(actions(w).all { it.cook == TestRecipes.COOK })
        // His kernel's other lines, and a line that isn't an action, offer nothing.
        assertEquals(emptyList(), Cook.actions(JsObj.of("_" to str("A kernel."), "1" to str("HIS MESSAGE. Run cook 1."), "2" to str("Hello there."))))
        // Change a line, and the action changes.
        check(w.pages.carryOut(w.pages.planChange(TestRecipes.KERNEL, "1", "ACTION: Say hello. Run cook:test 1.")).ok)
        assertEquals("Say hello", actions(w).first().words)
    }

    @Test
    fun a2TheAppSpeaksFromARecipeAndAChangedSentenceChangesWhatItSays() {
        val w = world()
        val first = run(w, "Hello").walk!!
        assertEquals(listOf("Hello from your cook."), first.said.map { it.words })
        assertTrue(first.done)
        check(w.pages.carryOut(w.pages.planChange(TestRecipes.COOK, "1.1", "SAY. Good morning from your cook.")).ok)
        assertEquals(listOf("Good morning from your cook."), run(w, "Hello").walk!!.said.map { it.words })
    }

    @Test
    fun a3TheAppReadsABlocksOpeningLine() {
        val w = world()
        assertEquals(listOf("The test block: a few parts to read, walk and add to."), run(w, "Read the test block").walk!!.said.map { it.words })
        check(w.pages.carryOut(w.pages.planChange(TestRecipes.BLOCK, "", "The test block, changed.")).ok)
        assertEquals(listOf("The test block, changed."), run(w, "Read the test block").walk!!.said.map { it.words })
    }

    @Test
    fun a4TheAppWalksToAPlaceAsBspWalksIt() {
        val w = world()
        val said = run(w, "Walk to 2.1").walk!!.said.single().words
        val bsp = Reach.walkPocket(PocketBsp(w.storage, shelf) { nowMs }, TestRecipes.BLOCK, "2.1", null).trim()
        assertEquals(bsp, said, "exactly as bsp() prints the walk")
        assertTrue(said.contains("The place at 2.1."), said)
        // A place that isn't there: the app says so, and nothing more.
        check(w.pages.carryOut(w.pages.planChange(TestRecipes.COOK, "3.1", "WALK. Walk test:block to 2.7. Carry it as THE WALK.")).ok)
        assertEquals(listOf("There is no place 2.7 in test:block."), run(w, "Walk to 2.1").walk!!.said.map { it.words })
    }

    @Test
    fun a5NothingIsWrittenWithoutHisYes() {
        val w = world()
        val before = w.storage.read(TestRecipes.BLOCK)
        val asked = run(w, "Add a line").walk!!
        val card = (asked.waiting as Cook.Wait.Him).card as Cook.Card.Line
        assertEquals(Cook.Card.Line(TestRecipes.BLOCK, "3", "A line added by the test cook."), card)
        // Not now: nothing written.
        asked.notNow()
        assertEquals(before, w.storage.read(TestRecipes.BLOCK))
        // Yes: written beneath 3, and the account says so.
        val yes = run(w, "Add a line").walk!!.yes()
        assertTrue(yes.done)
        assertEquals("A line added by the test cook.", w.pages.position(Region.POCKET, TestRecipes.BLOCK, "3.1")?.text)
        assertTrue(yes.accounts.any { it.contains("A line added beneath 3 of test:block") }, yes.accounts.toString())
        // Sundial 0.13.10: what his yes wrote, kept apart from the recipe's ACCOUNT line, so the card says it once.
        assertEquals(listOf("wrote “A line added by the test cook.” beneath 3 of test:block"), yes.wrote)
    }

    @Test
    fun a6AStepTheAppCantReadStopsTheActionAndSaysWhy() {
        val w = world()
        val bad = run(w, "A bad step")
        assertNull(bad.walk, "nothing runs, not even its first step")
        assertEquals(1, bad.refused.size)
        assertTrue(bad.refused.single().startsWith("step 5.2 couldn't be read: the sentence “FROBNICATE. Frobnicate the test block.” is none of the app's forms"), bad.refused.single())
        // A recipe that isn't there, and a cook block that isn't there.
        assertEquals(listOf("there is no recipe at 9 of cook:test"), Cook.startAction(Cook.Action("Nine", TestRecipes.COOK, "9"), w).refused)
        assertEquals(listOf("there is no block called cook:other in your pocket"), Cook.startAction(Cook.Action("Other", "cook:other", "1"), w).refused)
        assertNotNull(run(w, "Hello").walk)
    }

    @Test
    fun b1AStepGivesHerOneSmallJobWithTheMaterialItNamesAndHerWordsAreHers() {
        val w = world()
        val asked = run(w, "Her sentence about a line").walk!!
        val wait = asked.waiting as Cook.Wait.HerAsked
        assertEquals("The test block: a few parts to read, walk and add to.", wait.material, "handed exactly what the recipe read")
        assertEquals("Tell him in one sentence, in your own words, what this line says, adding nothing that isn't in it.", wait.ask)
        asked.herWords("  The test block has a few parts to read, walk and add to.  ")
        assertTrue(asked.done)
        assertEquals(listOf(Cook.Spoken("The test block has a few parts to read, walk and add to.", hers = true)), asked.said)
        assertEquals("The test block has a few parts to read, walk and add to.", asked.carried["THE SENTENCE"])
        // No words from her: the app says so plainly, as its own.
        val none = run(w, "Her sentence about a line").walk!!.herWords(null)
        assertEquals(listOf(Cook.Spoken("Her words didn't come.")), none.said)
    }

    @Test
    fun b5SheIsHandedThePlacesQuestionForTheDay() {
        val w = world()
        val asked = run(w, "Her question for today").walk!!
        val wait = asked.waiting as Cook.Wait.HerAsked
        assertEquals(TestRecipes.QUESTION, wait.material)
        assertTrue(wait.ask.contains("one question about today"), wait.ask)
        // A place with nothing written: the app says so, and she isn't asked.
        check(w.pages.carryOut(w.pages.planChange(TestRecipes.COOK, "7.1", "READ. Read 8 of test:block. Carry it as THE QUESTION.")).ok)
        val missing = run(w, "Her question for today").walk!!
        assertTrue(missing.done && missing.waiting == null)
        assertEquals(listOf("There is no place 8 in test:block."), missing.said.map { it.words })
    }

    @Test
    fun theTestRecipesAreBroughtUpToDateWithHisChangesKept() {
        val (storage, pages) = Bench.fixture(shelf, nowMs)
        // As 0.13.9 made them, then changed by him: his hello, and a part of his own at 4 of the test block.
        val oldKernel = TestRecipes.kernel().also { it.remove("6"); it.remove("7") }
        val oldCook = TestRecipes.cook().also { it.remove("6"); it.remove("7"); (it["1"] as JsObj)["1"] = str("SAY. Hello from Matthew's cook.") }
        val oldBlock = TestRecipes.block().also { it["4"] = str("Sing") }
        for ((n, b) in listOf(TestRecipes.KERNEL to oldKernel, TestRecipes.COOK to oldCook, TestRecipes.BLOCK to oldBlock)) check(pages.carryOut(pages.planKeep(n, b)).ok)
        fun had(n: String) = storage.read(n)?.let(::parseJson) as? JsObj
        val changes = TestRecipes.upToDate(::had)
        assertEquals(listOf(TestRecipes.KERNEL, TestRecipes.COOK, TestRecipes.BLOCK), changes.map { it.first })
        for ((n, b) in changes) check(pages.carryOut(pages.planWhole(n, b)).ok) { "$n couldn't be brought up to date" }
        assertEquals("ACTION: Her question for today. Run cook:test 7.", pages.position(Region.POCKET, TestRecipes.KERNEL, "7")?.text)
        assertEquals("SAY. Hello from Matthew's cook.", pages.position(Region.POCKET, TestRecipes.COOK, "1.1")?.text, "his change kept")
        assertEquals("Sing", pages.position(Region.POCKET, TestRecipes.BLOCK, "4")?.text, "his part kept")
        assertEquals(TestRecipes.QUESTION, pages.position(Region.POCKET, TestRecipes.BLOCK, "5")?.text, "the question at the first free part")
        assertEquals("READ. Read 5 of test:block. Carry it as THE QUESTION.", pages.position(Region.POCKET, TestRecipes.COOK, "7.1")?.text)
        // Up to date already: nothing changes.
        assertEquals(emptyList(), TestRecipes.upToDate(::had))
        val w = World(storage, pages)
        val wait = run(w, "Her question for today").walk!!.waiting as Cook.Wait.HerAsked
        assertEquals(TestRecipes.QUESTION, wait.material)
    }
}
