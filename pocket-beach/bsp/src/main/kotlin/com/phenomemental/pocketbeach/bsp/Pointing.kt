package com.phenomemental.pocketbeach.bsp

/**
 * Sundial 0.13.10, pointing, not naming (spine:pocket-beach
 * 1.1111787199998922): he points at a block of his, or a place in it; the
 * app walks it and hands her the walk beside his words, and the walker stays
 * offered for that block. A pointer stays on until he lifts it, and more than
 * one may be on. Nothing is read in because his words matched a block's name.
 */
object Pointing {
    /**
     * What he points at: his block [block], and the place [address] in it ("" for the block itself). Sundial 0.13.20: [said],
     * the place in words where an address would say nothing to him ("today", "this week", "today, 03:47"), as his chip shows it.
     */
    data class Pointer(val block: String, val address: String = "", val said: String? = null) {
        /** As a chip says it: the place in words when it has them; else the block, and the place when there is one. */
        val chip: String get() = said ?: if (address.isEmpty()) block else "$block at $address"
    }

    /**
     * What the app walks for [p], to hand her beside his words: the block's
     * top lines as bsp() reads them, then its shape worked out by the app (as
     * talk about this gave her since Sundial 0.13.5); or the place walked to
     * (the path from the block's opening line down to it, then the lines
     * beneath it). Null when the block, or the place, no longer stands.
     *
     * Sundial 0.13.20 (his phone, 5 December): a pointer at his days hands her
     * his day in words ([clockSaid]), never the path down. Pointed at his note
     * in today, she was handed ten addresses, each "(nothing written here)",
     * above it; she copied them back garbled, called them "clean and
     * precise", and took 99 seconds.
     */
    fun walk(pages: Pages, p: Pointer, nowMs: Long = System.currentTimeMillis(), zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): Chats.Attached? {
        val block = pages.whole(p.block)
        if (block is JsObj && Clock.isClock(p.block, floorDepth(block), collectUnderscore(block))) {
            val at = p.address.ifEmpty { Keep.dayAddress(Keep.dayOf(nowMs)) }
            if (!at.all { it.isDigit() || it == '.' } || at.substringBefore('.').length != TEMPORAL_FLOOR) return null
            val where = Clock.rungSaid(at, Keep.dayOf(nowMs), zone)
            return Chats.Attached(p.block, clockSaid(block, at, nowMs, zone), block = true, whole = false, pointed = true, at = p.address, clock = where)
        }
        val text = if (p.address.isNotEmpty()) Walking.place(pages, p.block, p.address)
            else Chats.discText(pages, Region.POCKET, p.block)?.let { top -> pages.whole(p.block)?.let { top + "\n\n" + BlockShape.of(p.block, it) } ?: top }
        return text?.let { Chats.Attached(p.block, it, block = true, whole = false, pointed = true, at = p.address) }
    }

    // ── his days, in words (Sundial 0.13.20) ──

    private val HM = java.time.format.DateTimeFormatter.ofPattern("HH:mm", java.util.Locale.UK)

    /** The keys walked from a clock's root to [address], whatever its rung: a '0' digit is the underscore; the fine digits follow. */
    internal fun clockKeys(address: String): List<String> {
        val lv = Clock.level(address)
        return address.substringBefore('.').take(lv.coerceAtMost(TEMPORAL_FLOOR)).map { if (it == '0') "_" else "$it" } + address.substringAfter('.', "").map { "$it" }
    }

    /** One thing he wrote in his clock: where it stands, when, said as a time of day (or the part of the day, for a line with no moment of its own), and his words. */
    class Written(val address: String, val time: String, val words: String)

    /** When the line at [address] was written, as a time on his phone's clock: its own instant where one was kept with it, else the start of its beat or moment; a gathering by its name. */
    private fun timeOf(address: String, node: Js?, zone: java.time.ZoneId): String {
        Keep.instantOf(node)?.let { return HM.format(java.time.Instant.ofEpochMilli(it).atZone(zone)) }
        if (Clock.level(address) == 9) return DAY_PARTS.getOrNull(address[8] - '1') ?: ""
        return runCatching { HM.format(java.time.Instant.ofEpochMilli(addressToSpan(address).startMs).atZone(zone)) }.getOrDefault("")
    }

