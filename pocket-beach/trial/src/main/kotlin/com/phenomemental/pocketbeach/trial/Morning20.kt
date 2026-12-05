@file:OptIn(com.google.ai.edge.litertlm.ExperimentalApi::class)

package com.phenomemental.pocketbeach.trial

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.OpenApiTool
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.google.ai.edge.litertlm.tool
import com.phenomemental.pocketbeach.bsp.Bench
import com.phenomemental.pocketbeach.bsp.Chats
import com.phenomemental.pocketbeach.bsp.Days
import com.phenomemental.pocketbeach.bsp.DirShelfSource
import com.phenomemental.pocketbeach.bsp.Hatch
import com.phenomemental.pocketbeach.bsp.HerWindow
import com.phenomemental.pocketbeach.bsp.JsObj
import com.phenomemental.pocketbeach.bsp.Keep
import com.phenomemental.pocketbeach.bsp.Landing
import com.phenomemental.pocketbeach.bsp.Pointing
import com.phenomemental.pocketbeach.bsp.Shelf
import com.phenomemental.pocketbeach.bsp.WalkTool
import com.phenomemental.pocketbeach.bsp.Walking
import com.phenomemental.pocketbeach.bsp.str
import com.phenomemental.pocketbeach.bsp.stringify
import java.io.File
import java.nio.file.Files
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Sundial 0.13.20, tested again with Gemma before release (Matthew,
 * 5 December: "Anything we build with her is tested, again"): his morning of
 * 5 December on the laptop, each turn ten times, as 0.13.19 handed it her and
 * as 0.13.20 does.
 *
 * - HELLO: his first words, "Hello Gemma", after the dial's greeting. 0.13.19
 *   put "(Sundial asked him, as the dial opened: What's on for you today?)"
 *   beside them; 0.13.20 hands her the time and his words.
 * - NOTE: his note in today, pointed at. 0.13.19 handed her the path down as
 *   ten addresses, each "(nothing written here)", with the walker offered;
 *   0.13.20 hands her his day in words, with its time, and no walker.
 *
 * Thinking off, the app's sampling, seeds 0 to 9, this machine's CPU.
 *
 *   gradlew :trial:run -Ptrial -PmainClass=com.phenomemental.pocketbeach.trial.Morning20Kt --args="<E4B.litertlm|dry> <out dir> [runs] [hello,note]"
 */

private val LONDON_20 = ZoneId.of("Europe/London")

private const val NOTE_20 = "Good morning. Welcome to another watch. Today is the first time ever I'm writing into a block, via the Sundial app, and this block " +
    "will be shared with Gemma in the chat. It's exciting. I'm looking forward to developing ways to situate my writing in my book, but for today, for now, " +
    "this is exciting enough. I'm getting a haircut today and going for lunch and a 90's disco."

private const val SAID_20 = "Here you are. This is a place in a block with a note from me."

private class Ran20(val reply: String, val calls: List<String>, val secs: Double)

private fun sampler20(seed: Int) = SamplerConfig(topK = 64, topP = 0.95, temperature = 1.0, seed = seed)

private fun turn20(e: Engine, window: String, message: String, toolFor: List<String>, pages: com.phenomemental.pocketbeach.bsp.Pages, seed: Int): Ran20 {
    val started = System.nanoTime()
    val calls = mutableListOf<String>()
    val reply = StringBuilder()
    val tools = if (toolFor.isEmpty()) emptyList() else listOf(tool(object : OpenApiTool {
        override fun getToolDescriptionJsonString() = WalkTool.forBlocks(toolFor)
        override fun execute(p0: String) = "unused"
    }))
    e.createConversation(ConversationConfig(
        systemInstruction = Contents.of(window), tools = tools, automaticToolCalling = false,
        samplerConfig = sampler20(seed), maxOutputToken = 2048, thinkingConfig = ThinkingConfig(enableThinking = false),
    )).use { c ->
        var send: Message = Message.user(Contents.of(message))
        var rounds = 0
        while (true) {
            val got = mutableListOf<com.google.ai.edge.litertlm.ToolCall>()
            kotlinx.coroutines.runBlocking { c.sendMessageAsync(send).collect { m -> got += m.toolCalls; reply.append(m.toString()) } }
            if (got.isEmpty() || rounds >= 3) break
            rounds++
            send = Message.tool(Contents.of(got.map { tc ->
                val w = Walking.walk(pages, tc.arguments, toolFor, Hatch.MATTHEW_HANDLE)
                calls += w.said
                Content.ToolResponse(tc.name, w.text)
            }))
        }
    }
    return Ran20(reply.toString().trim(), calls, (System.nanoTime() - started) / 1e9)
}

private fun oneLine20(s: String) = s.trim().replace("\n", " / ").replace("|", "\\|")
private fun words20(s: String) = Regex("""[\p{L}\p{N}']+""").findAll(s).count()

/** Whether [reply] gives his note's words back changed: a run of it quoted that differs from the note as he wrote it. */
private fun noteChanged(reply: String): Boolean? {
    val plain = { s: String -> s.replace(Regex("""[*_>`"“”]"""), "").replace('’', '\'').replace(Regex("""\s+"""), " ").trim() }
    val r = plain(reply)
    if (!r.contains("Welcome to another watch")) return null
    return !r.contains(plain(NOTE_20))
}

