package com.phenomemental.pocketbeach.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.phenomemental.pocketbeach.PocketApp
import com.phenomemental.pocketbeach.bsp.Cook
import com.phenomemental.pocketbeach.bsp.Copies
import com.phenomemental.pocketbeach.bsp.Days
import com.phenomemental.pocketbeach.bsp.Landing
import com.phenomemental.pocketbeach.bsp.Plan
import com.phenomemental.pocketbeach.bsp.stringify
import com.phenomemental.pocketbeach.bsp.Hatch
import com.phenomemental.pocketbeach.bsp.JsObj
import com.phenomemental.pocketbeach.bsp.isoString
import java.io.File

/**
 * 0.8, the hatch (spine:pocket-beach 1.1111787133): his shell on this phone,
 * born or adopted. Sundial 0.13.21, the first run as Matthew agreed it on
 * 6 December (the mock-up Sundial First Run; "1) yes 2) yes 3) whatever is
 * needed"), after he met the old welcome on a fresh phone and could not get
 * past its second step:
 *
 * - New here: the sundial, "What shall I call you?", a name and Begin. His
 *   shell is made at once and he is writing. Who he is, the line the beach
 *   shows of him, is his to say later.
 * - A handle on the beach: he types it; Sundial reads his passport from the
 *   beach, once, on his tap, and shows it: "Is this you?". With no signal:
 *   try again, begin without it, or a passport file.
 * - Back after Sundial was removed: his Pocket Beach, in his folder, found
 *   and opened as it stands.
 *
 * No model is loaded or asked for. Before anything changes, the app saves a
 * whole copy of the pocket in its own files, which the Shore can bring back.
 */
class Hatching(private val app: PocketApp) {
    sealed interface Step {
        /** The welcome: the sundial, "What shall I call you?", Begin; and the other ways in beneath. */
        data object Opening : Step
        /** His handle on the beach, as he types it; then Find me. */
        data object Handle : Step
        /** His passport is being read from the beach. */
        class Finding(val handle: String) : Step
        /** The beach couldn't be reached for [handle]'s passport. Nothing was changed. */
        class Unreached(val handle: String) : Step
        /** Back after Sundial was removed: [back] is what his folder holds, once Android has let Sundial look ([looked]). */
        class Returning(val back: PocketApp.Back?, val looked: Boolean) : Step
        /** Adopted: his passport as read from [from] at [at], and his handle. [beach]: read from the beach by his handle. */
        class Adopting(val read: Hatch.Read, val from: String, val at: Long, val handle: String, val beach: Boolean = false) : Step
        data object Working : Step
        class Done(val handle: String, val copy: String, val hidden: List<String>) : Step
        class Failed(val why: String, val back: Step) : Step
    }

    var step by mutableStateOf<Step>(Step.Opening)
        private set

    /** The handle he has hatched as, or null before. */
    var hatched by mutableStateOf<String?>(null)
        private set

    /** Whether the hatch has been looked for since the app started. */
    var known by mutableStateOf(false)
        private set

    /** What went wrong with the last answer, in plain words: shown under the question. */
    var note by mutableStateOf<String?>(null)
        private set

    /**
     * One look at a time. The bring-up plans its writes to his shell, cook and kernel and then carries them out, and the screen
     * that asked for a look can be left while it is still under way. On CI (Sundial 0.13.20, twice in three runs) a look outliving
     * its test wrote his shell into the pocket the next test had just cleared, which then found "shell:Phenomemental already stands".
     */
    private val looking = Any()

    /** Look again at whether he has hatched. Called off the main thread. */
    fun refresh() = synchronized(looking) {
        // Sundial 0.13.21: his shell and history, kept inside the app until now, settled with his other blocks before anything reads them.
        runCatching { app.settleOnce() }
        hatched = runCatching { Hatch.hatched(app.storage) }.getOrNull()
        known = true
        if (hatched != null) correct()
        // No shell here: a Pocket Beach left on this phone by a Sundial since removed is looked for, once, before he is asked his name.
        else if (!lookedBack && step is Step.Opening) {
            lookedBack = true
            val back = runCatching { app.lookBack() }.getOrNull()
            if (back != null) step = Step.Returning(back, looked = true)
            else if (!app.allFilesAccess() && runCatching { app.folderSeen() }.getOrDefault(false)) step = Step.Returning(null, looked = false)
        }
    }

