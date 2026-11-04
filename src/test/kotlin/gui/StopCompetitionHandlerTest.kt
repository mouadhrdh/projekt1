package gui

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import service.RootService

/**
 * Tests für den StopCompetitionHandler.
 */
class StopCompetitionHandlerTest {

    /** Erstellt ein Spiel mit 2 Fakultäten
     *
     * @return ein neues Spiel mit 2 Fakultäten
     */
    private fun createGame() : FacultyGame =
        FacultyGame(
            listOf(
                Faculty("Fakultät 1"),
                Faculty("Fakultät 2")
            )
        )

    /**
     * Prüft, ob die Aktion verfügbar ist, wenn ein Mitspieler
     * Forschungskarten besitzt und
     */
    @Test
    fun isAvailableReturnsTrueWhenOpponentHasResearchAndEnoughActionPoints() {
        val game = createGame()
        game.faculties[0].actionPoints = GameAction.STOP_COMPETITION.cost

        game.faculties[1].addResearch(
            ResearchCard(CardValue.ACE, CardSuit.SPADES)
        )

        assertTrue(StopCompetitionHandler.isAvailable(game))
    }
    /**
     * Prüft, ob die Aktion nicht verfügbar ist, wenn die aktive
     * Fakultät zu wenige Aktionspunkte besitzt.
     */
    @Test
    fun isAvailableReturnsFalseWhenNotEnoughActionPoints() {
        val game = createGame()
        game.faculties[0].actionPoints =
            GameAction.STOP_COMPETITION.cost - 1

        game.faculties[1].addResearch(
            ResearchCard(CardValue.ACE, CardSuit.SPADES)
        )

        assertFalse(StopCompetitionHandler.isAvailable(game))
    }

    /**
     * Prüft, ob die Aktion nicht verfügbar ist, wenn kein Mitspieler
     * einen gefüllten Forschungsstapel besitzt.
     */
    @Test
    fun isAvailableReturnsFalseWhenNoOpponentHasResearch() {
        val game = createGame()
        game.faculties[0].actionPoints = GameAction.STOP_COMPETITION.cost

        assertFalse(StopCompetitionHandler.isAvailable(game))
    }

    /**
     * Prüft, ob der eigene Forschungsstapel bei der Verfügbarkeitsprüfung
     * nicht als gültiges Ziel berücksichtigt wird.
     */
    @Test
    fun isAvailableReturnsFalseWhenOnlyActiveFacultyHasResearch() {
        val game = createGame()
        game.faculties[0].actionPoints = GameAction.STOP_COMPETITION.cost

        game.faculties[0].addResearch(
            ResearchCard(CardValue.ACE, CardSuit.SPADES)
        )

        assertFalse(StopCompetitionHandler.isAvailable(game))
    }

    /**
     * Prüft, ob bei einem ungültigen Ziel eine entsprechende Fehlermeldung
     * angezeigt wird.
     */
    @Test
    fun handleShowsErrorForInvalidTarget() {
        val errors = mutableListOf<String>()
        val handler = StopCompetitionHandler(RootService()) {
            errors.add(it)
        }

        handler.handle(GameTarget.Hand(0))

        assertEquals(listOf(GameAction.STOP_COMPETITION.hint), errors)
    }

    /**
     * Prüft, ob bei einem gültigen Forschungsziel die vorgesehene
     * Vorschau-Meldung angezeigt wird.
     */
    @Test
    fun handleShowsPreviewMessageForResearchTarget() {
        val errors = mutableListOf<String>()
        val handler = StopCompetitionHandler(RootService()) {
            errors.add(it)
        }

        handler.handle(
            GameTarget.Research(
                playerIndex = 1,
                suit = CardSuit.SPADES
            )
        )

        assertEquals(
            listOf("Diese Aktion wird erst mit der Service-Schicht aktiviert."),
            errors
        )
    }
}