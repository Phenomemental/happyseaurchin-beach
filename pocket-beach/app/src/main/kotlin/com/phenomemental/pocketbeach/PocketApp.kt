package com.phenomemental.pocketbeach

import com.phenomemental.pocketbeach.model.JobPrefs
import android.app.Application
import android.content.ComponentCallbacks2
import android.content.res.AssetManager
import android.os.Environment
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.phenomemental.pocketbeach.bsp.FileStorage
import com.phenomemental.pocketbeach.bsp.FolderStorage
import com.phenomemental.pocketbeach.bsp.Move
import com.phenomemental.pocketbeach.bsp.Private
import com.phenomemental.pocketbeach.bsp.Returning
import com.phenomemental.pocketbeach.bsp.Hatch
import com.phenomemental.pocketbeach.bsp.SwitchingStorage
import com.phenomemental.pocketbeach.bsp.RoutedStorage
import com.phenomemental.pocketbeach.bsp.Pages
import com.phenomemental.pocketbeach.bsp.PocketBsp
import com.phenomemental.pocketbeach.bsp.Shelf
import com.phenomemental.pocketbeach.bsp.ShelfSource
import com.phenomemental.pocketbeach.bsp.PoolMessage
import com.phenomemental.pocketbeach.bsp.PoolPost
import com.phenomemental.pocketbeach.bsp.Posted
import com.phenomemental.pocketbeach.bsp.Wire
import com.phenomemental.pocketbeach.model.Gemma
import com.phenomemental.pocketbeach.model.Gpu
import com.phenomemental.pocketbeach.model.Job
import com.phenomemental.pocketbeach.model.JobSettings
import com.phenomemental.pocketbeach.model.Mind
import com.phenomemental.pocketbeach.model.ModelStore
import com.phenomemental.pocketbeach.net.Connection
import com.phenomemental.pocketbeach.net.HttpsWire
import com.phenomemental.pocketbeach.ui.Asking
import com.phenomemental.pocketbeach.ui.Benching
import com.phenomemental.pocketbeach.ui.Received
import java.io.File
import java.io.FileNotFoundException

/**
 * The one pocket on this phone. The core (the bsp module) knows nothing of
 * Android: the app hands it a storage for the blocks — files under its private
 * filesDir, as regions/pocket/<name>.json, or, once they are kept there (Sundial
 * 0.11; from the first day, since 0.13.21), his folder, Documents/Pocket Beach
 * (Documents/Sundial, where they were moved before 0.13.21) — and the teaching shelf read from its
 * own assets. The pages the screens show are read and written through it.
 * The companion's model, and the one way out, are held here too.
 */
class PocketApp : Application() {
    /**
     * 0.8: the pocket, and beside it the hidden region (regions/app) the app's
     * own blocks move to once he has hatched: read and written by name as
     * before, never in his map or hers.
     */
    val storage: RoutedStorage by lazy {
        RoutedStorage(switching, privateRegion, Private::routes, openNow = runCatching { Private.open(switching, privateRegion) }.getOrDefault(false))
    }

    // ── Sundial 0.11: where his blocks are kept (spine:pocket-beach 1.111178719942) ──

    /** His blocks in the app's own files, as every version before 0.11 kept them; after the move, the copy kept inside the app. */
    val privatePocket by lazy { FileStorage(filesDir) }

    /** The private region (regions/app): the app's own blocks. From 0.11 to 0.13.20 his shell and his history too, which 0.13.21 settles into his pocket. Never in his folder. */
    val privateRegion by lazy { FileStorage(filesDir, "app") }

    /** The device tests' own folder in place of his (Documents/Sundial-test): no test touches his. */
    @Volatile var folderForTests: File? = null
        set(v) {
            field = v
            folderNameNow = folderDir.name
        }

    /**
     * Sundial 0.13.21: before a shell is made the app opens on the sundial and its welcome. The device tests that begin on Your
     * portfolio with no shell, as every version before did, say so here; a fresh phone never does.
     */
    @Volatile var opensOnPortfolioForTests = false

