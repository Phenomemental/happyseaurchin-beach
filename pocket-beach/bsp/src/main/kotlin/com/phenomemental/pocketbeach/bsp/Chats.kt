package com.phenomemental.pocketbeach.bsp

import java.io.File

/**
 * Sundial 0.12, the plain chat (spine:pocket-beach 1.111178719993): files
 * added to his message and read into the conversation as text, his
 * conversations kept inside the app and listed, and a conversation or a
 * reply shared out as text. Plain Kotlin; the app keeps the files.
 */
object Chats {
    /**
     * A file added to one of his messages: its name as he sees it, its text
     * as she reads it, and whether it is a block. A block is never handed her
     * as JSON (spine:pocket-beach 1.111178719993, revised 22 November): it is
     * readable text, its root line and parts indented; [whole] is false when it
     * was too big for her window, so she has its root and each part's opening
     * line, and the chip says so. Sundial 0.13.5: [view], talk about this;
     * Sundial 0.13.6: [walked], from the walker (what the walk printed), else
     * from the editor (the block's top lines as bsp() reads them). Sundial
     * 0.13.10, pointing (spine:pocket-beach 1.1111787199998922): [pointed], a
     * block he points at, or the place [at] in it, walked by the app and
     * handed her beside his words; nothing is read in because his words
     * matched a block's name.
     */
    data class Attached(
        val name: String, val text: String, val block: Boolean, val whole: Boolean = true,
        val view: Boolean = false, val walked: Boolean = false, val pointed: Boolean = false, val at: String = "",
        /** Sundial 0.13.20: for a pointer at his days, the place in words ("Today, Saturday 5 December"); its text is his day in words. */
        val clock: String? = null,
    ) {
        /** What it is, as a chip says it: the place in his days in words; else the block, and the place when he pointed at one. */
        val chip: String get() = clock ?: if (at.isEmpty()) name else "$name at $at"
    }

    /**
     * One exchange: his words, the files with them, her reply, and when he
     * sent it. Sundial 0.13.10: [app], an action he tapped, answered by the
     * app itself, never by her: [hers] is then what the app's card said.
     */
    data class Said(val his: String, val files: List<Attached>, val hers: String, val atMs: Long, val app: Boolean = false)

    /** A conversation as kept: when it began, and its exchanges in order. */
    data class Kept(val startedMs: Long, val exchanges: List<Said>) {
        /** Its first words of his, for the list of older conversations. */
        val opening: String get() = exchanges.firstOrNull()?.his?.trim()?.let { if (it.length <= 80) it else it.take(79).trimEnd() + "…" } ?: ""
    }

    /** The most of one file read into the conversation, in characters: her window is 8,192 tokens. */
    const val MOST_TEXT = 12_000

    /** The text files of his folder the paperclip offers: plain text, never hidden, never Sundial's own housekeeping. */
    val TEXT_KINDS = setOf("txt", "md", "markdown", "text")

    /** His turn with the files he added, each read in as text beneath his words, the time first as part 1 gives it. */
    fun withFiles(said: String, files: List<Attached>): String = buildString {
        append(said.trim())
        for (f in files) {
            append("\n\n(")
            append(
                when {
                    // Sundial 0.13.20: his days in words, each line his own, with the time he wrote it; no address and no block name.
                    f.clock != null -> "He is pointing at what he wrote in his days. His own words, each with the time he wrote it:"
                    f.pointed && f.at.isEmpty() -> "He is pointing at his block ${f.name}. The app walked it, as bsp() reads it: $TOP_LINES; then its shape, worked out by the app:"
                    f.pointed -> "He is pointing at ${f.at} in his block ${f.name}. The app walked to it: the path from the block's opening line down to it, then the lines beneath it:"
                    f.view && f.walked -> "What he is looking at: his walk of the block ${f.name}, then its shape, worked out by the app:"
                    f.view -> "His block ${f.name}, which he is looking at, as bsp() reads it: $TOP_LINES; then its shape, worked out by the app:"
                    f.block && f.whole -> "His block ${f.name}: its opening line, then each part beneath it:"
                    f.block -> "His block ${f.name}, too big to read whole here, as bsp() reads it: $TOP_LINES:"
                    else -> "His file ${f.name}:"
                },
            )
            append(")\n")
            append(clip(f.text))
        }
    }

