package com.phenomemental.pocketbeach.bsp

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Where the pocket keeps its blocks — the one thing the core asks of the
 * platform it runs on. The core reads and writes each block's stored JSON text
 * whole, lists the names present, and keeps, beside the blocks, what the beach
 * keeps beside its own: when each block was last written and when it was born.
 *
 * Calls arrive one at a time (PocketBsp serialises them), so an implementation
 * needs no locking of its own; it must only make each write land whole or not
 * at all.
 */
interface BlockStorage {
    /** The stored JSON text of a block, or null when there is none. */
    fun read(name: String): String?

    /** Store a block's JSON text, replacing what stood, whole or not at all. */
    fun write(name: String, json: String)

    /** Remove a block; nothing happens if there is none. */
    fun delete(name: String)

    /** The names of the blocks present, in any order. */
    fun names(): List<String>

    fun stamps(): Stamps

    fun setStamps(stamps: Stamps)

    /**
     * Replace every block and the stamps at once, as a restore does: afterwards
     * the storage holds exactly [blocks] (name to stored JSON text) and
     * [stamps], or, if anything stops it part way, exactly what it held before.
     */
    fun replaceAll(blocks: Map<String, String>, stamps: Stamps)

    /**
     * Sundial 0.11: the files this storage holds that it can't read as blocks,
     * left as they are and never written over, each with why. Only a folder
     * he can see has any (FolderStorage); the app's own files never do.
     */
    fun setAside(): List<SetAside> = emptyList()

    /**
     * Sundial 0.11: whether [text], what [name] holds now (null: nothing), is
     * what Sundial itself last wrote there. A storage only Sundial writes
     * says yes to everything; a folder he can see says yes only to what it
     * wrote itself, so a change made by another hand (a sync from the
     * laptop, an edit elsewhere) is told apart from Sundial's own.
     */
    fun writtenHere(name: String, text: String?): Boolean = true
}

/** A file in his folder Sundial can't read as a block: its [file] name, the block [name] it would hold, and [why] in plain words. */
data class SetAside(val file: String, val name: String, val why: String)

/** When each block was last written (touched) and first written (born): block name to ISO instant. */
data class Stamps(val touched: Map<String, String> = emptyMap(), val born: Map<String, String> = emptyMap())

/**
 * Blocks as files: <root>/regions/pocket/<name>.json, one per block, and the
 * stamps in <root>/regions/pocket.meta.json. Plain JVM files, so the same class
 * serves Android (root = the app's private files) and a Windows or Mac laptop.
 *
 * A write goes to a temporary file in the same folder and is then renamed over
 * the old one. A block name becomes a file name every file system accepts, and
 * two names never share a file (see [fileNameOf]).
 *
 * A replace of everything (a restore) writes the new blocks into a folder of
 * their own, then swaps the folders by renaming. Should the process stop part
 * way, the next start finishes the swap if it had begun and abandons it if it
 * had not, so the blocks are never a mix of the two.
 */
class FileStorage(root: File, region: String = "pocket") : BlockStorage {
    private val regions = File(root, "regions")
    private val dir = File(regions, region)
    private val metaFile = File(regions, "$region.meta.json")
    private val incoming = File(regions, "$region.incoming")
    private val incomingMeta = File(regions, "$region.meta.incoming.json")
    private val outgoing = File(regions, "$region.outgoing")

    init {
        finishReplace()
        dir.mkdirs()
    }

    private fun fileOf(name: String) = File(dir, fileNameOf(name))

    override fun read(name: String): String? = fileOf(name).takeIf { it.isFile }?.readText(Charsets.UTF_8)

    override fun write(name: String, json: String) = atomicWrite(fileOf(name), json)

    override fun delete(name: String) {
        fileOf(name).delete()
    }

    override fun names(): List<String> = (dir.listFiles() ?: emptyArray())
        .filter { it.isFile && it.name.endsWith(".json") }
        .map { blockNameOf(it.name) }

