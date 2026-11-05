package service

import entity.CardSuit
import entity.CardValue
import entity.ResearchCard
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
     * Hilfsmethode zum Starten eines neuen Spiels mit einer variablen Anzahl an Spielern für die Wertungs-Tests.
     *
     * @param players Die Namen der teilnehmenden Spieler.
     * @return Ein initialisiertes [RootService]-Objekt mit laufendem Spiel.
     */
    private fun setupScoringGame(vararg players: String): RootService{
        val rootService = RootService()
        rootService.gameService.startNewGame(players.toList())
        return rootService
    }

    /**
     * Testet, ob unpublizierte Karten auf den Forschungsstapeln korrekt mit 1 Punkt pro Karte gezählt werden.
     */
    @Test
    fun testStartedResearchPoints() {
        val rootService = setupScoringGame("Alice", "Bob")
        val faculty = rootService.currentGame!!.faculties[0]

        faculty.researchActivity[CardSuit.SPADES]!!.push(ResearchCard(CardValue.ACE, CardSuit.SPADES))
        faculty.researchActivity[CardSuit.SPADES]!!.push(ResearchCard(CardValue.TWO, CardSuit.SPADES))
        faculty.researchActivity[CardSuit.SPADES]!!.push(ResearchCard(CardValue.THREE, CardSuit.SPADES))

        rootService.gameService.calculateFinalScore()

        assertEquals(3, faculty.researchPoints)
    }

    /**
     * Testet die Regel der "breiten Aufstellung" (+3 Punkte für Publikationen in allen 4 Teilgebieten)
     * sowie die Mehrheiten-Berechnung.
     */
    @Test
    fun testBroadPositioning() {
        val rootService = setupScoringGame("Alice", "Bob")
        val faculty = rootService.currentGame!!.faculties[0]

        CardSuit.values().forEach { suit ->
            faculty.publications.add(ResearchCard(CardValue.ACE, suit))
        }

        rootService.gameService.calculateFinalScore()

        //in alle 4 felder publiziert und am meisten in alle 4 publiziert 3 + 4 * 5 = 23
        assertEquals(23, faculty.researchPoints)

        //hier nur in 3
        val rootService2 = setupScoringGame("Alice", "Bob")
        val faculty2 = rootService2.currentGame!!.faculties[0]
        faculty2.publications.add(ResearchCard(CardValue.ACE, CardSuit.SPADES))
        faculty2.publications.add(ResearchCard(CardValue.ACE, CardSuit.HEARTS))
        faculty2.publications.add(ResearchCard(CardValue.ACE, CardSuit.DIAMONDS))

        rootService2.gameService.calculateFinalScore()

        //nur in 3 gebiete am meisten publiziert
        assertEquals(15, faculty2.researchPoints)
    }

    /**
     * Testet den "Forschungsschwerpunkt" (Zusatzpunkte bei 8 oder mehr Karten in einem Gebiet).
     */
    @Test
    fun testResearchFocus() {
        val rootService = setupScoringGame("Alice", "Bob")
        val faculty = rootService.currentGame!!.faculties[0]

        repeat(8) {
            faculty.publications.add(ResearchCard(CardValue.ACE, CardSuit.SPADES))
        }
        rootService.gameService.calculateFinalScore()
        // 4 punkte für 8 oder mehr karten
        // 5 punkte für erster platz in Spades
        assertEquals(9, faculty.researchPoints)
    }

    /**
     * Testet die Sichtbarkeits-Mehrheiten und den korrekten Umgang mit Gleichständen
     * zwischen mehreren Spielern.
     */
    @Test
    fun testVisibilityMajorityAndTies() {
        val rootService = setupScoringGame("Alice", "Bob", "Charlie")
        val game = rootService.currentGame!!
        val alice = game.faculties[0]
        val bob = game.faculties[1]
        val charlie = game.faculties[2]

        // Alice und Bob haben beide 4 karten in Spades publiziert, Charlie nur 3
        repeat(4) { alice.publications.add(ResearchCard(CardValue.ACE, CardSuit.SPADES)) }
        repeat(4) { bob.publications.add(ResearchCard(CardValue.ACE, CardSuit.SPADES)) }
        repeat(3) { charlie.publications.add(ResearchCard(CardValue.ACE, CardSuit.SPADES)) }

        charlie.publications.add(ResearchCard(CardValue.ACE, CardSuit.HEARTS))

        rootService.gameService.calculateFinalScore()

        //beide teilen 1. platz und bekommen 5 punkte
        assertEquals(5, alice.researchPoints)
        assertEquals(5, bob.researchPoints)

        //platz 2 in Spades und platz 1 in Hearts
        assertEquals(7, charlie.researchPoints)
    }
}










