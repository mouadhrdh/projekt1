package service

import entity.CardSuit
import entity.CardValue
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class PlayerActionServiceTest {
    // Erstellt ein neues Spiel mit zwei Fakultäten.
    private fun setupGame(): RootService {
        val rootService = RootService()
        rootService.gameService.startNewGame(listOf("Alice", "Bob"))
        return rootService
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
        val rootService = setupGame()
        val game = rootService.currentGame!!

        // Ermittelt die aktive Fakultät und den Gegner.
        val current = game.faculties[game.facultyAtTurn]
        val opponentIndex = (game.facultyAtTurn + 1) % game.faculties.size
        val opponent = game.faculties[opponentIndex]

        // Gibt der aktiven Fakultät zwei Aktionspunkte.
        current.actionPoints = 2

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
    *
    * Die Aktion kostet 2 Aktionspunkte. Da nur 1 Aktionspunkt vorhanden ist,
    * muss eine IllegalStateException ausgelöst werden.
    *
    * Außerdem wird geprüft, dass sich der Spielzustand nicht verändert:
    * - Der eine Aktionspunkt bleibt erhalten.
    * - Die Karte bleibt auf dem Forschungsstapel.
    */
    @Test
    fun testStopCompetitionWithoutEnoughActionPoints() {
        val rootService = setupGame()
        val game = rootService.currentGame!!

        val current = game.faculties[game.facultyAtTurn]
        val opponentIndex = (game.facultyAtTurn + 1) % game.faculties.size
        val opponent = game.faculties[opponentIndex]

        // Eine Aktion mit nur einem Aktionspunkt muss fehlschlagen.
        current.actionPoints = 1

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
     *
     * Obwohl die aktive Fakultät genügend Aktionspunkte besitzt,
     * kann keine Karte entfernt werden. Deshalb muss eine
     * IllegalStateException ausgelöst werden.
     *
     * Zusätzlich wird geprüft, dass die Aktionspunkte nicht verloren gehen,
     * wenn die Aktion ungültig ist.
     */
    @Test
    fun testStopCompetitionWithEmptyStack() {
        val rootService = setupGame()
        val game = rootService.currentGame!!

        val current = game.faculties[game.facultyAtTurn]
        val opponentIndex = (game.facultyAtTurn + 1) % game.faculties.size
        val opponent = game.faculties[opponentIndex]

        current.actionPoints = 2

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
     *
     * Dafür wird als Ziel die aktuell aktive Fakultät übergeben.
     * Die Aktion muss deshalb mit einer IllegalArgumentException fehlschlagen.
     *
     * Zusätzlich wird geprüft, dass keine Aktionspunkte verbraucht werden,
     * weil die Aktion ungültig ist.
     */
    @Test
    fun testCannotStopSelf() {
        val rootService = setupGame()
        val game = rootService.currentGame!!

        val current = game.faculties[game.facultyAtTurn]
        current.actionPoints = 2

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
}