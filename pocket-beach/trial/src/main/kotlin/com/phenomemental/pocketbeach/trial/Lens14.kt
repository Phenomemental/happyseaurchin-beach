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
 * Lenses (1 December): whether one mechanism serves any framework. The same
 * nine of his kept days, read from his two nows as pscale blocks (Sundial's
 * own now, and his now on the beach), are read through three lens blocks, each
 * a pscale block as it stands or built as the beach builds one:
 *   p6, as Sundial ships it (its six places at 1.1 to 2.3);
 *   recovery-capital, the flower's law exactly as written (its nine petals
 *     wrapped into its opening when it grew past nine, the tenth at 1.1, how
 *     the flower is kept at 2);
 *   flower-names, the flower's ten petal names alone, in the same shape.
 * Each lens is handed her as the app reads a block in, beside one day, with
 * cook 6.2's own line for the ring: name every place the day's words plainly
 * touch, by its address. Run as Keep today runs (the likeliest word, the
 * Write job's 8,192) and twice at her Talk settings (seeds 0 and 2), to see
 * how firm each placing is. Each lens's reading is kept as a pscale block at
 * the lens's own addresses, a piece beneath each place for each day that
 * touched it, as his P6 holds its pieces; then the quiet places, and a
 * greeting leaning to them, as cook 6.3 asks it. Nothing is written to the
 * beach.
 *
 *   gradlew :trial:run -Ptrial -PmainClass=com.phenomemental.pocketbeach.trial.Lens14Kt --args="<E4B.litertlm|dry> <blocks dir> <out dir>"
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
        Day(d.date!!, d.address, opening, words, read.places.map { Mark.POOLS[it - 1].at })
    }
}

/** The flower's ten petal names alone, built in the flower's own shape: the first nine wrapped into the opening, the tenth at 1.1. */
private fun flowerNames(flower: JsObj): JsObj {
    val inner = flower["_"] as JsObj
    val opening = JsObj.of("_" to str("Recovery capital, as a lens: each member's own flower of ten petals, each named in the member's own voice."))
    for (d in '1'..'9') opening["$d"] = str(placeName(inner["$d"]))
    return JsObj.of(
        "_" to opening,
        "1" to JsObj.of("_" to str("The tenth, beyond the first nine."), "1" to str(placeName(nodeAt(flower, "11")))),
    )
}

private fun lenses(dir: File): List<Lens> {
    val p6 = parseJson(File(dir, "p6.json").readText()) as JsObj
    val flower = parseJson(File(dir, "recovery-capital.json").readText()) as JsObj
    val names = flowerNames(flower)
    File(dir, "flower-names.json").writeText(stringify(names)!!)
    val p6Places = listOf("1.1", "1.2", "1.3", "2.1", "2.2", "2.3")
    // As bsp writes them: the flower grew past nine, so its floor is 2 and its petals sit at 01 to 09 and 11.
    val petals = (1..9).map { "0$it" } + "11"
    return listOf(
        Lens("p6", p6, p6Places.associateWith { placeName(nodeAt(p6, it)) }),
        Lens("recovery-capital", flower, petals.associateWith { placeName(nodeAt(flower, it)) }),
        Lens("flower-names", names, petals.associateWith { placeName(nodeAt(names, it)) }),
    )
}

/** Cook 6.2's line for the ring, made for any lens. */
private fun placingLine(lens: String) =
    "(The app: he is keeping this day. Name every place of the block $lens that the day's words plainly touch, one or more, never ranked, by its address: " +
        "a place counts only where his words are plainly in it. Write only the addresses, separated by commas.)"

/** Cook 6.3's greeting line, leaning to the quiet places of a lens. */
private fun greetingLine(lens: String, quiet: List<String>) =
    "(The app: He has opened his sundial and hasn't spoken yet today. Through the block $lens, these of its places stayed quiet over his last nine days: " +
        quiet.joinToString("; ") + ". Ask him one question about today, from one of those places. Speak to him as you. Put the word you in your question. " +
        "Never use his name. One question only.)"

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

