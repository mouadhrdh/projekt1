package gui

/**
 * One accepted strategy-selection update, described only by detached display data.
 *
 * @property before Snapshot before the requested action.
 * @property after Snapshot supplied by the service refresh.
 * @property selectedIndex Position of the discarded hand card or the kept choice.
 */
internal data class StrategyTransition(
    val before: GameTableState,
    val after: GameTableState,
    val selectedIndex: Int
) {
    /** Whether this update opens the choice panel after discarding a hand card. */
    val opening: Boolean
        get() = before.drawnChoices.isEmpty()

    companion object {
        /**
         * Recognizes an accepted opening or completion without executing a game action.
         *
         * @param before Previously displayed state.
         * @param after Refreshed state.
         * @param target Target submitted by the player.
         * @return A matching transition, or null for unrelated or rejected updates.
         */
        fun from(before: GameTableState, after: GameTableState, target: GameTarget?): StrategyTransition? {
            val index = when (target) {
                is GameTarget.Hand -> target.index
                is GameTarget.Drawn -> target.index
                else -> return null
            }
            if (!sameTable(before, after)) return null
            val matches = when (target) {
                is GameTarget.Hand -> matchesOpening(before, after, index)
                is GameTarget.Drawn -> matchesCompletion(before, after, index)
            }
            return if (matches) StrategyTransition(before, after, index) else null
        }

        private fun sameTable(before: GameTableState, after: GameTableState): Boolean {
            if (before.currentPlayerIndex != after.currentPlayerIndex ||
                before.players.size != after.players.size ||
                before.literature != after.literature
            ) return false
            if (before.lastRound && !after.lastRound) return false
            if (!before.lastRound && after.lastRound && after.drawCount != 0) return false
            return before.players.indices.all { index ->
                val old = before.players[index]
                val new = after.players[index]
                val active = index == before.currentPlayerIndex
                val countsMatch = if (active) {
                    old.handCount == before.handCards.size && new.handCount == after.handCards.size
                } else {
                    old.handCount == new.handCount
                }
                old.name == new.name && old.research == new.research &&
                    old.publications == new.publications && countsMatch
            }
        }

        private fun matchesOpening(before: GameTableState, after: GameTableState, index: Int): Boolean {
            val discarded = before.handCards.getOrNull(index) ?: return false
            val choiceCount = minOf(2, before.drawCount)
            if (before.actionPoints < 1 || before.drawnChoices.isNotEmpty() || choiceCount == 0) return false
            if (after.drawnChoices.size != choiceCount || after.drawCount != before.drawCount - choiceCount) {
                return false
            }
            val remainingHand = before.handCards.filterIndexed { position, _ -> position != index }
            if (after.handCards != remainingHand || after.actionPoints != before.actionPoints) return false
            return after.discardCount == before.discardCount + 1 && after.discardTop == discarded
        }

        private fun matchesCompletion(before: GameTableState, after: GameTableState, index: Int): Boolean {
            val kept = before.drawnChoices.getOrNull(index) ?: return false
            val discarded = before.drawnChoices.filterIndexed { position, _ -> position != index }
            if (after.drawnChoices.isNotEmpty() || after.handCards != before.handCards + kept) return false
            if (after.actionPoints != before.actionPoints - 1 || after.drawCount != before.drawCount) return false
            return after.discardCount == before.discardCount + discarded.size &&
                after.discardTop == (discarded.lastOrNull() ?: before.discardTop)
        }
    }
}
