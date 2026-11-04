package service

import entity.Faculty
import entity.FacultyGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/**
 * Tests for logging player actions.
 */
class PlayerActionServiceTest {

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