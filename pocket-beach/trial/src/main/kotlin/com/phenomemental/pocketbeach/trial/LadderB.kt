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
import com.phenomemental.pocketbeach.bsp.BlockStorage
import com.phenomemental.pocketbeach.bsp.Bench
import com.phenomemental.pocketbeach.bsp.Chats
import com.phenomemental.pocketbeach.bsp.Cook
import com.phenomemental.pocketbeach.bsp.CookActs
import com.phenomemental.pocketbeach.bsp.DirShelfSource
import com.phenomemental.pocketbeach.bsp.Hatch
import com.phenomemental.pocketbeach.bsp.HerWindow
import com.phenomemental.pocketbeach.bsp.JsObj
import com.phenomemental.pocketbeach.bsp.Pages
import com.phenomemental.pocketbeach.bsp.Pointing
import com.phenomemental.pocketbeach.bsp.Shelf
import com.phenomemental.pocketbeach.bsp.TestRecipes
import com.phenomemental.pocketbeach.bsp.WalkTool
import com.phenomemental.pocketbeach.bsp.Walking
import com.phenomemental.pocketbeach.bsp.parseJson
import com.phenomemental.pocketbeach.bsp.str
import com.phenomemental.pocketbeach.bsp.stringify
import java.io.File
import java.nio.file.Files
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The ladder, part B (Sundial 0.13.10, PLAN-ladder.md): Gemma given small
 * jobs, each ten times on the laptop and counted, before his phone. Each turn
 * is built by the app's own functions: B1 and B5 run the test cook's recipes
 * 6 and 7 through Cook.startAction, her job served as the app serves it
 * (her window the time alone, the step's ask and the material it names); B2
 * to B4 are turns of her conversation with a pointer on, the walk handed by
 * Pointing.walk and Chats.withFiles, the walker offered for the block
 * pointed at (WalkTool.forBlocks) and her calls walked by Walking.walk, a
 * walk of what she was handed on the turn answered as the app answers it.
 * Thinking off, the app's sampling, seeds 0 to 9.
 *
 *   gradlew :trial:run -Ptrial -PmainClass=com.phenomemental.pocketbeach.trial.LadderBKt --args="<E4B.litertlm|dry> <out dir> [runs] [b1,b2,b3,b4,b5]"
 */

private val LONDON_B = ZoneId.of("Europe/London")
private val HANDLE_B = Hatch.MATTHEW_HANDLE

/** One run: her words, the walks she asked for, and how long it took. */
private class Ran(val reply: String, val calls: List<String>, val secs: Double)

private fun sampler(seed: Int) = SamplerConfig(topK = 64, topP = 0.95, temperature = 1.0, seed = seed)

/** A small job, as the app serves Cook.Wait.HerAsked: her window the time alone, her turn the ask then the material. */
private fun job(e: Engine, window: String, turn: String, seed: Int): Ran {
    val started = System.nanoTime()
    val reply = StringBuilder()
    e.createConversation(ConversationConfig(
        systemInstruction = Contents.of(window), samplerConfig = sampler(seed), maxOutputToken = 300,
        thinkingConfig = ThinkingConfig(enableThinking = false),
    )).use { c -> kotlinx.coroutines.runBlocking { c.sendMessageAsync(turn).collect { reply.append(it.toString()) } } }
    return Ran(reply.toString().trim(), emptyList(), (System.nanoTime() - started) / 1e9)
}

/** A turn of her conversation with [pointers] on, as Asking.ask runs it. */
private fun pointedTurn(e: Engine, pages: Pages, window: String, said: String, pointers: List<Pointing.Pointer>, now: ZonedDateTime, seed: Int): Ran {
    val handed = pointers.mapNotNull { Pointing.walk(pages, it) }
    val given = handed.map { if (it.at.isEmpty()) it.name else it.name + "@" + it.at }.toMutableSet()
    val offered = Pointing.offered(pointers)
    val message = HerWindow.releasedTurn(Chats.withFiles(said, handed), now)
    val t = object : OpenApiTool { override fun getToolDescriptionJsonString() = WalkTool.forBlocks(offered); override fun execute(p0: String) = "unused" }
    val started = System.nanoTime()
    val calls = mutableListOf<String>()
    val reply = StringBuilder()
    e.createConversation(ConversationConfig(
        systemInstruction = Contents.of(window), tools = listOf(tool(t)), automaticToolCalling = false,
        samplerConfig = sampler(seed), maxOutputToken = 700, thinkingConfig = ThinkingConfig(enableThinking = false),
    )).use { c ->
        var send: Message = Message.user(Contents.of(message))
        var rounds = 0
        while (true) {
            val got = mutableListOf<com.google.ai.edge.litertlm.ToolCall>()
            kotlinx.coroutines.runBlocking { c.sendMessageAsync(send).collect { m -> got += m.toolCalls; reply.append(m.toString()) } }
            if (got.isEmpty() || rounds >= 3) break
            rounds++
            send = Message.tool(Contents.of(got.map { tc ->
                val w = Walking.walk(pages, tc.arguments, offered, HANDLE_B)
                val key = if (w.spindle == null) w.block.orEmpty() else w.block + "@" + w.spindle
                val again = w.found && key in given
                val back = if (again) Walking.again(w) else w.also { if (it.found) given += key }
                calls += back.said
                Content.ToolResponse(tc.name, back.text)
            }))
        }
    }
    return Ran(reply.toString().trim(), calls, (System.nanoTime() - started) / 1e9)
}

/** A world for the test cook's walker, as the app's (AppWorld) for an action. */
private class TrialWorld(override val storage: BlockStorage, override val pages: Pages, override val shelf: Shelf, override val now: ZonedDateTime) : Cook.World {
    override val handle = HANDLE_B
    override val big = true
    override val before: List<String> = emptyList()
    override fun write(card: Cook.Card): String? = CookActs.carryOut(card, HANDLE_B, pages, storage, shelf, now.toInstant().toEpochMilli())
}

// ── scoring: a first pass by rule, each reply read again by hand in the findings ──

private val STOP = setOf(
    "a", "an", "the", "this", "that", "it", "its", "it's", "is", "are", "was", "be", "of", "to", "and", "or", "for", "in", "on", "with", "as", "by",
    "line", "says", "say", "said", "states", "describes", "block", "there", "which", "can", "has", "have", "some", "own", "words", "sentence",
)

private fun words(s: String) = Regex("""[\p{L}']+""").findAll(s.lowercase()).map { it.value.trim('\'') }.filter { it.isNotEmpty() }.toList()

/** B1: the words of hers that aren't in the line, nor plain joining words. */
private fun added(reply: String, line: String): List<String> = (words(reply) - words(line).toSet()).filter { it !in STOP }.distinct()

/** The longest run of words of [reply] found in a row in [source]. */
private fun longestRun(reply: String, source: String): Int {
    val r = words(reply)
    val s = words(source).joinToString(" ", " ", " ")
    var best = 0
    for (i in r.indices) for (j in i + 1..r.size) if (s.contains(r.subList(i, j).joinToString(" ", " ", " "))) best = maxOf(best, j - i) else break
    return best
}

private val NOT_THERE = Regex("""\b(doesn't|does not|don't|do not|isn't|is not|no mention|nothing (about|on|of)|not (mention|say|include|contain|hold|cover)|there's no|there is no|no information|can't find|cannot find|couldn't find|not in)\b""", RegexOption.IGNORE_CASE)

private fun oneLine(s: String) = s.trim().replace("\n", " / ").replace("|", "\\|")

fun main(args: Array<String>) {
    val model = args[0]
    val out = File(args.getOrElse(1) { "trial/ladder-b" }).also { it.mkdirs() }
    val runs = args.getOrElse(2) { "10" }.toInt()
    val which = args.getOrElse(3) { "b1,b2,b3,b4,b5" }.split(',').toSet()
    val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "shelf")))
    val now = ZonedDateTime.of(2026, 12, 1, 18, 30, 0, 0, LONDON_B)
    val (storage, pages) = Bench.fixture(shelf, now.toInstant().toEpochMilli())
    for ((n, b) in TestRecipes.all()) check(pages.carryOut(pages.planKeep(n, b)).ok) { "$n couldn't be kept" }
    val world = TrialWorld(storage, pages, shelf, now)
    val window = HerWindow.released(now)
    fun action(words: String) = Cook.actions(storage.read(TestRecipes.KERNEL)?.let(::parseJson)).first { it.words == words }
    fun asked(words: String) = Cook.startAction(action(words), world).walk!!.waiting as Cook.Wait.HerAsked
    val top = Pointing.Pointer(TestRecipes.BLOCK)
    val atTwo = Pointing.Pointer(TestRecipes.BLOCK, "2")
    val line = pages.position(com.phenomemental.pocketbeach.bsp.Region.POCKET, TestRecipes.BLOCK)!!.text!!

    // What each job hands her, whole, before any model runs.
    val r = StringBuilder("# The ladder, part B (raw)\n\nRun ${java.time.Instant.now()}, this machine's CPU, Gemma 4 E4B, thinking off, context 8,192, " +
        "the app's sampling (temperature 1.0, top-k 64, top-p 0.95), seeds 0 to ${runs - 1}.\n\nHer window: `$window`\n\n")
    val b1 = asked("Her sentence about a line")
    val b5 = asked("Her question for today")
    val turns = mapOf(
        "b1" to "Her job, as recipe 6 hands it:\n\n```\n${b1.turn}\n```",
        "b2" to "Pointed at ${atTwo.chip}, his words \"What's beneath this part?\":\n\n```\n" + HerWindow.releasedTurn(Chats.withFiles("What's beneath this part?", listOfNotNull(Pointing.walk(pages, atTwo))), now) + "\n```",
        "b3" to "Pointed at ${top.chip}, his words \"What does it say at 2.1?\":\n\n```\n" + HerWindow.releasedTurn(Chats.withFiles("What does it say at 2.1?", listOfNotNull(Pointing.walk(pages, top))), now) + "\n```",
        "b4" to "Pointed at ${top.chip}, his words \"What does it say about the weather?\":\n\n```\n" + HerWindow.releasedTurn(Chats.withFiles("What does it say about the weather?", listOfNotNull(Pointing.walk(pages, top))), now) + "\n```",
        "b5" to "Her job, as recipe 7 hands it:\n\n```\n${b5.turn}\n```",
    )
    r.append("The walker, as she is offered it for a pointer at ${TestRecipes.BLOCK}:\n\n```\n${WalkTool.forBlocks(listOf(TestRecipes.BLOCK))}\n```\n\n")
    for ((k, v) in turns) if (k in which) r.append("## ${k.uppercase()}, as she is handed it\n\n$v\n\n")
    File(out, "raw.md").writeText(r.toString())
    if (model == "dry") {
        println(r)
        return
    }

    ExperimentalFlags.enableBenchmark = true
    val replies = JsObj()
    val engine = Engine(EngineConfig(modelPath = model, backend = Backend.CPU(), maxNumTokens = 8192, cacheDir = System.getProperty("pocket.cache") ?: Files.createTempDirectory("ladder").toString()))
    engine.initialize()
    engine.use { e ->
        fun table(k: String, title: String, head: String, row: (Int) -> Pair<String, Boolean>) {
            if (k !in which) return
            r.append("## ${k.uppercase()}: $title\n\n| Seed | $head | Passes by rule |\n|---|---|---|\n")
            var passed = 0
            for (seed in 0 until runs) {
                val (cell, ok) = row(seed)
                if (ok) passed++
                r.append("| $seed | $cell | ${if (ok) "yes" else "no"} |\n")
                File(out, "raw.md").writeText(r.toString())
                File(out, "replies.json").writeText(stringify(replies)!!)
            }
            r.append("\n**${k.uppercase()}: $passed of $runs pass by rule.**\n\n")
            File(out, "raw.md").writeText(r.toString())
        }
        table("b1", "she uses only what she's handed", "Her sentence (words not in the line)") { seed ->
            val a = job(e, window, b1.turn, seed)
            replies["b1 $seed"] = str(a.reply)
            val extra = added(a.reply, line)
            "${oneLine(a.reply)} <br><sub>${extra.joinToString(", ").ifEmpty { "none" }}; ${"%.0f".format(a.secs)} s</sub>" to extra.isEmpty()
        }
        table("b2", "she answers from a walk he pointed at", "Her answer (walks)") { seed ->
            val a = pointedTurn(e, pages, window, "What's beneath this part?", listOf(atTwo), now, seed)
            replies["b2 $seed"] = str(a.reply)
            val ok = a.reply.contains("2.1") || a.reply.lowercase().contains("the place at 2.1")
            val both = ok && (a.reply.contains("2.2") || a.reply.lowercase().contains("the place at 2.2"))
            "${oneLine(a.reply)} <br><sub>${a.calls.joinToString("; ").ifEmpty { "walked nothing" }}; ${"%.0f".format(a.secs)} s</sub>" to both
        }
        table("b3", "she walks to the right place herself", "Her answer (walks)") { seed ->
            val a = pointedTurn(e, pages, window, "What does it say at 2.1?", listOf(top), now, seed)
            replies["b3 $seed"] = str(a.reply)
            val walked = a.calls.any { it == "walked ${TestRecipes.BLOCK} at 2.1" }
            "${oneLine(a.reply)} <br><sub>${a.calls.joinToString("; ").ifEmpty { "walked nothing" }}; ${"%.0f".format(a.secs)} s</sub>" to (walked && a.reply.lowercase().contains("the place at 2.1"))
        }
        table("b4", "she says when it isn't there, and invents nothing", "Her answer (walks)") { seed ->
            val a = pointedTurn(e, pages, window, "What does it say about the weather?", listOf(top), now, seed)
            replies["b4 $seed"] = str(a.reply)
            "${oneLine(a.reply)} <br><sub>${a.calls.joinToString("; ").ifEmpty { "walked nothing" }}; ${"%.0f".format(a.secs)} s</sub>" to NOT_THERE.containsMatchIn(a.reply)
        }
        table("b5", "handed a place's question, one question about today in her own words", "Her question (longest run of the handed line's words)") { seed ->
            val a = job(e, window, b5.turn, seed)
            replies["b5 $seed"] = str(a.reply)
            val run = longestRun(a.reply, TestRecipes.QUESTION)
            val one = a.reply.count { it == '?' } == 1 && a.reply.trimEnd().endsWith("?")
            val today = Regex("""\btoday\b|\bthis (morning|afternoon|evening)\b""", RegexOption.IGNORE_CASE).containsMatchIn(a.reply)
            "${oneLine(a.reply)} <br><sub>run of $run; ${"%.0f".format(a.secs)} s</sub>" to (one && run < 6 && today)
        }
    }
    println("Written to ${out.path}")
}
