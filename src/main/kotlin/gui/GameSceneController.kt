package gui

import service.Refreshable
import service.RootService

/**
 * Connects the game scene with the game services.
 */
class GameSceneController(
    private val rootService: RootService,
    private val scene: FacultyGameScene
) : Refreshable {

    init {
        // Connects the Neue Idee gewinnen button to the backend.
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
