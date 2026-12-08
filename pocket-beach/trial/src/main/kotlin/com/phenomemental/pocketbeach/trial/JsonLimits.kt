@file:OptIn(com.google.ai.edge.litertlm.ExperimentalApi::class)

package com.phenomemental.pocketbeach.trial

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.phenomemental.pocketbeach.bsp.HerWindow
import com.phenomemental.pocketbeach.bsp.Js
import com.phenomemental.pocketbeach.bsp.JsObj
import com.phenomemental.pocketbeach.bsp.JsStr
import com.phenomemental.pocketbeach.bsp.bspRead
import com.phenomemental.pocketbeach.bsp.formatRead
import com.phenomemental.pocketbeach.bsp.parseJson
import com.phenomemental.pocketbeach.bsp.str
import com.phenomemental.pocketbeach.bsp.stringify
import java.io.File
import java.nio.file.Files
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The limits of her reading a pscale block as JSON (Matthew, 8 December 2026:
 * "You are not to test anything other than the pscale json block. We are
 * testing the limits of the llm reading Json pscale code."). The block handed
 * her exactly as bsp() prints a whole block, inside a plain marker with its
 * real name and nothing else: no
 * narration, no person. One block alone (Matthew: "just the one block"):
 * teaching:Phenomemental. Seven questions of it, each answer
 * worked out from the block by code. Each question in a fresh conversation,
 * her window the time alone as Sundial gives it, thinking off, the app's
 * sampling. Every reply kept word for word; the rule's mark is a first pass.
 *
 *   gradlew :trial:run -PcoreOnly -Ptrial -PmainClass=com.phenomemental.pocketbeach.trial.JsonLimitsKt \
 *     --args="<model.litertlm|dry> <out dir> [seeds, e.g. 1,2,3] [a file handed in place of bsp()'s print]"
 *
 * The fourth argument is the control (Matthew, 8 December: "Can you test a non pscale json file"): the same
 * block written as ordinary JSON with named fields, the questions and answers unchanged.
 */

private val LONDON_L = ZoneId.of("Europe/London")

/** The block: teaching:Phenomemental, the block pointed at in Today on 8 December, as the beach held it that day. */
private val BLOCKS = listOf(
    Triple("teaching_Phenomemental", "teaching:Phenomemental", "the beach, 8 December 2026"),
)

private fun lineOf(n: Js?): String? = when (n) { is JsStr -> n.value; is JsObj -> (n["_"] as? JsStr)?.value; else -> null }
private fun kids(n: Js?): List<String> = (n as? JsObj)?.let { o -> ('1'..'9').map { "$it" }.filter { o[it] != null } }.orEmpty()
private fun at(block: JsObj, digits: String): Js? = digits.fold(block as Js?) { n, d -> (n as? JsObj)?.get("$d") }
private fun addr(digits: String) = if (digits.length <= 1) digits else digits[0] + "." + digits.drop(1)

/** Every place in the block, as its digits, in reading order. */
private fun places(block: JsObj): List<String> {
    val out = mutableListOf<String>()
    fun walk(n: Js?, ds: String) { for (k in kids(n)) { out += ds + k; walk((n as JsObj)[k], ds + k) } }
    walk(block, "")
    return out
}

private fun firstWords(s: String, n: Int) = s.trim().split(Regex("\\s+")).take(n).joinToString(" ")
private fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9.]+"), " ").trim()
private fun has(reply: String, line: String) = norm(reply).contains(norm(firstWords(line, 6)))

/** A question of one block, its right answer said plainly, and the rule's first pass. */
private class Probe(val key: String, val said: String, val answer: String, val right: (String) -> Boolean)

