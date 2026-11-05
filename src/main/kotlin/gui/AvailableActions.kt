package gui

import entity.FacultyGame

/**
 * Returns the implemented research action when the active player can select it.
 *
 * Availability is presentation feedback, not a replacement for service checks.
 * An unfinished strategy selection blocks research until that action is finished.
 * Other modules extend this shared function instead of declaring a second one.
 *
 * @param game Current game, read without changing cards or AP.
 * @param isAdjustingStrategy Whether a strategy selection is waiting to finish.
 * @return Research when the active player has a hand card and at least one AP;
 * otherwise an empty set, including when the active-player index is invalid.
 */
fun availableActions(
    game: FacultyGame,
    isAdjustingStrategy: Boolean = false
): Set<GameAction> {
    val faculty = game.faculties.getOrNull(game.facultyAtTurn) ?: return emptySet()
    return if (!isAdjustingStrategy && faculty.actionPoints >= 1 && faculty.handCards.isNotEmpty()) {
        setOf(GameAction.ADVANCE_RESEARCH)
    } else {
        emptySet()
    }
}
