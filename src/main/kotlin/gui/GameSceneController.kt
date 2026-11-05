package gui

import service.Refreshable
import service.RootService

/**
 * Verbindet die Spielansicht [FacultyGameScene] mit den Services.
 *
 * Klicks auf Karten und der Button "Neue Idee gewinnen" werden an den [RootService]
 * weitergegeben, und nach jeder Aktion wird der Spieltisch neu gezeichnet.
 *
 * @property rootService Zugriff auf die Services und das laufende Spiel.
 * @property scene Die Spielansicht, die gesteuert wird.
 */
class GameSceneController(
    private val rootService: RootService,
    private val scene: FacultyGameScene
) : Refreshable {

    init {
        // Verbindet den Button "Neue Idee gewinnen" mit dem Service.
        scene.onGainIdea = {
            rootService.playerActionService.gainNewIdea()
        }

        // Verbindet Klicks auf Karten mit den Aktionen.
        scene.onTargetSelected = { action, target -> handleTarget(action, target) }

        rootService.addRefreshable(this)
    }

    /** Führt die gewählte Aktion aus (aktuell "Literatur nutzen"). */
    private fun handleTarget(action: GameAction, target: GameTarget) {
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        if (action == GameAction.USE_LITERATURE && target is GameTarget.Literature) {
            rootService.playerActionService.useLiterature(game.centralLiterature[target.index])
        }
    }

    /** Zeichnet den Spieltisch nach einer Aktion neu. */
    override fun refreshAfterAction() {
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        scene.render(GameTableStateMapper.from(game, availableActions(game)))
    }
}