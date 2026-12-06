package com.phenomemental.pocketbeach.bsp

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Sundial 0.13.21, coming back: Sundial removed from his phone and put back
 * opens with nothing inside it; his Pocket Beach, in his folder, is found and
 * opened as it stands.
 */
class ReturningTest {
    private val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "../shelf")))
    private val now = 1_796_500_000_000L
    private val h = Hatch.MATTHEW_HANDLE
    private val passport = JsObj.of("_" to str("Matthew Bushell — digital social innovator."), "1" to str("The heart."))

    private fun temp(): File = Files.createTempDirectory("returning").toFile()

    /** A phone whose blocks are in his folder, hatched, with a block of his own; the folder, and the app's own files. */
    private fun inFolder(): Pair<File, File> {
        val folderDir = File(temp(), "Documents/Pocket Beach")
        val inside = temp()
        val storage = RoutedStorage(SwitchingStorage(FolderStorage(folderDir)), FileStorage(inside, "app"), Private::routes, openNow = false)
        val pages = Pages(storage, shelf, PocketBsp(storage, shelf) { now }) { now }
        check(pages.carryOut(pages.planKeep("garden", JsObj.of("_" to str("The garden, through the year."), "1" to str("Plant the bulbs.")))).ok)
        val planned = Hatch.plan(h, passport, pages, storage, now, "Hatched for the test.")
        check(Hatch.carryOut(planned, pages, storage).problem == null)
        return folderDir to inside
    }

    /** The phone after Sundial was removed and put back: the folder as it was, nothing inside the app. */
    private fun putBack(folderDir: File): Pair<RoutedStorage, Pages> {
        val storage = RoutedStorage(SwitchingStorage(FolderStorage(folderDir)), FileStorage(temp(), "app"), Private::routes, openNow = false)
        return storage to Pages(storage, shelf, PocketBsp(storage, shelf) { now }) { now }
    }

    @Test
    fun aWholePocketBeachIsFoundAndOpensAsItStood() {
        val (folderDir, _) = inFolder()
        val found = Returning.look(FolderStorage(folderDir))!!
        assertEquals(h, found.handle)
        assertTrue(found.hasShell)
        assertEquals(5, found.blocks, "his garden and his four")
        assertNotNull(found.lastWrittenMs)
        val shell = FolderStorage(folderDir).read(Hatch.shellOf(h))
        val (storage, pages) = putBack(folderDir)
        val (made, problem) = Returning.settle(h, pages, storage, now + 1000)
        assertNull(problem)
        assertEquals(emptyList(), made, "nothing is made: it is all there")
        assertEquals(h, Hatch.hatched(storage))
        assertEquals(shell, storage.read(Hatch.shellOf(h)), "his shell as it stood, byte for byte")
        assertEquals("Plant the bulbs.", pages.position(Region.POCKET, "garden", "1")?.text)
        assertTrue(storage.isOpen)
    }

    @Test
    fun aFolderFilledBeforeHisShellWasKeptThereHasItMadeAgainAroundWhatStands() {
        // As 0.11 to 0.13.20 left a folder: his passport, his stash and his own blocks; his shell and history were inside the app.
        val (folderDir, _) = inFolder()
        val folder = FolderStorage(folderDir)
        folder.delete(Hatch.shellOf(h))
        folder.delete(Hatch.historyOf(h))
        val garden = folder.read("garden")
        val found = Returning.look(FolderStorage(folderDir))!!
        assertEquals(h, found.handle)
        assertFalse(found.hasShell)
        assertEquals(3, found.blocks)
        val (storage, pages) = putBack(folderDir)
        assertNull(Hatch.hatched(storage))
        val (made, problem) = Returning.settle(h, pages, storage, now + 1000)
        assertNull(problem)
        assertEquals(listOf(Hatch.shellOf(h), Hatch.historyOf(h)), made)
        assertEquals(h, Hatch.hatched(storage))
        assertEquals(garden, storage.read("garden"), "what stood is not changed")
        // His shell made again lists the blocks that stand.
        val manifest = pages.outline(Region.POCKET, Hatch.shellOf(h))!!.joinToString("\n") { it.text.orEmpty() }
        assertTrue(manifest.contains("garden"), manifest)
        assertTrue(manifest.contains("Made again on this phone"), manifest)
    }

    @Test
    fun blocksMadeInsideTheAppBeforeHeOpenedHisFolderGoWithHim() {
        // As on 6 December: Sundial put back, a new block made inside it, and then his folder opened.
        val (folderDir, _) = inFolder()
        val inside = FileStorage(temp())
        inside.write("idea", """{"_":"A new block, made today."}""")
        inside.write("garden", """{"_":"Another garden, made inside the app."}""")
        inside.write(Asks.LOG, """{"_":"The ask log."}""")
        val folder = FolderStorage(folderDir)
        val gardenBefore = folder.read("garden")
        val hidden = FileStorage(temp(), "app")
        val (carried, left) = Returning.bringIn(inside, folder, hidden, Private::routes)
        assertEquals(listOf(Asks.LOG, "idea"), carried)
        assertEquals(listOf("garden"), left, "a block the folder already holds is left inside the app, and named")
        assertEquals("""{"_":"A new block, made today."}""", folder.read("idea"))
        assertEquals(gardenBefore, folder.read("garden"), "the folder's own is not written over")
        assertNull(folder.read(Asks.LOG), "the app's own block never goes to his folder")
        assertNotNull(hidden.read(Asks.LOG))
        assertNotNull(inside.read("idea"), "nothing inside the app is removed")
    }

    @Test
    fun anEmptyFolderIsNothingFoundAndBlocksWithNoPassportNameNobody() {
        assertNull(Returning.look(FolderStorage(File(temp(), "Pocket Beach"))))
        val dir = File(temp(), "Pocket Beach").apply { mkdirs() }
        File(dir, "garden.json").writeText("""{"_":"The garden."}""")
        File(dir, "notes.md").writeText("# not a block")
        val found = Returning.look(FolderStorage(dir))!!
        assertNull(found.handle)
        assertEquals(1, found.blocks)
        val (storage, pages) = putBack(dir)
        val (made, problem) = Returning.settle("Phenomemental", pages, storage, now)
        assertEquals(emptyList(), made)
        assertEquals("There is no passport for Phenomemental among these blocks.", problem)
        assertEquals("""{"_":"The garden."}""", storage.read("garden"))
    }
}
