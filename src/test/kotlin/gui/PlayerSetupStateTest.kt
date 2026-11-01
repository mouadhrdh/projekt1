package gui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Tests player setup without starting the graphical application.
 */
class PlayerSetupStateTest {

    /** Only participating players are required and forwarded. */
    @Test
    fun startUsesActiveTrimmedNames() {
        val state = PlayerSetupState()
        val received = mutableListOf<List<String>>()

        state.selectPlayerCount(2)
        state.updateName(0, "  Ada  ")
        state.updateName(1, "Linus")
        state.onStartGame = { names, random ->
            received.add(names)
            assertFalse(random)
        }

        assertTrue(state.canStart)
        assertTrue(state.requestStart())
        assertEquals(listOf("Ada", "Linus"), received.single())

        state.updateName(0, "Changed")
        assertEquals(listOf("Ada", "Linus"), received.single())
    }

    /** Blank names prevent the start callback from being invoked. */
    @Test
    fun blankActiveNamePreventsStart() {
        val state = PlayerSetupState()
        var calls = 0

        state.selectPlayerCount(2)
        state.updateName(0, "Ada")
        state.updateName(1, " \t ")
        state.onStartGame = { _, _ -> calls++ }

        assertFalse(state.canStart)
        assertFalse(state.requestStart())
        assertEquals(0, calls)
    }

    /** A valid form still requires a connected start callback. */
    @Test
    fun startRequiresCallback() {
        val state = configuredState()

        assertFalse(state.canStart)
        assertFalse(state.requestStart())

        state.onStartGame = { _, _ -> }

        assertTrue(state.canStart)

        state.onStartGame = null

        assertFalse(state.canStart)
        assertFalse(state.requestStart())
    }

    /** Changing the player count preserves hidden names. */
    @Test
    fun changingCountPreservesNames() {
        val state = configuredState()
        val originalNames = state.playerNames

        state.selectPlayerCount(2)
        state.selectPlayerCount(4)

        assertEquals(originalNames, state.playerNames)
    }

    /** Moving a player preserves the relative order of the others. */
    @Test
    fun moveChangesOnlyActiveOrder() {
        val state = configuredState()
        state.selectPlayerCount(3)

        state.movePlayer(0, 2)

        assertEquals(
            listOf("B", "C", "A", "D"),
            state.playerNames
        )

        state.movePlayer(0, 3)
        state.movePlayer(-1, 0)

        assertEquals(
            listOf("B", "C", "A", "D"),
            state.playerNames
        )
    }

    /** Random mode prevents manual moves and forwards its flag. */
    @Test
    fun randomOrderIsForwardedWithoutShufflingInTheGui() {
        val state = configuredState()
        var receivedNames = emptyList<String>()
        var receivedRandom = false

        state.selectShuffleOrder(true)
        state.movePlayer(0, 1)
        state.onStartGame = { names, random ->
            receivedNames = names
            receivedRandom = random
        }

        assertTrue(state.requestStart())
        assertEquals(listOf("A", "B", "C", "D"), receivedNames)
        assertTrue(receivedRandom)
    }

    /** Invalid counts and slot indices are rejected. */
    @Test
    fun invalidInputDoesNotChangeConfiguration() {
        val state = configuredState()

        assertFailsWith<IllegalArgumentException> {
            state.selectPlayerCount(1)
        }
        assertFailsWith<IllegalArgumentException> {
            state.selectPlayerCount(5)
        }
        assertFailsWith<IllegalArgumentException> {
            state.updateName(4, "Invalid")
        }

        assertEquals(4, state.playerCount)
        assertEquals(listOf("A", "B", "C", "D"), state.playerNames)
    }

    /** Creates a form with four named players and no start callback. */
    private fun configuredState(): PlayerSetupState =
        PlayerSetupState().apply {
            listOf("A", "B", "C", "D").forEachIndexed { index, name ->
                updateName(index, name)
            }
        }
}