package com.phenomemental.pocketbeach.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Sundial 0.13.22: Engine blocks numbers a recipe's steps as the cook's page does, so the number he reads there is the one he finds. */
class PageAddressTest {
    @Test
    fun aStepIsNumberedAsTheBlocksPageNumbersIt() {
        assertEquals("6.31", pageAddress("6.3.1"))
        assertEquals("6.3221", pageAddress("6.3.2.2.1"))
        assertEquals("6.3", pageAddress("6.3"))
        assertEquals("7.1", pageAddress("7.1"))
        // Sundial 0.13.23: the greeting's line handed her, beneath 3.2.
        assertEquals("3.22", pageAddress("3.2.2"))
        assertEquals("1.10.2", pageAddress("1.10.2"))
    }
}
