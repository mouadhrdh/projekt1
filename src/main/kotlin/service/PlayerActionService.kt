package service
import entity.Faculty

class PlayerActionService(val rootService: RootService) : AbstractRefreshingService() {
    /**
     * Logs an action performed by a faculty.
     *
     * @param faculty Faculty that performed the action.
     * @param actionDescription Description of the performed action.
     * @throws IllegalStateException if no game is running.
     */
    fun logAction(
        faculty: Faculty,
        actionDescription: String
    ) {
        val game = checkNotNull(rootService.currentGame) {
            "Es läuft kein Spiel."
        }

        val entry = "${faculty.name}: $actionDescription"
        game.actionLog.add(entry)
    }
}