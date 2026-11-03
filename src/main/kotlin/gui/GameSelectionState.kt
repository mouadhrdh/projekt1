package gui

import entity.CardSuit

/** Describes a clicked GUI target without holding or changing game entities. */
sealed interface GameTarget {

    /**
     * Identifies one card in the shared active-hand area.
     *
     * @property index Zero-based position in the displayed hand.
     */
    data class Hand(val index: Int) : GameTarget

    /**
     * Identifies one central literature card.
     *
     * @property index Zero-based position in the displayed literature.
     */
    data class Literature(val index: Int) : GameTarget

    /**
     * Identifies one card offered after discarding in "Strategie anpassen".
     *
     * @property index Zero-based position in the offered cards.
     */
    data class Drawn(val index: Int) : GameTarget

    /**
     * Identifies a player's research pile.
     *
     * @property playerIndex Zero-based position in the stable player order.
     * @property suit Suit of the clicked research pile.
     */
    data class Research(
        val playerIndex: Int,
        val suit: CardSuit
    ) : GameTarget
}

/**
 * Stores presentation selections without executing game actions.
 *
 * Target checks only route displayed cards and piles to the selected action.
 * The services remain responsible for AP and research-pile requirements.
 */
class GameSelectionState {

    /** Action waiting for a card or pile target, or null. */
    var selectedAction: GameAction? = null
        private set

    /** Last accepted target, or null before a target is selected. */
    var selectedTarget: GameTarget? = null
        private set

    /**
     * Selects an action enabled by the supplied presentation contract.
     *
     * Accepted actions clear the previous target. Gaining an idea is immediate
     * and therefore clears the target-selection mode as well.
     * Unavailable actions leave the existing selection unchanged.
     *
     * @param action Clicked action button.
     * @param availableActions Actions enabled by the host.
     * @return Whether the requested action is enabled.
     */
    fun selectAction(
        action: GameAction,
        availableActions: Set<GameAction>
    ): Boolean {
        if (action !in availableActions) return false

        selectedAction = if (action == GameAction.GAIN_IDEA) {
            null
        } else {
            action
        }
        selectedTarget = null
        return true
    }

    /**
     * Selects a displayed target matching the current action.
     *
     * Hand cards route to research or strategy, literature cards to literature
     * use, own research piles to publication and other players' research piles
     * to competition. Empty piles are not rejected here: their legality is a
     * service-layer decision. Invalid targets leave the selection unchanged.
     *
     * @param target Clicked GUI target.
     * @param state Snapshot currently displayed by the GUI.
     * @return Whether the target has a valid displayed position and action route.
     */
    fun selectTarget(target: GameTarget, state: GameTableState): Boolean {
        val choosing = state.drawnChoices.isNotEmpty()
        val accepted = when (target) {
            is GameTarget.Hand ->
                !choosing &&
                        target.index in state.handCards.indices &&
                        (selectedAction == GameAction.ADVANCE_RESEARCH ||
                                selectedAction == GameAction.ADJUST_STRATEGY)

            is GameTarget.Literature ->
                !choosing &&
                        target.index in state.literature.indices &&
                        selectedAction == GameAction.USE_LITERATURE

            is GameTarget.Drawn ->
                target.index in state.drawnChoices.indices

            is GameTarget.Research ->
                !choosing && acceptsResearch(target, state)
        }

        if (!accepted) return false
        if (target is GameTarget.Drawn) selectedAction = GameAction.ADJUST_STRATEGY
        selectedTarget = target
        return true
    }
    /** Prüft, ob der Forschungsstapel zur gewählten Aktion passt. */
    private fun acceptsResearch(
        target: GameTarget.Research,
        state: GameTableState
    ): Boolean =
        target.playerIndex in state.players.indices &&
                when (selectedAction) {
                    GameAction.PUBLISH_RESEARCH ->
                        target.playerIndex == state.currentPlayerIndex

                    GameAction.STOP_COMPETITION ->
                        target.playerIndex != state.currentPlayerIndex

                    else -> false
                }

    /** Clears selections after a game refresh or player handover. */
    fun reset() {
        selectedAction = null
        selectedTarget = null
    }
}
