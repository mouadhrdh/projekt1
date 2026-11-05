package gui

import entity.CardSuit
import entity.CardValue
import entity.FacultyGame
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import service.RootService
import org.junit.jupiter.api.Assertions.assertTrue
/** Testet, welche Aktionen die GUI für den Spieler am Zug freigibt. */
class LiteratureAvailableActionsTest {

    /** Startet ein Spiel, setzt die Aktionspunkte und füllt die zentrale Literatur. */
    private fun setupGame(actionPoints: Int, literatureCards: Int): FacultyGame {
        val rootService = RootService()
        rootService.gameService.startNewGame(listOf("Alice", "Bob"))
        val game = rootService.currentGame!!
        game.faculties[game.facultyAtTurn].actionPoints = actionPoints
        repeat(literatureCards) {
            game.centralLiterature.add(ResearchCard(CardValue.ACE, CardSuit.SPADES))
        }
        return game
    }

    /** Mit 2 Aktionspunkten und Literaturkarten ist "Literatur nutzen" erlaubt. */
    @Test
    fun testUseLiteratureAvailable() {
        assertEquals(setOf(GameAction.USE_LITERATURE), availableActions(setupGame(2, 3)))
    }

    /** Mit nur 1 Aktionspunkt ist "Literatur nutzen" nicht erlaubt. */
    @Test
    fun testUseLiteratureNotAvailableWithOneActionPoint() {
        assertEquals(emptySet<GameAction>(), availableActions(setupGame(1, 3)))
    }

    /** Ohne Karten in der zentralen Literatur ist "Literatur nutzen" nicht erlaubt. */
    @Test
    fun testUseLiteratureNotAvailableWithEmptyLiterature() {
        assertEquals(emptySet<GameAction>(), availableActions(setupGame(2, 0)))
    }

    /** Mit 1 Aktionspunkt, Handkarte und Nachziehstapel ist "Strategie anpassen" erlaubt. */
    @Test
    fun testAdjustStrategyAvailable() {
        val game = setupGame(1, 0)
        game.faculties[game.facultyAtTurn].handCards.add(ResearchCard(CardValue.ACE, CardSuit.SPADES))
        game.drawStack.push(ResearchCard(CardValue.ACE, CardSuit.HEARTS))
        assertTrue(GameAction.ADJUST_STRATEGY in availableActions(game))
    }
}