package service

import org.junit.jupiter.api.Assertions.*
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
}