package com.biasnil.audioforge.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BeatScoreTest {
    @Test
    fun perfectRunWithoutMissesIsSS() {
        assertEquals("SS", rankFor(1f, 0))
    }

    @Test
    fun aMissKeepsItFromSS() {
        assertEquals("S", rankFor(1f, 1))
    }

    @Test
    fun ranksFallWithAccuracy() {
        assertEquals("S", rankFor(0.95f, 2))
        assertEquals("A", rankFor(0.88f, 4))
        assertEquals("B", rankFor(0.78f, 6))
        assertEquals("C", rankFor(0.65f, 9))
        assertEquals("D", rankFor(0.30f, 20))
    }

    @Test
    fun rankValuesAreOrdered() {
        val ranks = listOf("", "D", "C", "B", "A", "S", "SS")
        assertEquals(ranks, ranks.sortedBy { rankValue(it) })
        assertTrue(rankValue("SS") > rankValue("S"))
    }
}
