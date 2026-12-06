package com.phenomemental.pocketbeach

import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import com.phenomemental.pocketbeach.bsp.BeachReader
import com.phenomemental.pocketbeach.bsp.Private
import com.phenomemental.pocketbeach.bsp.Reach
import com.phenomemental.pocketbeach.bsp.WireReply
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.phenomemental.pocketbeach.bsp.Hatch
import com.phenomemental.pocketbeach.bsp.HelloWorld
import com.phenomemental.pocketbeach.bsp.JsObj
import com.phenomemental.pocketbeach.bsp.Talks
import com.phenomemental.pocketbeach.bsp.collectUnderscore
import com.phenomemental.pocketbeach.bsp.parseJson
import com.phenomemental.pocketbeach.bsp.str
import com.phenomemental.pocketbeach.bsp.stringify
import com.phenomemental.pocketbeach.net.HttpsWire
import com.phenomemental.pocketbeach.ui.Hatching
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.hasTestTag
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 0.8, the hatch on the phone (spine:pocket-beach 1.1111787133), with a
 * stand-in for the model. Sundial 0.13.21, the first run as Matthew agreed it
 * on 6 December (the mock-up Sundial First Run): a fresh phone opens on the
 * sundial; a name and Begin, and he is writing, her model not asked for; his
 * handle read from the beach on his tap and shown for his yes; and a Pocket
 * Beach left on the phone by a Sundial since removed, found and opened as it
 * stood. In the tests' own folder, never his.
 */
