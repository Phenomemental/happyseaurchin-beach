package com.phenomemental.pocketbeach.bsp

/**
 * Sundial 0.13.9, part A (the app alone): three tiny blocks to show the app
 * driven by blocks, his own kernel and cook untouched. The test kernel lists
 * five actions, each naming a recipe in the test cook; each recipe is one to
 * three sentences the cook's walker carries out; the test block is what they
 * read, walk and add to. Each is a pscale block he can open and change in
 * the editor, and the app does what it then says, with no release.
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
    )

    fun cook(): JsObj = JsObj.of(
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
    )

    fun block(): JsObj = JsObj.of(
        "_" to str("The test block: a few parts to read, walk and add to."),
        "1" to str("The first part."),
        "2" to JsObj.of("_" to str("The second part, with places beneath."), "1" to str("The place at 2.1."), "2" to str("The place at 2.2.")),
        "3" to JsObj.of("_" to str("The third part: lines added here on your yes.")),
    )

    /** The three, by name, in the order they are made. */
    fun all(): List<Pair<String, JsObj>> = listOf(KERNEL to kernel(), COOK to cook(), BLOCK to block())
}
