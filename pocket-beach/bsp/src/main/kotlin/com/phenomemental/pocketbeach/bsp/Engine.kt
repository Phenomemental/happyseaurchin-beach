package com.phenomemental.pocketbeach.bsp

/**
 * Sundial 0.13.17, Engine blocks (agreed with Matthew on 3 December: "it's
 * kernel, cook and recipes that we need to be clear about what's being
 * read"): whether his kernel and cook are running as his, what each moment
 * of Sundial runs, in plain words, the sentences a recipe can use, and which
 * of his blocks are the engine's rather than his portfolio's.
 */
object Engine {
    /** Whether his kernel and cook run as his ([own]), and the plain line that says so, or why the shipped copy runs instead. */
    class Status(val own: Boolean, val said: String, val notes: List<String>)

    /** A step of a recipe: its place and its sentence. */
    class Step(val at: String, val sentence: String)

    /**
     * One line of his kernel, read: [words], the moment in plain words; the kernel's own line at [at]; the recipe it runs
     * ([place], [recipe], its [steps]) when it names one; whether Sundial has the moment now ([runs]), and why not.
     */
    class Moment(val at: String, val words: String, val line: String, val place: String?, val recipe: String?, val steps: List<Step>, val runs: Boolean, val why: String?)

    /** Each of Sundial's moments, by the label its kernel line begins with: the plain words, and why not when Sundial has it no longer. */
    private val MOMENTS = listOf(
        Triple(Cook.WRITES, "When you write", null),
        Triple(Cook.GREET, "When Talk opens and nothing's been said today", null),
        Triple(Cook.CLOSE, "When a conversation with Gemma ends", null),
        Triple("A TAP ON A CARD", "When you tap Yes on a card a recipe set out", null),
        Triple("OPENING THE APP", "When Sundial opens", null),
        Triple(Cook.MESSAGE, "When you send a message in Talk", "Sundial doesn't ask the kernel about your messages yet: Talk goes straight to Gemma."),
        Triple(Cook.KEEP, "Keep today", "Sundial has no Keep today now."),
        Triple(Cook.LISTEN, "A shell lifted to your ear", "No screen in Sundial lifts a shell."),
    )

    private val RUNS = Regex("""Run (cook(?::[\w\-]+)?) (\d(?:\.\d)?)\.""")

    /** His engine as it stands: whether his own kernel and cook run, and what each line of his kernel runs. */
    fun read(handle: String, storage: BlockStorage, procedures: Shelf?): Pair<Status, List<Moment>> {
        val loaded = Cook.load(handle, storage, procedures)
        val notes = listOfNotNull(loaded.steps) + loaded.fellBack.values
        val status = when {
            !loaded.own -> Status(false, loaded.refusal ?: "Your cook isn't in your pocket yet, so the shipped copy runs.", notes)
            else -> Status(true, "Your kernel and cook are running as yours.", notes)
        }
        val kernel = storage.read(Cook.kernelOf(handle))?.let { runCatching { parseJson(it) }.getOrNull() } as? JsObj
            ?: procedures?.load(Cook.SHIPPED_KERNEL) as? JsObj
        return status to moments(kernel, loaded.parsed)
    }

    /** The lines of [kernel], each read against [cook], the cook that runs. */
    fun moments(kernel: JsObj?, cook: Cook.Parsed?): List<Moment> {
        kernel ?: return emptyList()
        return (1..9).mapNotNull { k ->
            val line = (kernel["$k"] as? JsStr)?.value ?: collectUnderscore(kernel["$k"]) ?: return@mapNotNull null
            val t = line.trim()
            val known = MOMENTS.firstOrNull { (label, _, _) -> t.startsWith(label) }
            val action = Regex("""^ACTION: (.+?)\.""").find(t)?.groupValues?.get(1)
            val words = known?.second ?: action?.let { "Your action “$it”, under + in Talk" } ?: t.substringBefore('.').lowercase().replaceFirstChar { it.uppercase() }
            val why = known?.third ?: if (known == null && action == null) "Sundial has no moment by this name." else null
            val m = RUNS.find(t)
            val place = m?.groupValues?.get(2)
            val proc = if (m != null && m.groupValues[1] == "cook") place?.let { cook?.procedures?.get(it) } else null
            Moment("$k", words, t, place?.let { (if (m.groupValues[1] == "cook") "cook " else m.groupValues[1] + " ") + it }, proc?.name,
                proc?.steps?.let(::every).orEmpty(), why == null, why)
        }
    }

    /** Sundial 0.13.23: every step of a recipe, the lines beneath a step too (3.21 and 3.22 beneath 3.2), in the order they stand. */
    private fun every(steps: List<Cook.Step>): List<Step> = steps.flatMap { listOf(Step(it.at, it.sentence)) + every(it.kids) }

    /** A sentence a recipe can use: what it does, and an example as it would stand in a cook. */
    class Sentence(val does: String, val example: String)

    /** The sentences his recipes can use, each with an example; the ones he is likeliest to want first. */
    val SENTENCES = listOf(
        Sentence("Say a line, in the app's own words", "SAY. Kept, as you wrote it."),
        Sentence("Read a block's opening line", "READ. Read the opening line of test:block. Carry it as THE LINE."),
        Sentence("Read one place of a block", "READ. Read 4 of test:block. Carry it as THE QUESTION."),
        Sentence("Walk to a place, as bsp() walks it", "WALK. Walk test:block to 2.1. Carry it as THE WALK."),
        Sentence("Set out a new line for your yes, then write it on your yes", "SET OUT. Set out “A line.” beneath 3 of test:block, for his yes.  On his yes, write it."),
        Sentence("Give Gemma one small job", "ASK HER. Hand her THE LINE and ask her: “Say in one sentence what this line says.” Carry her words as THE SENTENCE."),
        Sentence("Keep what you wrote (WRITE only, on your send)", "Keep THE WORDS whole at THE PLACE."),
        Sentence("Run another recipe", "Run cook 4."),
        Sentence("Note what was done, in your history", "ACCOUNT. What was done, in a line."),
        Sentence("End the whole walk", "Stop."),
    )

    /** Whether [name] is one of the engine's blocks (what Sundial and Gemma run on), not his portfolio's. */
    fun isEngine(name: String, handle: String): Boolean =
        name in Hatch.fourOf(handle) || name == Cook.cookOf(handle) || name == Cook.kernelOf(handle) || name == Days.p6Of(handle) ||
            name in TestRecipes.all().map { it.first } || name.startsWith("words:") || name.startsWith("kernel:") || name.startsWith("cook:") ||
            Hidden.routes(name)

    /** What an engine block is for, in plain words; null for one this version doesn't describe. */
    fun purpose(name: String, handle: String): String? = when {
        name == Cook.kernelOf(handle) -> "which recipe each moment in Sundial runs"
        name == Cook.cookOf(handle) -> "the recipes, each step a sentence"
        name == Hatch.passportOf(handle) -> "who you are, as the beach knows you"
        name == Hatch.shellOf(handle) -> "what Gemma wakes holding"
        name == Hatch.historyOf(handle) -> "a line for each conversation and each change"
        name == Hatch.stashOf(handle) -> "what you've set aside"
        name == Days.p6Of(handle) -> "the P6 places your earlier days were kept in"
        name in TestRecipes.all().map { it.first } -> "a small working example of recipes"
        name.startsWith("words:") -> "what Sundial says on its screens"
        else -> null
    }
}