    private val documents: File get() = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)

    /**
     * His folder on this phone: Documents/Pocket Beach (Matthew, 6 December: yes to the name). Where his blocks were moved
     * before 0.13.21, or an earlier folder was found and opened, it is that one still, Documents/Sundial.
     */
    val folderDir: File
        get() = folderForTests ?: File(documents, prefs.getString(FOLDER_NAME, null) ?: if (inFolder) OLD_FOLDER else NEW_FOLDER)

    /** Whether his blocks are kept in his folder (after the move), not in the app's own files. */
    val inFolder: Boolean get() = prefs.getBoolean(IN_FOLDER, false)

    /** The device tests say whether Sundial has all-files access, whatever Android says. */
    @Volatile var accessForTests: Boolean? = null

    /** Whether Android lets Sundial reach shared storage: what his folder needs. */
    fun allFilesAccess(): Boolean = accessForTests ?: runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)

    /** Why no write may go now, or null: his blocks are in his folder, and Sundial has lost its access to it. */
    fun barred(): String? = if (inFolder && !allFilesAccess()) BARRED else null

    private val switching by lazy { SwitchingStorage(if (inFolder) FolderStorage(folderDir) else privatePocket, ::barred) }

    /** His folder as the pocket reads it, once his blocks are there; null while they are in the app's own files. */
    val folder: FolderStorage? get() = switching.target as? FolderStorage

    /** What the move would do now, writing nothing: which blocks go, which stay inside the app, and why it can't start, if it can't. */
    fun moveCheck(): Move.Check = Move.check(privatePocket, FolderStorage(folderDir), Private::routes)

    /**
     * The move (spine:pocket-beach 1.111178719933): a whole copy saved, every
     * block copied and checked, and only then the switch, between writes.
     * Blocking: call it off the main thread.
     */
    fun move(): Move.Moved = synchronized(pocket) {
        if (inFolder) return Move.Moved(emptyList(), emptyList(), null, "Your blocks are in Documents/$FOLDER already.")
        if (!storage.isOpen) return Move.Moved(emptyList(), emptyList(), null, "Your blocks move once you have a shell on this phone, so the app's own blocks stay inside the app.")
        if (!allFilesAccess()) return Move.Moved(emptyList(), emptyList(), null, "Sundial needs all-files access first.")
        val folder = FolderStorage(folderDir)
        val now = System.currentTimeMillis()
        val copy = File(File(filesDir, MOVE_COPIES), "before-the-folder-${com.phenomemental.pocketbeach.bsp.isoString(now).replace(':', '-')}.json")
        val moved = Move.carryOut(privatePocket, privateRegion, folder, Private::routes, storage, copy, now)
        if (moved.ok) {
            prefs.edit().putBoolean(IN_FOLDER, true).putString(FOLDER_NAME, folder.dir.name).commit()
            switching.target = folder
            folderNameNow = folderDir.name
        }
        moved
    }

    // ── Sundial 0.13.21: a Pocket Beach found again (Matthew, 6 December: Sundial removed and put back opened empty) ──

    /** The folders a Pocket Beach may stand in: its own name, then the name it had before 0.13.21. */
    private fun foldersToLook(): List<File> = folderForTests?.let { listOf(it) } ?: listOf(File(documents, NEW_FOLDER), File(documents, OLD_FOLDER))

    /**
     * Before Android has let Sundial into shared storage: whether such a folder is on this phone at all. Android may not
     * show it to an app without the access, so the welcome also lets him say so himself.
     */
    fun folderSeen(): Boolean = !inFolder && foldersToLook().any { runCatching { it.isDirectory }.getOrDefault(false) }

    /** A Pocket Beach found on this phone: the folder it is in, and what it holds. */
    class Back(val dir: File, val found: Returning.Found)

    /** With the access: the first of those folders that holds blocks, read and not changed; null when none does. Blocking. */
    fun lookBack(): Back? = if (inFolder || !allFilesAccess()) null else foldersToLook().firstNotNullOfOrNull { d ->
        runCatching { Returning.look(FolderStorage(d)) }.getOrNull()?.let { Back(d, it) }
    }

    /** What opening a Pocket Beach found did: the blocks made again, those carried in from inside the app, those left inside it; or why not. */
    class Opened(val handle: String?, val made: List<String>, val carried: List<String>, val left: List<String>, val problem: String?)

    /**
     * Open the Pocket Beach found, as it stands: his folder becomes the pocket; blocks made inside the app since it was put
     * back go with him; his shell, history and stash are made again only where the folder lacks them. Nothing in the folder
     * is changed. Blocking: call it off the main thread.
     */
    fun openBack(back: Back): Opened = synchronized(pocket) {
        fun no(why: String) = Opened(back.found.handle, emptyList(), emptyList(), emptyList(), why)
        val handle = back.found.handle ?: return no("That folder holds no passport, so Sundial can't tell whose it is.")
        if (inFolder) return no("Your blocks are in Documents/$FOLDER already.")
        if (!allFilesAccess()) return no("Sundial needs all-files access first.")
        runCatching { Hatch.hatched(storage) }.getOrNull()?.let { return no("This phone already holds a shell, ${Hatch.shellOf(it)}.") }
        val folder = FolderStorage(back.dir)
        val (carried, left) = runCatching { Returning.bringIn(privatePocket, folder, privateRegion, Private::routes) }.getOrElse { return no("The blocks inside Sundial couldn't be carried into the folder: ${it.message}.") }
        prefs.edit().putBoolean(IN_FOLDER, true).putString(FOLDER_NAME, back.dir.name).commit()
        switching.target = folder
        folderNameNow = folderDir.name
        val (made, problem) = runCatching { Returning.settle(handle, pages, storage, System.currentTimeMillis()) }.getOrElse { emptyList<String>() to (it.message ?: "it couldn't be opened") }
        if (problem != null) {
            prefs.edit().putBoolean(IN_FOLDER, false).remove(FOLDER_NAME).commit()
            switching.target = privatePocket
            folderNameNow = folderDir.name
            return no(problem)
        }
        Opened(handle, made, carried, left, null)
    }

    /**
     * Sundial 0.13.21: his shell and history, kept inside the app from 0.11 to 0.13.20, settled into his pocket with his
     * other blocks; a whole copy saved first. Nothing happens while his folder can't be reached. The names settled. Blocking.
     */
    fun settleOnce(): List<String> = synchronized(pocket) {
        if (barred() != null) return emptyList()
        val waiting = runCatching { storage.unsettled() }.getOrDefault(emptyList())
        if (waiting.isEmpty()) return emptyList()
        runCatching {
            val dir = File(filesDir, MOVE_COPIES).apply { mkdirs() }
            File(dir, "before-0.13.21-${com.phenomemental.pocketbeach.bsp.isoString(System.currentTimeMillis()).replace(':', '-')}.json").writeText(pages.saveCopy(this.waiting.text()), Charsets.UTF_8)
        }.onFailure { return emptyList() }
        runCatching { storage.settle() }.getOrDefault(emptyList())
    }

    /** Whether the copy kept inside the app from before the move still stands. */
    val privateCopyStands: Boolean
        get() = inFolder && File(filesDir, "regions/pocket").list()?.isNotEmpty() == true

    /** Remove the copy kept inside the app, on his word: his blocks stay in his folder. */
    fun removePrivateCopy() {
        if (!inFolder) return
        File(filesDir, "regions/pocket").deleteRecursively()
        File(filesDir, "regions/pocket.meta.json").delete()
    }

    /** The device tests begin with his blocks in the app's own files, as a fresh phone keeps them. */
    fun ownFilesForTests() = synchronized(pocket) {
        prefs.edit().putBoolean(IN_FOLDER, false).putBoolean(FOLDER_OFFERED, true).remove(FOLDER_NAME).commit()
        switching.target = privatePocket
        folderNameNow = folderDir.name
    }

    /** Whether Your pocket has offered the folder already: it asks once. */
    var folderOffered: Boolean
        get() = prefs.getBoolean(FOLDER_OFFERED, false)
        set(v) {
            prefs.edit().putBoolean(FOLDER_OFFERED, v).apply()
        }
    val shelf by lazy { Shelf(AssetShelfSource(assets)) }
    /** Rockpool: the app's own procedures as shipped (cook, kernel, spine:p6), read only. */
    val procedures by lazy { Shelf(AssetShelfSource(assets, "procedures/")) }
    val pocket: PocketBsp by lazy { PocketBsp(storage, shelf) }
    val pages: Pages by lazy { Pages(storage, shelf, pocket) }
    val models by lazy { ModelStore(this) }

    /** Gemma 4 E4B, the bigger: fetched only when Matthew asks for it in Settings. */
    val e4b by lazy { ModelStore(this, ModelStore.E4B) }

    /** The store of the model named [name] (Gemma 4 E2B or E4B). */
    fun store(name: String): ModelStore = if (name == ModelStore.E4B.name) e4b else models

    val gemma by lazy { Gemma({ name -> store(name) }, cacheDir.path, applicationInfo.nativeLibraryDir) }

    /** What the Ask screen asks: Gemma. The device tests put a stand-in here, since no test can run the model. */
    @Volatile private var standIn: Mind? = null
    var mind: Mind
        get() = standIn ?: gemma
        set(value) { standIn = value }
    val asking by lazy { Asking(this) }

    /** 0.8: his shell on this phone, born or adopted. */
    val hatching by lazy { com.phenomemental.pocketbeach.ui.Hatching(this) }
    val benching by lazy { Benching(this) }

    /** The one speech recogniser the app may hold, made on a tap and let go as soon as listening ends. */
    val speech by lazy { com.phenomemental.pocketbeach.ui.Speech() }

    /** A block another app has just shared in, waiting to be looked at. */
    var inbox by mutableStateOf<Received?>(null)

    /** What carries the one post. The device tests put a wire here that goes nowhere: no test posts to the beach. */
    @Volatile var wire: Wire = HttpsWire

    /** Sundial 0.12: the walker's read of the beach, a GET only, made only while Reach the beach is on. */
    @Volatile var reader: com.phenomemental.pocketbeach.bsp.BeachReader = com.phenomemental.pocketbeach.bsp.BeachReader { HttpsWire.get(it) }

    /**
     * Sundial 0.13.5: the whole pocket, saved before blocks come from the
     * beach in place of his or beside them: the app's own file, never a
     * block. Your pocket offers the newest back.
     */
    fun saveCopyBeforeTheBeach(): java.io.File {
        val dir = java.io.File(filesDir, BEACH_COPIES).apply { mkdirs() }
        val file = java.io.File(dir, "before-the-beach-${com.phenomemental.pocketbeach.bsp.isoString(System.currentTimeMillis()).replace(":", "-")}.json")
        file.writeText(pages.saveCopy(waiting.text()), Charsets.UTF_8)
        return file
    }

    companion object {
        /** Sundial 0.13.5: where the copies saved before blocks came from the beach are kept, in the app's own files. */
        const val BEACH_COPIES = "copies-before-the-beach"
    }

    /** The copies saved before blocks came from the beach, newest first. */
    fun beachCopies(): List<java.io.File> =
        (java.io.File(filesDir, BEACH_COPIES).listFiles() ?: emptyArray()).filter { it.isFile && it.name.endsWith(".json") }.sortedByDescending { it.name }

    /** What has been posted already, and where it landed. */
    val posts by lazy { Posts(this) }

    /** What the beach couldn't be reached for, kept for "Post now". */
    val unsent by lazy { Unsent(this, storage) }

    /** Sundial 0.10: today's words, not yet kept (spine:pocket-beach 1.111178719915). */
    val waiting by lazy { WaitingRoom(filesDir) }

    /** Sundial 0.10: where he stands, for the sun. */
    val where by lazy { WhereHeStands(this) }

    /** Sundial 0.10: the notes he has sent to his room. */
    val notesSent by lazy { NotesSent(filesDir) }

    /** Whether the phone has a connection, as Android says: only so "Post now" waits for one. */
    private var connected by mutableStateOf(false)

    /** The device tests say the connection is up or down, whatever Android says. */
    var connectedForTests by mutableStateOf<Boolean?>(null)

    val online: Boolean get() = connectedForTests ?: connected

    override fun onCreate() {
        super.onCreate()
        folderNameNow = folderDir.name
        runCatching { Connection.watch(this) { connected = it } }
    }

    /**
     * Send [message] once, as Matthew confirmed it: where it landed is kept,
     * and if the beach couldn't be reached the message is kept instead, to go
     * only when he taps "Post now". Blocking: call it off the main thread.
     */
    fun post(message: PoolMessage): Posted = (ownRoomRefuses(message)?.let { Posted.Refused(it) } ?: PoolPost.send(message, wire)).also { p ->
        val now = System.currentTimeMillis()
        when (p) {
            is Posted.Landed -> {
                posts.record(message, p.slot)
                unsent.drop(message)
            }
            is Posted.Unreached -> unsent.keep(message, p.why, p.mayHaveLanded, now)
            is Posted.Refused -> unsent.note(message, p.why, now)
        }
    }

    /**
     * Sundial 0.10: only this phone's own pocket, once hatched, posts, under
     * its own handle, to its own room. Why [message] may not go, or null when
     * it may. Nothing refused here touches the wire.
     */
    private fun ownRoomRefuses(message: PoolMessage): String? {
        if (message.scratch) return PoolPost.SCRATCH
        val own = runCatching { PoolPost.room(storage) }.getOrNull()
            ?: return "Posting waits for your shell: nothing is posted until this phone's pocket is hatched."
        if (own.scratch) return PoolPost.SCRATCH
        if (message.author != own.author || message.pool != own.pool)
            return "This post was made as ${message.author} for pool:${message.pool}; this phone posts only as ${own.author}, to pool:${own.pool}."
        return null
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Decision 13: when Android asks for memory back, the model goes first. Sundial 0.10.1: only when it is really short
        // (TRIM_MEMORY_COMPLETE), never because he looked at another app: the model is loaded once and kept.
        @Suppress("DEPRECATION")
        if (level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE) gemma.release()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        gemma.release()
    }

    private val prefs by lazy { getSharedPreferences("pocket", MODE_PRIVATE) }

    private val jobs by lazy {
        JobPrefs.talkTemperatureBackToDefault(prefs)
        mutableStateOf(Job.values().associateWith { JobPrefs.read(prefs, it) })
    }

    /** Each job's settings (Settings): Edge's for talking, 0.4's for writing, until he changes them. */
    fun settings(job: Job): JobSettings = jobs.value.getValue(job)

    /**
     * Sundial 0.10.1: a job he never set apart (its settings the app's own)
     * runs on Talk's engine, Talk's model, processor and context, with its own
     * drawing: Write and Sort never load a second model beside her talk's.
     */
    fun followsTalk(job: Job): Boolean = job != Job.TALK && settings(job) == JobSettings.of(job) && settings(Job.TALK).engine != settings(job).engine

    private fun effective(): Map<Job, JobSettings> {
        val talk = settings(Job.TALK)
        return jobs.value.mapValues { (job, s) -> if (followsTalk(job)) s.copy(model = talk.model, processor = talk.processor, context = talk.context) else s }
    }

    /** [job]'s settings as it runs: on the CPU when it asks for the GPU and another job's engine holds it (0.6.2); on Talk's engine when he never set it apart (0.10.1). */
    fun running(job: Job): JobSettings = Gpu.running(effective(), job)

    /** Why [job] runs on the CPU though set to the GPU: set apart from her engine, or the GPU couldn't take it. Null when it runs as set. */
    fun cpuWhy(job: Job): String? = Gpu.why(effective(), job)
        ?: running(job).takeIf { it.processor == "GPU" && mind.gpuFailed(it) }?.let { "the GPU couldn't take it, so it stays on the CPU until Sundial is opened again" }

    fun set(job: Job, s: JobSettings) {
        jobs.value = jobs.value + (job to s)
        JobPrefs.write(prefs, job, s)
    }

    private val details by lazy { mutableStateOf(prefs.getBoolean("showDetails", false)) }

    /** Whether Ask shows its workings under the conversation: her shell, the times, what each ask came to (Ask's Details switch). */
    var showDetails: Boolean
        get() = details.value
        set(on) {
            details.value = on
            prefs.edit().putBoolean("showDetails", on).apply()
        }

    private val reach by lazy { mutableStateOf(prefs.getBoolean("reachBeach", false)) }

    /** Sundial 0.12 (spine:pocket-beach 1.111178719995): whether the walker may read the beach's blocks, read only; off unless he turns it on in Settings. */
    var reachBeach: Boolean
        get() = reach.value
        set(on) {
            reach.value = on
            prefs.edit().putBoolean("reachBeach", on).apply()
        }

    /**
     * Sundial 0.12.1: the walk check's last result on this phone: how many of
     * how many arrived intact, how many arrived altered (as a number, or
     * changed; a call that never came isn't counted), when, and on which model.
     * Shown in Settings for him to report; since 0.13.2 it moves nothing: her
     * walks stay on the GPU, and the address guard holds.
     */
    class WalkChecked(val intact: Int, val of: Int, val altered: Int, val atMs: Long, val model: String) {
        /** Every address arrived as sent. */
        val allIntact: Boolean get() = intact == of
    }

    private val walkChecked by lazy {
        mutableStateOf(prefs.getInt("walkCheckOf", 0).takeIf { it > 0 }?.let { WalkChecked(prefs.getInt("walkCheckIntact", 0), it, prefs.getInt("walkCheckAltered", 0), prefs.getLong("walkCheckAt", 0), prefs.getString("walkCheckModel", "") ?: "") })
    }

    /** Sundial 0.12.1 (spine:pocket-beach 1.1111787199993): the walk check's last result, or null before he has run it. */
    var walkCheck: WalkChecked?
        get() = walkChecked.value
        set(c) {
            walkChecked.value = c
            prefs.edit().apply {
                if (c == null) remove("walkCheckOf").remove("walkCheckIntact").remove("walkCheckAltered").remove("walkCheckAt").remove("walkCheckModel")
                else putInt("walkCheckOf", c.of).putInt("walkCheckIntact", c.intact).putInt("walkCheckAltered", c.altered).putLong("walkCheckAt", c.atMs).putString("walkCheckModel", c.model)
            }.apply()
        }

    private val askLog by lazy { mutableStateOf(prefs.getBoolean("keepAskLog", false)) }

    /** 0.6.4: whether each exchange in Ask is kept in the ask log; off unless he turns it on in Settings. */
    var keepAskLog: Boolean
        get() = askLog.value
        set(on) {
            askLog.value = on
            prefs.edit().putBoolean("keepAskLog", on).apply()
        }

    /** When the last copy was saved, kept on the phone beside the blocks (never in a copy). */
    var lastSavedMs: Long?
        get() = prefs.getLong("lastSavedMs", -1L).takeIf { it >= 0 }
        set(ms) {
            prefs.edit().apply { if (ms == null) remove("lastSavedMs") else putLong("lastSavedMs", ms) }.apply()
        }
}

/** Sundial 0.13.21: his folder's name in Documents, Pocket Beach; and the name it had from 0.11 to 0.13.20, still used where his blocks were moved there. */
const val NEW_FOLDER = "Pocket Beach"
const val OLD_FOLDER = "Sundial"

@Volatile private var folderNameNow = NEW_FOLDER

/** His folder's name in Documents as every page says it: the one his blocks are in, or would go to. */
val FOLDER: String get() = folderNameNow

private const val IN_FOLDER = "blocksInFolder"
private const val FOLDER_NAME = "folderName"
private const val FOLDER_OFFERED = "folderOffered"
private const val MOVE_COPIES = "copies-before-folder"
val BARRED: String get() = "Sundial can't reach Documents/$FOLDER, where your blocks are kept, so nothing is written until Android lets it again."

/** The teaching shelf as the app bundles it, at the root of its assets. */
class AssetShelfSource(private val assets: AssetManager, private val folder: String = "") : ShelfSource {
    override fun read(file: String): String? = try {
        assets.open(folder + file).bufferedReader(Charsets.UTF_8).use { it.readText() }
    } catch (_: FileNotFoundException) {
        null
    }
}
