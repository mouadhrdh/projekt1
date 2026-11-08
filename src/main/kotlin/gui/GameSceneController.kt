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

    private val stopCompetitionHandler =
        StopCompetitionHandler(rootService, scene::showActionError)

    private var observedSoundGame: FacultyGame? = null
    private var lastRoundAnnounced = false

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

        fun reportRejection(error: RuntimeException) {
            val selectedCardMoved = selectedCard != null && hand.none { it === selectedCard }
            if (selectedCardMoved ||
                faculty.actionPoints != pointsBefore ||
                service.isAdjustingStrategy != strategyWasPending
            ) {
                throw error
            }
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
        val invalidTarget = "Die Auswahl passt nicht zur Spielaktion."
        when (action) {
            GameAction.GAIN_IDEA -> {
                require(target == null) { invalidTarget }
                service.gainNewIdea()
            }

            GameAction.USE_LITERATURE -> {
                require(target is GameTarget.Literature) { invalidTarget }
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
                    service.startAdjustStrategy(card)
                }

                is GameTarget.Drawn -> {
                    val card = requireNotNull(service.strategyChoices.getOrNull(target.index)) {
                        "Die ausgewählte gezogene Karte ist nicht mehr verfügbar."
                    }
                    service.finishAdjustStrategy(card)
                }

                else -> scene.showActionError(invalidTarget)
            }

            GameAction.STOP_COMPETITION ->
                stopCompetitionHandler.handle(requireNotNull(target) { invalidTarget })

            GameAction.ADVANCE_RESEARCH -> {
                require(target is GameTarget.Hand) { "Wähle eine Handkarte für Forschung vorantreiben." }
                val card = requireNotNull(selectedCard) {
                    "Die ausgewählte Handkarte ist nicht mehr verfügbar."
                }
                service.advanceResearch(card)
            }

            GameAction.PUBLISH_RESEARCH -> {
                require(target is GameTarget.Research && target.playerIndex == game.facultyAtTurn) {
                    GameAction.PUBLISH_RESEARCH.hint
                }
                service.publishResearch(target.suit)
            }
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

    /** Erstellt einen Snapshot für den Tisch oder eine private Kartenübergabe. */
    internal fun tableState(showActiveHand: Boolean = true): GameTableState? {
        val game = currentGameForDisplay() ?: return null
        val service = rootService.playerActionService
        return GameTableStateMapper.from(
            game,
            availableActions(game, service.isAdjustingStrategy),
            canEndTurn = rootService.gameService.canEndTurn(),
            lastRound = game.endgameTurnsLeft > 0 || (game.endgameTurnsLeft < 0 && game.drawStack.isEmpty()),
            drawnChoices = service.strategyChoices,
            showActiveHand = showActiveHand
        )
    }

    /** Gibt nach einer Aktion den aktuellen Spielzustand an die Anzeige weiter. */
    override fun refreshAfterAction() {
        val game = rootService.currentGame
        val state = tableState() ?: return
        displayState(state)
        if (game != null) announceLastRound(game, state)
    }

    /** Sends one final-round cue per game; a muted cue is never replayed. */
    private fun announceLastRound(game: FacultyGame, state: GameTableState) {
        if (rootService.currentGame !== game || game.endgameTurnsLeft == 0) return
        if (observedSoundGame !== game) {
            observedSoundGame = game
            lastRoundAnnounced = false
        }
        if (!state.lastRound || lastRoundAnnounced) return
        lastRoundAnnounced = true
        scene.showLastRoundNotice()
    }
}