@RunWith(AndroidJUnit4::class)
class HatchDeviceTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val app get() = Fresh.app
    private val wire = NowhereWire()
    private val mind = StandIn()
    private val h = Hatch.MATTHEW_HANDLE

    @Before
    fun standIns() {
        app.wire = wire
        app.mind = mind
    }

    @After
    fun backAsTheyWere() {
        app.wire = HttpsWire
        app.mind = app.gemma
        app.reader = BeachReader { HttpsWire.get(it) }
        app.accessForTests = null
        app.opensOnPortfolioForTests = true
    }

    private fun block(name: String): JsObj = parseJson(app.storage.read(name)!!) as JsObj

    private fun none(tag: String) = compose.onAllNodes(hasTestTag(tag), useUnmergedTree = true).fetchSemanticsNodes().isEmpty()

    private fun shell(command: String): String =
        android.os.ParcelFileDescriptor.AutoCloseInputStream(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)).use { it.readBytes().toString(Charsets.UTF_8) }

    private fun answer(words: String) {
        compose.waitFor("question")
        compose.onNodeWithTag("question").performTextInput(words)
        compose.tap("ask")
    }

    /** A fresh phone, as it leaves the shop: nothing inside the app, no access to shared storage, the app opening as it really does. */
    private fun freshPhone() {
        Fresh.clear()
        app.opensOnPortfolioForTests = false
        app.accessForTests = false
    }

    @Test
    fun aFreshPhoneOpensOnTheSundialAndANameIsEnough() {
        freshPhone()
        // Her model isn't on the phone: nothing of the first run may wait for it.
        app.mind = app.gemma
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("welcome-dial")
            compose.waitFor("hatch-opening", "What shall I call you?")
            assertTrue("no menu, no box, no download, no empty portfolio", none("menu") && none("question") && none("get-model") && none("portfolio-back"))
            compose.onNodeWithTag("hatch-name").performTextInput("two words")
            compose.tap("hatch-begin")
            compose.waitFor("hatch-note", "one word")
            assertTrue("nothing written for a name that can't be one", app.storage.names().none { it.startsWith("passport:") })
            compose.onNodeWithTag("hatch-name").performTextReplacement("ana")
            compose.tap("hatch-begin")
            // His shell is made at once, and his folder offered, once.
            compose.waitFor("folder-ask", timeoutMs = 20_000)
            for (n in Hatch.fourOf("ana")) assertTrue("$n made", app.pages.exists(n))
            assertEquals("a name alone opens his passport", "ana", collectUnderscore(block("passport:ana")))
            assertTrue("a whole copy saved first", File(app.filesDir, Hatching.COPIES).listFiles()!!.any { it.name.startsWith("before-the-hatch-") })
            assertNull("a new shell has no three lines", block("shell:ana")[Hatch.PLACES])
            compose.tap("folder-not-now")
            // He is on Today, greeted by the name he gave, and told where his blocks are.
            compose.waitFor("first-today", "This is today, ana.")
            compose.waitFor("dial")
            compose.waitFor("inside-only", "inside Sundial only")
            assertFalse(app.inFolder)
            // He is writing, though her model isn't on the phone.
            assertTrue("her download isn't asked for where he writes", none("get-model") && none("too-little-memory") && none("too-little-room"))
            answer("The first thing I wrote here.")
            compose.waitFor("write-entry", "The first thing I wrote here.", timeoutMs = 20_000)
            // Her model is asked for where he goes to talk with her, and nowhere else.
            compose.menu("places-talk")
            compose.waitUntil(15_000) { listOf("too-little-memory", "too-little-room", "get-model").any { !none(it) } }
            assertTrue("no box to talk in until she is here", none("question"))
        }
    }

    @Test
    fun hisHandleIsReadFromTheBeachOnHisTapAndShownForHisYes() {
        freshPhone()
        val passport = JsObj.of("_" to str("Matthew Bushell — digital social innovator."), "1" to str("The heart."))
        var reached = false
        val asked = mutableListOf<String>()
        app.reader = BeachReader { url ->
            asked += url
            when {
                !reached -> throw java.io.IOException("no route to the beach")
                url == Reach.blockUrl("passport:Phenomemental") -> WireReply(200, stringify(passport)!!)
                else -> WireReply(404, """{"error":"not found","code":"not_found"}""")
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("hatch-opening")
            compose.tap("hatch-have-handle")
            compose.waitFor("hatch-handle-title")
            assertTrue("nothing is read from the beach before his tap", asked.isEmpty())
            compose.onNodeWithTag("hatch-handle").performTextInput("Phenomemental")
            compose.tap("hatch-find")
            // No signal: said plainly, nothing changed, and the ways on.
            compose.waitFor("hatch-unreached", "reach the beach")
            compose.waitFor("hatch-begin-without")
            compose.waitFor("hatch-passport")
            assertTrue(app.storage.names().none { it.startsWith("passport:") })
            reached = true
            compose.tap("hatch-try-again")
            compose.waitFor("hatch-is-this-you")
            compose.waitFor("hatch-places", "Matthew Bushell")
            assertEquals("one block read, his passport, and nothing else", listOf(Reach.blockUrl("passport:Phenomemental")), asked.distinct())
            assertFalse("nothing written before his yes", app.pages.exists("passport:Phenomemental"))
            compose.tap("hatch-adopt")
            compose.waitFor("folder-ask", timeoutMs = 20_000)
            compose.tap("folder-not-now")
            compose.waitFor("first-today", "This is today, Phenomemental.")
            assertEquals("his passport as the beach holds it", stringify(passport), stringify(block("passport:Phenomemental")))
            for (n in Hatch.fourOf(h)) assertTrue("$n made", app.pages.exists(n))
        }
    }

    @Test
    fun aHandleTheBeachDoesntHoldIsSaidAndHeCanBeginWithoutTheBeach() {
        freshPhone()
        var reached = true
        app.reader = BeachReader { if (reached) WireReply(404, """{"error":"not found","code":"not_found"}""") else throw java.io.IOException("no route to the beach") }
        ActivityScenario.launch(MainActivity::class.java).use {
            compose.waitFor("hatch-opening")
            compose.tap("hatch-have-handle")
            compose.onNodeWithTag("hatch-handle").performTextInput("nobody")
            compose.tap("hatch-find")
            compose.waitFor("hatch-note", "The beach has no passport for nobody")
            compose.waitFor("hatch-handle-title")
            reached = false
            compose.onNodeWithTag("hatch-handle").performTextReplacement("ana")
            compose.tap("hatch-find")
            compose.waitFor("hatch-unreached")
            compose.tap("hatch-begin-without")
            compose.waitFor("folder-ask", timeoutMs = 20_000)
            compose.tap("folder-not-now")
            compose.waitFor("first-today", "This is today, ana.")
            assertEquals("ana", collectUnderscore(block("passport:ana")))
        }
    }

    @Test
    fun aPocketBeachLeftOnThePhoneIsFoundAndOpenedAsItStood() {
        shell("appops set --uid ${app.packageName} MANAGE_EXTERNAL_STORAGE allow")
        check(android.os.Environment.isExternalStorageManager()) { "the emulator gave Sundial all-files access" }
        // His blocks kept in his folder, his shell and history among them.
        Fresh.hatched()
        check(app.pages.carryOut(app.pages.planNewBlock("garden")).ok)
        check(app.pages.carryOut(app.pages.planAdd("garden", "", "plant the bulbs")).ok)
        app.move().let { check(it.ok) { it.problem!! } }
        val his = app.storage.names().filter { !Private.routes(it) }.sorted()
        val texts = his.associateWith { app.storage.read(it) }
        assertTrue(his.toString(), his.containsAll(Hatch.fourOf(h) + "garden"))
        // Sundial removed and put back: nothing inside the app, no word of a folder, and Android's access gone with it.
        app.ownFilesForTests()
        File(app.filesDir, "regions").deleteRecursively()
        app.storage.shut()
        app.hatching.reset()
        app.opensOnPortfolioForTests = false
        app.accessForTests = false
        assertNull("the phone opens with no shell", Hatch.hatched(app.storage))
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            // The folder is seen, and Android asked for, before anything else.
            compose.waitFor("hatch-welcome-back", "Welcome back.")
            compose.waitFor("hatch-allow")
            assertTrue(none("hatch-name") && none("menu"))
            // Allowed on Android's own page, and back.
            app.accessForTests = true
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)
            compose.waitFor("hatch-welcome-back", "Welcome back, Phenomemental.", timeoutMs = 15_000)
            compose.waitFor("hatch-back-found")
            assertFalse("nothing is opened before his tap", app.inFolder)
            compose.tap("hatch-open-it")
            compose.waitFor("dial", timeoutMs = 20_000)
            compose.waitFor("folder-said", "Your Pocket Beach is open")
            assertTrue(app.inFolder)
            assertEquals(h, Hatch.hatched(app.storage))
            // As it stood: every block of his, word for word (his shell lists the engine's blocks brought in as the app opens).
            for (n in his - Hatch.shellOf(h)) assertEquals(n, texts[n], app.storage.read(n))
            // His shell is the one that stood, not one made again: its own line, and how it was hatched, as they were.
            val before = parseJson(texts.getValue(Hatch.shellOf(h))!!) as JsObj
            assertEquals(collectUnderscore(before), collectUnderscore(block(Hatch.shellOf(h))))
            assertFalse("his shell wasn't made again", app.storage.read(Hatch.shellOf(h))!!.contains("Made again on this phone"))
            assertTrue("no offer of a folder he is already in", none("folder-ask") && none("inside-only"))
            // And he is writing in it.
            answer("Back again.")
            compose.waitFor("write-entry", "Back again.", timeoutMs = 20_000)
            assertTrue(File(Fresh.testFolder, "now.json").exists())
        }
    }

    @Test
    fun hisPassportAdoptedFromAFileKeepsHisBlocks() {
        Fresh.open().use {
            // A 0.7 pocket: her shell named, a block of his.
            HelloWorld.makeShell(app.pages, Talks.SHELL_RECIPE)
            check(app.pages.carryOut(app.pages.planAdd(HelloWorld.SHELL, "", "Matthew calls me Gemma.")).ok)
            check(app.pages.carryOut(app.pages.planNewBlock("garden")).ok)
            compose.tap("portfolio-back")
            compose.waitFor("hatch-opening")
            // The file picker can't be driven: the file, as Ask reads it.
            val passport = JsObj.of("_" to str("Matthew Bushell — digital social innovator."), "1" to str("The heart."))
            app.hatching.read(stringify(JsObj.of("passport:Phenomemental" to passport))!!, "passport-Phenomemental.json")
            compose.waitFor("hatch-read-at", "From passport-Phenomemental.json")
            compose.tap("hatch-adopt")
            compose.waitFor("folder-ask", timeoutMs = 20_000)
            compose.tap("folder-not-now")
            assertEquals(stringify(passport), stringify(block("passport:Phenomemental")))
            val shell = block("shell:Phenomemental")
            assertEquals(str("Matthew calls me Gemma."), (shell[Hatch.HER] as JsObj)["1"])
            assertTrue("his garden listed", stringify(shell["3"])!!.contains("\"garden\""))
            assertNotNull("her shell kept, in the hidden region", File(app.filesDir, "regions/app").listFiles()!!.firstOrNull { it.name.startsWith("pocket-companion") })
            assertTrue("his garden kept", app.pages.exists("garden"))
            // Sundial 0.12, the plain chat: his words talked with; nothing set out beneath her reply. Her window is the time alone.
            compose.menu("places-talk")
            answer("I've been making huge progress with my film making.")
            compose.waitFor("say")
            assertTrue(mind.talkInstruction, mind.talkInstruction.startsWith("It is "))
            assertFalse(mind.talkInstruction, mind.talkInstruction.contains("His heart") || mind.talkInstruction.contains("as a friend would"))
            answer("Keep that for me please")
            compose.waitUntil(20_000) { app.asking.settled && mind.talkMessages.size >= 2 }
            assertTrue("nothing set out", compose.onAllNodes(hasTestTag("yes"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
            assertFalse("nothing kept unasked", app.pages.exists("stash:Phenomemental") && stringify(block("stash:Phenomemental"))!!.contains("huge progress"))
            // Leaving Ask closes the conversation: one history entry, by the app.
            compose.menu("menu-blocks")
            compose.waitUntil(20_000) { block("history:Phenomemental").has("1") }
            val entry = block("history:Phenomemental")["1"] as JsObj
            assertTrue(stringify(entry)!!, collectUnderscore(entry)!!.startsWith("Talked with him: 2 messages, from “I've been making huge progress"))
        }
    }
}
