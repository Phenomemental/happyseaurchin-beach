package com.phenomemental.pocketbeach.bsp

/**
 * Sundial 0.13.10, pointing, not naming (spine:pocket-beach
 * 1.1111787199998922): he points at a block of his, or a place in it; the
 * app walks it and hands her the walk beside his words, and the walker stays
 * offered for that block. A pointer stays on until he lifts it, and more than
 * one may be on. Nothing is read in because his words matched a block's name.
 */
object Pointing {
    /** What he points at: his block [block], and the place [address] in it ("" for the block itself). */
    data class Pointer(val block: String, val address: String = "") {
        /** As a chip says it: the block, and the place when there is one. */
        val chip: String get() = if (address.isEmpty()) block else "$block at $address"
    }

    /**
     * What the app walks for [p], to hand her beside his words: the block's
     * top lines as bsp() reads them, then its shape worked out by the app (as
     * talk about this gave her since Sundial 0.13.5); or the place walked to
     * (the path from the block's opening line down to it, then the lines
     * beneath it). Null when the block, or the place, no longer stands.
     */
    fun walk(pages: Pages, p: Pointer): Chats.Attached? {
        val text = if (p.address.isNotEmpty()) Walking.place(pages, p.block, p.address)
            else Chats.discText(pages, Region.POCKET, p.block)?.let { top -> pages.whole(p.block)?.let { top + "\n\n" + BlockShape.of(p.block, it) } ?: top }
        return text?.let { Chats.Attached(p.block, it, block = true, whole = false, pointed = true, at = p.address) }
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
