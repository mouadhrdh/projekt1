package service

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

/**
 * Testklasse für den PlayerActionService.
 * Testet die Aktion "Strategie anpassen" (Ticket #20).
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

    /** Prüft Teil 1: Handkarte wird abgeworfen und 2 Karten gezogen, der AP wird noch nicht abgezogen. */
    @Test
    fun testStartAdjustStrategy() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!
        val discardCard = faculty.handCards[0]

        val drawn = rootService.playerActionService.startAdjustStrategy(discardCard)

        assertEquals(2, drawn.size)
        assertEquals(2, faculty.actionPoints)
        assertEquals(4, faculty.handCards.size)
        assertFalse(faculty.handCards.any { it === discardCard })
        assertEquals(1, game.discardStack.size)
        assertEquals(3, game.drawStack.size)
    }

    /** Prüft Teil 2: Eine Karte wird behalten, die andere abgeworfen und 1 AP wird abgezogen. */
    @Test
    fun testFinishAdjustStrategy() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!

        val drawn = rootService.playerActionService.startAdjustStrategy(faculty.handCards[0])
        rootService.playerActionService.finishAdjustStrategy(drawn[1])

        assertEquals(1, faculty.actionPoints)
        assertEquals(5, faculty.handCards.size)
        assertTrue(faculty.handCards.any { it === drawn[1] })
        assertFalse(faculty.handCards.any { it === drawn[0] })
        assertEquals(2, game.discardStack.size)
        assertEquals(3, game.drawStack.size)
    }

    /** Prüft, dass die Aktion ohne Aktionspunkte verhindert wird und nichts verändert. */
    @Test
    fun testStartAdjustStrategyWithoutActionPoints() {
        val rootService = RootService()
        val faculty = setupGame(rootService, actionPoints = 0)

        assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.startAdjustStrategy(faculty.handCards[0])
        }
        assertEquals(5, faculty.handCards.size)
        assertEquals(5, rootService.currentGame!!.drawStack.size)
    }

    /** Prüft, dass eine Karte, die nicht auf der Hand liegt, abgelehnt wird. */
    @Test
    fun testStartAdjustStrategyWithForeignCard() {
        val rootService = RootService()
        val faculty = setupGame(rootService)

        assertThrows(IllegalArgumentException::class.java) {
            rootService.playerActionService.startAdjustStrategy(ResearchCard(CardValue.KING, CardSuit.HEARTS))
        }
        assertEquals(2, faculty.actionPoints)
    }

    /** Prüft: Hat der Nachziehstapel nur noch eine Karte, wird nur diese gezogen und behalten. */
    @Test
    fun testAdjustStrategyWithOneCardLeft() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!
        repeat(4) { game.drawStack.pop() }

        val drawn = rootService.playerActionService.startAdjustStrategy(faculty.handCards[0])
        assertEquals(1, drawn.size)
        rootService.playerActionService.finishAdjustStrategy(drawn[0])

        assertEquals(5, faculty.handCards.size)
        assertEquals(1, faculty.actionPoints)
        assertEquals(1, game.discardStack.size)
        assertEquals(0, game.drawStack.size)
    }

    /** Prüft, dass die Aktion bei leerem Nachziehstapel verhindert wird. */
    @Test
    fun testStartAdjustStrategyWithEmptyDrawStack() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!
        repeat(5) { game.drawStack.pop() }

        assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.startAdjustStrategy(faculty.handCards[0])
        }
        assertEquals(2, faculty.actionPoints)
        assertEquals(5, faculty.handCards.size)
    }

    /** Prüft, dass Teil 2 ohne Teil 1 nicht möglich ist. */
    @Test
    fun testFinishAdjustStrategyWithoutStart() {
        val rootService = RootService()
        setupGame(rootService)

        assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.finishAdjustStrategy(ResearchCard(CardValue.ACE, CardSuit.SPADES))
        }
    }

    /** Prüft, dass nur eine der gezogenen Karten behalten werden darf. */
    @Test
    fun testFinishAdjustStrategyWithWrongCard() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        rootService.playerActionService.startAdjustStrategy(faculty.handCards[0])

        assertThrows(IllegalArgumentException::class.java) {
            rootService.playerActionService.finishAdjustStrategy(ResearchCard(CardValue.KING, CardSuit.HEARTS))
        }
    }
    /**
     * Testet, dass Forschung vorantreiben erfolgreich ausgeführt wird.
     */
    @Test
    fun testAdvanceResearchSuccessfully() {

        val rootService = RootService()
        val faculty = setupGame(rootService)

        val game = rootService.currentGame!!

        // Die erste Handkarte auswählen.
        val card = faculty.handCards[0]

        // Ausgangszustand speichern.
        val initialHand = faculty.handCards.toList()
        val initialDrawStackSize = game.drawStack.size

        // Aktion ausführen.
        rootService.playerActionService.advanceResearch(card)

        // 1 AP wurde verbraucht.
        assertEquals(
            1,
            faculty.actionPoints
        )

        // Die Hand enthält jetzt eine Karte weniger.
        assertEquals(
            initialHand.size - 1,
            faculty.handCards.size
        )

        // Die Karte befindet sich nicht mehr auf der Hand.
        assertFalse(
            faculty.handCards.contains(card)
        )

        // Die anderen Karten der Hand sind unverändert geblieben.
        val expectedHand = initialHand.filter { it != card }
        assertEquals(
            expectedHand,
            faculty.handCards
        )

        // Die Karte wurde auf den Forschungsstapel
        // ihrer Farbe gelegt.
        val researchPile = faculty.researchActivity
            .getValue(card.suit)

        assertTrue(
            researchPile.peekAll().contains(card)
        )

        // Der Nachziehstapel wurde entsprechend verändert.
        assertEquals(
            initialDrawStackSize - 1,
            game.drawStack.size
        )
    }

    /**
     * Testet, dass Forschung vorantreiben mit 0 AP
     * nicht ausgeführt werden kann.
     */
    @Test
    fun testAdvanceResearchWithoutActionPoints() {

        val rootService = RootService()
        val faculty = setupGame(
            rootService,
            actionPoints = 0
        )

        val card = faculty.handCards[0]

        assertThrows(
            IllegalStateException::class.java
        ) {
            rootService.playerActionService.advanceResearch(card)
        }

        // Keine AP wurden verändert.
        assertEquals(
            0,
            faculty.actionPoints
        )

        // Die Karte bleibt auf der Hand.
        assertTrue(
            faculty.handCards.contains(card)
        )
    }

    /**
     * Testet, dass eine Karte, die nicht auf der Hand liegt,
     * nicht für Forschung vorantreiben verwendet werden kann.
     */
    @Test
    fun testAdvanceResearchWithCardNotInHand() {

        val rootService = RootService()
        val faculty = setupGame(rootService)

        val cardNotInHand = ResearchCard(
            value = CardValue.ACE,
            suit = CardSuit.HEARTS
        )

        assertThrows(
            IllegalArgumentException::class.java
        ) {
            rootService.playerActionService.advanceResearch(cardNotInHand)
        }

        // AP wurden nicht verbraucht.
        assertEquals(
            2,
            faculty.actionPoints
        )
    }

    /**
     * Testet, dass die Karte auf den Forschungsstapel
     * mit der passenden Farbe gelegt wird.
     */
    @Test
    fun testAdvanceResearchUsesCorrectResearchPile() {

        val rootService = RootService()
        val faculty = setupGame(rootService)

        val card = ResearchCard(
            value = CardValue.ACE,
            suit = CardSuit.HEARTS
        )

        faculty.handCards.add(card)

        rootService.playerActionService.advanceResearch(card)

        val heartsPile = faculty.researchActivity
            .getValue(CardSuit.HEARTS)

        assertTrue(
            heartsPile.peekAll().contains(card)
        )

        // Die Karte darf nicht mehr auf der Hand sein.
        assertFalse(
            faculty.handCards.contains(card)
        )
    }
}