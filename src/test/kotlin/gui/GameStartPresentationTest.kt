package gui

import entity.CardSuit
import entity.CardValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Checks dealing presentation without starting BGW or changing game entities. */
class GameStartPresentationTest {

    /** Hands follow the supplied order; literature follows only after every hand. */
    @Test
    fun dealsRoundRobinThenRevealsLiterature() {
        val finalState = state()
        val plan = GameStartPresentation(finalState, listOf(2, 0, 1))

        assertEquals(listOf(0, 0, 0), plan.initialState.players.map { it.handCount })
        assertEquals(20, plan.initialState.drawCount)
        assertTrue(plan.initialState.literature.isEmpty())
        assertEquals(
            listOf(2, 0, 1, 2, 0, 1, null, null),
            plan.steps.map { it.playerIndex }
        )
        assertEquals(
            listOf(null, null, null, null, null, null, 0, 1),
            plan.steps.map { it.literatureIndex }
        )
        assertEquals(listOf(0, 0, 0, 1, 1, 1, 0, 1), plan.steps.map { it.cardIndex })
        assertEquals((19 downTo 12).toList(), plan.steps.map { it.state.drawCount })
        assertEquals(listOf(0, 0, 1), plan.steps.first().state.players.map { it.handCount })
        assertEquals(listOf(finalState.literature.first()), plan.steps[6].state.literature)
    }

    /** No turn input or hand face is exposed until the complete start presentation finishes. */
    @Test
    fun preservesPrivacyAndRestoresExactFinalState() {
        val finalState = state()
        val originalCounts = finalState.players.map { it.handCount }
        val originalFaces = finalState.handCards.toList()
        val plan = GameStartPresentation(finalState)
        val intermediate = listOf(plan.initialState) + plan.steps.dropLast(1).map { it.state }

        intermediate.forEach { snapshot ->
            assertTrue(snapshot.handCards.isEmpty())
            assertTrue(snapshot.availableActions.isEmpty())
            assertFalse(snapshot.canEndTurn)
            assertEquals(1, snapshot.currentPlayerIndex)
            assertEquals(finalState.actionPoints, snapshot.actionPoints)
            assertEquals(finalState.lastRound, snapshot.lastRound)
        }
        assertTrue(plan.steps.dropLast(1).none { it.isComplete })
        assertTrue(plan.steps.last().isComplete)
        assertSame(finalState, plan.steps.last().state)
        assertSame(finalState, plan.finalState)
        assertEquals(originalCounts, finalState.players.map { it.handCount })
        assertEquals(originalFaces, finalState.handCards)
        assertEquals(setOf(GameAction.GAIN_IDEA), plan.steps.last().state.availableActions)
        assertTrue(plan.steps.last().state.canEndTurn)
    }

    /** Unequal supplied hand sizes are respected without inventing missing cards. */
    @Test
    fun handlesUnevenHandsAndEmptyLiterature() {
        val finalState = state(handCounts = listOf(1, 3, 0), literatureCount = 0)
        val plan = GameStartPresentation(finalState, listOf(2, 1, 0))

        assertEquals(listOf(1, 0, 1, 1), plan.steps.map { it.playerIndex })
        assertTrue(plan.steps.all { it.literatureIndex == null })
        assertEquals(16, plan.initialState.drawCount)
        assertSame(finalState, plan.steps.last().state)
    }

    /** An already empty supplied start has no animation and keeps its final availability. */
    @Test
    fun emptyPresentationKeepsFinalState() {
        val finalState = state(handCounts = listOf(0, 0), literatureCount = 0)
        val plan = GameStartPresentation(finalState)

        assertTrue(plan.steps.isEmpty())
        assertSame(finalState, plan.initialState)
    }

    /** Missing, repeated and out-of-range player indices cannot define a dealing order. */
    @Test
    fun rejectsInvalidDealingOrders() {
        val finalState = state()
        listOf(listOf(0, 1), listOf(0, 0, 2), listOf(0, 1, 3)).forEach { order ->
            assertFailsWith<IllegalArgumentException> {
                GameStartPresentation(finalState, order)
            }
        }
    }

    /** The initial active hand needs exactly the faces provided in the final snapshot. */
    @Test
    fun rejectsInconsistentActiveHand() {
        assertFailsWith<IllegalArgumentException> {
            GameStartPresentation(state(activeFaceCount = 1))
        }
    }

    /** The temporary pre-deal count must not overflow its display type. */
    @Test
    fun rejectsInitialDeckCountOverflow() {
        assertFailsWith<IllegalArgumentException> {
            GameStartPresentation(state(drawCount = Int.MAX_VALUE))
        }
    }

    /** Creates supplied view data with a nonzero active index and explicit final availability. */
    private fun state(
        handCounts: List<Int> = listOf(2, 2, 2),
        literatureCount: Int = 2,
        activeFaceCount: Int = handCounts[1],
        drawCount: Int = 12
    ): GameTableState = GameTableState(
        players = handCounts.mapIndexed { index, count ->
            PlayerTableState("Player $index", count)
        },
        currentPlayerIndex = 1,
        handCards = List(activeFaceCount) { card() },
        literature = List(literatureCount) { card() },
        drawCount = drawCount,
        discardCount = 0,
        discardTop = null,
        actionPoints = 2,
        lastRound = true,
        availableActions = setOf(GameAction.GAIN_IDEA),
        canEndTurn = true
    )

    /** A visible face used only as presentation data in these tests. */
    private fun card(): CardFaceState = CardFaceState(CardSuit.SPADES, CardValue.TWO)
}
