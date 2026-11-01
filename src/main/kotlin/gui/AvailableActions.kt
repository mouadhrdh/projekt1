package gui

import entity.FacultyGame

/**
 * Bestimmt, welche Spielaktionen für den Spieler am Zug aktuell erlaubt sind.
 *
 * Aktuell wird nur "Literatur nutzen" berücksichtigt: Dafür sind 2 Aktionspunkte
 * und mindestens eine Karte in der zentralen Literatur nötig.
 *
 * @param game Das laufende Spiel.
 * @return Die Menge der aktivierbaren Aktionen.
 */
fun availableActions(game: FacultyGame): Set<GameAction> {
    val faculty = game.faculties[game.facultyAtTurn]
    return if (faculty.actionPoints >= 2 && game.centralLiterature.isNotEmpty()) {
        setOf(GameAction.USE_LITERATURE)
    } else {
        emptySet()
    }
}