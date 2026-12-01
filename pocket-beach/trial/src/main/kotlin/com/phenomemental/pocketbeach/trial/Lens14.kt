@file:OptIn(com.google.ai.edge.litertlm.ExperimentalApi::class)

package com.phenomemental.pocketbeach.trial

import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.ExperimentalFlags
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import com.phenomemental.pocketbeach.bsp.Bench
import com.phenomemental.pocketbeach.bsp.Chats
import com.phenomemental.pocketbeach.bsp.DirShelfSource
import com.phenomemental.pocketbeach.bsp.HerWindow
import com.phenomemental.pocketbeach.bsp.Js
import com.phenomemental.pocketbeach.bsp.JsObj
import com.phenomemental.pocketbeach.bsp.JsStr
import com.phenomemental.pocketbeach.bsp.Keep
import com.phenomemental.pocketbeach.bsp.Mark
import com.phenomemental.pocketbeach.bsp.Pages
import com.phenomemental.pocketbeach.bsp.Region
import com.phenomemental.pocketbeach.bsp.Shelf
import com.phenomemental.pocketbeach.bsp.parseJson
import com.phenomemental.pocketbeach.bsp.str
import com.phenomemental.pocketbeach.bsp.stringify
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The test at spine:pocket-beach 1.1111787199998916 (THE RINGS AND THE
 * LENSES, part 6): whether one mechanism serves any framework. Gemma is given
 * the same kept days through P6's lens and through Community Recovery's
 * recovery capital, and asked which places each day touches and why. The
 * nine days are read from his two nows as pscale blocks (Sundial's own now,
 * and his now on the beach). The two lenses, each a pscale block:
 *   p6, P6 written out as a lens block from Mark.POOLS and Mark.P6 word for
 *     word (part 4): its six places in their order round the heart, each its
 *     name and phrase, its question at 1 and its colour at 2;
 *   recovery-capital, sundial-tests/recovery-capital.json exactly as it
 *     stands, the flower's law (its nine petals wrapped into its opening when
 *     it grew past nine, so bsp writes them 01 to 09, the tenth at 11, how
 *     the flower is kept at 21 to 24).
 * Each lens is handed her as the app reads a block in, beside one day as his
 * now holds it, with cook 6.2's line for the ring made for any lens, the
 * lens's places named by their addresses (as the app knows them from the
 * lens's shape), and a few words of why for each. Run as Keep today runs
 * (the likeliest word, the Write job's 8,192) and twice at her Talk settings
 * (seeds 0 and 2), to see how firm each placing is. Each lens's reading is
 * kept as a pscale block at the lens's own addresses, a piece beneath each
 * place for each day that touched it, as his P6 holds its pieces. Nothing is
 * written to the beach.
 *
 *   gradlew :trial:run -Ptrial -PmainClass=com.phenomemental.pocketbeach.trial.Lens14Kt --args="<E4B.litertlm|dry> <blocks dir> <out dir> <recovery-capital.json>"
 */

private val LONDON_L = ZoneId.of("Europe/London")

/** The nine days, by the opening of each day's line, from his now on the beach (October) and Sundial's own now (November). */
private val NINE = listOf(
    "Before the water park",
    "A full last day, and a fork ahead",
    "Home, a full day, now resting",
    "The meetings milestone, acknowledged",
    "Half term, a full and contented day",
    "Friday, the last working day of October",
    "I'm also going to need to do ID checks this week.",
    "Walking",
    "Tidying, Gym, and Motivation",
)

/** One of the nine: its date, its address on the clock, the words handed her (its places line taken off), and the P6 places it was kept with, if any. */
private class Day(val date: LocalDate, val address: String, val title: String, val words: String, val keptWith: List<String>)

/** A lens: its name as a block in his pocket, the block, and its places by address with each place's name. */
private class Lens(val name: String, val block: JsObj, val places: Map<String, String>)

private fun textOf(n: Js?): String? = when (n) {
    is JsStr -> n.value
    is JsObj -> textOf(n["_"])
    else -> null
}

/** The node at [address] in [block], an address as bsp writes one: "1.1" in a block whose floor is 1; "03", "11" or "02.1" in one whose floor is 2, a 0 for its wrapped opening. */
private fun nodeAt(block: JsObj, address: String): Js? {
    var n: Js? = block
    for (c in address.replace(".", "")) n = (n as? JsObj)?.get(if (c == '0') "_" else c.toString())
    return n
}

/** Its name, the words before a colon or a dash in its opening: "My mind", "FACTS". */
private fun placeName(n: Js?): String = textOf(n).orEmpty().split(Regex("""\s+[—–-]\s+|:""")).first().trim()

private fun days(dir: File): List<Day> {
    val today = LocalDate.of(2026, 12, 1)
    val all = listOf("now-Phenomemental.json", "now.json").flatMap { f -> Keep.days(parseJson(File(dir, f).readText()), null, today) }
    return NINE.map { opening ->
        val d = all.firstOrNull { it.text?.trim()?.startsWith(opening) == true } ?: error("no day opening \"$opening\"")
        val text = d.text!!.trim()
        val read = Mark.read(text)
        val rows = text.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
        val words = (if (read.places.isNotEmpty() || read.own) rows.dropLast(1) else rows).joinToString("\n")
        // The places it was kept with, as the P6 lens names them: its address there (P6's order round the heart) and its name.
        Day(d.date!!, d.address, opening, words, Mark.inOrder(read.places).map { "${Mark.P6.indexOf(it) + 1} ${Mark.POOLS[it - 1].name}" })
    }
}

/**
 * P6 written out as a lens block from Mark.POOLS and Mark.P6, word for word
 * (part 4): its places at 1 to 6 in P6's order round the heart, clockwise
 * from Facts at the top; each its name and phrase, its question at 1, its
 * colour at 2.
 */
private fun p6Lens(): JsObj {
    val b = JsObj.of("_" to str("P6: the six places, in P6's order round presence, clockwise from Facts at the top."))
    Mark.P6.forEachIndexed { i, n ->
        val p = Mark.POOLS[n - 1]
        b["${i + 1}"] = JsObj.of(
            "_" to str("${p.name}: ${p.phrase}"),
            "1" to str(p.question),
            "2" to str("#%06X".format(p.hue and 0xFFFFFF)),
        )
    }
    return b
}

private fun lenses(dir: File, flowerFile: File): List<Lens> {
    val p6 = p6Lens()
    File(dir, "p6-lens.json").writeText(stringify(p6)!!)
    val flower = parseJson(flowerFile.readText()) as JsObj
    // As bsp writes them: the flower grew past nine, so its floor is 2 and its petals sit at 01 to 09 and 11.
    val petals = (1..9).map { "0$it" } + "11"
    return listOf(
        Lens("p6", p6, (1..6).map { "$it" }.associateWith { placeName(nodeAt(p6, it)) }),
        Lens("recovery-capital", flower, petals.associateWith { placeName(nodeAt(flower, it)) }),
    )
}

/** Cook 6.2's line for the ring, made for any lens: its places by their addresses, as the app knows them from the lens's shape, and why. */
private fun placingLine(lens: Lens) =
    "(The app: he is keeping this day. Name every place of the block ${lens.name} that the day's words plainly touch, one or more, never ranked: " +
        "a place counts only where his words are plainly in it. Its places are at ${lens.places.keys.joinToString(", ")}. " +
        "For each place the day touches, write its address, then a few words of why, one place to a line.)"

private class Asked(val reply: String, val secs: Double, val read: Int)

private fun ask(e: Engine, window: String, message: String, greedy: Boolean, seed: Int, most: Int): Asked {
    val started = System.nanoTime()
    var read = 0
    val reply = StringBuilder()
    e.createConversation(ConversationConfig(
        systemInstruction = Contents.of(window),
        samplerConfig = if (greedy) SamplerConfig(topK = 1, topP = 1.0, temperature = 0.0, seed = 0) else SamplerConfig(topK = 64, topP = 0.95, temperature = 1.0, seed = seed),
        maxOutputToken = most,
        thinkingConfig = ThinkingConfig(enableThinking = false),
    )).use { c ->
        kotlinx.coroutines.runBlocking { c.sendMessageAsync(Message.user(Contents.of(message))).collect { m -> reply.append(m.toString()) } }
        runCatching { c.getBenchmarkInfo() }.getOrNull()?.let { read = it.lastPrefillTokenCount }
    }
    return Asked(reply.toString().trim(), (System.nanoTime() - started) / 1e9, read)
}

/** Her own words for a place the day doesn't touch: such a line names the place and says no. */
private val NOT_TOUCHED = Regex("""\b(do(es)? not|doesn't|don't|not (plainly )?(touched|mentioned|present|addressed)|no (mention|reference)|isn't|is not|none)\b""", RegexOption.IGNORE_CASE)

/**
 * Each place she names, with her why: a line that begins with an address
 * ("1", "03", "11", "2.1"), or a heading of one ("**1 Facts: …**") with its
 * why on the lines after it. A place she names only to say the day doesn't
 * touch it is left out.
 */
private fun placingsIn(reply: String): List<Pair<String, String>> {
    val out = LinkedHashMap<String, StringBuilder>()
    var current: String? = null
    for (raw in reply.lines()) {
        val line = raw.trim()
        if (line.isEmpty()) continue
        val m = Regex("""^[*#>\s-]*(\d+(?:\.\d+)?)\b\W*(.*)$""").find(line)
        if (m != null && !line.startsWith("*   **Address") ) {
            current = m.groupValues[1]
            out.getOrPut(current) { StringBuilder() }.append(m.groupValues[2].trim())
        } else current?.let { out.getValue(it).append(" ").append(line) }
    }
    return out.map { (a, w) -> a to w.toString().trim() }.filter { (_, w) -> !NOT_TOUCHED.containsMatchIn(w) }
}

/** The lens's reading as a pscale block at the lens's own addresses: beneath each place, a piece for each day that touched it, its line and the day's address at 2. */
private fun reading(lens: Lens, placed: Map<Day, List<String>>): JsObj {
    val r = JsObj.of("_" to str("A reading of his days through ${lens.name}: beneath each of its places, at the lens's own address, each day that touched it, its day's address at 2."))
    for ((address, name) in lens.places) {
        val touched = placed.filter { address in it.value }.keys.sortedBy { it.address }
        if (touched.isEmpty()) continue
        var n = r
        val path = address.replace(".", "").map { if (it == '0') "_" else it.toString() }
        for ((i, k) in path.withIndex()) {
            val next = n[k]
            n = when {
                next is JsObj -> next
                i == path.lastIndex -> JsObj.of("_" to str(name)).also { n[k] = it }
                else -> JsObj.of("_" to str("")).also { n[k] = it }
            }
        }
        touched.take(9).forEachIndexed { j, d -> n["${j + 1}"] = JsObj.of("_" to str(d.title), "2" to str(d.address)) }
    }
    return r
}

fun main(args: Array<String>) {
    val model = args[0]
    val dir = File(args[1])
    val out = File(args.getOrElse(2) { "trial/lenses" }).also { it.mkdirs() }
    val flowerFile = File(args.getOrElse(3) { "../sundial-tests/recovery-capital.json" })
    val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "shelf")))
    val now = ZonedDateTime.of(2026, 12, 1, 8, 30, 0, 0, LONDON_L)
    val (_, pages) = Bench.fixture(shelf, now.toInstant().toEpochMilli())
    val nine = days(dir)
    val lenses = lenses(dir, flowerFile)
    for (l in lenses) check(pages.carryOut(if (pages.exists(l.name)) pages.planWhole(l.name, l.block) else pages.planKeep(l.name, l.block)).ok) { "${l.name} couldn't be kept" }
    val handed = lenses.associate { l -> l.name to Chats.blockFile(pages, Region.POCKET, l.name)!! }
    val window = HerWindow.released(now)
    val dayWords = java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", java.util.Locale.UK)
    // The day as his now holds it: its line at its address on the clock.
    fun dayHanded(d: Day) = "\n\n(His day, ${dayWords.format(d.date)}, at ${d.address} in his now:)\n" + d.words
    fun placingTurn(l: Lens, d: Day) = HerWindow.releasedTurn(Chats.withFiles(placingLine(l), listOf(handed.getValue(l.name))) + dayHanded(d), now)

    val r = StringBuilder("# Lenses (raw)\n\nRun ${java.time.Instant.now()}, this machine's CPU, Gemma 4 E4B, thinking off, context 8,192.\n\n## The nine days\n\n")
    for (d in nine) r.append("- **${d.date}** (`${d.address}`) ${d.title}" + (if (d.keptWith.isNotEmpty()) " — kept with ${d.keptWith.joinToString(", ")}" else "") + "\n")
    r.append("\n## The lenses, as she is handed them\n\n")
    for (l in lenses) {
        r.append("### ${l.name}\n\nIts places: " + l.places.entries.joinToString("; ") { "${it.key} ${it.value}" } + "\n\n```\n" + Chats.withFiles("", listOf(handed.getValue(l.name))).trim() + "\n```\n\n")
    }
    r.append("## One placing turn, whole (p6, the first day)\n\nHer window: `$window`\n\n```\n" + placingTurn(lenses[0], nine[0]) + "\n```\n\n")
    File(out, "raw.md").writeText(r.toString())
    if (model == "dry") {
        println(r)
        return
    }

    ExperimentalFlags.enableBenchmark = true
    val runs = listOf(Triple("likeliest", true, 0), Triple("seed 0", false, 0), Triple("seed 2", false, 2))
    val engine = Engine(EngineConfig(modelPath = model, backend = Backend.CPU(), maxNumTokens = 8192, cacheDir = System.getProperty("pocket.cache") ?: Files.createTempDirectory("lens").toString()))
    engine.initialize()
    engine.use { e ->
        for (l in lenses) {
            r.append("## Through ${l.name}\n\n| Day | " + runs.joinToString(" | ") { it.first } + " |\n|---|" + "---|".repeat(runs.size) + "\n")
            val placed = LinkedHashMap<Day, List<String>>()
            val whys = StringBuilder()
            val replies = JsObj()
            for (d in nine) {
                val cells = runs.map { (label, greedy, seed) ->
                    val a = ask(e, window, placingTurn(l, d), greedy, seed, 400)
                    val at = placingsIn(a.reply)
                    replies["${d.date} $label"] = str(a.reply)
                    if (label == "likeliest") {
                        placed[d] = at.map { it.first }.filter { it in l.places }
                        whys.append("**${d.date} ${d.title}** (the likeliest word):\n\n" + a.reply.lines().filter { it.isNotBlank() }.joinToString("\n") { "> $it" } + "\n\n")
                    }
                    val named = at.joinToString(", ") { (a2, _) -> if (a2 in l.places) "$a2 ${l.places[a2]}" else "$a2 (no place)" }
                    "${named.ifEmpty { "—" }} <br><sub>${"%.0f".format(a.secs)} s, read ${a.read}</sub>"
                }
                r.append("| ${d.date} ${d.title} | " + cells.joinToString(" | ") + " |\n")
                File(out, "raw.md").writeText(r.toString())
            }
            File(out, "replies-${l.name}.json").writeText(stringify(replies)!!)
            val read = reading(l, placed)
            File(out, "reading-${l.name}.json").writeText(stringify(read)!!)
            val counts = l.places.keys.associateWith { a -> placed.values.count { a in it } }
            r.append("\nAcross the nine (the likeliest word): " + counts.entries.joinToString("; ") { "${it.key} ${l.places[it.key]} ${it.value}" } + "\n\n")
            r.append("### Her why, through ${l.name}\n\n").append(whys)
            File(out, "raw.md").writeText(r.toString())
        }
    }
    println("Written to ${out.path}")
}
