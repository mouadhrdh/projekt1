package gui

import entity.CardSuit

/**
 * Describes one accepted research update without changing game or display data.
 *
 * A transition is recognized only when the selected hand card, its research
 * pile, AP, draw pile, literature and discard pile all match one service action.
 * Other players and publications must remain unchanged. Action availability and
 * turn-completion permission remain host decisions.
 *
 * @property before Detached snapshot displayed before the research request.
 * @property after Detached snapshot supplied after the service accepted it.
 * @property handIndex Selected card's zero-based index in the previous hand.
 * @property card Face of the hand card moved to its research pile.
 * @property drawnCard Newest literature card, or null when the draw pile was empty.
 * @property discardedLiterature Oldest literature card moved to the discard pile,
 * or null when the literature did not overflow.
 */
internal data class ResearchTransition(
    val before: GameTableState,
    val after: GameTableState,
    val handIndex: Int,
    val card: CardFaceState,
    val drawnCard: CardFaceState?,
    val discardedLiterature: CardFaceState?
) {
    companion object {
        /**
         * Recognizes one research action in the supplied display snapshots.
         *
         * Unrelated refreshes return null so the scene can display them directly
         * instead of animating a move that the service did not perform.
         *
         * @param before Previously displayed game data.
         * @param after New data after a service refresh.
         * @param handIndex Selected position in the previous active hand.
         * @return The complete transition, or null if any required change differs.
         */
        fun from(
            before: GameTableState,
            after: GameTableState,
            handIndex: Int
        ): ResearchTransition? {
            val card = before.handCards.getOrNull(handIndex) ?: return null
            if (!matchesHandAndPlayers(before, after, handIndex, card)) return null
            if (!matchesActionPointsAndRound(before, after)) return null
            val change = literatureChange(before, after) ?: return null

            return ResearchTransition(before, after, handIndex, card, change.drawn, change.discarded)
        }

        /** The literature card drawn by the action and the oldest card it pushed out, if any. */
        private class LiteratureChange(val drawn: CardFaceState?, val discarded: CardFaceState?)

        /** Checks the action points and the last-round flag after one research action. */
        private fun matchesActionPointsAndRound(before: GameTableState, after: GameTableState): Boolean {
            if (after.actionPoints != before.actionPoints - 1) return false
            if (before.lastRound && !after.lastRound) return false
            if (!before.lastRound && after.lastRound && before.drawCount != 1) return false
            return true
        }

        /** Finds the drawn and discarded literature cards, or null if the draw pile does not match. */
        private fun literatureChange(before: GameTableState, after: GameTableState): LiteratureChange? {
            val hasDraw = before.drawCount > 0
            if (after.drawCount != before.drawCount - (if (hasDraw) 1 else 0)) return null
            val drawn = if (hasDraw) after.literature.lastOrNull() ?: return null else null
            val discarded = if (hasDraw && before.literature.size == 6) {
                before.literature.first()
            } else null
            val change = LiteratureChange(drawn, discarded)
            return if (matchesLiteratureAndDiscard(before, after, change)) change else null
        }

        /** Checks literature, discard count and discard top against the expected change. */
        private fun matchesLiteratureAndDiscard(
            before: GameTableState,
            after: GameTableState,
            change: LiteratureChange
        ): Boolean {
            val drawn = change.drawn
            val discarded = change.discarded
            val expectedLiterature = when {
                drawn == null -> before.literature
                discarded != null -> before.literature.drop(1) + drawn
                else -> before.literature + drawn
            }
            if (after.literature != expectedLiterature) return false
            if (after.discardCount != before.discardCount + (if (discarded != null) 1 else 0)) return false
            return after.discardTop == (discarded ?: before.discardTop)
        }

        private fun matchesHandAndPlayers(
            before: GameTableState,
            after: GameTableState,
            handIndex: Int,
            card: CardFaceState
        ): Boolean {
            if (before.currentPlayerIndex != after.currentPlayerIndex ||
                before.players.size != after.players.size ||
                after.handCards != before.handCards.filterIndexed { index, _ -> index != handIndex }
            ) return false
            val active = before.currentPlayerIndex
            if (before.players[active].handCount != before.handCards.size ||
                after.players[active].handCount != after.handCards.size
            ) return false
            return before.players.indices.all { playerIndex ->
                val old = before.players[playerIndex]
                val new = after.players[playerIndex]
                val moved = playerIndex == active
                old.name == new.name && old.publications == new.publications &&
                    new.handCount == old.handCount - (if (moved) 1 else 0) &&
                    CardSuit.entries.all { suit ->
                        val expected = old.research[suit].orEmpty() +
                            (if (moved && suit == card.suit) listOf(card) else emptyList())
                        new.research[suit].orEmpty() == expected
                    }
            }
        }
    }
}
