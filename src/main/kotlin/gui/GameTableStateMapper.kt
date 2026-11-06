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
     * @return Detached display data for the existing game.
     * @throws IllegalArgumentException if the active index or display values
     * are outside the ranges required by GameTableState.
     */
    fun from(
        game: FacultyGame,
        availableActions: Set<GameAction> = emptySet(),
        canEndTurn: Boolean = false,
        lastRound: Boolean = false,
        drawnChoices: List<ResearchCard> = emptyList()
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
                    publications = faculty.publications.flatMap { publication ->
                        publication.map { it.toFaceState() }
                    }
                )
            },
            currentPlayerIndex = activeIndex,
            handCards = active.handCards.map { it.toFaceState() },
            literature = game.centralLiterature.map { it.toFaceState() },
            drawCount = game.drawStack.size,
            discardCount = game.discardStack.size,
            discardTop = game.discardStack.peekOrNull()?.toFaceState(),
            actionPoints = active.actionPoints,
            lastRound = lastRound,
            availableActions = availableActions,
            canEndTurn = canEndTurn,
            drawnChoices = drawnChoices.map { it.toFaceState() }
        )
    }

    /** Copies one card face without retaining its entity reference. */
    private fun ResearchCard.toFaceState(): CardFaceState =
        CardFaceState(suit = suit, value = value)
}