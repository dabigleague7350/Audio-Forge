package com.biasnil.audioforge.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GameOptionsTest {
    @Test
    fun `difficulty sets a higher combo multiplier ceiling`() {
        assertEquals(listOf(3, 5, 7, 10), (0..3).map { GameOptions.maximumComboMultiplier(it) })
    }

    @Test
    fun `combo multiplier stops at the selected difficulty ceiling`() {
        (0..3).forEach { difficulty ->
            assertEquals(GameOptions.maximumComboMultiplier(difficulty).toFloat(), GameOptions.comboMultiplier(10_000, difficulty), 0.001f)
        }
    }

    @Test
    fun `empty and negative combos keep the base multiplier`() {
        assertEquals(1f, GameOptions.comboMultiplier(0, 3), 0.001f)
        assertEquals(1f, GameOptions.comboMultiplier(-5, 3), 0.001f)
    }
}
