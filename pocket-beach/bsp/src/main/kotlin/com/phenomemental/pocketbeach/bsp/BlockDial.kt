package com.phenomemental.pocketbeach.bsp

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Sundial 0.13.13, the block being written (agreed with Matthew on
 * 2 December): held, the dial shows a block the way a block is made, its 0 at
 * the centre and its nine places round it, each the same size. "I think we
 * should consider the image as potential, so show 9 circles of equal size
 * around the edge. It's the block being written today."
 *
 * - Today is his now's day as the clock divides it: nine parts of 2 h 40 min
 *   each, by the beach's UTC (pscale://sundial), each part nine beats. A part
 *   is written when something he wrote today landed in it.
 * - Any block of his: its nine places at an address, each opening to the nine
 *   beneath it.
 *
 * Only his own lines are shown; no words of P6, which waits to come back as a
 * lens.
 */
object BlockDial {
    /** What the dial is showing: today, one part of today, or a block of his. */
    enum class Kind { TODAY, PART, BLOCK }

    /**
     * One of the nine circles: its [position] (1 to 9), its full [address]
     * (for today, "" where nothing is written), its line, how many lines stand
     * beneath it, and whether anything is written there. For today and its
     * parts, the stretch of the day it covers and what he wrote in it.
     */
    data class Place(
        val position: Int,
        val address: String,
        val text: String?,
        val beneath: Int,
        val written: Boolean,
        val fromMs: Long? = null,
        val toMs: Long? = null,
        val entries: List<Keep.Moment> = emptyList(),
        /** For a block, the keys walked from its opening to this place, as digits, '0' the underscore. */
        val path: String = "",
    )

    /**
     * What the dial draws: the [kind], the [block] ("now" for today), the
     * [address] shown (a part's digit for a part of today), the centre's own
     * line, the nine places in order, and [glow]: today's part or beat that is
     * now, or a block's place where his next line would land.
     */
    data class View(
        val kind: Kind,
        val block: String,
        val address: String,
        val centre: String?,
        val places: List<Place>,
        val glow: Int?,
        val day: LocalDate? = null,
        val trail: List<Place> = emptyList(),
        /** For a block, the keys walked from its opening to here, as digits, '0' the underscore: "", "1", "11", "0". */
        val path: String = "",
        /** For a block, whether this place's own line holds a block folded into it: its first nine, inside the centre. */
        val folded: Boolean = false,
    )

    private const val DAY_MS = 86_400_000.0
    private const val PART_MS = DAY_MS / 9
    private const val BEAT_MS = PART_MS / 9

    private fun dayStart(day: LocalDate): Long = day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    /** The part of the day (1 to 9) the instant [ms] falls in, as the clock's ninth digit has it. */
    fun partOf(ms: Long): Int = momentToAddress(ms)[8].digitToInt()

    /** The beat of its part (1 to 9) the instant [ms] falls in, as the clock's tenth digit has it. */
    fun beatOf(ms: Long): Int = momentToAddress(ms)[9].digitToInt()

    /** The stretch of [day] that its [part] (1 to 9) covers, from its first instant to the next part's. */
    fun partSpan(day: LocalDate, part: Int): Pair<Long, Long> {
        val s = dayStart(day)
        return (s + (part - 1) * PART_MS).toLong() to (s + part * PART_MS).toLong()
    }

    /** The stretch of [day]'s [part] that its [beat] (1 to 9) covers. */
    fun beatSpan(day: LocalDate, part: Int, beat: Int): Pair<Long, Long> {
        val s = dayStart(day) + (part - 1) * PART_MS
        return (s + (beat - 1) * BEAT_MS).toLong() to (s + beat * BEAT_MS).toLong()
    }

    private fun dayOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()

    /** Today, [day], as its nine parts, from what he wrote that day ([moments]); the part that is now glows. */
    fun today(day: LocalDate, moments: List<Keep.Moment>, nowMs: Long): View {
        val byPart = moments.filter { dayOf(it.atMs) == day }.sortedBy { it.atMs }.groupBy { partOf(it.atMs) }
        val places = (1..9).map { p ->
            val (from, to) = partSpan(day, p)
            val written = byPart[p].orEmpty()
            Place(p, if (written.isEmpty()) "" else "$p", null, written.map { beatOf(it.atMs) }.distinct().size, written.isNotEmpty(), from, to, written)
        }
        return View(Kind.TODAY, Days.NOW, "", null, places, partOf(nowMs).takeIf { dayOf(nowMs) == day }, day)
    }

