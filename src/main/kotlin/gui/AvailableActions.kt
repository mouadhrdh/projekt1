package gui

import entity.FacultyGame

fun availableActions(game: FacultyGame): Set<GameAction> {

    val faculty = game.faculties[game.facultyAtTurn]
    val actions = mutableSetOf<GameAction>()

    // Neue Idee gewinnen
    if (faculty.actionPoints >= 1 &&
    faculty.handCards.size < 6 &&
    !game.drawStack.isEmpty()
    ) {
        actions.add(GameAction.GAIN_IDEA)
    }

    return actions
}