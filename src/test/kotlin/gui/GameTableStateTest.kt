package gui

import entity.CardSuit
import entity.CardValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Tests detached table data and GUI target routing without starting BGW. */
class GameTableStateTest {

    private val firstCard = CardFaceState(CardSuit.SPADES, CardValue.ACE)
    private val secondCard = CardFaceState(CardSuit.CLUBS, CardValue.TWO)

    @Test
    fun stableSeatsPreserveOriginalPlayerOrder() {
        assertEquals(listOf(0, 2), stableSeats(2))
        assertEquals(listOf(0, 1, 3), stableSeats(3))
        assertEquals(listOf(0, 1, 2, 3), stableSeats(4))
        assertFailsWith<IllegalArgumentException> { stableSeats(1) }
        assertFailsWith<IllegalArgumentException> { stableSeats(5) }
    }

    @Test
    fun playerSnapshotsDetachNestedCollections() {
        val pile = mutableListOf(firstCard, secondCard)
        val research = mutableMapOf<CardSuit, List<CardFaceState>>(
            CardSuit.SPADES to pile
        )
        val publications = mutableListOf(listOf(firstCard))
        val player = PlayerTableState("Anna", 2, research, publications)

        pile.clear()
        research.clear()
        publications.clear()

        assertEquals(listOf(firstCard, secondCard), player.research[CardSuit.SPADES])
        assertEquals(secondCard, player.research[CardSuit.SPADES]?.last())
        assertTrue(player.research[CardSuit.HEARTS].orEmpty().isEmpty())
        assertEquals(CardSuit.entries.toSet(), player.research.keys)
        assertEquals(listOf(listOf(firstCard)), player.publications)
    }

    @Test
    fun tableSnapshotsDetachInputCollections() {
        val players = mutableListOf(
            PlayerTableState("Anna", 1),
            PlayerTableState("Ben", 1)
        )
        val hand = mutableListOf(firstCard)
        val literature = mutableListOf(secondCard)
        val actions = mutableSetOf(GameAction.ADVANCE_RESEARCH)
        val state = table(
            players = players,
            hand = hand,
            literature = literature,
            actions = actions
        )

        players.clear()
        hand.clear()
        literature.clear()
        actions.clear()

        assertEquals(listOf("Anna", "Ben"), state.players.map { it.name })
        assertEquals(listOf(firstCard), state.handCards)
        assertEquals(listOf(secondCard), state.literature)
        assertEquals(setOf(GameAction.ADVANCE_RESEARCH), state.availableActions)
    }

    @Test
    fun tableRejectsInvalidPlayerCountsAndActiveIndices() {
        assertFailsWith<IllegalArgumentException> {
            table(players = listOf(PlayerTableState("Anna", 1)))
        }
        assertFailsWith<IllegalArgumentException> {
            table(players = List(5) { PlayerTableState("Player", 1) })
        }
        assertFailsWith<IllegalArgumentException> { table(activeIndex = -1) }
        assertFailsWith<IllegalArgumentException> { table(activeIndex = 2) }
    }

    @Test
    fun tableRejectsOutOfRangeDisplayCounts() {
        assertFailsWith<IllegalArgumentException> {
            PlayerTableState("Anna", -1)
        }
        assertFailsWith<IllegalArgumentException> {
            PlayerTableState("Anna", 7)
        }
        assertFailsWith<IllegalArgumentException> {
            table(hand = List(7) { firstCard })
        }
        assertFailsWith<IllegalArgumentException> {
            table(literature = List(7) { firstCard })
        }
        assertFailsWith<IllegalArgumentException> { table(drawCount = -1) }
        assertFailsWith<IllegalArgumentException> { table(discardCount = -1) }
        assertFailsWith<IllegalArgumentException> { table(actionPoints = -1) }
        assertFailsWith<IllegalArgumentException> { table(actionPoints = 3) }
    }

    @Test
    fun availabilityIsSuppliedRatherThanCalculatedFromAp() {
        val defaultState = table()
        assertTrue(defaultState.availableActions.isEmpty())
        assertFalse(defaultState.canEndTurn)

        val suppliedState = table(
            actionPoints = 0,
            actions = setOf(GameAction.USE_LITERATURE),
            canEndTurn = true
        )
        assertEquals(setOf(GameAction.USE_LITERATURE), suppliedState.availableActions)
        assertTrue(suppliedState.canEndTurn)
    }

