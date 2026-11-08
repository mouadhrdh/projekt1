package gui

import entity.CardSuit

/**
 * One accepted removal from an opponent's research pile, using detached display data.
 *
 * @property before Snapshot before the player's request.
 * @property after Snapshot supplied by the service refresh.
 * @property target Opponent and research suit selected by the player.
 * @property card Top card moved from the opponent's pile to the discard pile.
 */
internal data class CompetitionTransition(
    val before: GameTableState,
    val after: GameTableState,
    val target: GameTarget.Research,
    val card: CardFaceState
) {
    companion object {
        /**
         * Recognizes an accepted competition action without executing it again.
         *
         * @param before Previously displayed snapshot.
         * @param after Refreshed snapshot supplied by the host.
         * @param target Opponent's research pile submitted by the player.
         * @return The accepted transition, or null for rejected or unrelated updates.
         */
        fun from(
            before: GameTableState,
            after: GameTableState,
            target: GameTarget.Research
        ): CompetitionTransition? {
            if (target.playerIndex !in before.players.indices || target.playerIndex == before.currentPlayerIndex) {
                return null
            }
            val researchStack = before.players[target.playerIndex]
                .research[target.suit]

            if (researchStack == null) {
                return null
            }

            val card = researchStack.lastOrNull()

            if (card == null) {
                return null
            }
            if (!matchesTable(before, after, card)) return null
            if (!matchesPlayers(before, after, target)) return null
            return CompetitionTransition(before, after, target, card)
        }

        private fun matchesTable(before: GameTableState, after: GameTableState, card: CardFaceState): Boolean {
            if (before.currentPlayerIndex != after.currentPlayerIndex || before.players.size != after.players.size) {
                return false
            }
            if (before.actionPoints < 2 || after.actionPoints != before.actionPoints - 2) return false
            if (before.handCards != after.handCards || before.literature != after.literature) return false
            if (before.drawCount != after.drawCount || before.lastRound != after.lastRound) return false
            if (before.drawnChoices.isNotEmpty() || after.drawnChoices.isNotEmpty()) return false
            return after.discardCount == before.discardCount + 1 && after.discardTop == card
        }

        private fun matchesPlayers(
            before: GameTableState,
            after: GameTableState,
            target: GameTarget.Research
        ): Boolean = before.players.indices.all { index ->
            val old = before.players[index]
            val new = after.players[index]
            val countsMatch = if (index == before.currentPlayerIndex) {
                old.handCount == before.handCards.size && new.handCount == after.handCards.size
            } else old.handCount == new.handCount
            old.name == new.name && countsMatch && old.publications == new.publications &&
                CardSuit.entries.all { suit ->
                    val previous = old.research.getValue(suit)
                    val expected = if (index == target.playerIndex && suit == target.suit) {
                        previous.dropLast(1)
                    } else previous
                    new.research.getValue(suit) == expected
                }
        }
    }
}