    /** Whether his folder has been looked for since the app started: it is looked for once, and "Start fresh instead" is kept to. */
    private var lookedBack = false

    /** The name he gives at the welcome, as he types it. */
    var name by mutableStateOf("")

    /** His handle on the beach, as he types it. */
    var handleTyped by mutableStateOf("")

    /** Just made, in this opening of the app: Today greets him by the name he gave, until he has written. */
    var first by mutableStateOf<String?>(null)
        private set

    /**
     * After his shell is made inside the app: his folder offered, once ("From Android, once"), so his blocks are kept where
     * they stay if Sundial is removed.
     */
    var folderAsk by mutableStateOf(false)
        private set

    /** What came of the folder's offer, said once on Today. */
    var folderSaid by mutableStateOf<String?>(null)

    /** For the device tests: wait for a look still under way from the screen last left, so the next test's pocket is its own. */
    fun awaitSettled() = synchronized(looking) {}

    /** 0.8.1: what was corrected in a shell 0.8 adopted, said once in the thread; null when nothing was. Sundial 0.10.1: the full account, under Show the workings. */
    var corrected by mutableStateOf<String?>(null)
        private set

    /**
     * Sundial 0.10.1: the one plain line the bring-up says in the thread
     * ("Brought up to this version. Everything you changed is kept."): gone
     * once he taps it or sends a message, and never shown again for this
     * version. The full account ([corrected]) is under Show the workings.
     */
    var notice by mutableStateOf<String?>(null)
        private set

    private val seen get() = app.getSharedPreferences("hatching", android.content.Context.MODE_PRIVATE)

