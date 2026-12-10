package com.markduenas.pigstally2.game

import com.markduenas.pigstally2.model.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Edge cases and game-flow rules not covered by GameEngineTest.
 */
class GameEngineRulesTest {

    private val gameEngine = GameEngine()

    private fun createTestGameState(
        playerCount: Int = 2,
        winningScore: Int = 100
    ): GameState {
        return GameState(
            players = (1..playerCount).map { Player(id = "player$it", name = "Player $it") },
            gameStarted = true,
            currentPlayerIndex = 0,
            winningScore = winningScore
        )
    }

    private fun GameState.withScore(playerId: String, score: Int): GameState {
        return copy(players = players.map { if (it.id == playerId) it.copy(totalScore = score) else it })
    }

    private fun roll(state: GameState, vararg positions: ScoringPosition): GameState {
        return positions.fold(state) { current, position ->
            gameEngine.processAction(current, GameAction.ScorePig(position))
        }
    }

    // --- Scoring rules ---

    @Test
    fun testSiderThenDotSiderIsPigOut() {
        // Sider entered first, Dot Sider second: opposite sides = Pig Out, never 1 point
        var state = createTestGameState().withScore("player1", 30)

        state = roll(state, ScoringPosition.DOT_DOWN)
        assertEquals(0, state.currentPlayerIndex) // No penalty until the pair is complete

        state = roll(state, ScoringPosition.DOT_UP)

        assertEquals(0, state.currentTurnScore)
        assertEquals(30, state.players[0].totalScore) // Banked score untouched
        assertEquals(1, state.currentPlayerIndex)
        assertEquals(TurnState(), state.currentTurnState)
    }

    @Test
    fun testPigOutLosesEarlierPairsInSameTurn() {
        var state = createTestGameState().withScore("player1", 30)

        state = roll(state, ScoringPosition.SNOUTER, ScoringPosition.SNOUTER) // 40
        state = gameEngine.processAction(state, GameAction.RollAgain)
        assertEquals(40, state.currentTurnScore)

        state = roll(state, ScoringPosition.DOT_UP, ScoringPosition.DOT_DOWN)

        assertEquals(0, state.currentTurnScore)
        assertEquals(30, state.players[0].totalScore) // The 40 turn points were never banked
        assertEquals(1, state.currentPlayerIndex)
    }

    @Test
    fun testOinkerOnSecondPigResetsTotalScore() {
        var state = createTestGameState().withScore("player1", 40)

        state = roll(state, ScoringPosition.TROTTER, ScoringPosition.OINKER)

        assertEquals(0, state.players[0].totalScore)
        assertEquals(0, state.currentTurnScore)
        assertEquals(1, state.currentPlayerIndex)
    }

    // --- Winning ---

    @Test
    fun testExactWinningScoreWins() {
        var state = createTestGameState().withScore("player1", 90)

        state = roll(state, ScoringPosition.TROTTER, ScoringPosition.RAZORBACK) // 10
        state = gameEngine.processAction(state, GameAction.BankPoints)

        assertTrue(state.gameEnded)
        assertEquals("player1", state.winner?.id)
        assertEquals(100, state.winner?.totalScore)
    }

    @Test
    fun testCustomWinningScoreIsNotReachedAt100() {
        var state = createTestGameState(winningScore = 200).withScore("player1", 95)

        state = roll(state, ScoringPosition.TROTTER, ScoringPosition.RAZORBACK) // 10
        state = gameEngine.processAction(state, GameAction.BankPoints)

        assertFalse(state.gameEnded)
        assertNull(state.winner)
        assertEquals(105, state.players[0].totalScore)
        assertEquals(1, state.currentPlayerIndex)
    }

    @Test
    fun testCustomWinningScoreReached() {
        var state = createTestGameState(winningScore = 200).withScore("player1", 190)

        state = roll(state, ScoringPosition.TROTTER, ScoringPosition.RAZORBACK) // 10
        state = gameEngine.processAction(state, GameAction.BankPoints)

        assertTrue(state.gameEnded)
        assertEquals("player1", state.winner?.id)
    }

    // --- Turn order ---

    @Test
    fun testRoundIncrementsWhenTurnWrapsToFirstPlayer() {
        var state = createTestGameState()

        state = roll(state, ScoringPosition.TROTTER, ScoringPosition.RAZORBACK)
        state = gameEngine.processAction(state, GameAction.BankPoints)
        assertEquals(1, state.currentPlayerIndex)
        assertEquals(1, state.roundNumber)

        state = roll(state, ScoringPosition.TROTTER, ScoringPosition.RAZORBACK)
        state = gameEngine.processAction(state, GameAction.BankPoints)
        assertEquals(0, state.currentPlayerIndex)
        assertEquals(2, state.roundNumber)
    }

