package gui

class AvailableActions (game: FacultyGame): Set<GameAction> {
    val faculty = game.faculties[game.facultyAtTurn]
    val actions = mutableSetOf<GameAction>()

    if (faculty.actionPoints >= 1 &&
    faculty.handCards.size < 6 &&
    !game.drawStack.isEmpty()
    ) {
        actions.add(GameAction.GAIN_NEW_IDEA)
    }

    return actions
}