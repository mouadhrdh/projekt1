package gui

import entity.CardSuit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import service.RootService

/** Tests research-animation recognition against actual service-produced snapshots. */
class ResearchTransitionTest {
    /** The selected card and the newly drawn literature face come from the real action. */
    @Test
    fun recognizesNormalResearchWithoutChangingEitherSnapshot() {
        val (before, after) = action(caseIndex = 0, handIndex = 1)
        val hand = before.handCards.toList()
        val literature = before.literature.toList()
        val transition = assertNotNull(ResearchTransition.from(before, after, 1))

        assertSame(before, transition.before)
        assertSame(after, transition.after)
        assertEquals(1, transition.handIndex)
        assertEquals(before.handCards[1], transition.card)
        assertEquals(after.literature.last(), transition.drawnCard)
        assertNull(transition.discardedLiterature)
        assertEquals(hand, before.handCards)
        assertEquals(literature, before.literature)
    }

    /** Existing research cards stay below the newly played card. */
    @Test
    fun recognizesAnAppendToAPopulatedResearchPile() {
        val (before, after) = action(caseIndex = 1, handIndex = 0)

        assertNotNull(ResearchTransition.from(before, after, 0))
        assertEquals(2, after.players[0].research.getValue(CardSuit.SPADES).size)
    }

    /** Full literature identifies the exact old face travelling to the discard pile. */
    @Test
    fun recognizesFullLiteratureOverflow() {
        val (before, after) = action(caseIndex = 2, handIndex = 2)
        val transition = assertNotNull(ResearchTransition.from(before, after, 2))

        assertEquals(before.literature.first(), transition.discardedLiterature)
        assertEquals(after.literature.last(), transition.drawnCard)
        assertEquals(6, after.literature.size)
    }

    /** Empty decks animate only the hand-to-research move. */
    @Test
    fun recognizesResearchWithoutDrawingFromAnEmptyDeck() {
        val (before, after) = action(caseIndex = 3, handIndex = 3)
        val transition = assertNotNull(ResearchTransition.from(before, after, 3))

        assertNull(transition.drawnCard)
        assertNull(transition.discardedLiterature)
        assertEquals(before.literature, after.literature)
        assertEquals(before.discardTop, after.discardTop)
    }

    /** A stale index, unchanged hand or extra AP payment is not one accepted research action. */
    @Test
    fun rejectsStaleSelectionAndIncorrectHandOrApChanges() {
        val (before, after) = action(0, 1)

        assertNull(ResearchTransition.from(before, after, -1))
        assertNull(ResearchTransition.from(before, after, before.handCards.size))
        assertNull(ResearchTransition.from(before, after, 0))
        assertNull(ResearchTransition.from(before, changed(after) { actionPoints = 2 }, 1))
        assertNull(ResearchTransition.from(before, changed(after) { hand = before.handCards }, 1))
    }

    /** A new player, opponent-pile change or publication change must use the normal refresh path. */
    @Test
    fun rejectsChangesToPlayerOrderOtherPilesAndPublications() {
        val (before, after) = action(0, 0)
        assertNull(ResearchTransition.from(before, changed(after) { currentPlayer = 1 }, 0))
        assertNull(ResearchTransition.from(before, changed(after) { players = players.reversed() }, 0))

        val opponent = after.players[1]
        val changedOpponent = PlayerTableState(
            opponent.name, opponent.handCount,
            research = mapOf(CardSuit.HEARTS to listOf(before.handCards.last())),
            publications = opponent.publications
        )
        assertNull(ResearchTransition.from(before, changed(after) {
            players = players.mapIndexed { index, player -> if (index == 1) changedOpponent else player }
        }, 0))

        val active = after.players[0]
        val published = PlayerTableState(
            active.name, active.handCount, active.research, listOf(listOf(before.handCards.first()))
        )
        assertNull(ResearchTransition.from(before, changed(after) {
            players = listOf(published) + players.drop(1)
        }, 0))
    }

    /** A wrong suited pile is rejected even when the hand and all counters look correct. */
    @Test
    fun rejectsAResearchCardPlacedOnAnotherSuit() {
        val (before, after) = action(0, 0)
        val active = after.players[0]
        val wrongPile = PlayerTableState(
            active.name, active.handCount,
            research = mapOf(CardSuit.HEARTS to listOf(before.handCards.first()))
        )

        assertNull(ResearchTransition.from(before, changed(after) {
            players = listOf(wrongPile) + players.drop(1)
        }, 0))
    }

    /** Literature order and discard accounting must match the same atomic service move. */
    @Test
    fun rejectsWrongLiteratureDeckOrDiscardUpdates() {
        val (before, after) = action(2, 0)

        assertNull(ResearchTransition.from(before, changed(after) {
            literature = literature.reversed()
        }, 0))
        assertNull(ResearchTransition.from(before, changed(after) {
            drawCount = before.drawCount
        }, 0))
        assertNull(ResearchTransition.from(before, changed(after) {
            discardCount = before.discardCount
        }, 0))
        assertNull(ResearchTransition.from(before, changed(after) {
            discardTop = after.literature.last()
        }, 0))
    }

    /** Host-derived availability and turn-completion feedback do not change the card movement. */
    @Test
    fun acceptsHostAvailabilityChangesWithoutChangingActionData() {
        val (before, after) = action(0, 0)

        assertNotNull(ResearchTransition.from(before, changed(after) {
            availableActions = emptySet()
            canEndTurn = true
        }, 0))
    }

    private fun action(caseIndex: Int, handIndex: Int): Pair<GameTableState, GameTableState> {
        val root = RootService()
        val game = researchPreviewGame(caseIndex)
        root.currentGame = game
        val before = GameTableStateMapper.from(game, availableActions(game))
        root.playerActionService.advanceResearch(game.faculties[0].handCards[handIndex])
        return before to GameTableStateMapper.from(game, availableActions(game))
    }

    private fun changed(state: GameTableState, change: Changes.() -> Unit): GameTableState =
        Changes(state).apply(change).build()

    /** Retains unchanged snapshot fields when constructing one deliberate invalid update. */
    private class Changes(state: GameTableState) {
        var players = state.players
        var currentPlayer = state.currentPlayerIndex
        var hand = state.handCards
        var literature = state.literature
        var drawCount = state.drawCount
        var discardCount = state.discardCount
        var discardTop = state.discardTop
        var actionPoints = state.actionPoints
        var lastRound = state.lastRound
        var availableActions = state.availableActions
        var canEndTurn = state.canEndTurn

        fun build(): GameTableState = GameTableState(
            players, currentPlayer, hand, literature, drawCount, discardCount, discardTop,
            actionPoints, lastRound, availableActions, canEndTurn
        )
    }
}