    @Test
    fun testPiggybackWithThreePlayersSkipsEliminatedPlayer() {
        var state = createTestGameState(playerCount = 3)

        // Player 1 is eliminated; the game goes on with two players
        state = roll(state, ScoringPosition.PIGGYBACK)
        assertTrue(state.players[0].isEliminated)
        assertFalse(state.gameEnded)
        assertEquals(1, state.currentPlayerIndex)

        // Player 2 banks, then player 3 banks; turn wraps past eliminated player 1
        state = roll(state, ScoringPosition.TROTTER, ScoringPosition.RAZORBACK)
        state = gameEngine.processAction(state, GameAction.BankPoints)
        assertEquals(2, state.currentPlayerIndex)

        state = roll(state, ScoringPosition.TROTTER, ScoringPosition.RAZORBACK)
        state = gameEngine.processAction(state, GameAction.BankPoints)
        assertEquals(1, state.currentPlayerIndex)
        assertEquals(2, state.roundNumber)
    }

    // --- Ignored actions ---

    @Test
    fun testScoringIgnoredBeforeGameStarts() {
        val state = createTestGameState().copy(gameStarted = false)

        assertSame(state, roll(state, ScoringPosition.TROTTER))
    }

    @Test
    fun testActionsIgnoredAfterGameEnds() {
        // A complete scoring pair, so banking and rolling again would be accepted if the game were still on
        val state = roll(createTestGameState(), ScoringPosition.TROTTER, ScoringPosition.RAZORBACK)
            .copy(gameEnded = true)
        assertEquals(10, state.currentTurnScore)
        assertTrue(state.currentTurnState.canRollAgain)

        assertSame(state, roll(state, ScoringPosition.TROTTER))
        assertSame(state, gameEngine.processAction(state, GameAction.BankPoints))
        assertSame(state, gameEngine.processAction(state, GameAction.RollAgain))
    }

    @Test
    fun testBankIgnoredWithoutCompletePair() {
        val fresh = createTestGameState()
        assertSame(fresh, gameEngine.processAction(fresh, GameAction.BankPoints))

        // One pig scored, the pair is not complete yet
        val onePig = roll(fresh, ScoringPosition.SNOUTER)
        assertSame(onePig, gameEngine.processAction(onePig, GameAction.BankPoints))
    }

    @Test
    fun testRollAgainIgnoredUntilPairComplete() {
        val onePig = roll(createTestGameState(), ScoringPosition.TROTTER)

        assertSame(onePig, gameEngine.processAction(onePig, GameAction.RollAgain))
    }

    // --- Undo ---

    @Test
    fun testUndoWithNothingToUndo() {
        val state = createTestGameState()

        assertSame(state, gameEngine.processAction(state, GameAction.UndoLastRoll))
    }

    @Test
    fun testUndoAfterRollAgainRemovesWholeCompletedPair() {
        var state = createTestGameState()
        state = roll(state, ScoringPosition.TROTTER, ScoringPosition.TROTTER) // 20
        state = gameEngine.processAction(state, GameAction.RollAgain)

        state = gameEngine.processAction(state, GameAction.UndoLastRoll)

        assertTrue(state.currentTurnState.completedPairs.isEmpty())
        assertEquals(0, state.currentTurnScore)
    }

    // --- Player setup ---

    @Test
    fun testStartGameNeedsTwoPlayers() {
        val onePlayer = createTestGameState(playerCount = 1).copy(gameStarted = false)
        assertFalse(gameEngine.processAction(onePlayer, GameAction.StartGame).gameStarted)

        val twoPlayers = createTestGameState(playerCount = 2).copy(gameStarted = false)
        assertTrue(gameEngine.processAction(twoPlayers, GameAction.StartGame).gameStarted)
    }

    @Test
    fun testAddPlayerWithBlankNameGetsDefaultName() {
        val state = createTestGameState().copy(gameStarted = false)

        val withBlank = gameEngine.processAction(state, GameAction.AddPlayer("  "))
        assertEquals(3, withBlank.players.size)
        assertEquals("Player 3", withBlank.players.last().name)
        assertTrue(withBlank.players.last().id.startsWith("player_"))

        val withName = gameEngine.processAction(state, GameAction.AddPlayer("Ann"))
        assertEquals("Ann", withName.players.last().name)
    }

    @Test
    fun testUpdatePlayerNameKeepsOldNameWhenBlank() {
        val state = createTestGameState()

        val renamed = gameEngine.processAction(state, GameAction.UpdatePlayerName("player1", "Ann"))
        assertEquals("Ann", renamed.players[0].name)

        val blank = gameEngine.processAction(renamed, GameAction.UpdatePlayerName("player1", ""))
        assertEquals("Ann", blank.players[0].name)
    }

    @Test
    fun testRemovingLastPlayerWhileCurrentResetsIndex() {
        val state = createTestGameState(playerCount = 3).copy(currentPlayerIndex = 2)

        val newState = gameEngine.processAction(state, GameAction.RemovePlayer("player3"))

        assertEquals(listOf("player1", "player2"), newState.players.map { it.id })
        assertEquals(0, newState.currentPlayerIndex)
    }

    @Test
    fun testNewGameActionResetsToTwoDefaultPlayers() {
        val state = createTestGameState(playerCount = 4).withScore("player1", 80)

        val newState = gameEngine.processAction(state, GameAction.NewGame)

        assertEquals(listOf("player_1", "player_2"), newState.players.map { it.id })
        assertTrue(newState.players.all { it.totalScore == 0 })
        assertFalse(newState.gameStarted)
        assertEquals(1, newState.roundNumber)
    }
}
