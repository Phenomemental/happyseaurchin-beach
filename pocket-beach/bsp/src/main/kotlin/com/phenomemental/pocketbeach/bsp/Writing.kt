package com.phenomemental.pocketbeach.bsp

import java.time.LocalDate

/**
 * Sundial 0.13.12, Write (agreed with Matthew on 2 December): what he writes
 * is kept whole, as he wrote it, where he chooses, and nothing else is done
 * to it: not cut into pieces, not placed, no words of hers added. Talk with
 * Gemma is talk, kept as conversation; writing is a page in a block. Any
 * analysis (a lens, P6) is a read of what is kept, later, never a way of
 * keeping it.
 *
 * Where it goes: today's page (his now at today, each entry at its minute,
 * as his days are kept), a place in one of his blocks (carrying on), or a
 * new block, his writing its opening line. A write anywhere but today's page
 * leaves one entry in his history, as every yes does, so the dial can count
 * the days he wrote anywhere and Carry on can offer the blocks he wrote in
 * last.
 */
object Writing {
    /** Where his words go: today's page, a place in a block ("" for beneath its opening line), or a new block by its name. */
    sealed class Into {
        object Today : Into()
        data class Block(val name: String, val address: String = "") : Into()
        data class New(val name: String) : Into()

        /** As the chip and the history say it. */
        val said: String get() = when (this) {
            Today -> "today's page"
            is Block -> if (address.isEmpty()) name else "$name at $address"
            is New -> "a new block, $name"
        }
    }

    /** What a write came to: where it landed (the address, "" for a new block's opening), or why it didn't. */
    class Wrote(val into: Into, val address: String?, val problem: String?) {
        val ok: Boolean get() = problem == null
    }

    /** The history entry's words for a write anywhere but today's page; every such entry begins "On his yes: wrote ". */
    const val WROTE = "wrote "

    /**
     * Write [words] whole into [into], at [atMs]. Today's page: his now at
     * today, the entry at its minute (Keep.moment), the block written whole
     * through the guard. A block: a new line beneath [Into.Block.address].
     * A new block: [words] its opening line. Elsewhere than today, one entry
     * in [handle]'s history says where.
     */
    fun write(pages: Pages, storage: BlockStorage, handle: String?, into: Into, words: String, atMs: Long): Wrote {
        val w = words.trim()
        if (w.isEmpty()) return Wrote(into, null, "There's nothing written yet.")
        val result = when (into) {
            Into.Today -> {
                val clock = storage.read(Days.NOW)?.let { runCatching { parseJson(it) }.getOrNull() } as? JsObj ?: Landing.emptyClock(Days.NOW_OPENING)
                val landed = Keep.moment(clock, Keep.Moment(w, atMs))
                if (landed.already) return Wrote(into, landed.address, null)
                val done = pages.carryOut(pages.planWhole(Days.NOW, clock))
                Wrote(into, landed.address, if (done.ok) null else done.problem ?: "it didn't land")
            }
            is Into.Block -> {
                // A place that is one line of words, nothing beneath it yet: made a node, its words its own line, so his
                // writing can stand beneath it (the beach refuses to bury a line's words under a wrap it never asked for).
                if (into.address.isNotEmpty()) {
                    val whole = pages.whole(into.name) as? JsObj
                    val at = whole?.let { runCatching { readAt(it, into.address) }.getOrNull() }
                    if (at is JsStr) {
                        val copy = deepCopy(whole) as JsObj
                        writeAt(copy, str(into.address), JsObj.of("_" to str(at.value)))
                        val made = pages.carryOut(pages.planWhole(into.name, copy))
                        if (!made.ok) return Wrote(into, null, made.problem ?: "the place couldn't take writing beneath it")
                    }
                }
                val done = pages.carryOut(pages.planAdd(into.name, into.address, w))
                Wrote(into, done.landsAt, if (done.ok) null else done.problem ?: "it didn't land")
            }
            is Into.New -> {
                val done = pages.carryOut(pages.planKeep(into.name, JsObj.of("_" to str(w))))
                Wrote(into, "", if (done.ok) null else done.problem ?: "it didn't land")
            }
        }
        if (result.ok && into != Into.Today && handle != null) {
            Close.recordYes(handle, WROTE + (if (into is Into.New) into.said else "in " + into.said), listOf(Cook.shortly(w)), emptyList(), pages)
        }
        return result
    }

    /** One write recorded in his history: when, and where. */
    data class Written(val atMs: Long, val where: String)

    /** Every write anywhere but today's page that his [history] records, oldest first. */
    fun written(history: Js?): List<Written> {
        val out = mutableListOf<Written>()
        fun walk(n: Js?) {
            val o = n as? JsObj ?: return
            val line = (o["_"] as? JsStr)?.value
            val at = (o["3"] as? JsStr)?.value?.let(::parseIsoMs)
            if (line != null && at != null && line.startsWith("On his yes: $WROTE")) out += Written(at, line.removePrefix("On his yes: $WROTE").trimEnd('.'))
            for (k in o.keys()) if (k != "3") walk(o[k])
        }
        walk(history)
        return out.sortedBy { it.atMs }
    }

    /** The days he wrote anywhere but today's page, by the beach's day (UTC), each with where. */
    fun daysElsewhere(history: Js?): Map<LocalDate, List<String>> =
        written(history).groupBy({ Keep.dayOf(it.atMs) }, { it.where })

    /** The blocks he wrote in last, newest first, each once: Carry on offers these first. */
    fun recent(history: Js?, standing: (String) -> Boolean): List<String> =
        written(history).asReversed().mapNotNull { w ->
            when {
                w.where.startsWith("in ") -> w.where.removePrefix("in ").substringBefore(" at ")
                w.where.startsWith("a new block, ") -> w.where.removePrefix("a new block, ")
                else -> null
            }
        }.distinct().filter(standing)

    /**
     * [days] (his now's) with the days he wrote only elsewhere added, each a
     * day of his with no line and no moment, so the dial and Your days count
     * every day he wrote, wherever.
     */
    fun withDaysElsewhere(days: List<Keep.KeptDay>, history: Js?, today: LocalDate): List<Keep.KeptDay> {
        val had = days.mapNotNull { it.date }.toSet()
        val more = daysElsewhere(history).filterKeys { it !in had && !it.isAfter(today) }.map { (d, where) ->
            Keep.KeptDay(Days.dayAddress(d), null, emptyList(), emptyList(), null, elsewhere = where)
        }
        return (days + more).sortedBy { it.address }
    }
}