    override fun stamps(): Stamps {
        val meta = metaFile.takeIf { it.isFile }?.let { runCatching { parseJson(it.readText(Charsets.UTF_8)) as? JsObj }.getOrNull() }
            ?: return Stamps()
        fun map(key: String): Map<String, String> {
            val o = meta[key] as? JsObj ?: return emptyMap()
            return o.keys().associateWith { jsString(o[it]) }
        }
        return Stamps(map("touched"), map("born"))
    }

    override fun setStamps(stamps: Stamps) = atomicWrite(metaFile, metaJson(stamps))

    override fun replaceAll(blocks: Map<String, String>, stamps: Stamps) {
        incoming.deleteRecursively()
        incoming.mkdirs()
        for ((name, json) in blocks) File(incoming, fileNameOf(name)).writeText(json, Charsets.UTF_8)
        atomicWrite(incomingMeta, metaJson(stamps))
        // The swap: once the old folder is moved aside, the new one is going in.
        outgoing.deleteRecursively()
        if (dir.exists()) move(dir, outgoing) else outgoing.mkdirs()
        move(incoming, dir)
        finishReplace()
    }

    /** Complete a replace that had begun its swap, or abandon one that had not (see [replaceAll]). */
    private fun finishReplace() {
        if (incoming.exists()) {
            if (!dir.exists() && outgoing.exists()) {
                move(incoming, dir)
            } else {
                incoming.deleteRecursively()
                incomingMeta.delete()
            }
        }
        if (incomingMeta.exists()) move(incomingMeta, metaFile)
        outgoing.deleteRecursively()
    }

    private fun metaJson(stamps: Stamps): String {
        fun obj(m: Map<String, String>) = JsObj().also { o -> m.forEach { (k, v) -> o[k] = str(v) } }
        return stringify(JsObj.of("touched" to obj(stamps.touched), "born" to obj(stamps.born)))!!
    }

    private fun move(from: File, to: File) {
        Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
    }

    private fun atomicWrite(target: File, text: String) {
        target.parentFile.mkdirs()
        val tmp = File.createTempFile(".write-", ".tmp", target.parentFile)
        try {
            tmp.writeText(text, Charsets.UTF_8)
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } finally {
            tmp.delete()
        }
    }
}

/**
 * 0.8, the hatch (spine:pocket-beach 1.1111787133): the app's own blocks move
 * to a hidden region she never sees, a folder of their own beside the pocket
 * (regions/app). Read and written by name as before, so nothing that keeps
 * them changes; listed with the pocket's, so a whole copy holds them too.
 * Before the hatch the region is shut and every block stays in the pocket,
 * as 0.7 kept them; [open] moves them, once, after a whole copy is saved.
 */
class RoutedStorage(private val pocket: BlockStorage, private val hidden: BlockStorage, private val routes: (String) -> Boolean, openNow: Boolean) : BlockStorage {
    @Volatile var isOpen: Boolean = openNow
        private set

    private fun away(name: String) = isOpen && routes(name)

    // Sundial 0.13.21: a block the hidden region no longer routes (his shell and his history, kept there from 0.11 to 0.13.20) is
    // still found where it was left, until it has been settled into the pocket ([settle]) or written again: a phone brought up
    // from an earlier version never opens as if it had no shell.
    private fun left(name: String) = isOpen && !routes(name) && pocket.read(name) == null

    override fun read(name: String): String? = when {
        away(name) -> hidden.read(name) ?: pocket.read(name)
        else -> pocket.read(name) ?: (if (isOpen) hidden.read(name) else null)
    }

    override fun write(name: String, json: String) {
        if (away(name)) {
            hidden.write(name, json)
            if (pocket.read(name) != null) pocket.delete(name)
        } else {
            pocket.write(name, json)
            if (isOpen && pocket.read(name) == json && hidden.read(name) != null) hidden.delete(name)
        }
    }

