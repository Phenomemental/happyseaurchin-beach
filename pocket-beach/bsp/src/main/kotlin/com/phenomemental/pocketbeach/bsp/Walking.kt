package com.phenomemental.pocketbeach.bsp

/**
 * Sundial 0.13, the walk (spine:pocket-beach 1.1111787199994 and
 * 1.1111787199995): the walk she asks for, checked against the block before
 * it is walked, and what she is handed back, readable text in the block's own
 * structure, never JSON. Sundial 0.13.10, pointing (1.1111787199998922): the
 * walker is offered for the blocks he points at, and only those; no block is
 * offered because his words matched its name.
 */
object Walking {
    /**
     * The block her call names, among [offered] (the blocks he points at):
     * the name as it is, in any capitals, or with his handle after it ("passport"
     * for "passport:Phenomemental"); null when it isn't one of them.
     */
    fun resolve(asked: String?, offered: List<String>, handle: String?): String? {
        val a = asked?.trim()?.removePrefix("pocket/")?.takeIf { it.isNotEmpty() } ?: return offered.singleOrNull()
        offered.firstOrNull { it.equals(a, ignoreCase = true) }?.let { return it }
        return offered.firstOrNull { n -> handle != null && n.equals("$a:$handle", ignoreCase = true) }
    }

    /**
     * Sundial 0.13.11: her call as it came, for the log: each argument as she sent it, a number bare and words in quotes, so a
     * walk to 2 she asked for as 2.1 can be told from one she asked for as 2.
     */
    fun asked(arguments: Map<String, Any?>): String =
        "bsp(" + arguments.entries.joinToString(", ") { (k, v) -> "$k " + when (v) { null -> "null"; is Number, is Boolean -> v.toString(); else -> "“$v”" } } + ")"

    /** What the walk she asked for came to: the block, the address, and what she is handed. */
    class Walked(val block: String?, val spindle: String?, val text: String, val found: Boolean, private val inWords: String? = null) {
        /** What she walked: the block, and the address when she gave one; for his days, the place in words. */
        val chip: String get() = inWords ?: (block + (spindle?.let { " at $it" } ?: ""))

        /** The chip on her reply, in words: "walked membership at 2.2", or for a walk the guard refused, "looked for 2.9 in membership". */
        val said: String get() = when {
            found -> "walked $chip"
            else -> "looked for ${spindle?.let { "$it in " }.orEmpty()}${block ?: "a block"}"
        }
    }

