package gui

import service.Refreshable
import service.RootService

/**
 * Connects the game scene with the services.
 *
 * The controller receives GUI selections and forwards them
 * to the corresponding player action.
 */
class GameSceneController(
    private val rootService: RootService,
    private val scene: FacultyGameScene
) : Refreshable {

    init {
        scene.onTargetSelected = { action, target ->
            handleTarget(action, target)
        }

        rootService.addRefreshable(this)
    }

    /**
     * Executes the selected player action.
     */
    private fun handleTarget(
        action: GameAction,
        target: GameTarget
    ) {
        val game = checkNotNull(rootService.currentGame) {
            "Es läuft kein Spiel."
        }

        when (action) {
            GameAction.ADVANCE_RESEARCH -> {
                if (target is GameTarget.Hand) {
                    val faculty = game.faculties[game.facultyAtTurn]
                    val card = faculty.handCards[target.index]

                    rootService.playerActionService.advanceResearch(card)
                }
            }

            else -> {
                // Other actions are handled in their respective branches.
            }
        }
    }

    /**
     * Redraws the game table after an action.
     */
    override fun refreshAfterAction() {
        val game = checkNotNull(rootService.currentGame) {
            "Es läuft kein Spiel."
        }

        scene.render(
            GameTableStateMapper.from(
                game,
                availableActions(game)
            )
        )
    }
}
