package service

import entity.Faculty
import entity.CardSuit
import entity.CardValue
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/**
 * Testklasse für den PlayerActionService.
 * Testet die Aktion "Konkurrenz ausbremsen".
 */
class PlayerActionServiceTest {

    /** Startet ein Spiel, gibt dem Spieler am Zug 5 Handkarten und legt 5 Karten auf den Nachziehstapel. */
    private fun setupGame(rootService: RootService, actionPoints: Int = 2): Faculty {
        rootService.gameService.startNewGame(listOf("Alice", "Bob"))
        val game = rootService.currentGame!!
        val faculty = game.faculties[game.facultyAtTurn]
        faculty.actionPoints = actionPoints
        repeat(5) { faculty.handCards.add(ResearchCard(CardValue.TWO, CardSuit.CLUBS)) }
        repeat(5) { game.drawStack.push(ResearchCard(CardValue.ACE, CardSuit.SPADES)) }
        return faculty
    }

    /**
     * Testet den normalen, erfolgreichen Ablauf der Aktion
     * "Konkurrenz ausbremsen".
     *
     * Die aktive Fakultät hat 2 Aktionspunkte und der Gegner
     * besitzt eine Karte auf dem ausgewählten Forschungsstapel.
     * Die Aktion muss erfolgreich ausgeführt werden:
     * - Beide Aktionspunkte werden verbraucht.
     * - Die Karte wird vom Forschungsstapel entfernt.
     * - Die entfernte Karte wird auf den Ablagestapel gelegt.
     */
    @Test
    fun testStopCompetitionSuccessfully() {
        val rootService = RootService()
        val current = setupGame(rootService)
        val game = rootService.currentGame!!

        // Ermittelt den Gegner.
        val opponentIndex = (game.facultyAtTurn + 1) % game.faculties.size
        val opponent = game.faculties[opponentIndex]

        // Legt eine Karte auf den Forschungsstapel des Gegners.
        val card = ResearchCard(CardValue.KING, CardSuit.HEARTS)
        opponent.researchActivity[CardSuit.HEARTS]!!.push(card)

        // Führt die Aktion aus.
        rootService.playerActionService.stopCompetition(
            opponentIndex,
            CardSuit.HEARTS
        )

        // Prüft, ob die Aktionspunkte korrekt reduziert wurden.
        assertEquals(0, current.actionPoints)

        // Prüft, ob die Karte aus dem Forschungsstapel entfernt wurde.
        assertTrue(
            opponent.researchActivity[CardSuit.HEARTS]!!.isEmpty()
        )

        // Prüft, ob die entfernte Karte auf dem Ablagestapel liegt.
        assertEquals(card, game.discardStack.pop())
    }

    /**
     * Testet, dass "Konkurrenz ausbremsen" nicht ausgeführt werden kann,
     * wenn die aktive Fakultät nicht genügend Aktionspunkte besitzt.
     */
    @Test
    fun testStopCompetitionWithoutEnoughActionPoints() {
        val rootService = RootService()
        val current = setupGame(rootService, actionPoints = 1)
        val game = rootService.currentGame!!

        // Ermittelt den Gegner.
        val opponentIndex = (game.facultyAtTurn + 1) % game.faculties.size
        val opponent = game.faculties[opponentIndex]

        // Bereitet einen nicht leeren Forschungsstapel vor.
        val card = ResearchCard(CardValue.KING, CardSuit.HEARTS)
        opponent.researchActivity[CardSuit.HEARTS]!!.push(card)

        // Erwartet eine Ausnahme wegen zu weniger Aktionspunkte.
        assertThrows<IllegalStateException> {
            rootService.playerActionService.stopCompetition(
                opponentIndex,
                CardSuit.HEARTS
            )
        }

        // Stellt sicher, dass der Spielzustand unverändert bleibt.
        assertEquals(1, current.actionPoints)
        assertEquals(
            card,
            opponent.researchActivity[CardSuit.HEARTS]!!.pop()
        )
    }

    /**
     * Testet, dass "Konkurrenz ausbremsen" nicht ausgeführt werden kann,
     * wenn der ausgewählte Forschungsstapel des Gegners leer ist.
     */
    @Test
    fun testStopCompetitionWithEmptyStack() {
        val rootService = RootService()
        val current = setupGame(rootService)
        val game = rootService.currentGame!!

        // Ermittelt den Gegner.
        val opponentIndex = (game.facultyAtTurn + 1) % game.faculties.size
        val opponent = game.faculties[opponentIndex]

        // Leert den ausgewählten Forschungsstapel.
        while (!opponent.researchActivity[CardSuit.HEARTS]!!.isEmpty()) {
            opponent.researchActivity[CardSuit.HEARTS]!!.pop()
        }

        // Erwartet eine Ausnahme, weil keine Karte entfernt werden kann.
        assertThrows<IllegalStateException> {
            rootService.playerActionService.stopCompetition(
                opponentIndex,
                CardSuit.HEARTS
            )
        }

        // Bei einer ungültigen Aktion dürfen keine Punkte verloren gehen.
        assertEquals(2, current.actionPoints)
    }

    /**
     * Testet, dass eine Fakultät nicht ihre eigene Forschung
     * mit der Aktion "Konkurrenz ausbremsen" auswählen kann.
     */
    @Test
    fun testCannotStopSelf() {
        val rootService = RootService()
        val current = setupGame(rootService)
        val game = rootService.currentGame!!

        // Die eigene Fakultät darf nicht als Gegner ausgewählt werden.
        assertThrows<IllegalArgumentException> {
            rootService.playerActionService.stopCompetition(
                game.facultyAtTurn,
                CardSuit.HEARTS
            )
        }

        // Prüft, dass keine Aktionspunkte abgezogen wurden.
        assertEquals(2, current.actionPoints)
    }

    /**
     * Testet, dass ein ungültiger Spielerindex abgelehnt wird.
     *
     * Sowohl ein negativer Index als auch ein Index außerhalb
     * des gültigen Bereichs müssen eine IllegalArgumentException
     * auslösen.
     */
    @Test
    fun testInvalidPlayerIndex() {
        val rootService = RootService()
        val current = setupGame(rootService)
        val game = rootService.currentGame!!

        // Ein negativer Spielerindex ist ungültig.
        assertThrows<IllegalArgumentException> {
            rootService.playerActionService.stopCompetition(
                -1,
                CardSuit.HEARTS
            )
        }

        // Prüft, dass keine Aktionspunkte abgezogen wurden.
        assertEquals(2, current.actionPoints)

        // Ein Index außerhalb des gültigen Bereichs ist ebenfalls ungültig.
        val invalidIndex = game.faculties.size

        assertThrows<IllegalArgumentException> {
            rootService.playerActionService.stopCompetition(
                invalidIndex,
                CardSuit.HEARTS
            )
        }

        // Auch hier dürfen keine Aktionspunkte abgezogen werden.
        assertEquals(2, current.actionPoints)
    }
}