    /**
     * Walk [arguments] (her call's, as the engine handed them) in [pages], his
     * pocket, among the blocks he points at ([offered]). The guard first: the
     * block must be one he points at, and the spindle a place that stands in
     * it; otherwise nothing is walked and she is told plainly there is no such
     * place, to answer without it.
     */
    fun walk(
        pages: Pages, arguments: Map<String, Any?>, offered: List<String>, handle: String?,
        nowMs: Long = System.currentTimeMillis(), zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    ): Walked {
        val asked = arguments["block"]?.toString()
        val block = resolve(asked, offered, handle) ?: return Walked(asked, null, "There is no block called ${asked ?: "that"} among those he points at (${offered.joinToString()}). Answer him without it.", false)
        val spindle = when (val s = arguments["spindle"]) {
            null -> null
            is Number -> s.toString()
            else -> s.toString().trim().takeIf { it.isNotEmpty() && it != "null" }
        }
        // Sundial 0.13.20: his days, walked, are handed her in words, as a pointer at them is (Pointing.clockSaid): a place on the
        // clock she names, else today. Never the path down as addresses. Tested on the laptop (trial/morning-0.13.20): with the
        // walker not offered for his days she opened nine replies in ten with a stage direction; offered, none in ten, but handed
        // the path down she gave an address back in three.
        val whole = pages.whole(block)
        if (whole is JsObj && Clock.isClock(block, floorDepth(whole), collectUnderscore(whole))) {
            val named = spindle?.replace(",", "")?.takeIf { s -> s.all { it.isDigit() || it == '.' } && s.count { it == '.' } <= 1 && s.substringBefore('.').length == TEMPORAL_FLOOR }
            val at = named ?: Keep.dayAddress(Keep.dayOf(nowMs))
            val where = Clock.rungSaid(at, Keep.dayOf(nowMs), zone)
            return Walked(block, null, "(His days, read by the app at $where: his own words, each with the time he wrote it.)\n" + Pointing.clockSaid(whole, at, nowMs, zone), true, "his days at $where")
        }
        val attention = when (val p = arguments["pscale_attention"]) {
            is Number -> p.toInt()
            null -> null
            else -> p.toString().trim().toIntOrNull()
        }
        if (spindle != null) {
            val bad = spindle.count { it == '.' } > 1 || !spindle.all { it.isDigit() || it == '.' || it == ',' }
            val view = if (bad) null else pages.position(Region.POCKET, block, spindle.replace(",", ""))
            if (view == null || view.address.isEmpty()) return Walked(block, spindle, "There is no place $spindle in his block $block. Answer him without it.", false)
            return Walked(block, view.address, readable(block, view, attention, pages.floorOf(block), pages.position(Region.POCKET, block)?.text), true)
        }
        val top = pages.position(Region.POCKET, block) ?: return Walked(block, null, "There is no block called $block in his pocket. Answer him without it.", false)
        return Walked(block, null, "(His block $block, as bsp() reads it: ${Chats.TOP_LINES}.)\n" + Chats.topLines(top), true)
    }

    /**
     * A place walked to, as readable text: the path from the opening line down
     * to it, each line indented by its depth, then the lines beneath it when
     * she asked deeper, as bsp() reads a pscale below the address's own (the
     * block's floor less the address's digits).
     */
    private fun readable(block: String, view: PositionView, attention: Int?, floor: Int, opening: String?): String = buildString {
        append("(His block $block, walked to ${view.address}: the path from its opening line down to it")
        // Sundial 0.13.10: with no pscale named, a place is walked with the lines beneath it, as a pointer at it is. On the
        // laptop (trial/ladder-b, B2), pointed at 2 and handed its lines, she walked 2 herself, was handed only "(2 beneath)",
        // and answered from that. A pscale named is read as bsp() reads it.
        val deeper = view.lines.isNotEmpty() && (attention == null || attention < floor - view.address.count { it.isDigit() })
        append(if (deeper) ", then the lines beneath it.)" else ".)")
        append("\n" + path(view, opening, deeper))
    }

    /**
     * Sundial 0.13.10: the place [address] in his block [block], as the app
     * walks it for a pointer: the path from the opening line down to it, then
     * the lines beneath it, each with how many stand beneath it. Null when the
     * block or the place doesn't stand.
     */
    fun place(pages: Pages, block: String, address: String): String? {
        val bad = address.count { it == '.' } > 1 || !address.all { it.isDigit() || it == '.' }
        val view = if (bad) null else pages.position(Region.POCKET, block, address)
        if (view == null || view.address.isEmpty()) return null
        return path(view, pages.position(Region.POCKET, block)?.text, deeper = true)
    }

    private fun path(view: PositionView, opening: String?, deeper: Boolean): String = buildString {
        append(opening ?: "(no opening line)")
        var depth = 1
        for (l in view.trail) {
            append("\n" + "  ".repeat(depth) + l.address + "  " + (l.text ?: "(nothing written here)"))
            depth++
        }
        append("\n" + "  ".repeat(depth) + view.address + "  " + (view.text ?: "(nothing written here)"))
        if (deeper) for (l in view.lines) append("\n" + "  ".repeat(depth + 1) + l.address + "  " + (l.text ?: "(nothing written here)") + (if (l.beneath > 0) "  (${l.beneath} beneath)" else ""))
        else if (view.lines.isNotEmpty()) append("\n" + "  ".repeat(depth + 1) + "(${view.lines.size} beneath)")
    }
}
