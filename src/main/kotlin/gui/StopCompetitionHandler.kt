package gui

import entity.FacultyGame
import service.RootService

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

    companion object {
        /** MEldung falls der service eine ablehnung ohne text meldet*/
        private const val DEFAULT_ERROR = "Die Aktion ist nicht möglich."

        /** Prüft, ob der Aktionsbutton "Konkkurrenz ausbremsen" aktiv sein soll
         *
         * Die Aktion ist möglicg, wenn der Spieler genug AP hat und min. 1 Mitspieler einen nicht leeren Forschungsstapel besitzt
         *
         * @param game das laufende spiel
         * @return `true`, wenn die aktion ausgeführt werden könnte
         */
        fun isAvailable(game: FacultyGame): Boolean {
            val activeIndex = game.facultyAtTurn
            val enoughActionPoints =
                game.faculties[activeIndex].actionPoints >= GameAction.STOP_COMPETITION.cost
            val opponentHasCards = game.faculties.withIndex().any { (index, faculty) ->
                index != activeIndex && faculty.researchActivity.values.any { !it.isEmpty() }
            }
            return enoughActionPoints && opponentHasCards
        }
    }
}