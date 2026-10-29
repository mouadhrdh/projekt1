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

    @Test
    fun testGainNewIdeaSuccessfully() {
        val rootService = setupGame()
        val game = rootService.currentGame!!
        val faculty = game.faculties[game.facultyAtTurn]

        // Bereitet eine gültige Aktion und eine leere Hand vor.
        faculty.actionPoints = 1
        faculty.handCards.clear()

        // Legt eine bekannte Karte oben auf den Nachziehstapel.
        val card = ResearchCard(CardValue.ACE, CardSuit.SPADES)
        game.drawStack.push(card)

        // Führt die Aktion aus.
        rootService.playerActionService.gainNewIdea()

        // Prüft, ob ein Aktionspunkt verbraucht wurde.
        assertEquals(0, faculty.actionPoints)

        // Prüft, ob die gezogene Karte der Hand hinzugefügt wurde.
        assertEquals(1, faculty.handCards.size)
        assertTrue(faculty.handCards.contains(card))
    }

    @Test
    fun testGainNewIdeaWithoutActionPoints() {
        val rootService = setupGame()
        val game = rootService.currentGame!!
        val faculty = game.faculties[game.facultyAtTurn]

        // Ohne Aktionspunkte darf die Aktion nicht ausgeführt werden.
        faculty.actionPoints = 0
        faculty.handCards.clear()

        assertThrows<IllegalStateException> {
            rootService.playerActionService.gainNewIdea()
        }

        // Prüft, dass Hand und Aktionspunkte unverändert bleiben.
        assertEquals(0, faculty.actionPoints)
        assertTrue(faculty.handCards.isEmpty())
    }

    @Test
    fun testGainNewIdeaWithFullHand() {
        val rootService = setupGame()
        val game = rootService.currentGame!!
        val faculty = game.faculties[game.facultyAtTurn]

        // Füllt die Hand mit sechs Karten.
        faculty.actionPoints = 1
        faculty.handCards.clear()

        repeat(6) {
            faculty.handCards.add(
                ResearchCard(CardValue.TWO, CardSuit.CLUBS)
            )
        }

        // Eine weitere Karte darf nicht gezogen werden.
        assertThrows<IllegalStateException> {
            rootService.playerActionService.gainNewIdea()
        }

        // Prüft, dass die Aktion keine Änderungen verursacht hat.
        assertEquals(1, faculty.actionPoints)
        assertEquals(6, faculty.handCards.size)
    }

    @Test
    fun testGainNewIdeaWithEmptyDrawStack() {
        val rootService = setupGame()
        val game = rootService.currentGame!!
        val faculty = game.faculties[game.facultyAtTurn]

        // Bereitet eine gültige Hand und einen Aktionspunkt vor.
        faculty.actionPoints = 1
        faculty.handCards.clear()

        // Entfernt alle Karten vom Nachziehstapel.
        while (!game.drawStack.isEmpty()) {
            game.drawStack.pop()
        }

        // Ohne Nachziehkarten muss die Aktion fehlschlagen.
        assertThrows<IllegalStateException> {
            rootService.playerActionService.gainNewIdea()
        }

        // Prüft, dass weder Hand noch Aktionspunkte verändert wurden.
        assertEquals(1, faculty.actionPoints)
        assertTrue(faculty.handCards.isEmpty())
    }
}