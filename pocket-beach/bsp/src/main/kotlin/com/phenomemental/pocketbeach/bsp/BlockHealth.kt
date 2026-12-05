package com.phenomemental.pocketbeach.bsp

/**
 * Sundial 0.13.19, block health, Sundial's half (agreed with Matthew on
 * 4 December: "this is also what you should be building the block health
 * tool on … The better the blocks are written and structured, the better
 * Gemma can help with the writing").
 *
 * A block's health is how well it is written and structured, by the
 * teaching blocks well-formed and sunstone 8. The teaching splits its checks
 * by what can decide them (well-formed 3): the mechanical half, which a
 * program decides because the beach already does, and the interpretive half,
 * which only a reader decides. This is the mechanical half, read with the
 * beach's own rules:
 *
 * - shape: every key the underscore or a single digit 1 to 9, and no JSON
 *   written as text (well-formed 1.1, 1.2; the beach gate, [validateShape]);
 * - a summary owed: in a block that grows by adding, once nine entries are
 *   complete the next zero place owes a sentence saying what they add up to
 *   (block-conventions; the beach's own [Beach.owedSummaries]);
 * - a line with lines beneath it but no words of its own, which frames
 *   nothing (well-formed 2.1);
 * - a place with no room left, its nine places taken (sunstone 1.6): by nine
 *   lines, or by eight and, at 3, the time the line itself arrived.
 *
 * Nothing here changes a block: the marks are for him. Gemma's half, the
 * reading (well-formed 2), is a recipe in his cook, and comes after.
 */
object BlockHealth {
    enum class Kind { SHAPE, OWED, NO_WORDS, FULL }

    /**
     * One thing found, at the place [path] (digits from the opening, '0' the
     * underscore, "" the opening itself: the paths [BlockDial] walks), of
     * [kind], said in plain words with the teaching it comes from.
     */
    data class Mark(val path: String, val kind: Kind, val why: String)

    /** What was found in a block: its marks, and whether the beach would accept its shape. */
    data class Report(val marks: List<Mark>) {
        val sound: Boolean get() = marks.none { it.kind == Kind.SHAPE }
        fun at(path: String): List<Mark> = marks.filter { it.path == path }
    }

    /**
     * The block [block], named [name], read for its health. [owed] is what the
     * beach says is owed (slot, span), as [Beach.owedSummaries] gives it; a
     * clock (his now, his days) is read for its shape alone, its lines being
     * dates that frame by the calendar.
     */
    fun read(block: Js?, name: String, owed: List<Pair<String, String>>): Report {
        val o = block as? JsObj ?: return Report(listOf(Mark("", Kind.SHAPE, "This isn't a block the beach would accept: it has no opening line and no places.")))
        val marks = mutableListOf<Mark>()
        shapeFaults(o, "", "").forEach { (path, said) -> marks += Mark(path, Kind.SHAPE, "The beach would refuse this: $said (well-formed 1.1, 1.2).") }
        val floor = floorDepth(o)
        if (Clock.isClock(name, floor, collectUnderscore(o))) return Report(marks)
        val owedAt = owed.associate { (slot, over) -> slot.dropLast(1) to over }
        for ((path, over) in owedAt) marks += Mark(
            path, Kind.OWED,
            "A summary is owed here: the nine entries before it, $over, are complete. Say in one sentence what they add up to; " +
                "a summary is navigation, not decoration (block-conventions; sunstone 8.2).",
        )
        fun walk(node: Js?, path: String) {
            val n = node as? JsObj ?: return
            val kids = ringBeneath(n)
            if (kids.isNotEmpty() && path !in owedAt && collectUnderscore(n).isNullOrBlank()) marks += Mark(
                path, Kind.NO_WORDS,
                if (path.isEmpty()) "The block has no opening line, so nothing frames what is in it. Say what it is for, in a full sentence (well-formed 2.1)."
                else "This line has lines beneath it but no words of its own, so it frames nothing for them. Give it a full sentence that stands alone (well-formed 2.1).",
            )
            // Full as the beach finds it: no free digit (a line's own arrival time takes 3, as it does when the beach places a line).
            // A folded block's centre holds its first nine by the fold itself: that is not a place to write in, so it isn't marked.
            val centre = path.isNotEmpty() && path.all { it == '0' }
            if (!centre && (1..9).all { n.has("$it") }) marks += Mark(
                path, Kind.FULL,
                when {
                    path.isEmpty() && floor == 1 -> "Its opening holds nine lines, the most a place holds: the next line written at the opening folds the whole block one level deeper (sunstone 1.6)."
                    kids.size < 9 -> "This place is full: its ${kids.size} lines and, at 3, the time it arrived take all nine places. Write beneath one of its lines instead (sunstone 1.6)."
                    else -> "This place holds nine lines, the most a place holds: write beneath one of them instead (sunstone 1.6)."
                },
            )
            for (k in kids) walk(n[k], path + k)
            // A block whose opening has folded holds its first nine inside the centre: read them too.
            (n["_"] as? JsObj)?.takeIf { ringBeneath(it).isNotEmpty() }?.let { walk(it, path + "0") }
        }
        walk(o, "")
        return Report(marks)
    }

    /**
     * Every place where the beach gate would refuse [node]: a key that isn't
     * the underscore or a digit 1 to 9, or a string that is JSON of an object
     * or array. The same two tests as [validateShape], every fault rather than
     * the first, each said at the place it stands in ([path]) and by the key
     * path the gate names ([keys]).
     */
    internal fun shapeFaults(node: Js?, path: String, keys: String): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        when (node) {
            is JsStr -> validateShape(node, keys)?.let { out += path to it }
            is JsArr -> node.items.forEachIndexed { i, x -> out += shapeFaults(x, path, "$keys[$i]") }
            is JsObj -> for (k in node.keys()) {
                val at = if (keys.isNotEmpty()) "$keys.$k" else k
                if (k != "_" && !(k.length == 1 && k[0] in '1'..'9')) {
                    out += path to (validateShape(JsObj.of(k to str("")), keys) ?: "invalid key \"$at\"")
                    continue
                }
                out += shapeFaults(node[k], path + (if (k == "_") "0" else k), at)
            }
            else -> {}
        }
        return out
    }

    /**
     * Where a line written at [address] of [name] goes, as the beach would
     * place it: how many lines stand there now, the address it would land at,
     * and whether it would fold the block (at the opening, when the opening is
     * full). Beneath any other place, nine is the most: [landsAt] is null and
     * [folds] false.
     */
    data class Room(val used: Int, val landsAt: String?, val folds: Boolean)
}
