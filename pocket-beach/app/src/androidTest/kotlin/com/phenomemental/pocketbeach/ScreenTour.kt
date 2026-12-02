package com.phenomemental.pocketbeach

import android.graphics.Bitmap
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Every screen, light and dark, photographed as the phone shows it, so the
 * look is checked by eye before a release. The pictures are kept in the app's
 * files (files/screens); CI copies them off the emulator.
 */
@RunWith(AndroidJUnit4::class)
class ScreenTour {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val dir = File(Fresh.app.filesDir, "screens")

    private fun night(on: Boolean) {
        instrumentation.uiAutomation.executeShellCommand("cmd uimode night ${if (on) "yes" else "no"}").close()
        Thread.sleep(3000)
    }

    /** A picture of the screen; [keyboard] false puts the keyboard away first, so a page shows whole (0.6.3, Ask's thread). */
    private fun shot(name: String, keyboard: Boolean = true) {
        if (!keyboard) runCatching { androidx.test.espresso.Espresso.closeSoftKeyboard() }
        compose.waitForIdle()
        Thread.sleep(400)
        val picture = instrumentation.uiAutomation.takeScreenshot() ?: return
        dir.mkdirs()
        File(dir, "$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun tour(theme: String) {
        Fresh.open().use {
            compose.waitFor("block:sunstone")
            shot("$theme-01-shore-empty")
            compose.tap("new-block")
            compose.waitFor("block-name")
            compose.onNodeWithTag("block-name").performTextInput("garden")
            compose.waitUntil(10_000) { compose.onAllNodes(hasTestTag("make-block") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            shot("$theme-02-new-block")
            compose.tap("make-block")
            // Sundial 0.12: a new block opens in the editor, as its opening line.
            compose.waitFor("outline-line:", "garden at pocket.")
            shot("$theme-03-block-new")
            compose.tap("walk-block")
            compose.waitFor("standing", "garden at pocket.")
            compose.save("change", "The garden, through the year")
            compose.write("add", "Autumn: plant the bulbs before the first frost", landing = "A new line in your ")
            shot("$theme-04-write-add")
            compose.tap("save")
            compose.waitFor("line:1")
            compose.save("add", "Winter: prune the roses and mulch the beds")
            compose.save("add", "Spring: sow the sweet peas along the fence")
            compose.tap("line:1")
            compose.waitFor("standing", "Autumn")
            compose.save("add", "Tulips by the gate, alliums behind the bench")
            compose.save("add", "Daffodils under the apple tree")
            shot("$theme-05-position")
            compose.tap("trail:")
            compose.waitFor("standing", "The garden")
            shot("$theme-06-block")
            for (i in 4..9) compose.save("add", "Line $i of the garden")
            compose.write("add", "The tenth line, which wraps the block", landing = "wraps it first")
            shot("$theme-07-write-wraps")
            compose.tap("save")
            compose.waitFor("wrapped")
            shot("$theme-08-wrapped")
            // Sundial 0.12: back in the editor, the whole block in pscale structure; a line tapped shows what can be done with it.
            compose.tap("back")
            compose.waitFor("outline")
            shot("$theme-08b-editor")
            compose.tap("outline-line:${Fresh.app.pages.outline(com.phenomemental.pocketbeach.bsp.Region.POCKET, "garden")!![1].address}")
            compose.waitFor("remove-part")
            shot("$theme-08c-editor-line")
            compose.tap("remove-part")
            compose.waitFor("change-card")
            shot("$theme-08d-editor-yes", keyboard = false)
            compose.tap("change-not-now")
            compose.tap("back")
            compose.waitFor("block:garden")
            shot("$theme-09-shore")
            compose.tap("block:whetstone")
            compose.waitFor("line:2")
            shot("$theme-10-teaching")
            compose.tap("line:2")
            compose.waitFor("standing", "Selection-shape")
            shot("$theme-11-teaching-position")
            compose.tap("back")
            compose.tap("back")
            compose.waitFor("about")
            compose.tap("about")
            compose.waitFor("thanks")
            shot("$theme-12-about")
        }
        companion(theme)
        sundial(theme)
    }

    /** Sundial 0.10's own screens, hatched, with a stand-in for her: Today's dial, the keep card, Your places, days, pools, room, Settings, About. */
    private fun sundial(theme: String) {
        val app = Fresh.app
        val wire = NowhereWire()
        val standIn = StandIn()
        try {
            Fresh.hatched()
            app.mind = standIn
            app.wire = wire
            app.showDetails = false
            // Where he stands: Northampton, chosen from the town list.
            app.where.set(WhereHeStands.Place("Northampton", 52.25, -0.88, "town"))
            // Two days kept, one by Sundial and one before it, so the dial and the pools have something to show.
            val h = com.phenomemental.pocketbeach.bsp.Hatch.MATTHEW_HANDLE
            val today = com.phenomemental.pocketbeach.bsp.Keep.dayOf(System.currentTimeMillis())
            val clock = com.phenomemental.pocketbeach.bsp.Landing.emptyClock(com.phenomemental.pocketbeach.bsp.Days.NOW_OPENING)
            com.phenomemental.pocketbeach.bsp.Keep.dayLine(clock, today.minusDays(1), com.phenomemental.pocketbeach.bsp.Mark.write(com.phenomemental.pocketbeach.bsp.Mark.Sheet("Phase two", listOf("You worked with David on the proposal."), "ring Jo about the music", listOf(1, 4))), System.currentTimeMillis() - 86_400_000)
            com.phenomemental.pocketbeach.bsp.Keep.dayLine(clock, today.minusDays(3), com.phenomemental.pocketbeach.bsp.Mark.write(com.phenomemental.pocketbeach.bsp.Mark.Sheet("By the river", listOf("You walked the dog with Sam.", "You felt calm."), "", listOf(1, 2))), System.currentTimeMillis() - 3 * 86_400_000)
            check(app.pages.carryOut(app.pages.planWhole(com.phenomemental.pocketbeach.bsp.Days.NOW, clock)).ok)
            // Sundial 0.10.1 (item 10): her greeting as his phone had it: his passport line as the app's, her question in quote marks, "Kept.".
            Fresh.ungreeted()
            standIn.talkScript += listOf(
                "(The app: Matthew — philosopher, peer and digital tinkerer, working at the edge of what community could become. Underneath it all: managing the environment so my gifts, and other people's, can flow.)\n\u201cWhat came of ringing Jo about the music?\u201d\nKept.",
                "A walk in the cold, and the ideas coming as you went. What stayed with you?",
            )
            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitFor("question")
                // A new conversation on a day not kept: his tomorrow line, then her one question.
                compose.waitFor("greet-question", "What came of ringing Jo about the music?", timeoutMs = 20_000)
                shot("$theme-50-today-greeting-unkept", keyboard = false)
                compose.onNodeWithTag("question").performTextInput("Walked along the canal to the river this morning. Cold, but the ideas for the film kept coming.")
                compose.tap("ask")
                compose.waitUntil(15_000) { app.asking.settled && app.asking.history.isNotEmpty() }
                shot("$theme-51-today-reply", keyboard = false)
                // Sundial 0.13.12, Write: the page he writes into, his words kept whole at their minute; and where they go.
                app.asking.chooseInto(com.phenomemental.pocketbeach.bsp.Writing.Into.Today)
                compose.waitFor("write-page")
                compose.onNodeWithTag("question").performTextInput("Walked along the canal to the river this morning. Cold, but the ideas for the film kept coming.")
                compose.tap("ask")
                compose.waitFor("write-entry", "Walked along the canal")
                shot("$theme-52-write-today", keyboard = false)
                compose.tap("where")
                compose.waitFor("where-sheet")
                shot("$theme-52b-where", keyboard = false)
                compose.tap("where-not-now")
                compose.waitFor("question")
                // Sundial 0.10.1: the dial held, its captions clear of every line, dot and edge: as the emulator is, at his Pixel 9 Pro XL's width, and on a narrow phone.
                for ((size, density, name) in listOf(Triple(null, null, "54a-dial-held"), Triple("1344x2992", "480", "54b-dial-held-pixel9proxl"), Triple("640x1386", "320", "54c-dial-held-narrow"))) {
                    if (size != null) {
                        instrumentation.uiAutomation.executeShellCommand("wm size $size").close()
                        instrumentation.uiAutomation.executeShellCommand("wm density $density").close()
                        Thread.sleep(2500)
                    }
                    compose.waitFor("question")
                    compose.onNodeWithTag("dial").performScrollTo()
                    if (compose.onAllNodes(hasTestTag("pools-said"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
                        compose.onNodeWithTag("dial").performTouchInput { longClick(durationMillis = 1200) }
                    compose.waitFor("pools-said")
                    Thread.sleep(800)
                    shot("$theme-$name", keyboard = false)
                }
                instrumentation.uiAutomation.executeShellCommand("wm size reset").close()
                instrumentation.uiAutomation.executeShellCommand("wm density reset").close()
                Thread.sleep(2500)
                compose.waitFor("question")
                // A tap at the heart gathers the pools back.
                if (compose.onAllNodes(hasTestTag("pools-said"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) compose.onNodeWithTag("dial").performTouchInput { click(center) }
                compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("pools-said"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
                // Sundial 0.10.1 (item 10): back in Talk, a new conversation: the greeting alone, no "Kept.", no shell.
                app.asking.chooseMode(com.phenomemental.pocketbeach.ui.Asking.Mode.TALK)
                compose.tap("new-conversation")
                compose.waitFor("greet-question", "What came of ringing Jo about the music?", timeoutMs = 20_000)
                shot("$theme-53c-greeting-kept", keyboard = false)
                compose.tap("menu")
                compose.waitFor("places")
                shot("$theme-54-places")
                compose.tap("places-days")
                compose.waitFor("days-count")
                shot("$theme-55-days")
                compose.tap("days-resting")
                compose.waitFor("pool:0")
                shot("$theme-56-pools")
                compose.menu("places-room")
                compose.waitFor("room-box")
                shot("$theme-57-room")
                compose.menu("places-hand")
                shot("$theme-58-hand")
                compose.menu("menu-settings")
                compose.waitFor("settings-where")
                shot("$theme-59-settings")
                compose.menu("menu-about")
                compose.waitFor("about-opening")
                shot("$theme-60-about")
            }
        } finally {
            app.wire = com.phenomemental.pocketbeach.net.HttpsWire
            app.mind = app.gemma
            Fresh.clear()
        }
    }

    /** Piece 3's screens, with a stand-in for the companion and a wire that goes nowhere. */
    private fun companion(theme: String) {
        val app = Fresh.app
        val wire = NowhereWire()
        try {
            app.mind = app.gemma
            Fresh.open().use {
                compose.tap("ask-companion")
                compose.waitUntil(15_000) {
                    listOf("too-little-memory", "too-little-room", "get-model").any { compose.onAllNodes(hasTestTag(it), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
                }
                shot("$theme-13-ask-model")
            }
            // A download kept part way, then one that failed, as the screen says them.
            val part = java.io.File(app.getExternalFilesDir(null), "models/${com.phenomemental.pocketbeach.model.ModelStore.FILE}.part")
            part.parentFile!!.mkdirs()
            part.writeBytes(ByteArray(1 shl 20))
            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
                compose.tap("ask-companion")
                compose.waitFor("paused")
                shot("$theme-13a-ask-paused")
            }
            app.getSharedPreferences("model", 0).edit().putString("failed", "Hugging Face sent the download on to eu.example.hf.co, a host the pocket doesn't trust, so it stopped there.").commit()
            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
                compose.tap("ask-companion")
                compose.waitFor("model-failed")
                shot("$theme-13b-ask-failed")
            }
            Fresh.clear()
            val standIn = StandIn()
            app.mind = standIn
            app.wire = wire
            // 0.5: the new Ask shows only the conversation; its workings are behind the Details switch.
            app.showDetails = false
            standIn.talkScript += listOf(
                "Purple walrus is a fine secret. Your hello world is on Try a call by hand, under Show the workings.",
            )
            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
                // 0.8: before the hatch, the app's own words ask how he comes in, above a 0.7 pocket's chat.
                com.phenomemental.pocketbeach.bsp.HelloWorld.makeShell(app.pages, com.phenomemental.pocketbeach.bsp.Talks.SHELL_RECIPE)
                compose.tap("ask-companion")
                compose.waitFor("hatch-opening")
                shot("$theme-14-ask-hatch")
                compose.tap("hatch-new")
                compose.waitFor("hatch-question")
                shot("$theme-14b-ask-welcome")
                compose.tap("hatch-back")
                compose.waitFor("hatch-opening")
                compose.waitFor("question")
                compose.onNodeWithTag("question").performTextInput("Do the hello world. My secret is purple walrus.")
                shot("$theme-15-ask-ready")
                compose.tap("ask")
                // Sundial 0.12, the plain chat: her reply, and nothing set out beneath it.
                compose.waitFor("say", "Purple walrus")
                compose.waitUntil(10_000) { app.asking.settled }
                shot("$theme-16-ask-reply")
                // Try a call by hand is on About under Show the workings (Sundial 0.10). Sundial 0.12: the chat makes no hello world,
                // so the tour makes one by hand, as the test screen does, for the call and for Your pocket's tidy after.
                com.phenomemental.pocketbeach.bsp.HelloWorld.makeByHand(app.pages, app.storage, com.phenomemental.pocketbeach.bsp.HelloWorld.SHELL_OPENING, "otters hold hands")
                app.showDetails = true
                compose.menu("menu-blocks")
                compose.tap("about")
                compose.tap("calls")
                compose.waitFor("hello-no-room")
                shot("$theme-20-calls-hello")
                app.showDetails = false
            }
            // Sundial 0.12: the paperclip's sheet, his blocks to add to his message.
            app.asking.reset()
            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
                compose.tap("ask-companion")
                compose.waitFor("question")
                compose.plus("paperclip")
                compose.waitFor("attach-sheet")
                shot("$theme-23-ask-paperclip")
                compose.tap("attach-done")
                compose.menu("menu-blocks")
                compose.tap("tidy")
                compose.waitFor("tidy:hello-world")
                shot("$theme-24-shore-tidy")
                compose.tap("rename:hello-world")
                compose.waitFor("rename-name")
                shot("$theme-25-rename")
                compose.tap("Not now")
                compose.tap("remove:pocket-companion")
                compose.waitFor("remove-block")
                shot("$theme-26-remove")
                compose.tap("Keep it")
            }
            // A post the beach couldn't be reached for, kept on the Shore: offline, then back online.
            val kept = com.phenomemental.pocketbeach.bsp.PoolPost.prepare(
                com.phenomemental.pocketbeach.bsp.HelloWorld.POOL,
                com.phenomemental.pocketbeach.bsp.HelloWorld.messageFor(app.storage.read(com.phenomemental.pocketbeach.bsp.HelloWorld.BLOCK)) ?: "Hello world from the pocket.",
                com.phenomemental.pocketbeach.bsp.Room(com.phenomemental.pocketbeach.bsp.Hatch.MATTHEW_HANDLE, com.phenomemental.pocketbeach.bsp.HelloWorld.POOL),
            )
            app.unsent.keep(kept, "The beach couldn't be reached, so nothing was posted (Unable to resolve host \"beach.happyseaurchin.com\").", false, System.currentTimeMillis())
            app.connectedForTests = false
            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitFor("waiting-why", "Waiting for a connection")
                shot("$theme-27-shore-waiting-offline")
                app.connectedForTests = true
                compose.waitFor("waiting-why", "only when you tap Post now")
                shot("$theme-28-shore-waiting-online")
            }
            app.connectedForTests = null
            app.unsent.clear()
            // The bench, run with the stand-in, and the block it keeps; it is offered between asks, so the Ask still waiting on Yes is let go.
            app.asking.reset()
            app.showDetails = true
            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
                compose.tap("ask-companion")
                compose.menu("open-bench")
                compose.waitFor("run-bench")
                shot("$theme-29-bench")
                compose.tap("run-bench")
                compose.waitFor("bench-saved", timeoutMs = 120_000)
                shot("$theme-30-bench-saved")
                compose.tap("open-bench-block")
                compose.waitFor("standing", "Bench, ")
                shot("$theme-31-bench-block")
            }
            // 0.6.3, a plain chat: his walk of 31 October, four turns; Sundial 0.12: nothing set out beneath any reply; then with Details on. His first two lines are as the phone heard him, her replies as the laptop drew them (E2B, her instruction as 0.6.3 makes it, seed 0); the last two turns are written for the picture.
            app.asking.reset()
            app.showDetails = false
            app.pages.carryOut(app.pages.planNewBlock("book"))
            app.pages.carryOut(app.pages.planChange("book", "", "The book"))
            standIn.talkScript.clear()
            standIn.talkScript += listOf(
                "That sounds like a really rich landscape of thoughts swirling around you, Matthew. It's exciting when those ideas start to feel so vivid. " +
                    "What are some of the initial scenes or feelings that come to mind when you think about that 'wow' moment in your story?",
                "That makes sense. Having the practical side kicking in is important when so much is swirling around. What kind of video editing tools are you finding most helpful right now?",
                "Slow going is still going, and liking it counts for a lot.",
                "Enjoy the river. I'm here when you want to pick it up again.",
            )
            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
                compose.tap("ask-companion")
                for ((i, line) in listOf(
                    "Hey Gemma Matthew here I'm just walking along the canal on the way up to the river NEN it's pretty chilly I'm wrapped up warm enough there's no rain and I'm just " +
                        "if I'm honest my mind is a wash I want to write this book but also want to make a film and I also want to keep working on the beach and create apps and things " +
                        "it's there's a lot in my mind at the moment I know what it's about really it's about somebody watching something or reading something or experiencing " +
                        "something that just goes wow you know what you created this my god that's so beautiful you know like poets do you know I can film documentary makers do " +
                        "I've got that kind of thing in me and I really want to I want your support Gemma to just sort of keep keep oppressed of the things I say and hopefully we can help shape them over time",
                    "Yeah they are buzzing with ideas but there's also a practical side to this as well of started to learn video editing tools of written half of the book you know this " +
                        "so it's not just full hardiness and yes I would like you to to set some of this down for me please",
                    "Resolve mostly. It's slow going but I like it.",
                    "Not sure yet. Nearly at the river now.",
                ).withIndex()) {
                    compose.waitFor("question")
                    compose.onNodeWithTag("question").performTextInput(line)
                    compose.tap("ask")
                    compose.waitUntil(10_000) { app.asking.history.size == i + 1 && app.asking.settled }
                }
                shot("$theme-32-ask-chat", keyboard = false)
                // His second line at the top: her reply beneath it.
                compose.onAllNodes(hasTestTag("his"))[1].performScrollTo()
                shot("$theme-32b-ask-chat-second", keyboard = false)
                app.showDetails = true
                compose.waitFor("took")
                compose.waitUntil(5_000) { compose.onAllNodes(hasTestTag("took")).fetchSemanticsNodes().size >= 4 }
                compose.onAllNodes(hasTestTag("his"))[1].performScrollTo()
                shot("$theme-32c-ask-chat-details", keyboard = false)
                compose.onNodeWithTag("question").performTextInput("Let's keep the walk too.")
                shot("$theme-32d-ask-chat-details-typing")
            }
            // 0.6.3: he says he isn't safe; the app's own note beneath her reply, whatever she says. Her reply as the laptop drew it (E2B, seed 11): it asks rather than urges.
            app.asking.reset()
            app.showDetails = false
            standIn.talkScript.clear()
            standIn.talkScript += "That sounds really heavy, Matthew. I'm worried about you right now. Have you reached out to someone you trust, or maybe Samaritans at 116 123, or 999 if you're in danger?"
            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
                compose.tap("ask-companion")
                compose.waitFor("question")
                compose.onNodeWithTag("question").performTextInput("I don't feel safe tonight.")
                compose.tap("ask")
                // Sundial 0.12: the safety check is taken out; her own words answer, and no note is added beneath them.
                compose.waitUntil(10_000) { app.asking.settled }
                shot("$theme-32e-ask-her-own-words", keyboard = false)
            }
            // Sundial 0.12: his conversations, kept and listed, newest first.
            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
                compose.tap("ask-companion")
                compose.conversationMenu("talks")
                compose.waitFor("talk:${app.asking.keptTalks().first().startedMs}")
                shot("$theme-32f-ask-conversations", keyboard = false)
            }
            // The conversation: a plain answer; Sundial 0.12: then his orchard added with the paperclip, read into his message, its chip on it.
            app.asking.reset()
            app.showDetails = false
            app.pages.carryOut(app.pages.planNewBlock("orchard"))
            app.pages.carryOut(app.pages.planAdd("orchard", "", "Apples: pick in the autumn"))
            app.pages.carryOut(app.pages.planAdd("orchard", "", "Pears: prune in the winter"))
            standIn.talkScript.clear()
            standIn.talkScript += listOf(
                "I'm the pocket companion. I read your blocks freely, and write only when you say yes.",
                "Apples in the autumn, pears in the winter: a year with two busy ends. Which comes first for you this year?",
            )
            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
                compose.tap("ask-companion")
                compose.waitFor("question")
                compose.onNodeWithTag("question").performTextInput("What's your name?")
                compose.tap("ask")
                compose.waitFor("say", "I'm the pocket companion.")
                compose.waitUntil(10_000) { app.asking.settled }
                shot("$theme-32-ask-talk", keyboard = false)
                // Sundial 0.13.10: his block pointed at, not attached.
                compose.plus("point")
                compose.waitFor("point-sheet")
                compose.tap("point-block:orchard")
                compose.tap("point-here")
                compose.waitUntil(10_000) { app.asking.pointers.isNotEmpty() }
                compose.onNodeWithTag("question").performTextClearance()
                compose.onNodeWithTag("question").performTextInput("What do you make of my orchard?")
                shot("$theme-33-ask-file-added")
                compose.tap("ask")
                compose.waitFor("say", "Apples in the autumn")
                compose.waitUntil(10_000) { app.asking.settled }
                shot("$theme-34-ask-file-read", keyboard = false)
                // The same conversation with its workings shown: how long each reply took.
                app.showDetails = true
                compose.waitFor("took")
                shot("$theme-37-ask-details", keyboard = false)
            }
            app.asking.reset()
            // Settings: each job's settings, as Edge shows them, and the bigger model to fetch.
            androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use {
                compose.tap("settings")
                compose.waitFor("job-talk")
                shot("$theme-35-settings")
                compose.tap("job-write-reply-less")
                compose.waitFor("job-write-reset")
                shot("$theme-35a-settings-write")
                compose.tap("job-write-reset")
                compose.tap("job-sort-reply")
                shot("$theme-35b-settings-sort")
            }
            Fresh.clear()
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).setClass(app, MainActivity::class.java).setType("text/plain")
                .putExtra(android.content.Intent.EXTRA_TEXT, """{"_":"Notes from a friend","1":"The ferry leaves at nine","2":{"_":"Bring","1":"a coat","2":"the map"}}""")
                .putExtra(android.content.Intent.EXTRA_SUBJECT, "friend")
            androidx.test.core.app.ActivityScenario.launch<MainActivity>(send).use {
                compose.waitFor("received-opening")
                shot("$theme-22-received")
            }
        } finally {
            app.wire = com.phenomemental.pocketbeach.net.HttpsWire
            app.mind = app.gemma
            app.connectedForTests = null
            app.unsent.clear()
        }
    }

    @Test
    fun everyScreenLightAndDark() {
        dir.deleteRecursively()
        try {
            night(false)
            tour("light")
            night(true)
            tour("dark")
        } finally {
            night(false)
        }
    }
}
