package service

import org.junit.jupiter.api.Assertions.*
import entity.Faculty
import entity.FacultyGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

/**
 * Testklasse für den GameService.
 * Testet die Spiel-Initialisierung und Spieler-Konfiguration (Ticket #14).
 */
class GameServiceTest {
    /** Prüft, dass ein Spiel mit 3 Spielern und den richtigen Namen erstellt wird. */
    @Test
    fun testStartNewGamePlayerConfiguration() {
        val rootService = RootService()
        rootService.gameService.startNewGame(listOf("Alice", "Bob", "Charlie"))

        // Überprüfen, ob das Spiel erfolgreich erstellt wurde
        assertNotNull(rootService.currentGame)

        // Überprüfen, ob genau 3 Spieler erstellt wurden und die Namen übereinstimmen
        val faculties = rootService.currentGame!!.faculties
        assertEquals(3, faculties.size)
        assertEquals("Alice", faculties[0].name)
        assertEquals("Bob", faculties[1].name)
        assertEquals("Charlie", faculties[2].name)
    }
    /** Prüft die Grenzfälle: genau 2 und genau 4 Spieler sind erlaubt. */
    @Test
    fun testStartNewGameWithMinAndMaxPlayers() {
        val rootService = RootService()

        // Grenzfall: genau 2 Spieler sind erlaubt
        rootService.gameService.startNewGame(listOf("A", "B"))
        assertEquals(2, rootService.currentGame!!.faculties.size)

        // Grenzfall: genau 4 Spieler sind erlaubt
        rootService.gameService.startNewGame(listOf("A", "B", "C", "D"))
        assertEquals(4, rootService.currentGame!!.faculties.size)
    }
    /** Prüft, dass 1 oder 5 Spieler abgelehnt werden und kein Spiel entsteht. */
    @Test
    fun testStartNewGameInvalidPlayerCount() {
        val rootService = RootService()

        // Test mit nur 1 Spieler (muss eine IllegalArgumentException werfen)
        assertThrows(IllegalArgumentException::class.java) {
            rootService.gameService.startNewGame(listOf("Alice"))
        }

        // Test mit 5 Spielern (muss ebenfalls eine IllegalArgumentException werfen)
        assertThrows(IllegalArgumentException::class.java) {
            rootService.gameService.startNewGame(listOf("A", "B", "C", "D", "E"))
        }

        // Bei ungültiger Konfiguration darf kein Spiel entstehen
        assertNull(rootService.currentGame)
    }
    /** Prüft, dass leere und doppelte Namen abgelehnt werden. */
    @Test
    fun testStartNewGameInvalidNames() {
        val rootService = RootService()

        // Leerer Name: Spieler wäre nicht erkennbar
        assertThrows(IllegalArgumentException::class.java) {
            rootService.gameService.startNewGame(listOf("Alice", " "))
        }

        // Doppelter Name: Spieler wären nicht eindeutig erkennbar
        assertThrows(IllegalArgumentException::class.java) {
            rootService.gameService.startNewGame(listOf("Alice", "Alice"))
        }

        assertNull(rootService.currentGame)
    }
    /**
     * Ticket #15: Prüft, dass die gewünschte Reihenfolge beim Spielstart
     * übernommen wird und die erste Fakultät am Zug ist.
     */
    @Test
    fun testStartNewGameWithChosenOrder() {
        val rootService = RootService()
        rootService.gameService.startNewGame(
            listOf("Alice", "Bob", "Charlie"),
            listOf("Charlie", "Alice", "Bob")
        )

        val game = rootService.currentGame!!
        assertEquals(listOf("Charlie", "Alice", "Bob"), game.faculties.map { it.name })
        assertEquals(0, game.facultyAtTurn)
    }

    /**
     * Ticket #15: Prüft, dass ohne Angabe einer Reihenfolge die Reihenfolge
     * der Namensliste gilt.
     */
    @Test
    fun testStartNewGameDefaultOrder() {
        val rootService = RootService()
        rootService.gameService.startNewGame(listOf("Alice", "Bob"))

        val names = rootService.currentGame!!.faculties.map { it.name }
        assertEquals(listOf("Alice", "Bob"), names)
    }

    /**
     * Ticket #15: Prüft, dass in der Reihenfolge jeder Spieler genau einmal
     * vorkommen muss und bei Fehlern kein Spiel entsteht.
     */
    @Test
    fun testStartNewGameInvalidOrder() {
        val rootService = RootService()
        val players = listOf("Alice", "Bob", "Charlie")

        // Ein Spieler fehlt in der Reihenfolge
        assertThrows(IllegalArgumentException::class.java) {
            rootService.gameService.startNewGame(players, listOf("Alice", "Bob"))
        }

        // Ein Spieler kommt doppelt vor
        assertThrows(IllegalArgumentException::class.java) {
            rootService.gameService.startNewGame(players, listOf("Alice", "Alice", "Bob"))
        }

        // Ein unbekannter Spieler steht in der Reihenfolge
        assertThrows(IllegalArgumentException::class.java) {
            rootService.gameService.startNewGame(players, listOf("Alice", "Bob", "Dave"))
        }

        assertNull(rootService.currentGame)
    }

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