    /**
     * Sundial 0.13.21 (Matthew, 6 December, after the app was removed and his shell went with it): every block of his is kept
     * with his other blocks, his shell and his history too. A block still in the hidden region that it no longer routes is
     * copied into the pocket, read back and compared, its stamps carried with it, and only then taken out of the hidden
     * region. One the pocket already holds is left where it is in both places, the pocket's read first. A pocket that can't be
     * written now (his folder, with Sundial's access to it lost) is left for the next opening. The names settled.
     */
    /** The blocks still in the hidden region that it no longer routes: what [settle] would carry over. */
    fun unsettled(): List<String> = if (!isOpen) emptyList() else hidden.names().filter { !routes(it) }.sorted()

    fun settle(): List<String> = synchronized(this) {
        if (!isOpen) return emptyList()
        val settled = mutableListOf<String>()
        for (name in hidden.names().filter { !routes(it) }.sorted()) {
            val text = hidden.read(name) ?: continue
            try {
                if (pocket.read(name) != null) continue
                val from = hidden.stamps()
                pocket.write(name, text)
                if (pocket.read(name) != text) continue
                val to = pocket.stamps()
                pocket.setStamps(Stamps(to.touched + from.touched.filterKeys { it == name }, to.born + from.born.filterKeys { it == name }))
                hidden.delete(name)
                settled += name
            } catch (_: Exception) {
                // Left where it is: it is still read from there.
            }
        }
        settled
    }

    override fun delete(name: String) {
        pocket.delete(name)
        hidden.delete(name)
    }

    override fun names(): List<String> = (pocket.names() + hidden.names()).distinct()

    override fun setAside(): List<SetAside> = pocket.setAside()

    override fun writtenHere(name: String, text: String?): Boolean = if (away(name) || left(name)) hidden.writtenHere(name, text) else pocket.writtenHere(name, text)

    override fun stamps(): Stamps {
        val a = pocket.stamps()
        val b = hidden.stamps()
        return Stamps(a.touched + b.touched, a.born + b.born)
    }

    override fun setStamps(stamps: Stamps) {
        fun part(m: Map<String, String>, there: Boolean) = m.filterKeys { away(it) == there }
        pocket.setStamps(Stamps(part(stamps.touched, false), part(stamps.born, false)))
        hidden.setStamps(Stamps(part(stamps.touched, true), part(stamps.born, true)))
    }

    override fun replaceAll(blocks: Map<String, String>, stamps: Stamps) {
        fun part(m: Map<String, String>, there: Boolean) = m.filterKeys { away(it) == there }
        hidden.replaceAll(part(blocks, true), Stamps(part(stamps.touched, true), part(stamps.born, true)))
        pocket.replaceAll(part(blocks, false), Stamps(part(stamps.touched, false), part(stamps.born, false)))
    }

    /** Shut the hidden region again, as an emptied pocket is (the device tests begin so): every block is read from the pocket. */
    fun shut() {
        isOpen = false
    }

    /** Open the hidden region: every block it routes moves there from the pocket, its stamps with it. The names moved. */
    fun open(): List<String> = synchronized(this) {
        val stamps = stamps()
        isOpen = true
        val moved = pocket.names().filter(routes).sorted()
        for (name in moved) {
            val json = pocket.read(name) ?: continue
            hidden.write(name, json)
            pocket.delete(name)
        }
        setStamps(stamps)
        moved
    }
}

/**
 * Sundial 0.11: the pocket's own storage, which can be switched between
 * calls without the app closing: from the app's private files to his folder
 * once the move has copied and checked every block (spine:pocket-beach
 * 1.111178719933). While [barred] gives a reason (his folder is in use and
 * Sundial has lost its access to it), every write is refused with that
 * reason, so nothing is written to a folder Sundial can't see whole.
 */
class SwitchingStorage(initial: BlockStorage, private val barred: () -> String? = { null }) : BlockStorage {
    @Volatile var target: BlockStorage = initial

