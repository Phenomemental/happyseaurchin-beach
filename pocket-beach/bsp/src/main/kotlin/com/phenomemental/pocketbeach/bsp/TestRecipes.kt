package com.phenomemental.pocketbeach.bsp

/**
 * Sundial 0.13.9, part A (the app alone): three tiny blocks to show the app
 * driven by blocks, his own kernel and cook untouched. The test kernel lists
 * five actions, each naming a recipe in the test cook; each recipe is one to
 * three sentences the cook's walker carries out; the test block is what they
 * read, walk and add to. Each is a pscale block he can open and change in
 * the editor, and the app does what it then says, with no release.
 * Sundial 0.13.10, part B: two more, each giving Gemma one small job with
 * the material the recipe names (B1, a sentence about a line; B5, a question
 * about today from a place's question), and the test block's question for
 * the day for B5 to read.
 */
object TestRecipes {
    const val KERNEL = "kernel:test"
    const val COOK = "cook:test"
    const val BLOCK = "test:block"

    fun kernel(): JsObj = JsObj.of(
        "_" to str("The test kernel: each part an action the app offers you, by its own words, and the recipe it runs in cook:test. Change a line and the action changes."),
        "1" to str("ACTION: Hello. Run cook:test 1."),
        "2" to str("ACTION: Read the test block. Run cook:test 2."),
        "3" to str("ACTION: Walk to 2.1. Run cook:test 3."),
        "4" to str("ACTION: Add a line. Run cook:test 4."),
        "5" to str("ACTION: A bad step. Run cook:test 5."),
        "6" to str("ACTION: Her sentence about a line. Run cook:test 6."),
        "7" to str("ACTION: Her question for today. Run cook:test 7."),
    )

    /** The test cook; [questionAt], where the test block's question for the day stands, for recipe 7 to read. */
    fun cook(questionAt: String = QUESTION_AT): JsObj = JsObj.of(
        "_" to str("The test cook: each part a recipe, each step a sentence the app carries out."),
        "1" to JsObj.of("_" to str("HELLO — the app speaks from a recipe."), "1" to str("SAY. Hello from your cook.")),
        "2" to JsObj.of(
            "_" to str("READ — the app reads a block's opening line."),
            "1" to str("READ. Read the opening line of test:block. Carry it as THE LINE."),
            "2" to str("SAY. THE LINE."),
        ),
        "3" to JsObj.of(
            "_" to str("WALK — the app walks to a place, as bsp() walks it."),
            "1" to str("WALK. Walk test:block to 2.1. Carry it as THE WALK."),
            "2" to str("SAY. THE WALK."),
        ),
        "4" to JsObj.of(
            "_" to str("ADD — nothing is written without your yes."),
            "1" to str("SET OUT. Set out “A line added by the test cook.” beneath 3 of test:block, for his yes."),
            "2" to str("On his yes, write it."),
            "3" to str("ACCOUNT. A line added beneath 3 of test:block, on his yes."),
        ),
        "5" to JsObj.of(
            "_" to str("A BAD STEP — a step the app can't read stops the action, and the app says why."),
            "1" to str("SAY. This comes first."),
            "2" to str("FROBNICATE. Frobnicate the test block."),
        ),
        "6" to JsObj.of(
            "_" to str("HER SENTENCE — she uses only what she's handed."),
            "1" to str("READ. Read the opening line of test:block. Carry it as THE LINE."),
            "2" to str("ASK HER. Hand her THE LINE and ask her: “Tell him in one sentence, in your own words, what this line says, adding nothing that isn't in it.” Carry her words as THE SENTENCE."),
        ),
        "7" to JsObj.of(
            "_" to str("HER QUESTION — handed a place's question, she asks one question about today, in her own words."),
            "1" to str("READ. Read $questionAt of test:block. Carry it as THE QUESTION."),
            "2" to str("ASK HER. Hand her THE QUESTION and ask her: “This is a question from his block. Ask him one question about today, in your own words, drawn from it. Write only your question.” Carry her words as THE ASKED."),
        ),
    )

    fun block(): JsObj = JsObj.of(
        "_" to str("The test block: a few parts to read, walk and add to."),
        "1" to str("The first part."),
        "2" to JsObj.of("_" to str("The second part, with places beneath."), "1" to str("The place at 2.1."), "2" to str("The place at 2.2.")),
        "3" to JsObj.of("_" to str("The third part: lines added here on your yes.")),
        QUESTION_AT to str(QUESTION),
    )

    /** Sundial 0.13.10: the test block's question for the day, and where it stands in a test block made fresh. */
    const val QUESTION = "A question for the day: what did you make or mend with your own hands?"
    const val QUESTION_AT = "4"

    /** The three, by name, in the order they are made. */
    fun all(): List<Pair<String, JsObj>> = listOf(KERNEL to kernel(), COOK to cook(), BLOCK to block())

    /**
     * Sundial 0.13.10: the test recipes brought up to date, his own changes
     * kept. [had] gives each block as it stands in his pocket, null when it
     * isn't there. A block that isn't there is made as it ships; a block that
     * is gets only the parts it lacks, each part he has changed left as he has
     * it. The question for the day goes at 4 of the test block, or at the
     * first free part when he has put something of his own there, and recipe
     * 7 reads it there. Only the blocks that change, each whole, in order.
     */
    fun upToDate(had: (String) -> JsObj?): List<Pair<String, JsObj>> {
        val out = mutableListOf<Pair<String, JsObj>>()
        val block = had(BLOCK)
        var questionAt = QUESTION_AT
        if (block == null) out += BLOCK to block()
        else {
            val merged = deepCopy(block) as JsObj
            val shipped = block()
            for (k in (1..9).map { "$it" }) if (k != QUESTION_AT && !merged.has(k) && shipped.has(k)) merged[k] = deepCopy(shipped[k]!!)
            val standing = (1..9).map { "$it" }.firstOrNull { k -> textOf(merged[k]) == QUESTION }
            questionAt = standing ?: (listOf(QUESTION_AT) + (1..9).map { "$it" }).firstOrNull { !merged.has(it) } ?: QUESTION_AT
            if (standing == null && !merged.has(questionAt)) merged[questionAt] = str(QUESTION)
            if (stringify(merged) != stringify(block)) out += BLOCK to merged
        }
        for ((name, shipped) in listOf(KERNEL to kernel(), COOK to cook(questionAt))) {
            val now = had(name)
            if (now == null) { out += name to shipped; continue }
            val merged = deepCopy(now) as JsObj
            for (k in (1..9).map { "$it" }) if (!merged.has(k) && shipped.has(k)) merged[k] = deepCopy(shipped[k]!!)
            if (stringify(merged) != stringify(now)) out += name to merged
        }
        return listOf(KERNEL, COOK, BLOCK).mapNotNull { n -> out.firstOrNull { it.first == n } }
    }

    private fun textOf(v: Js?): String? = (v as? JsStr)?.value ?: (v as? JsObj)?.let { collectUnderscore(it) }
}
