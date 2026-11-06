package gui

import entity.CardSuit
import entity.FacultyGame
import entity.ResearchCard

/** Reads an existing game without constructing or modifying game entities. */
object GameTableStateMapper {

    /**
     * Creates detached GUI data from an initialized game.
     *
     * Faculty order is preserved. Research piles are read without removing
     * cards and copied from bottom to top, so the last card is the visible top.
     * This mapper does not decide legal actions, end turns or calculate scores.
     *
     * @param game Existing, initialized game.
     * @param availableActions Availability supplied by the host.
     * @param canEndTurn Whether the host currently permits ending the turn.
     * @param lastRound Final-round status supplied by the host.
     * @param drawnChoices Cards offered by "Strategie anpassen", if any.
     * @param showActiveHand Whether the current player's private cards and controls can be shown.
     * @return Detached display data for the existing game.
     * @throws IllegalArgumentException if the active index or display values
     * are outside the ranges required by GameTableState.
     */
    fun from(
        game: FacultyGame,
        availableActions: Set<GameAction> = emptySet(),
        canEndTurn: Boolean = false,
        lastRound: Boolean = false,
        drawnChoices: List<ResearchCard> = emptyList(),
        showActiveHand: Boolean = true
    ): GameTableState {
        val faculties = game.faculties.toList()
        val activeIndex = game.facultyAtTurn
        require(activeIndex in faculties.indices) {
            "The active-player index must refer to an existing faculty."
        }
        val active = faculties[activeIndex]

        return GameTableState(
            players = faculties.map { faculty ->
                PlayerTableState(
                    name = faculty.name,
                    handCount = faculty.handCards.size,
                    research = CardSuit.entries.associateWith { suit ->
                        faculty.researchActivity[suit]
                            ?.peekAll()
                            ?.asReversed()
                            ?.map { it.toFaceState() }
                            .orEmpty()
                    },
                    publications = faculty.publications.map { publication ->
                        publication.map { it.toFaceState() }
                    }
                )
            },
            currentPlayerIndex = activeIndex,
            handCards = if (showActiveHand) active.handCards.map { it.toFaceState() } else emptyList(),
            literature = game.centralLiterature.map { it.toFaceState() },
            drawCount = game.drawStack.size,
            discardCount = game.discardStack.size,
            discardTop = game.discardStack.peekOrNull()?.toFaceState(),
            actionPoints = active.actionPoints,
            lastRound = lastRound,
            availableActions = if (showActiveHand) availableActions else emptySet(),
            canEndTurn = showActiveHand && canEndTurn,
            drawnChoices = if (showActiveHand) drawnChoices.map { it.toFaceState() } else emptyList()
        )
    }

    /** Copies one card face without retaining its entity reference. */
    private fun ResearchCard.toFaceState(): CardFaceState =
        CardFaceState(suit = suit, value = value)
}
