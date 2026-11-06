package service

import entity.FacultyGame


/**
 * The root service class is responsible for managing services and the entity layer reference.
 * This class acts as a central hub for every other service within the application.
 *
 */
class RootService {

    val gameService: GameService = GameService(this)

    val playerActionService: PlayerActionService = PlayerActionService(this)

    var currentGame: FacultyGame? = null
        set(value) {
            if (field !== value) playerActionService.resetStrategySelection()
            field = value
        }

    fun addRefreshable(newRefreshable: Refreshable) {
        gameService.addRefreshable(newRefreshable)
        playerActionService.addRefreshable(newRefreshable)
    }
    fun addRefreshables(vararg newRefreshables: Refreshable) {
        newRefreshables.forEach { addRefreshable(it) }
    }
}
