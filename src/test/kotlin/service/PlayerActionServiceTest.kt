package service

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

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
     * Testet, ob das Publizieren mit weniger als zwei Karten auf dem Forschungsstapel fehlschlägt.
     * Es wird eine [IllegalStateException] erwartet, da mindestens 2 Karten benötigt werden.
     */
    @Test
    fun testPublishResearchWithNotEnoughCards() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val suit = CardSuit.SPADES

        //nur 1 Karte
        faculty.researchActivity[suit]!!.push(ResearchCard(CardValue.ACE, suit))

        val exception = assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.publishResearch(suit)
        }
        assertEquals("Der Forschungsstapel muss mindestens 2 Karten enthalten.", exception.message)
    }

    /**
     * Testet, ob das Publizieren mit unzureichenden Aktionspunkten (weniger als 2) blockiert wird.
     * Es wird eine [IllegalStateException] erwartet.
     */
    @Test
    fun testPublishResearshWithNotEnoughActionPoints() {
        val rootService = RootService()
        val faculty = setupGame(rootService, actionPoints = 1)
        val suit = CardSuit.SPADES

        //karten hinlegen
        faculty.researchActivity[suit]!!.push(ResearchCard(CardValue.ACE, suit))
        faculty.researchActivity[suit]!!.push(ResearchCard(CardValue.TWO, suit))

        val exception = assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.publishResearch(suit)
        }
        assertEquals("Nicht genug Aktionspunkte.", exception.message)
    }

    /**
     * Testet den erfolgreichen Ablauf einer Publikation inklusive Erstpublikations-Bonus.
     * Überprüft den korrekten Abzug der Aktionspunkte, die korrekte Punkteberechnung (Basis + Bonus)
     * und das physische Verschieben der Karten vom Forschungsstapel auf den Publikationsstapel.
     */
    @Test
    fun testPublishResearchFirstPublicationAndMoveCards() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        faculty.researchPoints = 0
        val suit = CardSuit.SPADES
        val card1 = ResearchCard(CardValue.ACE, suit)
        val card2 = ResearchCard(CardValue.TWO, suit)
        faculty.researchActivity[suit]!!.push(card1)
        faculty.researchActivity[suit]!!.push(card2)

        rootService.playerActionService.publishResearch(suit)

        assertEquals(0, faculty.actionPoints)

        assertEquals(4, faculty.researchPoints)

        assertEquals(0, faculty.researchActivity[suit]!!.size)
        assertEquals(2, faculty.publications.size)
        assertTrue(faculty.publications.flatten().contains(card1))
        assertTrue(faculty.publications.flatten().contains(card2))
    }

    /**
     * Testet eine Publikation, bei der der Erstpublikations-Bonus nicht gewährt wird,
     * da ein gegnerischer Spieler bereits in demselben Teilgebiet publiziert hat.
     * Überprüft, ob ausschließlich die korrekten Basispunkte vergeben werden.
     */
    @Test
    fun testPublishResearchWithoutFirstPublicationBonus() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!

        //erst publikation an den gegner geben
        val opponent = game.faculties.first {it !== faculty}
        val suit = CardSuit.SPADES
        opponent.publications.add(listOf(ResearchCard(CardValue.ACE, suit)))

        faculty.researchPoints = 0

        repeat(3) {
            faculty.researchActivity[suit]!!.push(ResearchCard(CardValue.ACE, suit))
        }

        rootService.playerActionService.publishResearch(suit)

        assertEquals(5, faculty.researchPoints)
        assertEquals(3, faculty.publications.size)
    }

    /**
     * Testet die Publikation einer besonders großen Menge an Karten (hier 5),
     * um den Fallback-Zweig (else) der Punkteberechnung auf die maximalen Basispunkte (9) zu überprüfen.
     */
    @Test
    fun testPublishResearchWithFiveCards() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        faculty.researchPoints = 0
        val suit = CardSuit.SPADES

        repeat(5) {
            faculty.researchActivity[suit]!!.push(ResearchCard(CardValue.ACE, suit))
        }

        rootService.playerActionService.publishResearch(suit)

        assertEquals(10, faculty.researchPoints)
    }

}






