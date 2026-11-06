package gui

import entity.FacultyGame

/**
 * Bestimmt, welche Spielaktionen für den Spieler am Zug aktuell erlaubt sind.
 *
 * "Neue Idee gewinnen" kostet 1 Aktionspunkt und braucht weniger als 6 Handkarten
 * sowie eine Karte im Nachziehstapel. "Literatur nutzen" kostet 2 Aktionspunkte und
 * braucht mindestens eine Karte in der zentralen Literatur. "Strategie anpassen"
 * kostet 1 Aktionspunkt und braucht eine Handkarte sowie mindestens eine Karte im
 * Nachziehstapel.
 *
 * @param game Das laufende Spiel.
 * @return Die Menge der aktivierbaren Aktionen.
 */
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

    // Literatur nutzen
    if (faculty.actionPoints >= 2 && game.centralLiterature.isNotEmpty()) {
        actions.add(GameAction.USE_LITERATURE)
    }

    // Strategie anpassen
    if (faculty.actionPoints >= 1 &&
        faculty.handCards.isNotEmpty() &&
        game.drawStack.size >= 1
    ) {
        actions.add(GameAction.ADJUST_STRATEGY)
    }

    if (StopCompetitionHandler.isAvailable(game)) {
        actions.add(GameAction.STOP_COMPETITION)
    }

    return actions
}