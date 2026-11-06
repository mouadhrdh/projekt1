package gui

import entity.FacultyGame
import entity.ResearchCard
import service.Refreshable
import service.RootService

/**
 * Verbindet die Spielansicht mit den gemeinsamen Services.
 *
 * @param rootService Zugriff auf das laufende Spiel und seine Services.
 * @param scene Spielansicht, deren Aktionen mit den Services verbunden werden.
 * @param displayState Empfängt den aktuellen Anzeigestand nach einem Refresh.
 */
class GameSceneController(
    private val rootService: RootService,
    private val scene: FacultyGameScene,

    private val displayState: (GameTableState) -> Unit = scene::render

) : Refreshable {

    private var drawnChoices: List<ResearchCard> = emptyList()

    private val stopCompetitionHandler =
        StopCompetitionHandler(rootService, scene::showActionError)

    init {
        scene.onGainIdea = { handleTarget(GameAction.GAIN_IDEA, null) }
        scene.onTargetSelected = { action, target -> handleTarget(action, target) }
        rootService.addRefreshable(this)
    }

    private fun handleTarget(action: GameAction, target: GameTarget?) {
        val game = currentGameForDisplay() ?: return
        val faculty = game.faculties[game.facultyAtTurn]
        val hand = faculty.handCards
        val selectedCard = (target as? GameTarget.Hand)?.let { hand.getOrNull(it.index) }
        val service = rootService.playerActionService
        val pointsBefore = faculty.actionPoints
        val strategyWasPending = service.isAdjustingStrategy
        val choicesBefore = drawnChoices

        fun reportRejection(error: RuntimeException) {
            val selectedCardMoved = selectedCard != null && hand.none { it === selectedCard }
            if (selectedCardMoved ||
                faculty.actionPoints != pointsBefore ||
                service.isAdjustingStrategy != strategyWasPending
            ) {
                throw error
            }
            drawnChoices = choicesBefore
            scene.showActionError(error.message ?: "Die Aktion ist momentan nicht möglich.")
        }


        try {
            val finishingStrategy = action == GameAction.ADJUST_STRATEGY && target is GameTarget.Drawn
            check(!strategyWasPending || finishingStrategy) { "Schließe zuerst Strategie anpassen ab." }
            executeAction(action, target, game, selectedCard)
        } catch (error: IllegalArgumentException) {
            reportRejection(error)
        } catch (error: IllegalStateException) {
            reportRejection(error)



        }
    }

    private fun executeAction(
        action: GameAction,
        target: GameTarget?,
        game: FacultyGame,
        selectedCard: ResearchCard?
    ) {
        val service = rootService.playerActionService
        val unsupported = "Diese Aktion ist noch nicht mit der Service-Schicht verbunden."
        when (action) {
            GameAction.GAIN_IDEA -> {
                require(target == null) { unsupported }
                service.gainNewIdea()
            }

            GameAction.USE_LITERATURE -> {
                require(target is GameTarget.Literature) { unsupported }
                val card = requireNotNull(game.centralLiterature.getOrNull(target.index)) {
                    "Die ausgewählte Literaturkarte ist nicht mehr verfügbar."
                }
                service.useLiterature(card)
            }

            GameAction.ADJUST_STRATEGY -> when (target) {
                is GameTarget.Hand -> {
                    val card = requireNotNull(selectedCard) {
                        "Die ausgewählte Handkarte ist nicht mehr verfügbar."
                    }
                    drawnChoices = service.startAdjustStrategy(card)
                    // Der Service meldet den Start, bevor er die Auswahl zurückgibt.
                    refreshAfterAction()
                }

                is GameTarget.Drawn -> {
                    val card = requireNotNull(drawnChoices.getOrNull(target.index)) {
                        "Die ausgewählte gezogene Karte ist nicht mehr verfügbar."
                    }
                    drawnChoices = emptyList()
                    service.finishAdjustStrategy(card)
                }

                else -> scene.showActionError(unsupported)
            }

            GameAction.STOP_COMPETITION ->
                stopCompetitionHandler.handle(requireNotNull(target) { unsupported })

            GameAction.ADVANCE_RESEARCH -> {
                require(target is GameTarget.Hand) { "Wähle eine Handkarte für Forschung vorantreiben." }
                val card = requireNotNull(selectedCard) {
                    "Die ausgewählte Handkarte ist nicht mehr verfügbar."
                }
                service.advanceResearch(card)
            }

            else -> scene.showActionError(unsupported)
        }
    }

    private fun currentGameForDisplay(): FacultyGame? {
        val game = rootService.currentGame
        if (game == null) {
            scene.showActionError("Es läuft kein Spiel.")
            return null
        }
        if (game.facultyAtTurn !in game.faculties.indices) {
            scene.showActionError("Der aktive Spieler ist nicht verfügbar.")
            return null
        }
        return game
    }

    /** Gibt nach einer Aktion den aktuellen Spielzustand an die Anzeige weiter. */
    override fun refreshAfterAction() {
        val game = currentGameForDisplay() ?: return
        displayState(
            GameTableStateMapper.from(
                game,
                availableActions(game, rootService.playerActionService.isAdjustingStrategy),
                drawnChoices = drawnChoices
            )
        )
    }
}