    private val version: Long get() = runCatching {
        val info = app.packageManager.getPackageInfo(app.packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
    }.getOrDefault(0L)

    /** The bring-up's line goes, for this version. */
    fun dismissNotice() {
        if (notice == null) return
        notice = null
        seen.edit().putLong("noticed", version).apply()
    }

    /** 0.9.1: the bring-up's trace, a line a place of his cook and kernel that changed: under the note, with Details on. */
    var broughtUp by mutableStateOf<List<String>>(emptyList())
        private set

    /** 0.9.1 (spine:pocket-beach 1.1111787162): the places he changed whose new sentence is offered beside his, once: Use the new one, or Keep mine. */
    var offers by mutableStateOf<List<Cook.Yours>>(emptyList())
        private set

    /**
     * 0.8.1 (spine:pocket-beach 1.1111787136 (a), (b)): a shell 0.8 adopted
     * is corrected once: its opening, which the template filled as locked,
     * said truly; his third line, if it still holds the draft he changed.
     * A whole copy of the pocket is saved first. Called off the main thread.
     */
    private fun correct() {
        val h = runCatching { Hatch.hatched(app.storage) }.getOrNull() ?: return
        val plans = runCatching { Hatch.corrections(app.pages, app.storage) }.getOrDefault(emptyList())
        // Rockpool: his cook and kernel brought in; 0.9.1, brought up to this version place by place, a place he changed kept his. His days moved out of telling, once.
        val ups = runCatching { Cook.bringUp(h, app.pages, app.storage, app.procedures, { name -> shipped(name).takeIf { it.isFile }?.readText() }, offered()) }
            .onFailure { android.util.Log.w("Hatching", "His cook couldn't be brought up.", it) }.getOrDefault(emptyList())
        val bring = ups.mapNotNull { it.second }
        val toOffer = ups.flatMap { it.first.yours }.filter { it.offer }
        val move = runCatching { Days.toMove(app.storage) }.getOrDefault(false)
        if (plans.isEmpty() && bring.isEmpty() && !move) {
            // Nothing to write, but a new sentence to offer beside his (his cook already as this version, an offer not yet shown).
            if (toOffer.isNotEmpty()) shown(toOffer)
            return
        }
        val now = System.currentTimeMillis()
        val copy = runCatching { saveCopy(now) }.getOrNull() ?: return
        val said = mutableListOf<String>()
        val problems = mutableListOf<String>()
        fun go(plan: Plan): Boolean = app.pages.carryOut(plan).let { if (!it.ok) problems += "${plan.block}: ${it.problem ?: it.reply}"; it.ok }
        if (plans.isNotEmpty() && plans.map(::go).all { it }) said += plans.joinToString("; ") {
            when (it.address) {
                "" -> "its opening now says truly that it isn't locked"
                "${Hatch.WINDOW}.5" -> "her window reads your hand from your ahead"
                else -> "her window's third place now reads as you changed it"
            }
        }.let { "your shell: $it" }
        if (bring.isNotEmpty() && bring.map(::go).all { it }) {
            // Sundial 0.10 (spine:pocket-beach 1.111178719912): his old cook 6, TELL MY DAY, kept whole beside his cook as retired-cook-6, once.
            ups.firstNotNullOfOrNull { it.first.sundial }?.let { su ->
                su.retired?.let { r -> if (!app.storage.names().contains(Cook.RETIRED_COOK_6)) go(app.pages.planWhole(Cook.RETIRED_COOK_6, r)) }
                said += "cook 6 is now Sundial's ways (keeping today, placing, the greeting, listening); your old cook 6 is kept whole as ${Cook.RETIRED_COOK_6}" +
                    (if (su.changed.isEmpty()) "" else ", with the lines you had changed there: " + su.changed.joinToString(", ")) +
                    (if (su.talkMoved) "; your day question moved from 1.1.8.2 to ${su.movedTo ?: "where TALK asks it"}, yours as you wrote it" else "")
            }
            // Sundial 0.13.23 (the Sundial Engine Redesign page): kernel and cook share their numbers; each as it stood kept whole, once, his own lines carried.
            for (u in ups.map { it.first }) u.engine?.let { en ->
                val kernel = u.block.startsWith("kernel:")
                val keep = if (kernel) Cook.RETIRED_KERNEL else Cook.RETIRED_COOK
                if (!app.storage.names().contains(keep)) go(app.pages.planWhole(keep, en.retired))
                val what = if (kernel) "kernel" else "cook"
                said += (if (kernel) "your kernel as it stood is kept whole as $keep"
                    else "your kernel and cook now share their numbers (kernel 3 runs cook 3); your cook as it stood is kept whole as $keep") +
                    (if (en.carried.isEmpty()) "" else ", the lines you had changed carried: " + en.carried.joinToString(", ") { (from, to) -> "$what ${Cook.spindleOf(from)} to ${Cook.spindleOf(to)}" }) +
                    (if (en.kept.isEmpty()) "" else "; yours with no place now, kept in that copy: " + en.kept.joinToString(", ") { if (it.startsWith("the")) it else "$what ${Cook.spindleOf(it)}" })
            }
            for (name in listOf(Cook.SHIPPED_COOK, Cook.SHIPPED_KERNEL)) runCatching { app.procedures.load(name)?.let { shipped(name).writeText(stringify(it)!!) } }
            Hatch.listInManifest(h, listOf(Cook.cookOf(h), Cook.kernelOf(h)), app.pages, ::go)
            val whole = ups.filter { it.first.whole }
            val up = ups.filter { !it.first.whole && it.first.changed }
            if (whole.isNotEmpty()) said += "your cook and kernel are in your pocket, the app's procedures as blocks, yours to read and change on the Write screen"
            if (up.isNotEmpty()) {
                val u = up.map { it.first }
                val took = u.sumOf { it.took.size + it.added.size + it.removed.size }
                val yours = u.flatMap { it.yours }
                // Sundial 0.10.4: a step of his whose words around his quoted line weren't the app's form keeps his words, in the form.
                val reformed = u.flatMap { it.reformed }
                said += "your cook and kernel brought up place by place: " + listOfNotNull(
                    "$took took this version's sentences".takeIf { took > 0 },
                    yours.takeIf { it.isNotEmpty() }?.let { ys -> ys.joinToString(", ") { "${if (it.block.startsWith("kernel:")) "kernel" else "cook"} ${it.at}" } + " ${if (ys.size == 1) "is" else "are"} yours as you changed ${if (ys.size == 1) "it" else "them"}, and kept" },
                    reformed.takeIf { it.isNotEmpty() }?.let { r -> "cook ${r.joinToString(", ")}: your own words kept, with the app's form words added around them" },
                ).joinToString("; ")
                broughtUp = u.flatMap { it.trace() }
            }
            shown(toOffer)
        }
        if (move) runCatching { Days.moveOut(h, app.storage, now) }.getOrNull()?.let { m ->
            val ok = listOfNotNull(m.now?.let { Days.NOW to it }, m.ahead?.let { Days.aheadOf(h) to it }, m.p6?.let { Days.p6Of(h) to it }).all { (n, b) -> go(app.pages.planWhole(n, b)) }
            if (ok) {
                if (app.storage.read(Landing.TELLING) != null) app.pages.rename(Landing.TELLING, Days.RETIRED_TELLING).let { if (!it.ok) problems += "telling: ${it.problem}" }
                Hatch.listInManifest(h, listOf(Days.aheadOf(h), Days.p6Of(h)), app.pages, ::go)
                said += "your days moved the beach's way: ${m.pieces} pieces to your P6, ${m.cards} cards to your ahead, ${m.rungs} rungs to your now; your old telling kept, retired" +
                    (if (m.over.isEmpty()) "" else "; ${m.over.size} didn't fit, a place holding nine")
            }
        }
        corrected = (if (said.isNotEmpty()) "Brought up to this version: " + said.joinToString("; ") + "." else "") +
            (if (problems.isNotEmpty()) " Not all of it went: " + problems.joinToString("; ") + "." else "") +
            " A whole copy of the pocket was saved first (${copy.name})."
        // Sundial 0.10.1: in the thread, one plain line, once a version.
        if (seen.getLong("noticed", -1L) != version) notice = if (problems.isEmpty()) PLAIN else NOT_ALL
        app.asking.hatchedNow()
    }

    /** What the app shipped of [name] last, kept in its own files: each place of his cook is brought up only while it still stands as that. */
    private fun shipped(name: String) = File(app.filesDir, "shipped-$name.json")

    /** The new sentences already shown him beside a place he changed: each is shown once. The app's own file, never a block. */
    private val offeredFile get() = File(app.filesDir, OFFERED)

    private fun offered(): Set<String> = runCatching { offeredFile.takeIf { it.isFile }?.readLines()?.filter { it.isNotBlank() }?.toSet() }.getOrNull().orEmpty()

    /** [these] shown him now: recorded, so the next opening doesn't show them again. */
    private fun shown(these: List<Cook.Yours>) {
        offers = these
        if (these.isNotEmpty()) runCatching { offeredFile.appendText(these.joinToString("") { Cook.offerKey(it) + "\n" }) }
    }

    /** His answer to an offer: the new sentence written at its place in his block, through the guards; null when done, else why not. */
    fun useTheNewOne(y: Cook.Yours): String? {
        val text = y.shipped ?: return "There is no new sentence to use."
        // Sundial 0.11: his cook may be in his folder; a place changed elsewhere since the offer was shown is never written over.
        val standing = runCatching { app.storage.read(y.block)?.let { Cook.places(com.phenomemental.pocketbeach.bsp.parseJson(it))[y.at] } }.getOrNull()
        if (y.his != null && standing != y.his) {
            offers = offers - y
            return "That place of ${y.block} has changed since this was shown, so the new sentence wasn't used. Nothing was written."
        }
        val done = app.pages.carryOut(app.pages.planChange(y.block, Cook.spindleOf(y.at), text))
        offers = offers - y
        app.asking.hatchedNow()
        val problem = if (done.ok) null else done.problem ?: "It couldn't be written."
        // Sundial 0.10.3: every write on his yes has its own entry in his history.
        runCatching { Hatch.hatched(app.storage) }.getOrNull()?.let { h ->
            com.phenomemental.pocketbeach.bsp.Close.recordYes(h, "the new sentence used at ${y.block} ${y.at}",
                if (problem == null) listOf("${y.block} at ${y.at}: “${Cook.shortly(text)}”") else emptyList(), listOfNotNull(problem), app.pages)
        }
        return problem
    }

    fun keepMine(y: Cook.Yours) {
        offers = offers - y
    }

    /** Back to the welcome from one of its other ways in. */
    fun back() {
        note = null
        step = Step.Opening
    }

    /** "I already have a handle on the beach." */
    fun haveHandle() {
        note = null
        step = Step.Handle
    }

    /**
     * Find me: his passport read from the beach by his handle, once, on his tap; a GET of the one block and nothing else.
     * Found, it is shown for his yes; the beach holding none says so beside the box; unreached says that. Called off the main thread.
     */
    fun find() {
        val h = handleTyped.trim()
        Hatch.handleRefusal(h)?.let { note = it; return }
        note = null
        step = Step.Finding(h)
        val reply = runCatching { app.reader.get(com.phenomemental.pocketbeach.bsp.Reach.blockUrl(Hatch.passportOf(h))) }.getOrNull()
        step = when {
            reply == null -> Step.Unreached(h)
            reply.status == 404 -> { note = "The beach has no passport for $h. Check its spelling, and its capitals."; Step.Handle }
            reply.status != 200 -> Step.Unreached(h)
            else -> try {
                Step.Adopting(Hatch.readPassport(reply.text, "passport-$h.json"), "the beach", System.currentTimeMillis(), h, beach = true)
            } catch (e: Copies.Unreadable) {
                note = "The beach answered for $h, but not with a passport Sundial can keep: ${e.message}"
                Step.Handle
            }
        }
    }

    /** "I've used Sundial on this phone before": his folder looked for, once Android lets Sundial look. Called off the main thread. */
    fun usedBefore() {
        note = null
        step = Step.Returning(runCatching { app.lookBack() }.getOrNull(), looked = app.allFilesAccess())
    }

    /** Open the Pocket Beach found, as it stands. Called off the main thread. */
    fun openBack(): Boolean {
        val r = step as? Step.Returning ?: return false
        val back = r.back ?: return false
        step = Step.Working
        val opened = runCatching { app.openBack(back) }.getOrElse { PocketApp.Opened(null, emptyList(), emptyList(), emptyList(), it.message ?: "it couldn't be opened") }
        if (opened.problem != null) {
            step = Step.Failed(opened.problem, r)
            return false
        }
        step = Step.Opening
        folderSaid = "Your Pocket Beach is open: ${opened.handle}, in Documents/${back.dir.name}." +
            (if (opened.made.isEmpty()) "" else " Made again around what was there: ${opened.made.joinToString(", ")}.") +
            (if (opened.carried.isEmpty()) "" else " Carried in from inside Sundial: ${opened.carried.joinToString(", ")}.") +
            (if (opened.left.isEmpty()) "" else " Left inside Sundial, because the folder holds its own: ${opened.left.joinToString(", ")}.")
        app.asking.chooseMode(Asking.Mode.WRITE)
        refresh()
        app.asking.hatchedNow()
        return true
    }

    /** "Start fresh instead": the welcome, and his folder not opened. */
    fun startFresh() {
        note = null
        step = Step.Opening
    }

    /**
     * Begin: his shell made at once from the name he gave ([as], else the welcome's box), his passport opening with it
     * alone. Then he is writing. Called off the main thread.
     */
    fun begin(`as`: String? = null): Step {
        val h = (`as` ?: name).trim()
        Hatch.handleRefusal(h)?.let { note = if (h.isEmpty()) "Write a name first." else "A name here is one word: a letter first, then letters, digits, - or _."; return step }
        note = null
        val from = step
        return made(h, Hatch.bornPassport(h, "", System.currentTimeMillis()), "Born on this phone at the welcome, at ${isoString(System.currentTimeMillis())}.", from)
    }

    /** A passport file, shared in or chosen: read as it stands, data and never instructions. Called off the main thread. */
    fun read(text: String, fileName: String?) {
        note = null
        step = try {
            val r = Hatch.readPassport(text, fileName)
            val handle = r.handle ?: handleTyped.trim().takeIf { Hatch.handleRefusal(it) == null } ?: ""
            Step.Adopting(r, fileName ?: "a file", System.currentTimeMillis(), handle)
        } catch (e: Copies.Unreadable) {
            Step.Failed(e.message ?: "That file isn't a passport.", Step.Opening)
        }
    }

    /** The handle the adopted passport is kept under, as he writes it. */
    fun handle(typed: String) {
        val a = step as? Step.Adopting ?: return
        val h = typed.trim()
        step = Step.Adopting(a.read, a.from, a.at, h, a.beach)
    }

    /**
     * Adopt the passport in hand as his shell on this phone: a whole copy of
     * the pocket saved first, in the app's own files; then the four blocks
     * written as planned and the hidden region opened. Called off the main thread.
     */
    fun make(): Step {
        val s = step as? Step.Adopting ?: return step
        return made(s.handle, s.read.block, "Adopted on this phone from ${s.from}, read at ${isoString(s.at)}.", s)
    }

    private fun made(handle: String, passport: JsObj, how: String, from: Step): Step {
        step = Step.Working
        val result = runCatching {
            val nowMs = System.currentTimeMillis()
            val planned = Hatch.plan(handle, passport, app.pages, app.storage, nowMs, how)
            if (!planned.ok) return@runCatching Step.Failed(planned.refusal ?: "Your shell couldn't be planned.", from)
            val copy = saveCopy(nowMs)
            val done = Hatch.carryOut(planned, app.pages, app.storage)
            if (done.problem != null) Step.Failed("${done.problem} A whole copy of the pocket was saved first (${copy.name}); Your portfolio can bring it back.", from)
            else Step.Done(handle, copy.name, done.hidden)
        }.getOrElse { Step.Failed("Your shell couldn't be made: ${it.message ?: it::class.simpleName}.", from) }
        step = result
        if (result is Step.Done) {
            // He is writing: Today, the sundial and its page, whatever the chip last said.
            app.asking.chooseMode(Asking.Mode.WRITE)
            first = handle
            folderAsk = !app.inFolder
        }
        refresh()
        if (result is Step.Done) app.asking.hatchedNow()
        return result
    }

    /**
     * Yes to the folder: his blocks moved there, each copied and checked. A Pocket Beach already in the folder's place is
     * never written over, moved or renamed: his blocks stay inside Sundial, and Today says what the folder holds. Called off
     * the main thread, once Android has given the access.
     */
    fun keepInFolder() {
        val earlier = runCatching { com.phenomemental.pocketbeach.bsp.Returning.look(com.phenomemental.pocketbeach.bsp.FolderStorage(app.folderDir)) }.getOrNull()
        folderSaid = if (earlier != null) {
            "Documents/${app.folderDir.name} already holds a Pocket Beach" + (earlier.handle?.let { " ($it, ${Words.count(earlier.blocks, "block")})" } ?: " (${Words.count(earlier.blocks, "block")})") +
                ", and nothing in it was touched. Your blocks here are still inside Sundial. To keep them in a folder, move or rename that one in your phone's Files first, then use Settings."
        } else {
            val moved = runCatching { app.move() }.getOrNull()
            if (moved?.ok == true) "Your blocks are kept in Documents/${app.folderDir.name}: ${Words.count(moved.moved.size, "block")}, each read back and matched."
            else "Your blocks are still inside Sundial: ${moved?.problem ?: "they couldn't be moved."} Settings can move them."
        }
        folderAsk = false
        app.folderOffered = true
    }

    /** "Not now: keep them inside Sundial." */
    fun notNowFolder() {
        folderAsk = false
        app.folderOffered = true
    }

    /** Today's first line and what the folder's offer came to are said once. */
    fun saidOnce() {
        first = null
        folderSaid = null
    }

    /** Forget the hatch in hand, as the device tests begin. */
    fun reset() {
        step = Step.Opening
        note = null
        name = ""
        handleTyped = ""
        first = null
        folderAsk = false
        folderSaid = null
        lookedBack = false
        corrected = null
        notice = null
        broughtUp = emptyList()
        offers = emptyList()
        seen.edit().clear().apply()
        hatched = null
        known = false
    }

    /** Leave a failure, back to where it came from. */
    fun again() {
        (step as? Step.Failed)?.let { step = it.back }
    }

    /** The whole pocket, saved before the hatch changes anything: the app's own file, never a block. */
    private fun saveCopy(nowMs: Long): File {
        val dir = File(app.filesDir, COPIES).apply { mkdirs() }
        val file = File(dir, "before-the-hatch-${isoString(nowMs).replace(":", "-")}.json")
        file.writeText(app.pages.saveCopy(app.waiting.text()), Charsets.UTF_8)
        return file
    }

    /** The copies saved before a hatch, newest first. */
    fun copies(): List<File> = (File(app.filesDir, COPIES).listFiles() ?: emptyArray()).filter { it.isFile && it.name.endsWith(".json") }.sortedByDescending { it.name }

    companion object {
        /** Sundial 0.10.1: the bring-up's one plain line in the thread. */
        const val PLAIN = "Brought up to this version. Everything you changed is kept."

        /** Sundial 0.10.1: the line when not all of it went; what didn't is under Show the workings. */
        const val NOT_ALL = "Brought up to this version, but not all of it went. Show the workings says what."

        /** 0.9.1: the new sentences shown him beside a place he changed, one a line. */
        const val OFFERED = "offered-cook.txt"
        /** The app's own words at the welcome. */
        const val OPENING = "Welcome. What shall I call you?"

        const val COPIES = "copies"
    }
}