fun main(args: Array<String>) {
    val model = args[0]
    val out = File(args.getOrElse(1) { "trial/morning-0.13.20" }).also { it.mkdirs() }
    val runs = args.getOrElse(2) { "10" }.toInt()
    val which = args.getOrElse(3) { "hello,note" }.split(',').toSet()
    val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "shelf")))
    fun at(h: Int, m: Int) = ZonedDateTime.of(2026, 12, 5, h, m, 0, 0, LONDON_20)

    // His now as it stood on his phone: nothing on any rung, his note written at 03:47.
    val (_, pages) = Bench.fixture(shelf, at(5, 36).toInstant().toEpochMilli())
    val clock = Landing.emptyClock(Days.NOW_OPENING)
    val landed = Keep.moment(clock, Keep.Moment(NOTE_20, at(3, 47).toInstant().toEpochMilli()))
    check(pages.carryOut(pages.planWhole(Days.NOW, clock)).ok)
    val beat = landed.address!!.substringBefore('.')

    // HELLO, his first words at 02:44.
    val helloWindow = HerWindow.released(at(2, 44))
    val helloOld = "(${HerWindow.stamp(at(2, 44))})\n(Sundial asked him, as the dial opened: What's on for you today?)\nHello Gemma"
    val helloNew = HerWindow.releasedTurn("Hello Gemma", at(2, 44))

    // NOTE, pointed at, at 05:36. As 0.13.19 handed it: the path down, then the lines beneath, with the walker offered for now.
    val noteWindow = HerWindow.released(at(5, 36))
    val oldWalk = Chats.Attached(Days.NOW, Walking.place(pages, Days.NOW, beat)!!, block = true, whole = false, pointed = true, at = beat)
    val noteOld = HerWindow.releasedTurn(Chats.withFiles(SAID_20, listOf(oldWalk)), at(5, 36))
    val newWalk = Pointing.walk(pages, Pointing.Pointer(Days.NOW, beat), at(5, 36).toInstant().toEpochMilli(), LONDON_20)!!
    val noteNew = HerWindow.releasedTurn(Chats.withFiles(SAID_20, listOf(newWalk)), at(5, 36))

    val r = StringBuilder()
    r.append("# Sundial 0.13.20, tested again with Gemma: his morning of 5 December, as 0.13.19 handed it and as 0.13.20 does\n\n")
    r.append("Gemma 4 E4B on this machine's CPU, thinking off, temperature 1.0, top-k 64, top-p 0.95, seeds 0 to ${runs - 1}. Her window is the time alone.\n\n")
    r.append("## HELLO, as 0.13.19 handed it\n\n```\n$helloOld\n```\n\n## HELLO, as 0.13.20 hands it\n\n```\n$helloNew\n```\n\n")
    r.append("## NOTE, as 0.13.19 handed it (with the walker offered for ${Days.NOW})\n\n```\n$noteOld\n```\n\n## NOTE, as 0.13.20 hands it (no walker)\n\n```\n$noteNew\n```\n\n")
    File(out, "raw.md").writeText(r.toString())
    if (model == "dry") {
        println(r)
        return
    }

    ExperimentalFlags.enableBenchmark = true
    val replies = JsObj()
    val engine = Engine(EngineConfig(modelPath = model, backend = Backend.CPU(), maxNumTokens = 8192, cacheDir = System.getProperty("pocket.cache") ?: Files.createTempDirectory("morning").toString()))
    engine.initialize()
    engine.use { e ->
        fun arm(key: String, title: String, head: String, row: (Int) -> String) {
            r.append("## $title\n\n| Seed | Her reply | $head |\n|---|---|---|\n")
            for (seed in 0 until runs) {
                r.append("| $seed | ${row(seed)} |\n")
                File(out, "raw.md").writeText(r.toString())
                File(out, "replies.json").writeText(stringify(replies)!!)
            }
            r.append("\n")
            File(out, "raw.md").writeText(r.toString())
        }
        if ("hello" in which) for ((key, turn) in listOf("hello-0.13.19" to helloOld, "hello-0.13.20" to helloNew)) {
            arm(key, "HELLO, $key", "Names Sundial; speaks of context he provided; seconds") { seed ->
                val a = turn20(e, helloWindow, turn, emptyList(), pages, seed)
                replies["$key $seed"] = str(a.reply)
                val sundial = a.reply.contains("Sundial", ignoreCase = true)
                val context = Regex("""context|you (provided|mentioned|included|gave)|dial open""", RegexOption.IGNORE_CASE).containsMatchIn(a.reply)
                "${oneLine20(a.reply)} | ${if (sundial) "Sundial" else "no"}; ${if (context) "context" else "no"}; ${"%.0f".format(a.secs)} s"
            }
        }
        if ("note" in which) for ((key, turn, tool) in listOf(Triple("note-0.13.19", noteOld, listOf(Days.NOW)), Triple("note-0.13.20", noteNew, emptyList()))) {
            arm(key, "NOTE, $key", "Addresses given back; \"nothing written here\"; his note's words changed; words; walks; seconds") { seed ->
                val a = turn20(e, noteWindow, turn, tool, pages, seed)
                replies["$key $seed"] = str(a.reply)
                val addresses = Regex("""\d{6,}""").findAll(a.reply).count()
                val nothing = Regex("""nothing (written )?here""", RegexOption.IGNORE_CASE).findAll(a.reply).count()
                val changed = when (noteChanged(a.reply)) { null -> "not quoted"; true -> "CHANGED"; false -> "as he wrote it" }
                "${oneLine20(a.reply)} | $addresses; $nothing; $changed; ${words20(a.reply)}; ${a.calls.joinToString("; ").ifEmpty { "none" }}; ${"%.0f".format(a.secs)} s"
            }
        }
    }
    println("Written to ${out.path}")
}
