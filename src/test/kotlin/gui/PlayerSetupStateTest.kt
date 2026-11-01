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

    /** Duplicate active names prevent both ways of starting a game. */
    @Test
    fun duplicateActiveNamesPreventStart() {
        val state = configuredState()
        var calls = 0

        state.selectPlayerCount(2)
        state.updateName(1, "A")
        state.onStartGame = { _, _ -> calls++ }

        assertFalse(state.canStart)
        assertFalse(state.requestStart())
        assertEquals(0, calls)
    }

    /** Surrounding whitespace cannot make duplicate names distinct. */
    @Test
    fun namesEqualAfterTrimmingPreventStart() {
        val state = configuredState()
        var calls = 0

        state.selectPlayerCount(2)
        state.updateName(0, " Ada ")
        state.updateName(1, "\tAda  ")
        state.onStartGame = { _, _ -> calls++ }

        assertFalse(state.canStart)
        assertFalse(state.requestStart())
        assertEquals(0, calls)
        assertEquals(listOf(" Ada ", "\tAda  ", "C", "D"), state.playerNames)
    }

    /** Correcting a duplicate restores starting with trimmed names. */
    @Test
    fun correctingDuplicateNameAllowsStart() {
        val state = configuredState()
        val received = mutableListOf<List<String>>()

        state.selectPlayerCount(2)
        state.updateName(0, " Ada ")
        state.updateName(1, "Ada")
        state.onStartGame = { names, _ -> received.add(names) }

        assertFalse(state.canStart)
        assertFalse(state.requestStart())
        assertTrue(received.isEmpty())

        state.updateName(1, " Linus ")

        assertTrue(state.canStart)
        assertTrue(state.requestStart())
        assertEquals(listOf("Ada", "Linus"), received.single())
        assertEquals(listOf(" Ada ", " Linus ", "C", "D"), state.playerNames)
    }

    /** Hidden duplicates are checked only when those slots become active. */
    @Test
    fun inactiveDuplicateNamesDoNotPreventStart() {
        val state = configuredState()
        val received = mutableListOf<List<String>>()

        state.selectPlayerCount(2)
        state.updateName(2, " A ")
        state.updateName(3, " B ")
        state.onStartGame = { names, _ -> received.add(names) }
        val originalNames = state.playerNames

        assertTrue(state.canStart)
        assertTrue(state.requestStart())
        assertEquals(listOf("A", "B"), received.single())

        state.selectPlayerCount(4)

        assertFalse(state.canStart)
        assertFalse(state.requestStart())
        assertEquals(1, received.size)

        state.selectPlayerCount(2)

        assertTrue(state.canStart)
        assertTrue(state.requestStart())
        assertEquals(2, received.size)
        assertEquals(originalNames, state.playerNames)
    }

    /** Duplicate feedback ignores blanks and hidden slots and clears after correction. */
    @Test
    fun duplicateFeedbackOnlyConsidersEnteredActiveNames() {
        val state = PlayerSetupState()

        assertFalse(state.hasDuplicateActiveNames)

        state.updateName(0, "Ada")
        state.updateName(1, " \t ")
        assertFalse(state.hasDuplicateActiveNames)

        state.updateName(1, "\tAda  ")
        assertTrue(state.hasDuplicateActiveNames)

        state.updateName(1, "Linus")
        assertFalse(state.hasDuplicateActiveNames)

        state.selectPlayerCount(2)
        state.updateName(2, " Ada ")
        assertFalse(state.hasDuplicateActiveNames)

        state.selectPlayerCount(3)
        assertTrue(state.hasDuplicateActiveNames)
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