package com.phenomemental.pocketbeach.bsp

import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 0.8: golden cases for every hatch write (spine:pocket-beach 1.1111787135).
 * The calls the phone's hatch makes, exactly as its Pages plan them, are
 * kept in conformance/hatch-case.json; conformance/corpus.mjs puts them to
 * the pinned handler, and GoldenTest holds the core to every reply and every
 * block it leaves. This test holds that file to what the hatch makes now:
 * run with HATCH_WRITE=1 to write it again, then conformance/generate.sh.
 *
 * Two cases: an adopted pocket whose companion is named (the four blocks
 * whole, "Keep that" appended to his stash, the close's history entry, a
 * new name changed at her place), and a pocket hatched with her unnamed (her
 * name added at her place).
 */
class HatchGoldenTest {
    private val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "../shelf")))
    private val now = ZonedDateTime.of(2026, 11, 1, 8, 40, 0, 0, ZoneId.of("Europe/London"))
    private val nowMs = now.toInstant().toEpochMilli()
    private val h = Hatch.MATTHEW_HANDLE
    private val file = File("../conformance/hatch-case.json")

    private val passport = JsObj.of(
        "_" to str("Phenomemental — Matthew, his passport as the beach holds it (a stand-in for the golden case)."),
        "1" to str("His heart, in his own words."),
        "2" to JsObj.of("_" to str("What he needs."), "1" to str("Collaborators for the commons.")),
    )

    private fun case(name: String, named: Boolean): JsObj {
        val (storage, pages) = Bench.fixture(shelf, nowMs, Talks.SHELL_RECIPE)
        if (named) check(pages.carryOut(pages.planAdd(HelloWorld.SHELL, "", "Matthew calls me Gemma.")).ok)
        Before012.ensure(pages)
        val seed = JsArr(storage.names().sorted().map<String, Js?> { n -> JsObj.of("block" to str(n), "content" to parseJson(storage.read(n)!!)) }.toMutableList())
        val calls = mutableListOf<Js?>()
        fun go(plan: Plan) {
            assertTrue(plan.refusal == null, "${plan.block}: ${plan.refusal}")
            calls += parseJson(stringify(plan.call!!)!!)
            assertTrue(pages.carryOut(plan).ok, plan.block)
        }
        fun proposed(action: Acts.Action) = Acts.propose("", listOf(action), storage, shelf, HelloWorld.SHELL_OPENING, HelloWorld.seal(), nowMs).proposal!!.writes.single().plan
        val planned = Hatch.plan(h, passport, pages, storage, nowMs, "Adopted on this phone from passport-$h.json, read at ${isoString(nowMs)}.")
        planned.plans.forEach(::go)
        if (named) {
            go(proposed(Acts.Action.Add(Hatch.stashOf(h), null, "I've been making huge progress with my film making and am eagerly awaiting my first pilot to be rendered.")))
            go(Close.plan(Close.Talk(listOf("Hi Gemma I've been making huge progress with my film making.", "Keep that for me please"), listOf("her window"), listOf("stash:$h: one line")), pages, storage)!!)
            go(proposed(Hatch.nameAction(h, pages, "Robin")))
        } else {
            go(proposed(Hatch.nameAction(h, pages, "Gemma")))
        }
        for (b in Hatch.fourOf(h)) calls += JsObj.of("agent_id" to str("pocket"), "block" to str(b))
        calls += JsObj.of("agent_id" to str("pocket"), "block" to str(Hatch.shellOf(h)), "spindle" to str(Hatch.WINDOW))
        return JsObj.of("name" to str(name), "seed" to seed, "calls" to JsArr(calls))
    }

    /** 0.8.1: a shell 0.8 hatched, corrected: its opening said truly, his third line as he changed it. */
    private fun corrected(): JsObj {
        val (storage, pages) = Bench.fixture(shelf, nowMs, Talks.SHELL_RECIPE)
        check(Hatch.carryOut(Hatch.plan(h, passport, pages, storage, nowMs, "Adopted on this phone."), pages, storage).problem == null)
        val opening = collectUnderscore(parseJson(storage.read(Hatch.shellOf(h))!!))!!
        check(pages.carryOut(pages.planChange(Hatch.shellOf(h), "", opening.replace(Hatch.UNLOCKED_LINE, Hatch.lockedLine(h)))).ok)
        val seed = JsArr(storage.names().sorted().map<String, Js?> { n -> JsObj.of("block" to str(n), "content" to parseJson(storage.read(n)!!)) }.toMutableList())
        val calls = mutableListOf<Js?>()
        for (plan in Hatch.corrections(pages, storage)) {
            calls += parseJson(stringify(plan.call!!)!!)
            assertTrue(pages.carryOut(plan).ok)
        }
        assertTrue(calls.size == 1)
        calls += JsObj.of("agent_id" to str("pocket"), "block" to str(Hatch.shellOf(h)))
        return JsObj.of("name" to str("the hatch of 0.8, corrected"), "seed" to seed, "calls" to JsArr(calls))
    }

    /**
     * Rockpool: a pocket 0.8.1 left, brought up to this release. His cook and
     * kernel brought in whole; his days moved out of telling (his now with
     * the six taken out, his ahead, his P6); her window pointed at his ahead;
     * then a day told and landed, and a keeping the walker set out.
     */
    private fun rockpool(): JsObj {
        // Sundial 0.13.23: the golden cases stand on the procedures 0.13.22 shipped, so conformance/hatch-case.json keeps its calls.
        val procedures = Shelf(DirShelfSource(File(javaClass.getResource("/procedures-0.13.22")!!.toURI())))
        val (storage, pages) = Bench.fixture(shelf, nowMs, Talks.SHELL_RECIPE)
        check(pages.carryOut(pages.planAdd(HelloWorld.SHELL, "", "Matthew calls me Gemma.")).ok)
        check(Hatch.carryOut(Hatch.plan(h, passport, pages, storage, nowMs, "Adopted on this phone."), pages, storage).problem == null)
        check(pages.carryOut(pages.planChange(Hatch.shellOf(h), "${Hatch.WINDOW}.5", Hatch.OLD_HAND)).ok)
        val old = Telling.shape()
        (old["2"] as JsObj)["2"] = JsObj.of("_" to str("This week"), "1" to str("Cut the second film"))
        check(pages.carryOut(pages.planWhole(Landing.TELLING, old)).ok)
        check(pages.carryOut(pages.planWhole(Landing.NOW, Before012.withDay(null, Before012.dayAddress(nowMs), "Walked the dog with Sam.", mapOf("1.1" to listOf("Walked the dog with Sam."), "1.2" to listOf("Calm"))).first)).ok)
        val seed = JsArr(storage.names().sorted().map<String, Js?> { n -> JsObj.of("block" to str(n), "content" to parseJson(storage.read(n)!!)) }.toMutableList())
        val calls = mutableListOf<Js?>()
        fun go(plan: Plan) {
            assertTrue(plan.refusal == null, "${plan.block}: ${plan.refusal}")
            calls += parseJson(stringify(plan.call!!)!!)
            assertTrue(pages.carryOut(plan).ok, plan.block)
        }
        // As the app does it at opening: his shell put right, his cook and kernel brought in and listed, his days moved and listed.
        Hatch.corrections(pages, storage).forEach(::go)
        Cook.bringIn(h, pages, storage, procedures).forEach(::go)
        Hatch.listInManifest(h, listOf(Cook.cookOf(h), Cook.kernelOf(h)), pages) { go(it); true }
        val moved = Days.moveOut(h, storage, nowMs)!!
        listOfNotNull(moved.now?.let { Days.NOW to it }, moved.ahead?.let { Days.aheadOf(h) to it }, moved.p6?.let { Days.p6Of(h) to it }).forEach { (n, b) -> go(pages.planWhole(n, b)) }
        Hatch.listInManifest(h, listOf(Days.aheadOf(h), Days.p6Of(h)), pages) { go(it); true }
        // Sundial 0.10: his day kept the one way, in Sundial's form, each moment at its minute, no P6.
        val day = Days.landing(h, Keep.dayOf(nowMs), Mark.Sheet("Jo and the pilot", listOf("You rang Jo about the music.", "You mean to send the pilot this week.")), listOf(1, 5),
            listOf(Keep.Moment("Rang Jo about the music. I need to send the pilot this week.", nowMs - 120_000)),
            Days.intents(listOf("I need to send the pilot this week."), listOf("i need to"), Keep.dayOf(nowMs), null), emptyList(), now)
        Days.blocks(day, { n -> storage.read(n)?.let(::parseJson) }, nowMs).blocks.forEach { (n, b) -> go(pages.planWhole(n, b)) }
        go(Acts.propose("", CookActs.actions(Cook.Card.Keep(Hatch.stashOf(h), "Jo's doing the music for the pilot."), h, pages), storage, shelf, HelloWorld.SHELL_OPENING, HelloWorld.seal(), nowMs).proposal!!.writes.single().plan)
        for (b in listOf(Cook.cookOf(h), Cook.kernelOf(h), Days.NOW, Days.aheadOf(h), Days.p6Of(h), Hatch.stashOf(h))) calls += JsObj.of("agent_id" to str("pocket"), "block" to str(b))
        calls += JsObj.of("agent_id" to str("pocket"), "block" to str(Hatch.shellOf(h)), "spindle" to str(Hatch.WINDOW))
        return JsObj.of("name" to str("sundial: his cook brought in, his days moved, a day kept"), "seed" to seed, "calls" to JsArr(calls))
    }

    /** 0.9.1 (spine:pocket-beach 1.1111787162): his cook as 0.9 left it, two places changed by him, brought up place by place; then the new sentence taken for one. */
    private fun broughtUp(): JsObj {
        // Sundial 0.13.23: the golden cases stand on the procedures 0.13.22 shipped, so conformance/hatch-case.json keeps its calls.
        val procedures = Shelf(DirShelfSource(File(javaClass.getResource("/procedures-0.13.22")!!.toURI())))
        val (storage, pages) = Bench.fixture(shelf, nowMs, Talks.SHELL_RECIPE)
        check(pages.carryOut(pages.planAdd(HelloWorld.SHELL, "", "Matthew calls me Gemma.")).ok)
        check(Hatch.carryOut(Hatch.plan(h, passport, pages, storage, nowMs, "Adopted on this phone."), pages, storage).problem == null)
        val past = parseJson(stringify(procedures.load("${Cook.PAST}${Cook.SHIPPED_COOK}"))!!) as JsObj
        (past["5"] as JsObj)["6"] = str("Hand her THE READING and THE PLACE with this line: “The app: name its places for him in a sentence or two, never their lines.”")
        (past["6"] as JsObj)["1"] = str("LIFT. Lift his telling from THE MESSAGE: after the colon first; else what he said before. Carry it as THE TELLING.")
        // Sundial 0.10: a TALK line of his own, kept, the shipped one offered beside it.
        (jsGet(jsGet(jsGet(past, "1"), "1"), "8") as JsObj)["1"] = str("Hand her this line: “The app: nothing is being kept or set out from this. Talk with him warmly, in a sentence or two, and ask one thing. Speak to him as you, never by his name.”")
        check(pages.carryOut(pages.planWhole(Cook.cookOf(h), past)).ok)
        check(pages.carryOut(pages.planWhole(Cook.kernelOf(h), parseJson(stringify(procedures.load("${Cook.PAST}${Cook.SHIPPED_KERNEL}"))!!) as JsObj)).ok)
        val seed = JsArr(storage.names().sorted().map<String, Js?> { n -> JsObj.of("block" to str(n), "content" to parseJson(storage.read(n)!!)) }.toMutableList())
        val calls = mutableListOf<Js?>()
        fun go(plan: Plan) {
            assertTrue(plan.refusal == null, "${plan.block}: ${plan.refusal}")
            calls += parseJson(stringify(plan.call!!)!!)
            assertTrue(pages.carryOut(plan).ok, plan.block)
        }
        val ups = Cook.bringUp(h, pages, storage, procedures)
        ups.mapNotNull { it.second }.forEach(::go)
        // As the app does at opening: his old cook 6 kept whole, retired.
        ups.firstNotNullOf { it.first.sundial?.retired }.let { go(pages.planWhole(Cook.RETIRED_COOK_6, it)) }
        val talk = ups.flatMap { it.first.yours }.single { it.at == "1.1.8.1" }
        go(pages.planChange(talk.block, Cook.spindleOf(talk.at), talk.shipped!!))
        for (b in listOf(Cook.cookOf(h), Cook.kernelOf(h), Cook.RETIRED_COOK_6)) calls += JsObj.of("agent_id" to str("pocket"), "block" to str(b))
        return JsObj.of("name" to str("sundial 0.10: his cook brought up to Sundial's ways, his changes kept, his old cook 6 retired, the new TALK line taken"), "seed" to seed, "calls" to JsArr(calls))
    }

    @Test
    fun theHatchCasesAreWhatTheHatchMakes() {
        val made = stringifyPretty(JsArr(mutableListOf<Js?>(case("the hatch, adopted, her name changed", true), case("the hatch, her name added", false), corrected(), rockpool(), broughtUp()))) + "\n"
        if (System.getenv("HATCH_WRITE") == "1") file.writeText(made)
        assertTrue(file.isFile, "no $file: run with HATCH_WRITE=1, then conformance/generate.sh")
        assertEquals(file.readText(), made, "conformance/hatch-case.json lags the hatch: run with HATCH_WRITE=1, then conformance/generate.sh")
    }
}
