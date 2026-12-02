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
     * One of the nine circles: its [position] (1 to 9), its full [address] in
     * the block ("" where nothing stands), its line, how many lines stand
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

    /** The position (1 to 9) a line at [address] holds among its siblings, in a block whose floor is [floor]. */
    fun positionOf(address: String, floor: Int): Int? =
        runCatching { parseSpindle(address, floor).digits.lastOrNull()?.digitToInt() }.getOrNull()?.takeIf { it in 1..9 }

    /**
     * His block [name] at [address] ("" its opening): the centre its line,
     * the nine places the lines beneath it. Null when there is no such block
     * or place. [glow] is the place his next line would land in, when he is
     * writing there and a place is free.
     */
    fun block(pages: Pages, name: String, address: String = "", writingHere: Boolean = false): View? {
        val v = pages.position(Region.POCKET, name, address) ?: return null
        val places = (1..9).map { p ->
            val l = v.lines.firstOrNull { positionOf(it.address, v.floor) == p }
            Place(p, l?.address ?: "", l?.text, l?.beneath ?: 0, l != null)
        }
        val glow = if (!writingHere || v.full) null else places.firstOrNull { !it.written }?.position
        val trail = v.trail.mapNotNull { t -> positionOf(t.address, v.floor)?.let { Place(it, t.address, t.text, 0, true) } }
        return View(Kind.BLOCK, name, v.address, v.text, places, glow, trail = trail)
    }

    /** The positions (1 to 9) of [name]'s opening that hold a line: the small ring of dots beside it in Your blocks. */
    fun filled(pages: Pages, name: String): Set<Int> =
        runCatching { block(pages, name)?.places?.filter { it.written }?.map { it.position }?.toSet() }.getOrNull().orEmpty()
}
