package gui

import entity.FacultyGame

/**
 * Ermittelt die verfügbaren Aktionen für die Fakultät am Zug.
 *
 * @param game Das laufende Spiel.
 * @param isAdjustingStrategy Ob die Kartenauswahl für „Strategie anpassen“ offen ist.
 * @return Die aktuell verfügbaren Aktionen.
 */
fun availableActions(game: FacultyGame, isAdjustingStrategy: Boolean = false): Set<GameAction> {
    val faculty = game.faculties.getOrNull(game.facultyAtTurn) ?: return emptySet()
    val actions = mutableSetOf<GameAction>()

    if (faculty.actionPoints >= 1 &&
        faculty.handCards.size < 6 &&
        !game.drawStack.isEmpty()
    ) {
        actions.add(GameAction.GAIN_IDEA)
    }

    if (faculty.actionPoints >= 2 && game.centralLiterature.isNotEmpty()) {
        actions.add(GameAction.USE_LITERATURE)
    }

    if (faculty.actionPoints >= 1 &&
        faculty.handCards.isNotEmpty() &&
        game.drawStack.size >= 1
    ) {
        actions.add(GameAction.ADJUST_STRATEGY)
    }


    if (!isAdjustingStrategy &&
        faculty.actionPoints >= 1 &&
        faculty.handCards.isNotEmpty()
    ) {
        actions.add(GameAction.ADVANCE_RESEARCH)
    }

    if (StopCompetitionHandler.isAvailable(game)) {
        actions.add(GameAction.STOP_COMPETITION)

    }

    return actions
}
