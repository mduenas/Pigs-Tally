package com.markduenas.pigstally2.game

import com.markduenas.pigstally2.model.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameViewModelTest {

    // No storage is passed, so the view model never launches work on this scope
    private fun createViewModel() = GameViewModel(scope = CoroutineScope(Dispatchers.Unconfined))

    @Test
    fun testInitialState() {
        val viewModel = createViewModel()

        val state = viewModel.gameState.value
        assertEquals(listOf("player_1", "player_2"), state.players.map { it.id })
        assertFalse(state.gameStarted)
        assertEquals(GamePreferences.DEFAULT, viewModel.preferences.value)
    }

    @Test
    fun testNewGameUsesPreferences() {
        val viewModel = createViewModel()
        viewModel.updatePreferences(GamePreferences(defaultPlayerCount = 4, winningScore = 250))

        viewModel.newGame()

        val state = viewModel.gameState.value
        assertEquals(4, state.players.size)
        assertEquals("Player 4", state.players.last().name)
        assertEquals(250, state.winningScore)
        assertFalse(state.gameStarted)
        assertEquals(GamePreferences(4, 250), viewModel.preferences.value)
    }

    @Test
    fun testPlayTurnAndBank() {
        val viewModel = createViewModel()
        viewModel.startGame()

        viewModel.scorePig(ScoringPosition.TROTTER)
        viewModel.scorePig(ScoringPosition.TROTTER)
        assertEquals(20, viewModel.gameState.value.currentTurnScore)

        viewModel.bankPoints()

        val state = viewModel.gameState.value
        assertEquals(20, state.players[0].totalScore)
        assertEquals(1, state.currentPlayerIndex)
    }

    @Test
    fun testRollAgainAndUndo() {
        val viewModel = createViewModel()
        viewModel.startGame()

        viewModel.scorePig(ScoringPosition.TROTTER)
        viewModel.scorePig(ScoringPosition.RAZORBACK)
        viewModel.rollAgain()
        viewModel.scorePig(ScoringPosition.SNOUTER)
        assertEquals(20, viewModel.gameState.value.currentTurnScore)

        viewModel.undoLastRoll()

        assertEquals(10, viewModel.gameState.value.currentTurnScore)
        assertEquals(1, viewModel.gameState.value.currentTurnState.completedPairs.size)
    }

    @Test
    fun testCustomWinningScoreEndsGame() {
        val viewModel = createViewModel()
        viewModel.updatePreferences(GamePreferences(defaultPlayerCount = 2, winningScore = 50))
        viewModel.newGame()
        viewModel.startGame()

        // Double Leaning Jowler = 60 (15 + 15 + 30 bonus), past the 50 target
        viewModel.scorePig(ScoringPosition.LEANING_JOWLER)
        viewModel.scorePig(ScoringPosition.LEANING_JOWLER)
        viewModel.bankPoints()

        val state = viewModel.gameState.value
        assertTrue(state.gameEnded)
        assertEquals("player_1", state.winner?.id)
        assertEquals(60, state.winner?.totalScore)
    }

    @Test
    fun testPlayerManagement() {
        val viewModel = createViewModel()

        // Added players get a random "player_N" id that can equal a default player's id,
        // so clear the defaults first and work with the added player alone
        viewModel.removePlayer("player_1")
        viewModel.removePlayer("player_2")
        assertTrue(viewModel.gameState.value.players.isEmpty())

        viewModel.addPlayer("Ann")
        val ann = viewModel.gameState.value.players.single()
        assertEquals("Ann", ann.name)

        viewModel.updatePlayerName(ann.id, "Annie")
        assertEquals("Annie", viewModel.gameState.value.players.single().name)

        viewModel.removePlayer(ann.id)
        assertTrue(viewModel.gameState.value.players.isEmpty())
    }
}
