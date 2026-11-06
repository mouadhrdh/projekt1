package gui

import entity.FacultyGame
import service.PlayableAction
import service.playableActions

/**
 * Ermittelt die verfügbaren Aktionen für die Fakultät am Zug.
 *
 * @param game Das laufende Spiel.
 * @param isAdjustingStrategy Ob die Kartenauswahl für „Strategie anpassen“ offen ist.
 * @return Die aktuell verfügbaren Aktionen.
 */
fun availableActions(game: FacultyGame, isAdjustingStrategy: Boolean = false): Set<GameAction> =
    playableActions(game, isAdjustingStrategy).mapTo(mutableSetOf()) { action ->
        when (action) {
            PlayableAction.ADVANCE_RESEARCH -> GameAction.ADVANCE_RESEARCH
            PlayableAction.GAIN_IDEA -> GameAction.GAIN_IDEA
            PlayableAction.ADJUST_STRATEGY -> GameAction.ADJUST_STRATEGY
            PlayableAction.USE_LITERATURE -> GameAction.USE_LITERATURE
            PlayableAction.PUBLISH_RESEARCH -> GameAction.PUBLISH_RESEARCH
            PlayableAction.STOP_COMPETITION -> GameAction.STOP_COMPETITION
        }
    }