    /** One [part] of [day], opened: its nine beats, each with what he wrote in it; the beat that is now glows. */
    fun part(day: LocalDate, part: Int, moments: List<Keep.Moment>, nowMs: Long): View {
        val inPart = moments.filter { dayOf(it.atMs) == day && partOf(it.atMs) == part }.sortedBy { it.atMs }
        val byBeat = inPart.groupBy { beatOf(it.atMs) }
        val places = (1..9).map { b ->
            val (from, to) = beatSpan(day, part, b)
            val written = byBeat[b].orEmpty()
            Place(b, if (written.isEmpty()) "" else "$part.$b", null, 0, written.isNotEmpty(), from, to, written)
        }
        val (from, to) = partSpan(day, part)
        val now = beatOf(nowMs).takeIf { dayOf(nowMs) == day && partOf(nowMs) == part }
        return View(Kind.PART, Days.NOW, "$part", null, places, now, day, listOf(Place(part, "$part", null, byBeat.size, inPart.isNotEmpty(), from, to, inPart)))
    }

    /**
     * His block [name], walked by [path] (digits from its opening, '0' the
     * underscore; "" the opening itself): the centre that place's own line,
     * the nine places the lines one step beneath it. Read from the block
     * itself, not its disc: a block whose opening has folded (a tenth line
     * added when its nine were full, so the whole block went into the centre
     * and its floor rose) still shows its top nine, and the nine it began
     * with are inside the centre ([View.folded]), opened by path "0".
     *
     * [writingAt] is the address the chip sends his words to in this block
     * ("" its opening), or null when it sends them elsewhere: then [View.glow]
     * is the place here his next line would land in, if it lands here.
     * Null when there is no such block or place.
     */
    fun block(pages: Pages, name: String, path: String = "", writingAt: String? = null): View? {
        val whole = pages.whole(name) ?: return null
        val floor = floorDepth(whole)
        var node: Js? = whole
        for (d in path) node = (node as? JsObj)?.get(if (d == '0') "_" else "$d") ?: return null
        val kids = ringBeneath(node).toSet()
        val obj = node as? JsObj
        val places = (1..9).map { p ->
            val child = obj?.takeIf { "$p" in kids }?.get("$p")
            Place(p, addressOf(path + p, floor), textOf(child), ringBeneath(child).size, child != null, path = path + p)
        }
        val trail = (1 until path.length).map { k -> path.take(k) }.map { t -> Place(t.last().digitToInt(), addressOf(t, floor), null, 0, true, path = t) }
        return View(
            Kind.BLOCK, name, if (path.isEmpty()) "" else addressOf(path, floor), textOf(node), places, glowIn(whole, floor, path, writingAt),
            // Folded only where something stands inside the centre: a block made with a deep floor (his now, on the clock) has an
            // underscore chain to its opening line and nothing beside it (Matthew's phone, 2 December: it opened to nothing).
            trail = trail, path = path, folded = (obj?.get("_") as? JsObj)?.let { ringBeneath(it).isNotEmpty() } == true,
        )
    }

    /** The full-width address of [path] in a block whose floor is [floor]: "3", "1.1" at floor 1; "10", "11", "03" at floor 2. */
    fun addressOf(path: String, floor: Int): String = fullWidthAddress(path.toList(), floor)

    /** The path ('0' the underscore) an [address] of [name] walks; "" for its opening, or when it can't be read. */
    fun pathOf(pages: Pages, name: String, address: String): String {
        if (address.isEmpty()) return ""
        val floor = floorDepth(pages.whole(name) ?: return "")
        return runCatching { parseSpindle(address, floor).digits.joinToString("") }.getOrDefault("")
    }

    private fun textOf(node: Js?): String? = when (node) {
        is JsStr -> node.value
        else -> collectUnderscore(node)
    }

    /**
     * The place, among the nine at [path], his next line would land in when
     * he writes at [writingAt]: beneath a place, its first free digit; at the
     * opening, the block's next free slot, as the beach allocates it (none
     * when the opening is full and the next line would fold it).
     */
    private fun glowIn(whole: Js, floor: Int, path: String, writingAt: String?): Int? {
        writingAt ?: return null
        val slot = if (writingAt.isEmpty()) freeSlot(whole, floor) else {
            val at = runCatching { parseSpindle(writingAt, floor).digits.joinToString("") }.getOrNull() ?: return null
            if (at != path) return null
            var node: Js? = whole
            for (d in at) node = (node as? JsObj)?.get(if (d == '0') "_" else "$d") ?: return null
            val kids = ringBeneath(node).toSet()
            (1..9).firstOrNull { "$it" !in kids }?.let { at + it }
        } ?: return null
        return if (slot.length > path.length && slot.startsWith(path)) slot[path.length].digitToInt() else null
    }

    /** The first path of [levels] digits, none of them 0, where nothing stands beneath [node]: the beach's next zero-free slot. */
    private fun freeSlot(node: Js?, levels: Int): String? {
        if (node == null || node == JsNull) return "1".repeat(levels)
        if (levels == 0) return null
        val o = node as? JsObj ?: return null
        for (k in 1..9) freeSlot(o["$k"], levels - 1)?.let { return "$k$it" }
        return null
    }

    /** The positions (1 to 9) of [name]'s opening that hold a line: the small ring of dots beside it in Your blocks. */
    fun filled(pages: Pages, name: String): Set<Int> =
        runCatching { block(pages, name)?.places?.filter { it.written }?.map { it.position }?.toSet() }.getOrNull().orEmpty()
}
