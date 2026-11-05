package service

import entity.Faculty
import entity.FacultyGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class GameServiceTest {
    /**
     * Erstellt ein Spiel mit der angegebenen Anzahl an Fakultäten
     * und setzt es als aktuell laufendes Spiel im RootService.
     *
     * @param rootService Der RootService, dem das Spiel zugewiesen wird.
     * @param playerCount Die Anzahl der Fakultäten im Spiel.
     * @return Das erstellte Spiel.
     */
    private fun createGame(rootService: RootService, playerCount: Int): FacultyGame {
        val faculties = MutableList(playerCount) { index ->
            Faculty("Fakultät ${index + 1}")
        }

        val game = FacultyGame(faculties)
        rootService.currentGame = game
        return game
    }

    /**
     * Prüft, ob startTurn() die Aktionspunkte der aktiven Fakultät
     * auf den Ausgangswert zurücksetzt.
     *
     * Die Aktionspunkte der anderen Fakultäten dürfen dabei
     * nicht verändert werden.
     */
    @Test
    fun startTurnSetztAPzurueck () {
        val rootService = RootService()
        val gameService = rootService.gameService
        val game = createGame(rootService, 2)

        game.faculties[0].actionPoints = 0
        game.faculties[1].actionPoints = 1

        gameService.startTurn()

        assertEquals(2, game.faculties[0].actionPoints)
        assertEquals(1, game.faculties[1].actionPoints)
    }

    /**
     * Prüft, ob startTurn() eine IllegalStateException auslöst,
     * wenn aktuell kein Spiel läuft.
     */
    @Test
    fun startTurnWirftExceptionWennKeinSpielLäuft() {
        val rootService = RootService()
        val gameService = rootService.gameService

        assertThrows(IllegalStateException::class.java) {
            gameService.startTurn()
        }
    }

    /**
     * Prüft, ob endTurn() zur nächsten Fakultät wechselt,
     * die Aktionspunkte der neuen aktiven Fakultät zurücksetzt
     * und bei leerem Nachziehstapel die Schlussrunde einleitet.
     */
    @Test
    fun endTurnWechsetZurNaechstenFakultät() {
        val rootService = RootService()
        val gameService = rootService.gameService
        val game = createGame(rootService, 3)

        game.endgameTurnsLeft = -1

        gameService.endTurn()

        assertEquals(1, game.facultyAtTurn)
        assertEquals(2, game.faculties[1].actionPoints)
        assertEquals(2, game.endgameTurnsLeft)
    }

    /**
     * Prüft, ob endTurn() das Spiel beendet und die Schlusswertung
     * durchführt, wenn keine weiteren Spielzüge der Schlussrunde
     * ausstehen.
     */
    @Test
    fun endTurnbeendetSpielNachSchlussrunde() {
        val rootService = RootService()
        val gameService = rootService.gameService
        val game = createGame(rootService, 3)

        game.endgameTurnsLeft = 1

        gameService.endTurn()

        assertEquals(0, game.endgameTurnsLeft)
    }

    /**
     * Prüft, ob endTurn() eine IllegalStateException auslöst,
     * wenn das Spiel bereits beendet wurde.
     */
    @Test
    fun endTurnwirftExceptionwennSpielBereitsBeendetIst() {
        val rootService = RootService()
        val gameService = rootService.gameService
        val game = createGame(rootService, 2)

        game.endgameTurnsLeft = 0

        assertThrows(IllegalStateException::class.java) {
            gameService.endTurn()
        }
    }

    /**
     * Prüft, ob endTurn() eine IllegalStateException auslöst,
     * wenn aktuell kein Spiel läuft.
     */
    @Test
    fun endTurnwirftExceptionwennKeinSpielLaeuft() {
        val rootService = RootService()
        val gameService = rootService.gameService

        assertThrows(IllegalStateException::class.java) {
            gameService.endTurn()
        }
    }
}