    /**
     * His block [name] as she reads it, never JSON: whole, in pscale structure,
     * when it fits her window ([most] characters, at most [Pages.outline]'s
     * lines); otherwise its root and each part's opening line, the disc at
     * pscale 0, marked as not whole. Null when there is no such block.
     */
    fun blockFile(pages: Pages, region: Region, name: String, most: Int = MOST_TEXT): Attached? {
        val lines = pages.outline(region, name) ?: return null
        val whole = outlineAsText(lines)
        if (whole.length <= most && lines.size < OUTLINE_MOST) return Attached(name, whole, block = true)
        return Attached(name, discText(pages, region, name) ?: return null, block = true, whole = false)
    }

    /** What a block's top lines are, in words, wherever she is handed them (Sundial 0.13.6). */
    const val TOP_LINES = "the start of its opening line and of each part's, and how many lines stand beneath each part"

    /**
     * Sundial 0.13.5, talk about this: what he is looking at ([view], as his
     * screen shows the block [name]) with its shape worked out by the app
     * (BlockShape), one file beside his next words.
     */
    fun lookingAt(name: String, view: String, block: Js, walked: Boolean = false): Attached =
        Attached(name, view.trim() + "\n\n" + BlockShape.of(name, block), block = false, view = true, walked = walked)

    /** The most lines of a block read whole; a block with more is given as its opening lines. */
    const val OUTLINE_MOST = 600

    /**
     * A block's top lines, the disc at pscale 0 as bsp() reads it, as readable
     * text: its opening line and each part's, each cut as bsp() cuts it to its
     * first 150 characters, and how many lines stand beneath each part.
     * Sundial 0.13.6: before, each line was given whole, and in his blocks an
     * opening line is often a paragraph: his passport's top came to about
     * 1,500 tokens against bsp's 400, and four blocks filled her conversation
     * past where her words broke down.
     */
    fun discText(pages: Pages, region: Region, name: String): String? = pages.position(region, name)?.let(::topLines)

    /** [top]'s opening line and each part's, cut as bsp() cuts them, with how many lines stand beneath each part. */
    fun topLines(top: PositionView): String = buildString {
        append(top.text?.let(::bspCut) ?: "(no opening line)")
        for (l in top.lines) {
            append("\n  ${l.address}  ${l.text?.let(::bspCut) ?: "(nothing written here)"}")
            if (l.beneath > 0) append("  (${l.beneath} beneath)")
        }
    }

    /**
     * A file chosen from elsewhere, as she reads it: a pscale block (a JSON
     * object of an underscore and digits) is turned into readable text as his
     * own blocks are, never handed her as JSON; anything else is its text.
     */
    fun picked(name: String, text: String, shelf: Shelf): Attached {
        val block = runCatching { parseJson(text) }.getOrNull() as? JsObj
        if (block != null && block.keys().isNotEmpty() && block.keys().all { it == "_" || it.length == 1 && it[0] in '1'..'9' }) {
            val held = MemoryStorage()
            val title = name.substringBeforeLast(".json").ifBlank { "block" }
            held.write(title, stringify(block)!!)
            val read = runCatching { blockFile(Pages(held, shelf, PocketBsp(held, shelf)), Region.POCKET, title) }.getOrNull()
            if (read != null) return read
        }
        return Attached(name, text, block = false)
    }

    /** A file's text, cut to [MOST_TEXT] with a plain mark where it was cut. */
    fun clip(text: String): String = if (text.length <= MOST_TEXT) text.trimEnd() else text.take(MOST_TEXT).trimEnd() + "\n… (cut here: the file runs on)"

