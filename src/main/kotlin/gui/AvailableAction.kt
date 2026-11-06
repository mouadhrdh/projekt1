package gui

import entity.FacultyGame

/**
 * Returns the actions currently available to the active player.
 */
fun availableActions(game: FacultyGame, isAdjustingStrategy: Boolean = false): Set<GameAction> {
    val faculty = game.faculties[game.facultyAtTurn]
    val actions = mutableSetOf<GameAction>()

    // Forschung vorantreiben
    if (
        faculty.actionPoints >= 1 &&
        faculty.handCards.isNotEmpty()
    ) {
        actions.add(GameAction.ADVANCE_RESEARCH)
    }
    if (!isAdjustingStrategy && faculty.actionPoints >= 1 && faculty.handCards.isNotEmpty()) {
        actions.add(GameAction.ADVANCE_RESEARCH)
    }
    return actions
}
