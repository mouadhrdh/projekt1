package gui

import service.Refreshable
import service.RootService

/**
 * Connects the game scene with the game services.
 *
 * @property rootService Access to the services and the current game.
 * @property scene The game scene controlled by this controller.
 */
class GameSceneController(
    private val rootService: RootService,
    private val scene: FacultyGameScene
) : Refreshable {

    init {
        scene.onGainIdea = {
            rootService.playerActionService.gainNewIdea()
        }

        rootService.addRefreshable(this)
    }

    /** Redraws the game table after an action. */
    override fun refreshAfterAction() {
        val game = checkNotNull(rootService.currentGame) {
            "No game is currently running."
        }

        scene.render(
            GameTableStateMapper.from(game, availableActions(game))
        )
    }
}