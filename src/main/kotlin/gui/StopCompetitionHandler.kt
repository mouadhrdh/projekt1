package gui

import entity.FacultyGame
import service.PlayableAction
import service.RootService
import service.playableActions

/**
 * Verarbeitet die Aktion „Konkurrenz ausbremsen“ und prüft,
 * ob das angeklickte Ziel für diese Aktion gültig ist.
 *
 * @property rootService Zugriff auf die Services des Spiels.
 * @property showError Funktion zum Anzeigen von Fehlermeldungen in der Spielansicht.
 */
class StopCompetitionHandler(
    private val rootService: RootService,
    private val showError: (String) -> Unit
) {

    /** Führt Konkurrenz ausbremsen für den angeklickten Forschungsstapel aus
     *
     * @param target das angeklickte Ziel der Spielansicht
     */
    fun handle(target: GameTarget) {
        if (target !is GameTarget.Research) {
            showError(GameAction.STOP_COMPETITION.hint)
            return
        }

        try {
            rootService.playerActionService.stopCompetition(target.playerIndex, target.suit)
        } catch (error: IllegalArgumentException) {
            showError(error.message ?: DEFAULT_ERROR)
        } catch (error: IllegalStateException) {
            showError(error.message ?: DEFAULT_ERROR)
        }
    }

    /**
     * Enthält statische Hilfsfunktionen und Konstanten für
     * den StopCompetitionHandler.
     *
     * Dazu gehören die Standardfehlermeldung und die Prüfung,
     * ob die Aktion „Konkurrenz ausbremsen“ verfügbar ist.
     */
    companion object {
        /** Meldung, falls der Service eine Ablehnung ohne Text meldet. */
        private const val DEFAULT_ERROR = "Die Aktion ist nicht möglich."

        /** Prüft, ob der Aktionsbutton „Konkurrenz ausbremsen“ aktiv sein soll.
         *
         * Die Aktion ist möglich, wenn der Spieler genug AP hat und ein Mitspieler einen nicht leeren
         * Forschungsstapel besitzt.
         *
         * @param game Das laufende Spiel.
         * @return `true`, wenn die Aktion ausgeführt werden kann.
         */
        fun isAvailable(game: FacultyGame): Boolean = PlayableAction.STOP_COMPETITION in playableActions(game)
    }
}
