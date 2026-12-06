package com.phenomemental.pocketbeach.bsp

/**
 * Sundial 0.13.21, coming back (Matthew, 6 December 2026: Sundial was removed
 * from his phone and put back, and opened empty; every block kept inside the
 * app had gone with it). His blocks are kept in a folder on the phone, his
 * shell and history among them, and a Sundial that opens with nothing inside
 * it looks there before it asks who he is: a Pocket Beach found is opened as
 * it stands.
 */
object Returning {
    /**
     * What a folder holds: whose it is ([handle], from its shell, else its one
     * passport; null when it names nobody), how many blocks, when the last was
     * written, and whether his shell is among them (a folder filled by 0.11 to
     * 0.13.20 has his passport but not his shell, which was kept inside the app).
     */
    class Found(val handle: String?, val blocks: Int, val lastWrittenMs: Long?, val hasShell: Boolean)

    /** Look at [folder], writing nothing; null when it holds no block. */
    fun look(folder: BlockStorage): Found? {
        val names = folder.names().filter { n -> folder.read(n)?.let { blockProblem(it) == null } == true }
        if (names.isEmpty()) return null
        fun handles(role: String) = names.filter { it.startsWith("$role:") }.map { it.removePrefix("$role:") }.filter { Hatch.handleRefusal(it) == null }.sorted()
        val passports = handles("passport")
        val shelled = handles("shell").firstOrNull { it in passports }
        val handle = shelled ?: passports.singleOrNull()
        val last = folder.stamps().touched.filterKeys { it in names }.values.mapNotNull(::parseIsoMs).maxOrNull()
        return Found(handle, names.size, last, shelled != null)
    }

    /**
     * Before his folder becomes the pocket again: the blocks inside the app
     * ([inside]) go with him. Each of his that [folder] doesn't hold is copied
     * into it and read back; each of the app's own ([routes]) goes to the
     * app's own region ([hidden]). A block the folder already holds is left
     * inside the app, unread, and named. Nothing inside the app is removed.
     * The names carried, and the names left.
     */
    fun bringIn(inside: BlockStorage, folder: BlockStorage, hidden: BlockStorage, routes: (String) -> Boolean): Pair<List<String>, List<String>> {
        val carried = mutableListOf<String>()
        val left = mutableListOf<String>()
        for (name in inside.names().sorted()) {
            val text = inside.read(name) ?: continue
            val to = if (routes(name)) hidden else folder
            if (to.read(name) != null) { if (to.read(name) != text && !routes(name)) left += name; continue }
            runCatching { to.write(name, text) }
            if (to.read(name) == text) carried += name else left += name
        }
        return carried to left
    }

    /**
     * His pocket made whole for [handle] once his folder is the pocket again:
     * of his shell, his history and his stash, whichever is missing is made
     * as the hatch makes it, his shell listing the blocks that stand; then the
     * app's own region is opened. Nothing that stands is changed. The blocks
     * made, or null with why not when his passport isn't there to make them for.
     */
    fun settle(handle: String, pages: Pages, storage: BlockStorage, nowMs: Long): Pair<List<String>, String?> {
        if (storage.read(Hatch.passportOf(handle)) == null) return emptyList<String>() to "There is no passport for $handle among these blocks."
        val made = mutableListOf<String>()
        val missing = listOf(
            Hatch.shellOf(handle) to { Hatch.shellBlock(handle, null, storage.names(), pages::floorOf, nowMs, "Made again on this phone at ${isoString(nowMs)}, from the blocks in his folder: Sundial had been removed, and his shell before was kept inside it.") },
            Hatch.historyOf(handle) to { Hatch.filled(Templates.HISTORY, handle, nowMs) },
            Hatch.stashOf(handle) to { Hatch.filled(Templates.STASH, handle, nowMs) },
        ).filter { (name, _) -> storage.read(name) == null }
        for ((name, block) in missing) {
            val done = pages.carryOut(pages.planKeep(name, block()))
            if (!done.ok) return made to "$name couldn't be made: ${done.problem ?: done.reply}"
            made += name
        }
        (storage as? RoutedStorage)?.open()
        return made to null
    }
}
