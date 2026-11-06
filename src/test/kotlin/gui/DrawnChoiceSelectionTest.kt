package gui

import entity.CardSuit
import entity.CardValue
import entity.FacultyGame
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import service.RootService

/** Testet die Auswahl der gezogenen Karten bei "Strategie anpassen". */
class DrawnChoiceSelectionTest {

    /** Startet ein Spiel und legt eine Karte auf die Hand des aktiven Spielers. */
    private fun startGame(): FacultyGame {
        val rootService = RootService()
        rootService.gameService.startNewGame(listOf("Alice", "Bob"))
        val game = checkNotNull(rootService.currentGame)
        game.faculties[game.facultyAtTurn].handCards.add(card())
        return game
    }

    /** Erzeugt eine Beispielkarte. */
    private fun card(): ResearchCard =
        ResearchCard(CardValue.ACE, CardSuit.SPADES)

    /** Baut den Anzeigezustand mit der angegebenen Anzahl gezogener Karten. */
    private fun stateWith(game: FacultyGame, drawnCount: Int): GameTableState =
        GameTableStateMapper.from(
            game,
            drawnChoices = List(drawnCount) { card() }
        )

    /** Der Mapper übernimmt die angebotenen Karten in den Anzeigezustand. */
    @Test
    fun mapperCopiesDrawnChoices() {
        val state = stateWith(startGame(), 2)
        assertEquals(2, state.drawnChoices.size)
    }

    /** Ohne angebotene Karten bleibt die Liste leer. */
    @Test
    fun drawnChoicesEmptyByDefault() {
        val state = GameTableStateMapper.from(startGame())
        assertTrue(state.drawnChoices.isEmpty())
    }

    /** Eine gültige gezogene Karte wird gewählt und setzt die Aktion. */
    @Test
    fun selectDrawnCardAcceptsValidIndex() {
        val state = stateWith(startGame(), 2)
        val selection = GameSelectionState()

        assertTrue(selection.selectTarget(GameTarget.Drawn(1), state))
        assertEquals(GameAction.ADJUST_STRATEGY, selection.selectedAction)
        assertEquals(GameTarget.Drawn(1), selection.selectedTarget)
    }

    /** Ein Index außerhalb der gezogenen Karten wird abgelehnt. */
    @Test
    fun selectDrawnCardRejectsInvalidIndex() {
        val state = stateWith(startGame(), 2)
        val selection = GameSelectionState()

        assertFalse(selection.selectTarget(GameTarget.Drawn(2), state))
        assertNull(selection.selectedTarget)
    }

    /** Ohne angebotene Karten kann keine gezogene Karte gewählt werden. */
    @Test
    fun selectDrawnCardRejectedWithoutChoices() {
        val state = GameTableStateMapper.from(startGame())
        val selection = GameSelectionState()

        assertFalse(selection.selectTarget(GameTarget.Drawn(0), state))
    }

    /** Während der Auswahl sind Handkarten nicht mehr wählbar. */
    @Test
    fun handCardRejectedWhileChoosing() {
        val game = startGame()
        val actions = setOf(GameAction.ADJUST_STRATEGY)
        val selection = GameSelectionState()
        selection.selectAction(GameAction.ADJUST_STRATEGY, actions)

        val plain = GameTableStateMapper.from(game)
        assertTrue(selection.selectTarget(GameTarget.Hand(0), plain))

        val choosing = stateWith(game, 2)
        assertFalse(selection.selectTarget(GameTarget.Hand(0), choosing))
    }
}