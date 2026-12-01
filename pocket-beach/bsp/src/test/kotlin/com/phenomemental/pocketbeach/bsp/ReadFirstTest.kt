package com.phenomemental.pocketbeach.bsp

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Sundial 0.13.3 (spine:pocket-beach 1.1111787199994, revised 23 November):
 * a reply that writes a tool call or "data received" is told apart. Sundial
 * 0.13.10: the block his words named, read first, is gone with naming
 * (PointingTest has what replaced it).
 */
class ReadFirstTest {
    private val shelf = Shelf(DirShelfSource(File(System.getProperty("pocket.shelf") ?: "../shelf")))
    private val h = "Phenomemental"

    @Test
    fun aWrittenToolCallOrDataReceivedIsToldApart() {
        assertTrue(NothingRead.pretends("```tool_code\nprint(bsp(block=\"passport:Phenomemental\"))\n```"))
        assertTrue(NothingRead.pretends("bsp(agent_id=\"pocket\", block=\"passport:Phenomemental\")"))
        assertTrue(NothingRead.pretends("Data received. Your passport says you belong to the Temporal Weavers Guild."))
        assertTrue(NothingRead.pretends("{\"name\": \"bsp\", \"arguments\": {\"block\": \"passport\"}}"))
        assertTrue(NothingRead.pretends("<|tool_call|>call:bsp{block:passport}"))
        assertFalse(NothingRead.pretends("Your passport says to keep things short, one thing at a time."))
        assertFalse(NothingRead.pretends("I haven't read your passport yet. Shall I?"))
        assertFalse(NothingRead.pretends("The data you gave me was received with thanks."))
        // His phone, 19:21: her summary of the file he attached named the protocol, and the mark fired.
        assertFalse(NothingRead.pretends("The documentation describes the **BSP (Block-Spindle-Point)** protocol, a hierarchical addressing system."))
        assertFalse(NothingRead.pretends("BSP (Block Spindle Point) walks a block"))
        assertTrue(NothingRead.pretends("bsp( block = \"strata\", spindle = \"3.4\" )"))
        assertTrue(NothingRead.pretends("BSP(\"strata\")"))
    }
}
