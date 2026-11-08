package service
import entity.CardSuit
import entity.CardValue
import entity.ResearchCard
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
     * Prüft, dass refreshAfterGameEnd nach der Schlusswertung
     * genau einmal mit der richtigen Rangliste aufgerufen wird.
     */
    @Test
    fun endTurnRuftRefreshAfterGameEndEinmalMitRichtigerRanglisteAuf() {
        val rootService = RootService()
        val gameService = rootService.gameService
        val game = createGame(rootService, 3)

        // Forschungspunkte für eine eindeutige Rangliste festlegen.
        game.faculties[0].researchPoints = 30
        game.faculties[1].researchPoints = 20
        game.faculties[2].researchPoints = 10

        var refreshCallCount = 0
        var receivedRanking: List<Pair<Int, Faculty>>? = null

        rootService.addRefreshable(object : Refreshable {
            override fun refreshAfterGameEnd(rangliste: List<Pair<Int, Faculty>>) {
                refreshCallCount++
                receivedRanking = rangliste
            }
        })

        // Schlussrunde beenden.
        game.endgameTurnsLeft = 1
        gameService.endTurn()

        // Genau ein Aufruf.
        assertEquals(1, refreshCallCount)

        // Richtige Rangliste: erste Fakultät Platz 1 usw.
        val expectedRanking = listOf(
            1 to game.faculties[0],
            2 to game.faculties[1],
            3 to game.faculties[2]
        )

        assertEquals(expectedRanking, receivedRanking)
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

    /**
     * Überprüft, ob ein neues Spiel mit drei Spielern korrekt erstellt wird.
     *
     * Dabei wird geprüft, ob:
     * - das Spiel erfolgreich initialisiert wird.
     * - genau drei Spieler erstellt werden.
     * - die Spielernamen in der angegebenen Reihenfolge übernommen werden.
     */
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
     * Hilfsmethode zum Starten eines neuen Spiels mit einer variablen Anzahl an Spielern.
     * Wird genutzt, um schnell und flexibel einen Spielzustand für die Tests aufzubauen.
     *
     * @param players Die Namen der teilnehmenden Fakultäten/Spieler.
     * @return Ein initialisiertes [RootService]-Objekt mit einem laufenden Spiel.
     */
    private fun setupScoringGame(vararg players: String): RootService {
        val rootService = RootService()
        rootService.gameService.startNewGame(players.toList())
        return rootService
    }

    /**
     * Testet die Ermittlung der Rangliste bei eindeutigen Punktzahlen.
     * Überprüft, ob die Fakultäten korrekt absteigend nach Punkten sortiert
     * und mit den richtigen Platzierungen (Rang 1, 2 und 3) versehen werden.
     */
    @Test
    fun testdetermineWinnersNoTies() {
        val rootService = setupScoringGame("Alice", "Bob", "Charlie")
        val game = rootService.currentGame!!

        game.faculties[0].researchPoints = 15 //Alice
        game.faculties[1].researchPoints = 5 // Bob
        game.faculties[2].researchPoints = 10 //Charlie

        val winners = rootService.gameService.determineWinners()
        assertEquals(3, winners.size)

        assertEquals(1, winners[0].first)
        assertEquals("Alice", winners[0].second.name)

        assertEquals(2, winners[1].first)
        assertEquals("Charlie", winners[1].second.name)

        assertEquals(3, winners[2].first)
        assertEquals("Bob", winners[2].second.name)
    }

    /**
     * Testet die Ermittlung der Rangliste bei Punktegleichständen.
     * Überprüft, ob Spieler mit derselben Punktzahl den exakt gleichen Rang erhalten
     * und der darauffolgende Spieler den korrekten nächsten Rang bekommt.
     */
    @Test
    fun testdetermineWinnersWithTie() {
        val rootService = setupScoringGame("Alice", "Bob", "Charlie", "David")
        val game = rootService.currentGame!!

        game.faculties[0].researchPoints = 10 //Alice
        game.faculties[1].researchPoints = 10 //Bob
        game.faculties[2].researchPoints = 5 //Charlie
        game.faculties[3].researchPoints = 5 //David

        val winners = rootService.gameService.determineWinners()

        assertEquals(4, winners.size)

        assertEquals(1, winners[0].first)
        assertEquals(10, winners[0].second.researchPoints)
        assertEquals(1, winners[1].first)
        assertEquals(10, winners[1].second.researchPoints)

        assertEquals(2, winners[2].first)
        assertEquals(5, winners[2].second.researchPoints)
        assertEquals(2, winners[3].first)
        assertEquals(5, winners[3].second.researchPoints)
    }

    /**
     * Testet das Verhalten der Gewinnermittlung, wenn aktuell gar kein Spiel läuft.
     * Es wird erwartet, dass die Funktion sicherheitshalber eine leere Liste zurückgibt,
     * anstatt abzustürzen.
     */
    @Test
    fun testdetermineWinnersNoGame() {
        val rootService = RootService()

        val winners = rootService.gameService.determineWinners()

        assertTrue(winners.isEmpty())
    }

    /**
     * Überprüft, ob Forschungskarten in einem Forschungsstapel
     * bei der Berechnung der Endpunktzahl korrekt berücksichtigt werden.
     *
     * Dabei wird geprüft, ob drei Karten im Forschungsstapel
     * drei Forschungspunkte ergeben.
     */
    @Test
    fun testStartedResearchPoints() {
        val rootService = setupScoringGame("Alice", "Bob")
        val faculty = rootService.currentGame!!.faculties[0]
        val stack = faculty.researchActivity.getValue(CardSuit.SPADES)

        stack.push(ResearchCard(CardValue.ACE, CardSuit.SPADES))
        stack.push(ResearchCard(CardValue.TWO, CardSuit.SPADES))
        stack.push(ResearchCard(CardValue.THREE, CardSuit.SPADES))

        rootService.gameService.calculateFinalScore()

        assertEquals(3, faculty.researchPoints)
    }

    /**
     * Überprüft die Punktevergabe für eine breite thematische Ausrichtung.
     *
     * Dabei wird geprüft, ob die Veröffentlichung von Karten aus allen
     * vier Forschungsbereichen zusätzliche Forschungspunkte einbringt
     * und ob bei einer Veröffentlichung aus nur drei Bereichen
     * die entsprechende Punktzahl korrekt berechnet wird.
     */
    @Test
    fun testBroadPositioning() {
        val rootService = setupScoringGame("Alice", "Bob")
        val faculty = rootService.currentGame!!.faculties[0]
        val opponent = rootService.currentGame!!.faculties[1]

        CardSuit.entries.forEach { suit ->
            faculty.publications.add(listOf(ResearchCard(CardValue.ACE, suit)))
        }

        rootService.gameService.calculateFinalScore()

        assertEquals(23, faculty.researchPoints)
        assertEquals(0, opponent.researchPoints)

        val secondGame = setupScoringGame("Alice", "Bob")
        val secondFaculty = secondGame.currentGame!!.faculties[0]
        listOf(CardSuit.SPADES, CardSuit.HEARTS, CardSuit.DIAMONDS).forEach { suit ->
            secondFaculty.publications.add(listOf(ResearchCard(CardValue.ACE, suit)))
        }

        secondGame.gameService.calculateFinalScore()

        assertEquals(15, secondFaculty.researchPoints)
    }

    /**
     * Überprüft die Punktevergabe für eine fokussierte Forschungsausrichtung.
     *
     * Dabei wird getestet, ob acht veröffentlichte Karten desselben
     * Forschungsbereichs, aufgeteilt auf zwei Veröffentlichungen,
     * korrekt bewertet werden.
     */
    @Test
    fun testResearchFocus() {
        val rootService = setupScoringGame("Alice", "Bob")
        val faculty = rootService.currentGame!!.faculties[0]
        val cards = CardValue.entries.take(8).map { value ->
            ResearchCard(value, CardSuit.SPADES)
        }
        faculty.publications.addAll(cards.chunked(4))

        rootService.gameService.calculateFinalScore()

        assertEquals(9, faculty.researchPoints)
    }

    /**
     * Überprüft die Punktevergabe bei einer Mehrheit und bei einem Gleichstand
     * in einem Forschungsbereich.
     *
     * Dabei wird geprüft, ob die Spieler mit der höchsten Anzahl an
     * veröffentlichten Karten die entsprechenden Punkte erhalten
     * und wie zusätzliche Veröffentlichungen in anderen Forschungsbereichen
     * die Gesamtpunktzahl beeinflussen.
     */
    @Test
    fun testVisibilityMajorityAndTies() {
        val rootService = setupScoringGame("Alice", "Bob", "Charlie")
        val (alice, bob, charlie) = rootService.currentGame!!.faculties
        val spades = CardValue.entries.map { value ->
            ResearchCard(value, CardSuit.SPADES)
        }
        alice.publications.add(spades.take(4))
        bob.publications.add(spades.drop(4).take(4))
        charlie.publications.add(spades.drop(8).take(3))
        charlie.publications.add(listOf(ResearchCard(CardValue.ACE, CardSuit.HEARTS)))

        rootService.gameService.calculateFinalScore()

        assertEquals(5, alice.researchPoints)
        assertEquals(5, bob.researchPoints)
        assertEquals(7, charlie.researchPoints)
    }
}
