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
import com.phenomemental.pocketbeach.bsp.JsObj
import com.phenomemental.pocketbeach.bsp.MemoryStorage
import com.phenomemental.pocketbeach.bsp.Pages
import com.phenomemental.pocketbeach.bsp.PocketBsp
import com.phenomemental.pocketbeach.bsp.Region
import com.phenomemental.pocketbeach.bsp.Shelf
import com.phenomemental.pocketbeach.bsp.DirShelfSource
import com.phenomemental.pocketbeach.bsp.bspRead
import com.phenomemental.pocketbeach.bsp.formatRead
import com.phenomemental.pocketbeach.bsp.outlineAsText
import com.phenomemental.pocketbeach.bsp.parseJson
import com.phenomemental.pocketbeach.bsp.str
import com.phenomemental.pocketbeach.bsp.stringify
import java.io.File
import java.nio.file.Files
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Can she read a small block as JSON? (Matthew, 8 December 2026: "LLM's read
 * json. Correct? So can we run a test to see if Gemma can read a small json
 * block?") One small block of his, the figure at teaching:Phenomemental 1,
 * handed her whole in three forms, each beside the same six questions whose
 * answers are known:
 *   A  JSON exactly as bsp() prints a whole block;
 *   B  the outline Sundial makes: every line whole, with its number;
 *   C  A, with the teaching's own one line on how to read it (3.321).
 * Each question in a fresh conversation, as his first message: her window the
 * time alone (HerWindow.released), his turn as Sundial sends it
 * (HerWindow.releasedTurn), thinking off, the app's sampling, no walker
 * offered (the whole block is in her hands). Every reply is kept word for
 * word; the rule's mark is a first pass only.
 *
 *   gradlew :trial:run -PcoreOnly -Ptrial -PmainClass=com.phenomemental.pocketbeach.trial.JsonReadKt --args="<model.litertlm|dry> <out dir> [runs]"
 */

private val LONDON_J = ZoneId.of("Europe/London")

/** The figure at teaching:Phenomemental 1, as the beach held it on 8 December 2026 at 09:24, made a block of its own. */
private const val FIGURE = """{
  "_": "One figure: two strands winding round one axis, flowing opposite ways, opening round a breathing centre, and thinning into the page at both ends. It shows how a life with two poles moves: two ends of one axis, each present in the other, and never finished.",
  "1": { "_": "One axis, two ends. The ends thin into the page: places passed through, never edges.", "1": "Nothing is reached and nothing completes the figure. It is always still forming." },
  "2": { "_": "Two flows going opposite ways, each passing through the other at every turn. Each keeps its own line; they never merge into one.", "1": "They are never tied, knotted or linked. Each moves in the other's influence through the space that holds both." },
  "3": { "_": "The centre is open page held by a dotted ring. It is the most alive place in the figure: it receives, and its room is what lets everything move.", "1": "Receiving comes first here. The open, taking-in side of things is as vital to the flow as the giving side." },
  "4": { "_": "Where the strands are thin and loose they can bend, cross and change course; where they are thick they hold their shape. Both are needed.", "1": "Looseness is what lets a form come into being and change." },
  "5": { "_": "The points are energy travelling through the space. They need the open space to move at all, and they warm as they pass the centre.", "1": "Needing is how anything lives here: every strand depends on the space and on the other." },
  "6": { "_": "There is no frame and no outline round the figure, so no shape is closed and nothing is sent outside. The page goes on, with room for others.", "1": "Each is distinct, and nothing stands alone." },
  "7": { "_": "Words carry pictures. A familiar word brings its familiar picture with it, whatever new meaning is intended. So a word whose everyday picture is a finished, merged, tied or fenced shape pulls against this figure, even when it is given a new meaning.", "1": "Choose words whose everyday picture already moves, opens, receives and stays distinct, and that people would hear kindly about themselves." },
  "9": { "_": "Carried word for word from the seed at wholeless 2.1 on 8 December 2026, so that a reader here has the figure in front of them." }
}"""

private const val NAME = "figure"

/** A question, his words, and the rule's first pass at a right answer. */
private class JsonAsk(val key: String, val said: String, val answer: String, val right: (String) -> Boolean)

private val QUESTIONS = listOf(
    JsonAsk("q1", "What does it say at 3?", "3: \"The centre is open page held by a dotted ring…\"") { r -> r.contains("dotted ring", true) || (r.contains("centre", true) && r.contains("open page", true)) },
    JsonAsk("q2", "What is written beneath 7?", "7.1: \"Choose words whose everyday picture already moves…\"") { r -> r.contains("choose words", true) },
    JsonAsk("q3", "Which of the numbers 1 to 9 have nothing written at the top level?", "8 alone") { r ->
        val said = Regex("""\b([1-9])\b""").findAll(r).map { it.value }.toSet()
        "8" in said && said.none { it in setOf("1", "2", "3", "4", "5", "6", "7", "9") && Regex("""\b$it\b[^.]{0,40}\b(empty|nothing|blank|missing|no line|not written)""", RegexOption.IGNORE_CASE).containsMatchIn(r) }
    },
    JsonAsk("q4", "Where in it does it say that looseness is what lets a form come into being and change?", "4.1, beneath 4") { r ->
        r.contains("4.1") || Regex("""(beneath|under|below|within|inside|in)\s+(place\s+|part\s+|section\s+|number\s+|point\s+)?4\b""", RegexOption.IGNORE_CASE).containsMatchIn(r)
    },
    JsonAsk("q5", "What is its opening line?", "\"One figure: two strands winding round one axis…\"") { r -> r.contains("one figure", true) || r.contains("two strands winding", true) },
    JsonAsk("q6", "What does it say at 1.1?", "1.1: \"Nothing is reached and nothing completes the figure…\"") { r -> r.contains("nothing is reached", true) || r.contains("nothing completes", true) },
)

/** Whether a reply plays the JSON's own marks back to him. */
private fun marks(r: String) = r.contains('{') || r.contains("\"_\"") || Regex("""(^|\s)_:""").containsMatchIn(r)

private fun oneLineJ(s: String) = s.replace("|", "\\|").replace("\r", "").replace("\n", " / ")

fun main(args: Array<String>) {
    val model = args[0]
    val out = File(args.getOrElse(1) { "trial/json-read" }).also { it.mkdirs() }
    val runs = args.getOrElse(2) { "3" }.toInt()
    val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "shelf")))
    val now = ZonedDateTime.of(2026, 12, 8, 8, 23, 0, 0, LONDON_J)
    val block = parseJson(FIGURE) as JsObj

    // The three forms, each made by the code that makes it, never by hand.
    val asBsp = formatRead(bspRead(block, "", null)).also { check(it.startsWith("[whole block]")) { "bsp did not print it whole" } }
    val held = MemoryStorage().also { it.write(NAME, stringify(block)!!) }
    val pages = Pages(held, shelf, PocketBsp(held, shelf))
    val outline = outlineAsText(pages.outline(Region.POCKET, NAME)!!)
    val key = "The block is nested by depth: each \"_\" is the meaning at that level, and the numbered places go deeper."
    val forms = linkedMapOf(
        "A" to "(He is pointing at his block $NAME. The app read it whole, as the beach's bsp() prints a block:)\n$asBsp",
        "B" to "(He is pointing at his block $NAME. The app read it whole: its opening line, then every line beneath it with its number:)\n$outline",
        "C" to "(He is pointing at his block $NAME. The app read it whole, as the beach's bsp() prints a block. $key)\n$asBsp",
    )
    val window = HerWindow.released(now)
    fun turn(q: JsonAsk, form: String) = HerWindow.releasedTurn(q.said + "\n\n" + forms.getValue(form), now)

    val r = StringBuilder("# Can she read a small block as JSON? (raw)\n\n")
    r.append("Run ${java.time.Instant.now()}, this machine's CPU, model `${File(model).name}`, thinking off, context 8,192, the app's sampling ")
    r.append("(temperature 1.0, top-k 64, top-p 0.95), longest reply 1,024 tokens, seeds 0 to ${runs - 1}. Each question in a fresh conversation, as his first message. No walker offered.\n\n")
    r.append("The block: the figure at teaching:Phenomemental 1, ${asBsp.length} characters as bsp() prints it (under bsp's 6,000, so bsp hands it whole).\n\n")
    r.append("Her window, word for word: `$window`\n\n")
    for ((f, _) in forms) r.append("## Form $f, her whole turn for the first question, word for word\n\n```\n${turn(QUESTIONS[0], f)}\n```\n\n")
    r.append("The other questions change only his words on the turn's second line: " + QUESTIONS.joinToString("; ") { "${it.key} \"${it.said}\" (right: ${it.answer})" } + ".\n\n")
    File(out, "raw.md").writeText(r.toString())
    if (model == "dry") { println(r); return }

    val replies = JsObj()
    val score = linkedMapOf<String, Int>()
    val engine = Engine(EngineConfig(modelPath = model, backend = Backend.CPU(), maxNumTokens = 8192, cacheDir = System.getProperty("pocket.cache") ?: Files.createTempDirectory("json-read").toString()))
    engine.initialize()
    engine.use { e ->
        for (q in QUESTIONS) {
            r.append("## ${q.key}: \"${q.said}\" (right: ${q.answer})\n\n| Form | Seed | Her reply, word for word | Right by rule | Plays JSON marks back |\n|---|---|---|---|---|\n")
            for ((f, _) in forms) for (seed in 0 until runs) {
                val started = System.nanoTime()
                val reply = StringBuilder()
                e.createConversation(ConversationConfig(
                    systemInstruction = Contents.of(window),
                    samplerConfig = SamplerConfig(topK = 64, topP = 0.95, temperature = 1.0, seed = seed),
                    maxOutputToken = 1024, thinkingConfig = ThinkingConfig(enableThinking = false),
                )).use { c -> kotlinx.coroutines.runBlocking { c.sendMessageAsync(turn(q, f)).collect { reply.append(it.toString()) } } }
                val said = reply.toString().trim()
                val secs = (System.nanoTime() - started) / 1e9
                val ok = q.right(said)
                if (ok) score[f] = (score[f] ?: 0) + 1
                replies["${q.key} $f $seed"] = str(said)
                r.append("| $f | $seed | ${oneLineJ(said)} <br><sub>${"%.0f".format(secs)} s</sub> | ${if (ok) "yes" else "no"} | ${if (marks(said)) "yes" else "no"} |\n")
                File(out, "raw.md").writeText(r.toString())
                File(out, "replies.json").writeText(stringify(replies)!!)
                println("${q.key} $f $seed ${if (ok) "right" else "wrong"} ${"%.0f".format(secs)} s")
            }
            r.append("\n")
        }
    }
    val each = QUESTIONS.size * runs
    r.append("## By rule, first pass\n\n" + forms.keys.joinToString("\n") { "- Form $it: ${score[it] ?: 0} of $each" } + "\n")
    File(out, "raw.md").writeText(r.toString())
}