    @Test
    fun unavailableActionsPreserveTheCurrentSelection() {
        val selection = GameSelectionState()
        val available = setOf(GameAction.ADVANCE_RESEARCH)
        val state = table()
        val target = GameTarget.Hand(0)

        assertTrue(selection.selectAction(GameAction.ADVANCE_RESEARCH, available))
        assertTrue(selection.selectTarget(target, state))
        assertFalse(selection.selectAction(GameAction.STOP_COMPETITION, available))

        assertEquals(GameAction.ADVANCE_RESEARCH, selection.selectedAction)
        assertEquals(target, selection.selectedTarget)
    }

    @Test
    fun changingActionClearsOldTargetsAndIdeasNeedNoTargetMode() {
        val selection = GameSelectionState()
        val available = GameAction.entries.toSet()
        selection.selectAction(GameAction.ADVANCE_RESEARCH, available)
        selection.selectTarget(GameTarget.Hand(0), table())

        assertTrue(selection.selectAction(GameAction.USE_LITERATURE, available))
        assertNull(selection.selectedTarget)
        assertEquals(GameAction.USE_LITERATURE, selection.selectedAction)

        assertTrue(selection.selectAction(GameAction.GAIN_IDEA, available))
        assertNull(selection.selectedAction)
        assertNull(selection.selectedTarget)
    }

    @Test
    fun handAndLiteratureTargetsRespectDisplayedBoundsAndRoutes() {
        val selection = GameSelectionState()
        val available = GameAction.entries.toSet()
        val state = table()

        for (action in listOf(
            GameAction.ADVANCE_RESEARCH,
            GameAction.ADJUST_STRATEGY
        )) {
            selection.selectAction(action, available)
            assertTrue(selection.selectTarget(GameTarget.Hand(0), state))
            assertFalse(selection.selectTarget(GameTarget.Hand(-1), state))
            assertFalse(selection.selectTarget(GameTarget.Hand(2), state))
            assertFalse(selection.selectTarget(GameTarget.Literature(0), state))
        }

        selection.selectAction(GameAction.USE_LITERATURE, available)
        assertTrue(selection.selectTarget(GameTarget.Literature(0), state))
        assertFalse(selection.selectTarget(GameTarget.Literature(-1), state))
        assertFalse(selection.selectTarget(GameTarget.Literature(1), state))
        assertFalse(selection.selectTarget(GameTarget.Hand(0), state))
    }

    @Test
    fun researchTargetsRespectOwnershipButDoNotCheckPileContents() {
        val selection = GameSelectionState()
        val available = GameAction.entries.toSet()
        val state = table(activeIndex = 1)
        val ownPile = GameTarget.Research(1, CardSuit.SPADES)
        val otherPile = GameTarget.Research(0, CardSuit.SPADES)

        selection.selectAction(GameAction.PUBLISH_RESEARCH, available)
        assertTrue(selection.selectTarget(ownPile, state))
        assertFalse(selection.selectTarget(otherPile, state))
        assertFalse(
            selection.selectTarget(GameTarget.Research(2, CardSuit.SPADES), state)
        )

        selection.selectAction(GameAction.STOP_COMPETITION, available)
        assertTrue(selection.selectTarget(otherPile, state))
        assertFalse(selection.selectTarget(ownPile, state))
        assertFalse(
            selection.selectTarget(GameTarget.Research(-1, CardSuit.SPADES), state)
        )
    }

    @Test
    fun resetClearsBothSelections() {
        val selection = GameSelectionState()
        selection.selectAction(
            GameAction.ADVANCE_RESEARCH,
            setOf(GameAction.ADVANCE_RESEARCH)
        )
        selection.selectTarget(GameTarget.Hand(0), table())

        selection.reset()

        assertNull(selection.selectedAction)
        assertNull(selection.selectedTarget)
        assertFalse(selection.selectTarget(GameTarget.Hand(0), table()))
    }
    /** Builds a [GameTableState] with sensible defaults, so each test names only what it changes. */
    @Suppress("LongParameterList")
    private fun table(
        players: List<PlayerTableState> = listOf(
            PlayerTableState("Anna", 2),
            PlayerTableState("Ben", 2)
        ),
        activeIndex: Int = 0,
        hand: List<CardFaceState> = listOf(firstCard, secondCard),
        literature: List<CardFaceState> = listOf(firstCard),
        drawCount: Int = 26,
        discardCount: Int = 0,
        actionPoints: Int = 2,
        actions: Set<GameAction> = emptySet(),
        canEndTurn: Boolean = false
    ): GameTableState = GameTableState(
        players = players,
        currentPlayerIndex = activeIndex,
        handCards = hand,
        literature = literature,
        drawCount = drawCount,
        discardCount = discardCount,
        discardTop = null,
        actionPoints = actionPoints,
        lastRound = false,
        availableActions = actions,
        canEndTurn = canEndTurn
    )
}
