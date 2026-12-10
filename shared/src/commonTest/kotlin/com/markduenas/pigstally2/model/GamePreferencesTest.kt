package com.markduenas.pigstally2.model

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GamePreferencesTest {

    @Test
    fun testDefaultsAreValid() {
        assertTrue(GamePreferences.DEFAULT.isValid())
    }

    @Test
    fun testPlayerCountBoundaries() {
        assertFalse(GamePreferences(defaultPlayerCount = 1).isValid())
        assertTrue(GamePreferences(defaultPlayerCount = 2).isValid())
        assertTrue(GamePreferences(defaultPlayerCount = 6).isValid())
        assertFalse(GamePreferences(defaultPlayerCount = 7).isValid())
    }

    @Test
    fun testWinningScoreBoundaries() {
        assertFalse(GamePreferences(winningScore = 49).isValid())
        assertTrue(GamePreferences(winningScore = 50).isValid())
        assertTrue(GamePreferences(winningScore = 500).isValid())
        assertFalse(GamePreferences(winningScore = 501).isValid())
        assertFalse(GamePreferences(winningScore = 0).isValid())
    }
}
