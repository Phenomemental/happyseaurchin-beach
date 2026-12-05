package com.phenomemental.pocketbeach.bsp

/**
 * Sundial 0.13.20, his roster (agreed with Matthew on 5 December: "David
 * uses all sorts of names. So how do I as a user navigate? I don't see what
 * I need to see"): his blocks in his own groups, each group a sentence of
 * his, kept at place 6 of his shell, where David keeps his own
 * (shell:happyseaurchin 6: "THE ROSTER … what David owns, read when you need
 * to find something"). Every list of blocks in Sundial is drawn from it.
 *
 * - A group is a place beneath 6: its own line says what its blocks are for;
 *   the lines beneath it are block names (a name may carry a note after
 *   " — ", as a shell's manifest does). A group holds nine, as any place does.
 * - Which block is in which group is the roster's to say and his to change by
 *   editing a line. The app's code decides it once only, in the draft he is
 *   shown for his yes ([draft]); from then on nothing here reads a block's
 *   name to place it.
 * - A block of his that no group names is never left out of view: it is
 *   listed as not yet placed ([View.unplaced]). David's own roster was found
 *   on 18 August 2026 to have "silently stopped tracking David's own blocks".
 * - A line of the roster that names no block he has (a block since renamed or
 *   removed, or his old three lines at 6 from before 0.12) is shown nowhere
 *   and left as it stands.
 */
object Roster {
    /** The roster's place in his shell: David's own. */
    const val PLACE = "6"

    /** A group as the lists show it: where it stands ("6.3"), its sentence, and the blocks of his it names, in its order. */
    class Group(val address: String, val sentence: String, val blocks: List<String>)

    /** His roster read against the blocks he has: its groups, and the blocks no group names. */
    class View(val groups: List<Group>, val unplaced: List<String>) {
        /** Whether a roster stands: at least one group names a block of his. */
        val stands: Boolean get() = groups.any { it.blocks.isNotEmpty() }
    }

    /** A roster line's block name: the words before a note. */
    fun nameOf(line: String): String = line.substringBefore(" —").substringBefore(" - ").trim()

    private fun lineOf(node: Js?): String? = when (node) {
        is JsStr -> node.value
        is JsObj -> collectUnderscore(node)
        else -> null
    }?.trim()?.takeIf { it.isNotEmpty() }

    /**
     * His roster as it stands at 6 of [shell], read against [names], the
     * blocks he has: each group with the blocks of his it names; then the
     * blocks no group names. A block named twice is shown in the first group
     * that names it.
     */
    fun view(shell: Js?, names: List<String>): View {
        val have = names.toSet()
        val placed = LinkedHashSet<String>()
        val groups = mutableListOf<Group>()
        val roster = (shell as? JsObj)?.get(PLACE) as? JsObj
        if (roster != null) for (k in ringBeneath(roster)) {
            val node = roster[k]
            // A block named at the roster's own level stands as a group of one, with no sentence of its own (David's 6.3, "marks").
            val own = lineOf(node)?.let(::nameOf)?.takeIf { it in have && (node !is JsObj || ringBeneath(node).isEmpty()) }
            if (own != null) {
                if (placed.add(own)) groups += Group("$PLACE.$k", "", listOf(own))
                continue
            }
            val group = node as? JsObj ?: continue
            val blocks = ringBeneath(group).mapNotNull { lineOf(group[it])?.let(::nameOf) }.filter { it in have && placed.add(it) }
            groups += Group("$PLACE.$k", lineOf(group).orEmpty(), blocks)
        }
        return View(groups.filter { it.blocks.isNotEmpty() || it.sentence.isNotEmpty() }, names.filter { it !in placed })
    }

    /** What stands at 6 of [shell] now, as lines, when it is no roster of his blocks: shown before a draft replaces it. Empty when 6 is free. */
    fun standing(shell: Js?, names: List<String>): List<String> {
        val at = (shell as? JsObj)?.get(PLACE) ?: return emptyList()
        if (view(shell, names).stands) return emptyList()
        val node = at as? JsObj ?: return listOfNotNull(lineOf(at))
        return listOfNotNull(lineOf(node)) + ringBeneath(node).mapNotNull { lineOf(node[it]) }
    }

    /** A drafted group: its sentence and its blocks. */
    class Drafted(val sentence: String, val blocks: List<String>)

