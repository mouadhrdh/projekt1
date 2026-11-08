package gui

import entity.CardSuit

/**
 * Describes one accepted publication without moving entities or calculating points.
 *
 * @property before Snapshot before the player's request.
 * @property after Snapshot supplied by the service refresh.
 * @property target Own research pile selected for publication.
 * @property cards Published group in its original bottom-to-top order.
 */
internal data class PublicationTransition(
    val before: GameTableState,
    val after: GameTableState,
    val target: GameTarget.Research,
    val cards: List<CardFaceState>
) {
    companion object {
        /**
         * Recognizes exactly one completed publication supplied by the service.
         *
         * @param before Previously displayed snapshot.
         * @param after Refreshed snapshot supplied by the host.
         * @param target Own research pile submitted by the player.
         * @return The accepted transition, or null for rejected or unrelated updates.
         */
        fun from(
            before: GameTableState,
            after: GameTableState,
            target: GameTarget.Research
        ): PublicationTransition? {
            if (target.playerIndex != before.currentPlayerIndex) return null
            val cards = before.players[target.playerIndex].research.getValue(target.suit)
            if (cards.size < 2 || !matchesTable(before, after)) return null
            if (!matchesPlayers(before, after, target, cards)) return null
            return PublicationTransition(before, after, target, cards)
        }

        private fun matchesTable(before: GameTableState, after: GameTableState): Boolean {
            if (before.currentPlayerIndex != after.currentPlayerIndex || before.players.size != after.players.size) {
                return false
            }
            if (before.actionPoints < 2 || after.actionPoints != before.actionPoints - 2) return false
            if (before.handCards != after.handCards || before.literature != after.literature) return false
            if (before.drawCount != after.drawCount || before.lastRound != after.lastRound) return false
            if (before.discardCount != after.discardCount || before.discardTop != after.discardTop) return false
            return before.drawnChoices.isEmpty() && after.drawnChoices.isEmpty()
        }

        private fun matchesPlayers(
            before: GameTableState,
            after: GameTableState,
            target: GameTarget.Research,
            cards: List<CardFaceState>
        ): Boolean = before.players.indices.all { index ->
            val old = before.players[index]
            val new = after.players[index]
            val active = index == before.currentPlayerIndex
            val countsMatch = if (active) {
                old.handCount == before.handCards.size && new.handCount == after.handCards.size
            } else old.handCount == new.handCount
            val publications = if (active) old.publications + listOf(cards) else old.publications
            old.name == new.name && countsMatch && new.publications == publications &&
                CardSuit.entries.all { suit ->
                    val expected = if (active && suit == target.suit) emptyList() else old.research.getValue(suit)
                    new.research.getValue(suit) == expected
                }
        }
    }
}
