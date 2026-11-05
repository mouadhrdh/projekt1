package gui

import entity.CardSuit
import entity.CardValue
import entity.FacultyGame
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import service.RootService

/**
 * Tests whether the GUI correctly enables the
 * "Neue Ideen gewinnen" action.
 */
class AvailableActionsTest {

    /**
     * Starts a game with two players and sets the
     * action points of the current player.
     */
    private fun setupGame(
        actionPoints: Int
    ): FacultyGame {
        val rootService = RootService()

        rootService.gameService.startNewGame(
            listOf("Alice", "Bob")
        )

        val game = rootService.currentGame!!

        game.faculties[game.facultyAtTurn].actionPoints = actionPoints

        return game
    }

    /**
     * With at least 1 action point, an available hand slot
     * and cards in the draw stack, "Neue Ideen gewinnen"
     * should be available.
     */
    @Test
    fun testGainIdeaAvailable() {
        val game = setupGame(1)

        // The player has 5 cards, so there is still room for another card.
        game.faculties[game.facultyAtTurn].handCards.add(
            ResearchCard(CardValue.ACE, CardSuit.SPADES)
        )
        game.faculties[game.facultyAtTurn].handCards.add(
            ResearchCard(CardValue.TWO, CardSuit.HEARTS)
        )
        game.faculties[game.facultyAtTurn].handCards.add(
            ResearchCard(CardValue.THREE, CardSuit.CLUBS)
        )
        game.faculties[game.facultyAtTurn].handCards.add(
            ResearchCard(CardValue.FOUR, CardSuit.DIAMONDS)
        )
        game.faculties[game.facultyAtTurn].handCards.add(
            ResearchCard(CardValue.FIVE, CardSuit.SPADES)
        )

        // The draw stack contains a card.
        game.drawStack.push(
            ResearchCard(CardValue.SIX, CardSuit.HEARTS)
        )

        assertTrue(GameAction.GAIN_IDEA in availableActions(game))
    }

    /**
     * With no action points, "Neue Ideen gewinnen"
     * should not be available.
     */
    @Test
    fun testGainIdeaNotAvailableWithoutActionPoints() {
        val game = setupGame(0)

        game.faculties[game.facultyAtTurn].handCards.add(
            ResearchCard(CardValue.ACE, CardSuit.SPADES)
        )

        game.drawStack.push(
            ResearchCard(CardValue.TWO, CardSuit.HEARTS)
        )

        assertEquals(
            emptySet<GameAction>(),
            availableActions(game)
        )
    }

    /**
     * With six cards in the hand, "Neue Ideen gewinnen"
     * should not be available.
     */
    @Test
    fun testGainIdeaNotAvailableWithFullHand() {
        val game = setupGame(1)

        repeat(6) {
            game.faculties[game.facultyAtTurn].handCards.add(
                ResearchCard(CardValue.ACE, CardSuit.SPADES)
            )
        }

        game.drawStack.push(
            ResearchCard(CardValue.TWO, CardSuit.HEARTS)
        )

        assertFalse(GameAction.GAIN_IDEA in availableActions(game))
    }

    /**
     * With an empty draw stack, "Neue Ideen gewinnen"
     * should not be available.
     */
    @Test
    fun testGainIdeaNotAvailableWithEmptyDrawStack() {
        val game = setupGame(1)

        game.faculties[game.facultyAtTurn].handCards.add(
            ResearchCard(CardValue.ACE, CardSuit.SPADES)
        )

        assertEquals(
            emptySet<GameAction>(),
            availableActions(game)
        )
    }
}