    /** The text files in [dir], newest first: plain text only, no hidden file and no folder. */
    fun textFiles(dir: File): List<File> =
        (dir.listFiles() ?: emptyArray()).filter { it.isFile && !it.name.startsWith(".") && it.extension.lowercase() in TEXT_KINDS }
            .sortedByDescending { it.lastModified() }

    /** A conversation as text, to share out or save: his words and hers, a line between each; an action he tapped, with the app's answer. */
    fun asText(kept: Kept, his: String = "Matthew", hers: String = "Gemma"): String = kept.exchanges.joinToString("\n\n") { s ->
        buildString {
            append("$his: ${s.his.trim()}")
            if (s.files.isNotEmpty()) append("\n(with ${s.files.joinToString(", ") { if (it.pointed) "pointing at ${it.chip}" else it.name }})")
            if (s.hers.isNotBlank()) append("\n\n${if (s.app) "Sundial" else hers}: ${s.hers.trim()}")
        }
    }

    // ── kept as JSON in the app's own files ──

    fun toJson(kept: Kept): String = stringify(JsObj.of(
        "started" to JsNum(kept.startedMs.toDouble()),
        "exchanges" to JsArr(kept.exchanges.map { s ->
            JsObj.of(
                "his" to str(s.his), "hers" to str(s.hers), "at" to JsNum(s.atMs.toDouble()), "app" to JsBool(s.app),
                "files" to JsArr(s.files.map { f ->
                    JsObj.of("name" to str(f.name), "text" to str(f.text), "block" to JsBool(f.block), "whole" to JsBool(f.whole)).also { o ->
                        // Sundial 0.13.10: a block or place he pointed at, kept as such.
                        if (f.pointed) { o["pointed"] = JsBool(true); o["at"] = str(f.at) }
                    } as Js?
                }.toMutableList()),
            ) as Js?
        }.toMutableList()),
    ))!!

    fun fromJson(text: String): Kept? = runCatching {
        val o = parseJson(text) as JsObj
        Kept(
            (o["started"] as JsNum).value.toLong(),
            (o["exchanges"] as JsArr).items.map { e ->
                val x = e as JsObj
                Said(
                    (x["his"] as JsStr).value, ((x["files"] as? JsArr)?.items ?: emptyList()).map { f ->
                        val g = f as JsObj
                        Attached(
                            (g["name"] as JsStr).value, (g["text"] as JsStr).value, (g["block"] as? JsBool)?.value ?: false, (g["whole"] as? JsBool)?.value ?: true,
                            pointed = (g["pointed"] as? JsBool)?.value ?: false, at = (g["at"] as? JsStr)?.value ?: "",
                        )
                    },
                    (x["hers"] as? JsStr)?.value ?: "", (x["at"] as JsNum).value.toLong(), (x["app"] as? JsBool)?.value ?: false,
                )
            },
        )
    }.getOrNull()

    /** The file a conversation begun at [startedMs] is kept in, inside [dir]. */
    fun fileOf(dir: File, startedMs: Long): File = File(dir, "talk-$startedMs.json")

    /** Every kept conversation in [dir], newest first; a file that can't be read is passed over. */
    fun all(dir: File): List<Kept> = (dir.listFiles() ?: emptyArray()).filter { it.isFile && it.name.startsWith("talk-") && it.name.endsWith(".json") }
        .mapNotNull { runCatching { fromJson(it.readText()) }.getOrNull() }.filter { it.exchanges.isNotEmpty() }.sortedByDescending { it.startedMs }

    /** Keep [kept] in [dir], written whole through a temporary file. */
    fun keep(dir: File, kept: Kept) {
        dir.mkdirs()
        val file = fileOf(dir, kept.startedMs)
        val tmp = File(dir, file.name + ".tmp")
        tmp.writeText(toJson(kept))
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }
}