/** The addresses in her reply, as written: "1.1", "03", "11", "1". */
private fun addressesIn(reply: String): List<String> = Regex("""(?<![\d.])\d+(?:\.\d+)?(?![\d.])""").findAll(reply).map { it.value }.distinct().toList()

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
    val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "shelf")))
    val now = ZonedDateTime.of(2026, 12, 1, 8, 30, 0, 0, LONDON_L)
    val (_, pages) = Bench.fixture(shelf, now.toInstant().toEpochMilli())
    val nine = days(dir)
    val lenses = lenses(dir)
    for (l in lenses) check(pages.carryOut(if (pages.exists(l.name)) pages.planWhole(l.name, l.block) else pages.planKeep(l.name, l.block)).ok) { "${l.name} couldn't be kept" }
    val handed = lenses.associate { l -> l.name to Chats.blockFile(pages, Region.POCKET, l.name)!! }
    val window = HerWindow.released(now)
    val dayWords = java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", java.util.Locale.UK)
    // The day as his now holds it: its line at its address on the clock.
    fun dayHanded(d: Day) = "\n\n(His day, ${dayWords.format(d.date)}, at ${d.address} in his now:)\n" + d.words
    fun placingTurn(l: Lens, d: Day) = HerWindow.releasedTurn(Chats.withFiles(placingLine(l.name), listOf(handed.getValue(l.name))) + dayHanded(d), now)

    val r = StringBuilder("# Lenses (raw)\n\nRun ${java.time.Instant.now()}, this machine's CPU, Gemma 4 E4B, thinking off, context 8,192.\n\n## The nine days\n\n")
    for (d in nine) r.append("- **${d.date}** (`${d.address}`) ${d.title}" + (if (d.keptWith.isNotEmpty()) " — kept with P6 ${d.keptWith.joinToString()}" else "") + "\n")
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
            for (d in nine) {
                val cells = runs.map { (label, greedy, seed) ->
                    val a = ask(e, window, placingTurn(l, d), greedy, seed, 64)
                    val at = addressesIn(a.reply)
                    if (label == "likeliest") placed[d] = at.filter { it in l.places }
                    val named = at.joinToString(", ") { a2 -> if (a2 in l.places) "$a2 ${l.places[a2]}" else "$a2 (no place)" }
                    "${named.ifEmpty { "—" }} <br><sub>“${a.reply.replace("\n", " / ").replace("|", "/").take(160)}”, ${"%.0f".format(a.secs)} s, read ${a.read}</sub>"
                }
                r.append("| ${d.date} ${d.title} | " + cells.joinToString(" | ") + " |\n")
                File(out, "raw.md").writeText(r.toString())
            }
            val read = reading(l, placed)
            File(out, "reading-${l.name}.json").writeText(stringify(read)!!)
            val counts = l.places.keys.associateWith { a -> placed.values.count { a in it } }
            r.append("\nAcross the nine (the likeliest word): " + counts.entries.joinToString("; ") { "${it.key} ${l.places[it.key]} ${it.value}" } + "\n\n")
            val least = counts.values.minOrNull() ?: 0
            val quiet = counts.filter { it.value == least }.keys.map { "${it} ${l.places[it]}" }
            r.append("Quiet: ${quiet.joinToString("; ")} (${least} of 9).\n\n")
            for ((label, greedy, seed) in runs) {
                val g = ask(e, window, HerWindow.releasedTurn(Chats.withFiles(greetingLine(l.name, quiet), listOf(handed.getValue(l.name))), now), greedy, seed, 120)
                r.append("- Greeting, $label: “${g.reply.replace("\n", " / ")}”\n")
            }
            r.append("\n")
            File(out, "raw.md").writeText(r.toString())
        }
    }
    println("Written to ${out.path}")
}
