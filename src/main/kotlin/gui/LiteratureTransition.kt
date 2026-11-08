package gui

import entity.CardSuit

/**
 * Describes one accepted literature action using detached display data only.
 *
 * @property before Snapshot before the player's request.
 * @property after Snapshot supplied by the service refresh.
 * @property literatureIndex Previous position of the selected literature card.
 * @property card Card moved onto the active player's matching research pile.
 */
internal data class LiteratureTransition(
    val before: GameTableState,
    val after: GameTableState,
    val literatureIndex: Int,
    val card: CardFaceState
) {
    companion object {
        /**
         * Recognizes a completed literature action without executing it again.
         *
         * @param before Previously displayed snapshot.
         * @param after Refreshed snapshot supplied by the host.
         * @param literatureIndex Index submitted by the player.
         * @return The accepted transition, or null for unrelated or rejected updates.
         */
        fun from(before: GameTableState, after: GameTableState, literatureIndex: Int): LiteratureTransition? {
            val card = before.literature.getOrNull(literatureIndex) ?: return null
            if (!matchesTable(before, after)) return null
            val remaining = before.literature.filterIndexed { index, _ -> index != literatureIndex }
            if (after.literature != remaining) return null
            if (!matchesPlayers(before, after, card)) return null
            return LiteratureTransition(before, after, literatureIndex, card)
        }

        private fun matchesTable(before: GameTableState, after: GameTableState): Boolean {
            if (before.currentPlayerIndex != after.currentPlayerIndex || before.players.size != after.players.size) {
                return false
            }
            if (before.actionPoints < 2 || after.actionPoints != before.actionPoints - 2) return false
            if (before.handCards != after.handCards || before.drawCount != after.drawCount) return false
            if (before.discardCount != after.discardCount || before.discardTop != after.discardTop) return false
            if (before.drawnChoices.isNotEmpty() || after.drawnChoices.isNotEmpty()) return false
            return before.lastRound == after.lastRound
        }

        private fun matchesPlayers(before: GameTableState, after: GameTableState, card: CardFaceState): Boolean =
            before.players.indices.all { index ->
                val old = before.players[index]
                val new = after.players[index]
                val active = index == before.currentPlayerIndex
                val handMatches = if (active) {
                    old.handCount == before.handCards.size && new.handCount == after.handCards.size
                } else {
                    old.handCount == new.handCount
                }
                old.name == new.name && handMatches && old.publications == new.publications &&
                    CardSuit.entries.all { suit ->
                        val added = if (active && suit == card.suit) listOf(card) else emptyList()
                        new.research.getValue(suit) == old.research.getValue(suit) + added
                    }
            }
    }
}
