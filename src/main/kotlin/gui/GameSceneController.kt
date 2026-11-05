package gui

import entity.ResearchCard
import service.Refreshable
import service.RootService

/**
 * Connects research selections on the table to the shared game services.
 *
 * The service owns all card and AP changes and emits the successful refresh.
 * Expected selection or rule rejections release the GUI's submission lock and
 * appear as German feedback. Unexpected failures remain visible to the caller.
 * Construct this controller once for a scene and keep it for that scene's life.
 *
 * @param rootService Shared services and authoritative current game.
 * @param scene Table whose research target callback is connected.
 * @param displayState Receives each fresh display snapshot. By default it renders
 * the supplied scene; an application host can instead update its shared views.
 */
class GameSceneController(
    private val rootService: RootService,
    private val scene: FacultyGameScene,
    private val displayState: (GameTableState) -> Unit = scene::render
) : Refreshable {

    init {
        scene.onTargetSelected = { action, target -> handleTarget(action, target) }
        rootService.addRefreshable(this)
    }

    /** Rejects unsupported requests explicitly so input never waits for a missing refresh. */
    private fun handleTarget(action: GameAction, target: GameTarget) {
        var selected: ResearchSelection? = null
        try {
            selected = selectedResearchCard(action, target)
            rootService.playerActionService.advanceResearch(selected.card)
        } catch (error: IllegalArgumentException) {
            reportRejection(error, selected)
        } catch (error: IllegalStateException) {
            reportRejection(error, selected)
        }
    }

    /** A failure after the selected card has moved belongs to refresh/display, not to rule rejection. */
    private fun reportRejection(error: RuntimeException, selected: ResearchSelection?) {
        if (selected != null && selected.hand.none { it === selected.card }) throw error
        scene.showActionError(error.message ?: "Die Aktion ist momentan nicht möglich.")
    }

    /** Resolves a displayed hand index against the current active player's actual cards. */
    private fun selectedResearchCard(action: GameAction, target: GameTarget): ResearchSelection {
        require(action == GameAction.ADVANCE_RESEARCH) {
            "Diese Aktion ist noch nicht mit der Service-Schicht verbunden."
        }
        require(target is GameTarget.Hand) { "Wähle eine Handkarte für Forschung vorantreiben." }
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        val faculty = checkNotNull(game.faculties.getOrNull(game.facultyAtTurn)) {
            "Der aktive Spieler ist nicht verfügbar."
        }
        val card = requireNotNull(faculty.handCards.getOrNull(target.index)) {
            "Die ausgewählte Handkarte ist nicht mehr verfügbar."
        }
        return ResearchSelection(faculty.handCards, card)
    }

    /** Keeps the original hand reference so committed moves cannot be mistaken for rejections. */
    private data class ResearchSelection(val hand: List<ResearchCard>, val card: ResearchCard)

    /**
     * Maps the service's current state and passes one fresh snapshot to the host.
     *
     * This method neither executes an action nor changes cards, AP or turn order.
     * The service calls it after a successful action; the host can also call it
     * once after initializing a game. A missing game or active player is reported
     * through the scene's error feedback instead of retaining a submission lock.
     */
    override fun refreshAfterAction() {
        val game = rootService.currentGame
        if (game == null) {
            scene.showActionError("Es läuft kein Spiel.")
            return
        }
        if (game.facultyAtTurn !in game.faculties.indices) {
            scene.showActionError("Der aktive Spieler ist nicht verfügbar.")
            return
        }
        displayState(
            GameTableStateMapper.from(
                game,
                availableActions(game, rootService.playerActionService.isAdjustingStrategy)
            )
        )
    }
}