    /** Every line beneath the day, gathering, beat or moment at [address] in [clock], earliest first: his words, each with its time. */
    fun writtenBeneath(clock: JsObj, address: String, zone: java.time.ZoneId): List<Written> {
        val out = mutableListOf<Written>()
        fun under(node: Js?, at: String) {
            val o = node as? JsObj ?: return
            val lv = Clock.level(at)
            if (lv >= 13) return
            for (k in ringBeneath(o)) {
                val child = o[k]
                val next = when {
                    lv < 10 -> (at.take(lv) + k).padEnd(TEMPORAL_FLOOR, '0')
                    lv == 10 -> at.take(10) + "." + k
                    else -> at + k
                }
                Keep.lineOf(child)?.let { out += Written(next, timeOf(next, child, zone), it) }
                under(child, next)
            }
        }
        under(Keep.find(clock, clockKeys(address)), address)
        return out.sortedBy { it.address }
    }

    /**
     * The place [address] of his [clock], said in words for her (the entry
     * law, function:now 1: "said to a person, never carrying an address, a
     * block name or a link"; ways:clock 2: "a read at a rung arrives with
     * every coarser rung's voicing above it"): each rung above it that he has
     * written, coarsest first, by its name ("December 2026: …"); the place's
     * own line; and, for a day or a place within one, every line he wrote
     * beneath it, each with its time. For a week, month, season or year: the
     * lines one step beneath it, each by its name. A rung with nothing written
     * is not said at all, and no address is.
     */
    fun clockSaid(clock: JsObj, address: String, nowMs: Long, zone: java.time.ZoneId): String = buildString {
        val today = Keep.dayOf(nowMs)
        fun said(at: String) = Clock.rungSaid(at, today, zone)
        fun line(at: String) = Keep.lineOf(Keep.find(clock, clockKeys(at)))
        for (r in Clock.trail(address)) line(r)?.let { appendLine("${said(r)}: ${it.trim()}") }
        val own = line(address)
        val lv = Clock.level(address)
        val beneath = if (lv >= 8) writtenBeneath(clock, address, zone).map { "  ${it.time}  ${it.words.trim().replace("\n", "\n         ")}" }
            else (Keep.find(clock, clockKeys(address)) as? JsObj)?.let { o ->
                ringBeneath(o).mapNotNull { k -> ((address.take(lv) + k).padEnd(TEMPORAL_FLOOR, '0')).let { at -> line(at)?.let { "  ${said(at)}: ${it.trim()}" } } }
            }.orEmpty()
        // A beat is headed by its day and its part of the day; each line beneath carries its own time. Its start ("from 03:33")
        // is not said: on the laptop she took it for a time he had written at (trial/morning-0.13.20, the final arm's first run).
        val head = if (lv == 10) said(address.take(9) + "0") else said(address)
        when {
            own != null -> appendLine("$head: ${own.trim()}")
            beneath.isNotEmpty() -> appendLine("$head:")
            else -> appendLine("$head: he has written nothing here yet.")
        }
        beneath.forEach { appendLine(it) }
    }.trimEnd()

    /** A place in his clock he can point at from the sheet: where, how the sheet and his chip say it, and his words there. */
    class ClockPlace(val address: String, val said: String, val words: String?)

    /**
     * What he can point at in his [clock] today, in words: today itself; each
     * thing he wrote today, by its time; and each coarser rung he has written
     * (this week, this month, the season, the year). No address is shown him.
     */
    fun clockPlaces(clock: JsObj, nowMs: Long, zone: java.time.ZoneId): List<ClockPlace> {
        val today = Keep.dayOf(nowMs)
        val day = Keep.dayAddress(today)
        val out = mutableListOf(ClockPlace(day, "today", Keep.lineOf(Keep.find(clock, clockKeys(day)))))
        for (w in writtenBeneath(clock, day, zone)) out += ClockPlace(w.address, "today, ${w.time}", w.words)
        for (r in Clock.trail(day).reversed()) Keep.lineOf(Keep.find(clock, clockKeys(r)))?.let { out += ClockPlace(r, Clock.rungSaid(r, today, zone), it) }
        return out
    }

    /** The blocks the walker is offered for while [pointers] are on: each block pointed at, once. */
    fun offered(pointers: List<Pointer>): List<String> = pointers.map { it.block }.distinct()

    /**
     * The places he can point at in [block], beneath [address] ("" for its
     * parts): each its address, its words and how many lines stand beneath it,
     * as the point sheet lists them. Null when there is no such place.
     */
    fun places(pages: Pages, block: String, address: String = ""): List<Line>? =
        pages.position(Region.POCKET, block, address)?.lines
}
