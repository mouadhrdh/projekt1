package service

 src/test/kotlin/service/PlayerActionServiceTest.kt
import entity.Faculty
import entity.FacultyGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

import entity.CardSuit
import entity.CardValue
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
 src/test/kotlin/service/PlayerActionServiceTest.kt
        }
    }

    /**
     * Checks that an action is correctly added to the action log.
     */
    @Test
    fun testLogActionStoresEntry() {
        val rootService = RootService()
        val faculty = Faculty("Alice")
        val game = FacultyGame(mutableListOf(faculty))

        rootService.currentGame = game

        rootService.playerActionService.logAction(
            faculty,
            "Neue Idee gewinnen"
        )

        assertEquals(
            listOf("Alice: Neue Idee gewinnen"),
            game.actionLog
        )
    }

    /**
     * Checks that actions are stored in chronological order.
     */
    @Test
    fun testLogActionPreservesChronologicalOrder() {
        val rootService = RootService()
        val faculty = Faculty("Alice")
        val game = FacultyGame(mutableListOf(faculty))

        rootService.currentGame = game

        rootService.playerActionService.logAction(
            faculty,
            "Erste Aktion"
        )

        rootService.playerActionService.logAction(
            faculty,
            "Zweite Aktion"
        )

        assertEquals(
            listOf(
                "Alice: Erste Aktion",
                "Alice: Zweite Aktion"
            ),
            game.actionLog
        )
    }

    /**
     * Checks that logging an action without an active game
     * throws an IllegalStateException.
     */
    @Test
    fun testLogActionWithoutRunningGame() {
        val rootService = RootService()

        assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.logAction(
                Faculty("Alice"),
                "Neue Idee gewinnen"
            )
        }
    }
}