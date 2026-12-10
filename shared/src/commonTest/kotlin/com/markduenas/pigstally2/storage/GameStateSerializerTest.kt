package com.markduenas.pigstally2.storage

import com.markduenas.pigstally2.model.GameState
import com.markduenas.pigstally2.model.Player
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameStateSerializerTest {

    private fun createSavedGameState(): GameState {
        return GameState(
            players = listOf(
                Player(id = "player1", name = "Ann", totalScore = 42),
                Player(id = "player2", name = "Bob", totalScore = 7, isEliminated = true),
                Player(id = "player3", name = "Cy", totalScore = 0)
            ),
            currentPlayerIndex = 2,
            currentTurnScore = 15,
            gameStarted = true,
            gameEnded = false,
            roundNumber = 4
        )
    }

    @Test
    fun testSerializedFormat() {
        // The stored string format must stay stable so saved games can still be read
        val serialized = GameStateSerializer.serialize(createSavedGameState())

        assertEquals(
            "player1,Ann,42,false;player2,Bob,7,true;player3,Cy,0,false|2|15|true|false||4",
            serialized
        )
    }

    @Test
    fun testRoundTripKeepsPlayersAndProgress() {
        val original = createSavedGameState()

        val restored = GameStateSerializer.deserialize(GameStateSerializer.serialize(original))

        assertNotNull(restored)
        assertEquals(original.players, restored.players)
        assertEquals(2, restored.currentPlayerIndex)
        assertEquals(15, restored.currentTurnScore)
        assertTrue(restored.gameStarted)
        assertEquals(false, restored.gameEnded)
        assertNull(restored.winner)
        assertEquals(4, restored.roundNumber)
    }

    @Test
    fun testRoundTripRestoresWinnerFromPlayers() {
        val winner = Player(id = "player1", name = "Ann", totalScore = 105)
        val original = GameState(
            players = listOf(winner, Player(id = "player2", name = "Bob", totalScore = 60)),
            gameStarted = true,
            gameEnded = true,
            winner = winner
        )

        val restored = GameStateSerializer.deserialize(GameStateSerializer.serialize(original))

        assertNotNull(restored)
        assertTrue(restored.gameEnded)
        assertEquals(winner, restored.winner)
    }

    @Test
    fun testRoundTripWithNoPlayers() {
        val restored = GameStateSerializer.deserialize(GameStateSerializer.serialize(GameState()))

        assertNotNull(restored)
        assertTrue(restored.players.isEmpty())
        assertEquals(0, restored.currentPlayerIndex)
        assertEquals(1, restored.roundNumber)
    }

    @Test
    fun testTooFewFieldsReturnsNull() {
        assertNull(GameStateSerializer.deserialize(""))
        assertNull(GameStateSerializer.deserialize("player1,Ann,0,false|0|0|true|false|"))
    }

    @Test
    fun testIncompletePlayerReturnsNull() {
        // Player entry is missing its score and eliminated flag
        assertNull(GameStateSerializer.deserialize("player1,Ann|0|0|true|false||1"))
    }

    @Test
    fun testUnreadableValuesFallBackToDefaults() {
        val restored = GameStateSerializer.deserialize("player1,Ann,lots,maybe|x|y|yes|no||z")

        assertNotNull(restored)
        val player = restored.players.single()
        assertEquals("Ann", player.name)
        assertEquals(0, player.totalScore)
        assertEquals(false, player.isEliminated)
        assertEquals(0, restored.currentPlayerIndex)
        assertEquals(0, restored.currentTurnScore)
        assertEquals(false, restored.gameStarted)
        assertEquals(false, restored.gameEnded)
        assertEquals(1, restored.roundNumber)
    }

    @Test
    fun testUnknownWinnerIdIsIgnored() {
        val restored = GameStateSerializer.deserialize("player1,Ann,100,false|0|0|true|true|ghost|2")

        assertNotNull(restored)
        assertTrue(restored.gameEnded)
        assertNull(restored.winner)
    }
}
