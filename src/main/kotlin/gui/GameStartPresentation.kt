package gui

/**
 * One card arrival in the presentation of an already initialized game.
 *
 * Exactly one destination is present: [playerIndex] for a hand or
 * [literatureIndex] for a literature card. The snapshot describes the table
 * after that card arrives. It contains no opponent hand faces.
 *
 * @property state Display snapshot after the card arrives.
 * @property playerIndex Stable player index receiving a face-down card, or null.
 * @property literatureIndex Position of the revealed literature card, or null.
 * @property cardIndex Zero-based card position within the destination hand or literature.
 * @property isComplete Whether this arrival finishes the complete presentation.
 */
data class GameStartStep(
    val state: GameTableState,
    val playerIndex: Int? = null,
    val literatureIndex: Int? = null,
    val cardIndex: Int,
    val isComplete: Boolean
)

/**
 * Plans the initial dealing presentation from authoritative display data.
 *
 * This class neither deals game entities nor decides starting hand sizes.
 * Hand sizes, literature order, active player and final action availability
 * are supplied by the host in [finalState]. Only temporary display snapshots
 * are constructed. They disable actions and hide all active hand faces until
 * the last card arrives. The last step retains the exact [finalState] object.
 *
 * Hands are presented one card per player per round, skipping a player once
 * its supplied hand size is reached. Literature is revealed afterwards in
 * its supplied order. The default dealing order follows the stable player
 * list as a presentation convention; the host can supply the actual order.
 *
 * @property finalState Authoritative, fully initialized display snapshot.
 * @param dealingOrder A permutation of all stable player indices.
 * @throws IllegalArgumentException if the order is not a permutation, the
 * active hand count differs from its supplied faces, or the initial deck
 * count cannot be represented as an Int.
 */
class GameStartPresentation(
    val finalState: GameTableState,
    dealingOrder: List<Int> = finalState.players.indices.toList()
) {
    /** Empty hands and literature before the first arrival, or the final state if no cards move. */
    val initialState: GameTableState

    /** Ordered arrivals; empty when the supplied state has no cards to present. */
    val steps: List<GameStartStep>

    init {
        val playerIndices = finalState.players.indices.toList()
        require(dealingOrder.size == playerIndices.size &&
                dealingOrder.toSet() == playerIndices.toSet()) {
            "The dealing order must contain every player index exactly once."
        }
        require(finalState.players[finalState.currentPlayerIndex].handCount ==
                finalState.handCards.size) {
            "The active player's hand count must match the supplied hand cards."
        }

        val destinations = mutableListOf<Destination>()
        val largestHand = finalState.players.maxOf { it.handCount }
        for (cardIndex in 0 until largestHand) {
            dealingOrder.forEach { playerIndex ->
                if (cardIndex < finalState.players[playerIndex].handCount) {
                    destinations += Destination(playerIndex, null, cardIndex)
                }
            }
        }
        finalState.literature.indices.forEach { index ->
            destinations += Destination(null, index, index)
        }

        val initialDrawCount = finalState.drawCount.toLong() + destinations.size
        require(initialDrawCount <= Int.MAX_VALUE) {
            "The initial displayed deck count is too large."
        }

        val dealtCounts = MutableList(playerIndices.size) { 0 }
        var revealedLiterature = 0
        initialState = if (destinations.isEmpty()) finalState else {
            snapshot(dealtCounts, revealedLiterature, initialDrawCount.toInt())
        }
        val arrivals = mutableListOf<GameStartStep>()
        destinations.forEachIndexed { index, destination ->
            destination.playerIndex?.let { dealtCounts[it]++ }
            if (destination.literatureIndex != null) revealedLiterature++
            val complete = index == destinations.lastIndex
            val state = if (complete) finalState else {
                snapshot(
                    dealtCounts,
                    revealedLiterature,
                    initialDrawCount.toInt() - index - 1
                )
            }
            arrivals += GameStartStep(
                state = state,
                playerIndex = destination.playerIndex,
                literatureIndex = destination.literatureIndex,
                cardIndex = destination.cardIndex,
                isComplete = complete
            )
        }
        steps = arrivals.toList()
    }

    /** Builds detached, noninteractive display data without revealing any hand faces. */
    private fun snapshot(
        dealtCounts: List<Int>,
        revealedLiterature: Int,
        drawCount: Int
    ): GameTableState = GameTableState(
        players = finalState.players.mapIndexed { index, player ->
            PlayerTableState(
                name = player.name,
                handCount = dealtCounts[index],
                research = player.research,
                publications = player.publications
            )
        },
        currentPlayerIndex = finalState.currentPlayerIndex,
        handCards = emptyList(),
        literature = finalState.literature.take(revealedLiterature),
        drawCount = drawCount,
        discardCount = finalState.discardCount,
        discardTop = finalState.discardTop,
        actionPoints = finalState.actionPoints,
        lastRound = finalState.lastRound,
        availableActions = emptySet(),
        canEndTurn = false
    )

    /** A presentation destination, without an entity reference or hidden card face. */
    private data class Destination(
        val playerIndex: Int?,
        val literatureIndex: Int?,
        val cardIndex: Int
    )
}