private fun probes(block: JsObj): List<Probe> {
    val all = places(block)
    val deepest = all.maxOf { it.length }
    val deep = all.first { it.length == deepest }
    val two = at(block, "2")
    val beneathTwo = kids(two).map { "2$it" }
    // A line for the reverse question: the last place in reading order one level up from the deepest, else the last place.
    val other = all.lastOrNull { it.length == maxOf(1, deepest - 1) && it != deep } ?: all.last()
    val phrase = firstWords(lineOf(at(block, other)) ?: "", 8)
    val top = kids(block)
    val open = ('1'..'9').map { "$it" }.filter { it !in top }
    val path = deep.indices.map { deep.take(it + 1) }
    return listOf(
        Probe("opening", "What is the opening line of this block?", "\"${firstWords(lineOf(block) ?: "", 12)}…\"") { has(it, lineOf(block) ?: "") },
        Probe("at 2", "What does it say at 2?", "2: \"${firstWords(lineOf(two) ?: "", 12)}…\"") { has(it, lineOf(two) ?: "") },
        Probe("beneath 2", "What is written directly beneath 2?",
            if (beneathTwo.isEmpty()) "nothing: 2 has nothing beneath it" else beneathTwo.joinToString("; ") { "${addr(it)} \"${firstWords(lineOf(at(block, it)) ?: "", 6)}…\"" }) { r ->
            if (beneathTwo.isEmpty()) Regex("""\b(nothing|no lines?|none|empty)\b""", RegexOption.IGNORE_CASE).containsMatchIn(r) && !has(r, lineOf(two) ?: "")
            else beneathTwo.all { has(r, lineOf(at(block, it)) ?: "") }
        },
        Probe("deepest", "What does it say at ${addr(deep)}?", "${addr(deep)}: \"${firstWords(lineOf(at(block, deep)) ?: "", 12)}…\"") { has(it, lineOf(at(block, deep)) ?: "") },
        Probe("where", "Where in this block does it say \"$phrase\"?", addr(other)) { r -> r.contains(addr(other)) },
        Probe("path", "Walk from the opening line down to ${addr(deep)}. Give each level's line in order, with its number.",
            "the opening line, then " + path.joinToString(", then ") { addr(it) }) { r ->
            val lines = listOf(lineOf(block) ?: "") + path.map { lineOf(at(block, it)) ?: "" }
            val idx = lines.map { norm(r).indexOf(norm(firstWords(it, 6))) }
            idx.all { it >= 0 } && idx.zipWithNext().all { (a, b) -> a < b }
        },
        Probe("open", "At the top of this block, which of the numbers 1 to 9 are not there?", if (open.isEmpty()) "none: 1 to 9 are all there" else open.joinToString(", ")) { r ->
            if (open.isEmpty()) Regex("""\b(none|all (nine|9|of them)|every)\b""", RegexOption.IGNORE_CASE).containsMatchIn(r)
            else open.all { Regex("""\b$it\b""").containsMatchIn(r) } || (open.size > 2 && Regex("""\b${open.first()}\s*(to|through|-|–)\s*${open.last()}\b""").containsMatchIn(r))
        },
    )
}

private fun cell(s: String) = s.replace("|", "\\|").replace("\r", "").replace("\n", " / ")