    /**
     * A first roster, drafted from the blocks he has for his yes: who he is,
     * what is kept over time, his days and his hand, the engine, then his own
     * blocks nine to a group. This is the one time the app's code places a
     * block by what it knows of it; his yes makes the roster his, and from
     * then it is read, never drafted again. [who] is his name as his passport
     * gives it, or his handle. Blocks past what nine groups of nine hold stay
     * not yet placed, and are listed so.
     */
    fun draft(names: List<String>, handle: String, who: String, isClock: (String) -> Boolean): List<Drafted> {
        val left = names.distinct().toMutableList()
        fun take(pick: (String) -> Boolean): List<String> = left.filter(pick).also { left.removeAll(it) }
        val out = mutableListOf<Drafted>()
        // Nine to a group, as a place holds; what a group can't hold goes in another beside it, while there is room for one.
        fun group(sentence: String, more: String, blocks: List<String>) =
            blocks.chunked(9).forEachIndexed { i, chunk -> if (out.size < 9) out += Drafted(if (i == 0) sentence else more, chunk) }
        group("Who $who is: the passport others read, and the shell that lists these blocks.", "More of who $who is.", take { it == Hatch.passportOf(handle) || it == Hatch.shellOf(handle) })
        group("What is kept over time: the history Sundial writes, and the stash of notes kept by choice.", "More of what is kept over time.", take { it == Hatch.historyOf(handle) || it == Hatch.stashOf(handle) })
        group("The days and the hand: what $who is about at each scale, and what is held toward doing.", "More of the days and the hand.", take { isClock(it) || it == Days.aheadOf(handle) || it == Days.p6Of(handle) })
        group("The engine: the blocks that say what Sundial does, each one $who's to change.", "More of the engine's blocks.", take { Engine.isEngine(it, handle) })
        group("$who's own writing and working blocks.", "More of $who's own blocks.", left.sorted())
        return out
    }

    /** The roster's own line, in a draft. */
    fun opening(who: String) = "The roster: every block $who keeps, in $who's own groups. Each group's line says what its blocks are for; read here to find a block."

    /** [shell] with [drafted] at its place 6, whatever stood there: to be written whole on his yes, through the guard. */
    fun withDraft(shell: JsObj, who: String, drafted: List<Drafted>): JsObj {
        val out = parseJson(stringify(shell)!!) as JsObj
        out[PLACE] = JsObj.of(
            "_" to str(opening(who)),
            *drafted.take(9).mapIndexed { i, g -> "${i + 1}" to JsObj.of("_" to str(g.sentence), *g.blocks.take(9).mapIndexed { j, b -> "${j + 1}" to str(b) }.toTypedArray()) }.toTypedArray(),
        )
        return out
    }

    // ── set out for his yes, and written on it ──

    /** His roster drafted from what he has now, for his yes: who it speaks of, its groups, and the lines at 6 it would replace (none when 6 is free). */
    class Offer(val who: String, val groups: List<Drafted>, val replaces: List<String>)

    private fun clockIn(pages: Pages): (String) -> Boolean = { n -> (pages.whole(n) as? JsObj)?.let { Clock.isClock(n, floorDepth(it), collectUnderscore(it)) } == true }

    /** His blocks, by name, as every list has them: all that are his, never the app's own hidden ones. */
    fun his(pages: Pages): List<String> = pages.shore().mine.map { it.name }

    /** His roster as it stands, read against the blocks he has; before the hatch, no groups and every block not yet placed. */
    fun view(handle: String?, pages: Pages): View = view(handle?.let { pages.whole(Hatch.shellOf(it)) }, his(pages))

    /** A first roster for [handle], drafted from his blocks as they stand; null before the hatch. */
    fun offer(handle: String, pages: Pages): Offer? {
        val shell = pages.whole(Hatch.shellOf(handle)) as? JsObj ?: return null
        val names = his(pages)
        val who = Hatch.nameFromPassport(pages.position(Region.POCKET, Hatch.passportOf(handle))?.text, handle) ?: handle
        return Offer(who, draft(names, handle, who, clockIn(pages)), standing(shell, names))
    }

    /**
     * On his yes: [offer] written at 6 of his shell, the whole shell through
     * the guard (written only if it stands as it did when the offer was made
     * from it), with its entry in his history. Null when written, else why
     * not, in plain words.
     */
    fun make(handle: String, pages: Pages, offer: Offer): String? {
        val name = Hatch.shellOf(handle)
        val seen = pages.seen(name)
        val shell = seen.text?.let { runCatching { parseJson(it) }.getOrNull() } as? JsObj ?: return "your shell couldn't be read"
        val done = runCatching { pages.carryOut(pages.planWhole(name, withDraft(shell, offer.who, offer.groups)), seen) }.getOrNull()
        val problem = if (done?.ok == true) null else done?.problem ?: "your shell couldn't be written"
        Close.recordYes(
            handle, "his roster made, at 6 of his shell",
            if (problem == null) offer.groups.map { "his roster: “${it.sentence}” ${it.blocks.joinToString(", ")}" } else emptyList(), listOfNotNull(problem), pages,
        )
        return problem
    }

    /** On his tap: [block] placed in the group at [group] ("6.3") of his roster, a line added beneath it. Null when placed, else why not. */
    fun place(handle: String, pages: Pages, block: String, group: String): String? {
        val name = Hatch.shellOf(handle)
        val seen = pages.seen(name)
        val plan = pages.planAdd(name, group, block)
        plan.refusal?.let { return if (pages.room(name, group)?.landsAt == null) "that group holds nine already; choose another, or open your roster and make a new group" else it }
        val done = runCatching { pages.carryOut(plan, seen) }.getOrNull()
        return if (done?.ok == true) null else done?.problem ?: "your roster couldn't be written"
    }
}
