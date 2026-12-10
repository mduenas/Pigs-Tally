package com.markduenas.pigstally2.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameStateTest {

    private fun players(vararg eliminated: Boolean): List<Player> {
        return eliminated.mapIndexed { index, isEliminated ->
            Player(id = "player${index + 1}", name = "Player ${index + 1}", isEliminated = isEliminated)
        }
    }

    @Test
    fun testNextPlayerSkipsEliminatedPlayers() {
        val state = GameState(players = players(false, true, false), currentPlayerIndex = 0)

        assertEquals("player3", state.nextPlayer?.id)
        assertEquals(listOf("player1", "player3"), state.activePlayers.map { it.id })
    }

    @Test
    fun testNextPlayerWrapsAround() {
        val state = GameState(players = players(true, false, false), currentPlayerIndex = 2)

        assertEquals("player2", state.nextPlayer?.id)
    }

    @Test
    fun testNoNextPlayerWhenOneActivePlayerLeft() {
        val state = GameState(players = players(false, true), currentPlayerIndex = 0)

        assertNull(state.nextPlayer)
        assertFalse(state.canContinueGame())
    }

    @Test
    fun testCanContinueGame() {
        val state = GameState(players = players(false, false), gameStarted = true)
        assertTrue(state.canContinueGame())

        assertFalse(state.copy(gameEnded = true).canContinueGame())
        assertFalse(state.copy(winner = state.players[0]).canContinueGame())
    }

    @Test
    fun testCurrentPlayerOutOfRangeIsNull() {
        assertNull(GameState().currentPlayer)
        assertNull(GameState(players = players(false, false), currentPlayerIndex = 5).currentPlayer)
    }
}