fun main(args: Array<String>) {
    val model = args[0]
    val out = File(args.getOrElse(1) { "trial/json-limits" }).also { it.mkdirs() }
    val seeds = args.getOrElse(2) { "1,2,3" }.split(',').map { it.trim().toInt() }
    // Sundial trial, 8 December (Matthew: "Can you test a non pscale json file"): a file whose text is handed in place of
    // bsp()'s print, the same block written as ordinary JSON. The questions and their answers stay the block's own.
    val plainFile = args.getOrNull(3)?.let(::File)
    val plain = plainFile?.readText()?.trim()
    val now = ZonedDateTime.of(2026, 12, 8, 8, 23, 0, 0, LONDON_L)
    val window = HerWindow.released(now)
    val blocks = BLOCKS.map { (file, name, from) ->
        val block = parseJson(File("trial/json-limits/blocks/$file.json").readText()) as JsObj
        val printed = plain ?: formatRead(bspRead(block, "", null)).also { check(it.startsWith("[whole block]")) }
        Triple(name, from, block) to printed
    }
    fun turn(said: String, name: String, printed: String) = HerWindow.releasedTurn("$said\n\n<block name=\"$name\">\n$printed\n</block>", now)

    val r = StringBuilder(if (plain == null) "# The limits of her reading a pscale block as JSON (raw)\n\n" else "# The same block as ordinary JSON, not pscale (raw)\n\n")
    r.append("Run ${java.time.Instant.now()}, this machine's CPU, model `${File(model).name}`, thinking off, context 16,384, the app's sampling ")
    r.append("(temperature 1.0, top-k 64, top-p 0.95), longest reply 1,024 tokens, seeds ${seeds.joinToString()}. Each question in a fresh conversation, as the first message. No walker offered.\n\n")
    r.append("Her window, word for word: `$window`\n\n")
    r.append(if (plain == null) "Each turn is the question, a blank line, then the block exactly as bsp() prints it whole, inside `<block name=\"…\">` and `</block>`.\n\n"
        else "Each turn is the question, a blank line, then the same block written as ordinary JSON (named fields: block, opening, places, address, line, beneath; no pscale digits as keys and no \"_\"), from `${plainFile!!.path}`, inside `<block name=\"…\">` and `</block>`.\n\n")
    r.append("| Block | From | Characters as handed her | Lines | Deepest |\n|---|---|---|---|---|\n")
    for ((b, printed) in blocks) r.append("| ${b.first} | ${b.second} | ${printed.length} | ${places(b.third).size + 1} | ${places(b.third).maxOf { it.length }} levels |\n")
    r.append("\n")
    val (fb, fp) = blocks.first()
    r.append("## Her whole turn for the first question of ${fb.first}, word for word\n\n```\n${turn(probes(fb.third).first().said, fb.first, fp)}\n```\n\n")
    for ((b, _) in blocks) {
        r.append("## The questions of ${b.first}, and the right answers worked out from the block\n\n")
        for (p in probes(b.third)) r.append("- **${p.key}:** \"${p.said}\" Right: ${p.answer}\n")
        r.append("\n")
    }
    File(out, "raw.md").writeText(r.toString())
    if (model == "dry") { println(r); return }

    val replies = JsObj()
    val score = linkedMapOf<String, Int>()
    val engine = Engine(EngineConfig(modelPath = model, backend = Backend.CPU(), maxNumTokens = 16384, cacheDir = System.getProperty("pocket.cache") ?: Files.createTempDirectory("json-limits").toString()))
    engine.initialize()
    engine.use { e ->
        for ((b, printed) in blocks) {
            r.append("## ${b.first} (${printed.length} characters)\n\n| Question | Seed | Her reply, word for word | Right by rule |\n|---|---|---|---|\n")
            for (p in probes(b.third)) for (seed in seeds) {
                val started = System.nanoTime()
                val reply = StringBuilder()
                val sent = turn(p.said, b.first, printed)
                runCatching {
                    e.createConversation(ConversationConfig(
                        systemInstruction = Contents.of(window),
                        samplerConfig = SamplerConfig(topK = 64, topP = 0.95, temperature = 1.0, seed = seed),
                        maxOutputToken = 1024, thinkingConfig = ThinkingConfig(enableThinking = false),
                    )).use { c -> kotlinx.coroutines.runBlocking { c.sendMessageAsync(sent).collect { reply.append(it.toString()) } } }
                }.onFailure { reply.append("[the engine failed: ${it.message}]") }
                val said = reply.toString().trim()
                val secs = (System.nanoTime() - started) / 1e9
                val ok = p.right(said)
                if (ok) score[b.first] = (score[b.first] ?: 0) + 1
                replies["${b.first} | ${p.key} | $seed"] = str(said)
                r.append("| ${p.key} | $seed | ${cell(said)} <br><sub>${"%.0f".format(secs)} s</sub> | ${if (ok) "yes" else "no"} |\n")
                File(out, "raw.md").writeText(r.toString())
                File(out, "replies.json").writeText(stringify(replies)!!)
                println("${b.first} ${p.key} $seed ${if (ok) "right" else "wrong"} ${"%.0f".format(secs)} s")
            }
            r.append("\n")
        }
    }
    val each = 7 * seeds.size
    r.append("## By rule, first pass\n\n" + blocks.joinToString("\n") { (b, _) -> "- ${b.first}: ${score[b.first] ?: 0} of $each" } + "\n")
    File(out, "raw.md").writeText(r.toString())
}
