package gui

import entity.FacultyGame

/**
 * Bestimmt, welche Spielaktionen für den Spieler am Zug aktuell erlaubt sind.
 *
 * "Literatur nutzen" kostet 2 Aktionspunkte und braucht mindestens eine Karte
 * in der zentralen Literatur. "Strategie anpassen" kostet 1 Aktionspunkt und
 * braucht eine Handkarte sowie mindestens eine Karte im Nachziehstapel.
 *
 * @param game Das laufende Spiel.
 * @return Die Menge der aktivierbaren Aktionen.
 */
fun availableActions(game: FacultyGame): Set<GameAction> {
    val faculty = game.faculties[game.facultyAtTurn]
    val actions = mutableSetOf<GameAction>()
    if (faculty.actionPoints >= 2 && game.centralLiterature.isNotEmpty()) {
        actions.add(GameAction.USE_LITERATURE)
    }
    if (faculty.actionPoints >= 1 &&
        faculty.handCards.isNotEmpty() &&
        game.drawStack.size >= 1
    ) {
        actions.add(GameAction.ADJUST_STRATEGY)
    }
    return actions
}