    private fun writable(): BlockStorage {
        barred()?.let { throw Barred(it) }
        return target
    }

    override fun read(name: String): String? = target.read(name)
    override fun write(name: String, json: String) = writable().write(name, json)
    override fun delete(name: String) = writable().delete(name)
    override fun names(): List<String> = target.names()
    override fun stamps(): Stamps = target.stamps()
    override fun setStamps(stamps: Stamps) = writable().setStamps(stamps)
    override fun replaceAll(blocks: Map<String, String>, stamps: Stamps) = writable().replaceAll(blocks, stamps)
    override fun setAside(): List<SetAside> = target.setAside()
    override fun writtenHere(name: String, text: String?): Boolean = target.writtenHere(name, text)
}

/** A write refused because Sundial can't reach the folder his blocks are kept in. */
class Barred(message: String) : IllegalStateException(message)

/** Blocks held in memory only, gone when the process ends. For tests, and for any front end that keeps nothing. */
class MemoryStorage : BlockStorage {
    /**
     * Sundial 0.10: a stand-in room for a scratch pocket that has no hatched
     * shell (the bench's, the tests'), so a post can be offered and judged
     * there. The phone's own pocket is never a MemoryStorage, so it posts only
     * to the room its hatched shell names (spine:pocket-beach 1.1111787171).
     * Every room read from a MemoryStorage is marked scratch, and a post made
     * for it is refused by PoolPost.send before the wire is touched.
     */
    var standInRoom: Room? = null

    private val blocks = HashMap<String, String>()
    private var stamps = Stamps()

    override fun read(name: String): String? = blocks[name]
    override fun write(name: String, json: String) { blocks[name] = json }
    override fun delete(name: String) { blocks.remove(name) }
    override fun names(): List<String> = blocks.keys.toList()
    override fun stamps(): Stamps = stamps
    override fun setStamps(stamps: Stamps) { this.stamps = stamps }

    override fun replaceAll(blocks: Map<String, String>, stamps: Stamps) {
        this.blocks.clear()
        this.blocks.putAll(blocks)
        this.stamps = stamps
    }
}

private const val KEPT = "-_.!~'()"
private val RESERVED = Regex("^(con|prn|aux|nul|com[0-9]|lpt[0-9])$")

private fun hex2(c: Int) = c.toString(16).uppercase().padStart(2, '0')

/**
 * The file a block lives in. Lower-case letters, digits and -_.!~'() stand as
 * themselves, so "garden" is garden.json; every other byte of the name's UTF-8
 * is written %XX. Capitals are encoded too, so on a file system that ignores
 * case (Windows, a Mac) "Garden" and "garden" are still two files; and a name
 * Windows keeps for devices (con, nul, com1, …) has its first letter encoded.
 */
fun fileNameOf(blockName: String): String {
    val out = StringBuilder()
    for (b in blockName.toByteArray(Charsets.UTF_8)) {
        val c = b.toInt() and 0xff
        val ch = c.toChar()
        if (ch in 'a'..'z' || ch in '0'..'9' || ch in KEPT) out.append(ch) else out.append('%').append(hex2(c))
    }
    var s = out.toString()
    if (RESERVED.matches(s.substringBefore('.'))) s = "%" + hex2(s[0].code) + s.substring(1)
    return "$s.json"
}

/** The block name a file holds, the inverse of [fileNameOf]. */
fun blockNameOf(fileName: String): String {
    val s = fileName.removeSuffix(".json")
    val bytes = java.io.ByteArrayOutputStream()
    var i = 0
    while (i < s.length) {
        if (s[i] == '%' && i + 3 <= s.length) {
            bytes.write(s.substring(i + 1, i + 3).toInt(16)); i += 3
        } else {
            bytes.write(s.substring(i, i + 1).toByteArray(Charsets.UTF_8)); i++
        }
    }
    return bytes.toString(Charsets.UTF_8.name())
}
