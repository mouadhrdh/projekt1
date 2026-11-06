package gui

import entity.FacultyGame
import entity.ResearchCard
import service.Refreshable
import service.RootService

/**
 * Verbindet die Spielansicht [FacultyGameScene] mit den Services.
 *
 * Klicks auf Karten und der Button "Neue Idee gewinnen" werden an den [RootService]
 * weitergegeben, und nach jeder Aktion wird der Spieltisch neu gezeichnet.
 * Unterstützt werden "Literatur nutzen" und "Strategie anpassen".
 *
 * @property rootService Zugriff auf die Services und das laufende Spiel.
 * @property scene Die Spielansicht, die gesteuert wird.
 */
class GameSceneController(
    private val rootService: RootService,
    private val scene: FacultyGameScene
) : Refreshable {

    /** Karten, die "Strategie anpassen" gerade zur Auswahl anbietet. */
    private var drawnChoices: List<ResearchCard> = emptyList()

    init {
        // Verbindet den Button "Neue Idee gewinnen" mit dem Service.
        scene.onGainIdea = {
            rootService.playerActionService.gainNewIdea()
        }

        // Verbindet Klicks auf Karten mit den Aktionen.
        scene.onTargetSelected = { action, target -> handleTarget(action, target) }

        rootService.addRefreshable(this)
    }

    /** Führt die gewählte Aktion aus. */
    private fun handleTarget(action: GameAction, target: GameTarget) {
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        when {
            action == GameAction.USE_LITERATURE && target is GameTarget.Literature ->
                rootService.playerActionService.useLiterature(
                    game.centralLiterature[target.index]
                )

            action == GameAction.ADJUST_STRATEGY && target is GameTarget.Hand ->
                startStrategy(game, target.index)

            action == GameAction.ADJUST_STRATEGY && target is GameTarget.Drawn ->
                finishStrategy(target.index)

            action == GameAction.ADVANCE_RESEARCH && target is GameTarget.Hand -> {
                val card = game.faculties[game.facultyAtTurn]
                    .handCards.getOrNull(target.index)

                if (card == null) {
                    scene.showActionError("Die ausgewählte Handkarte ist nicht mehr verfügbar.")
                } else {
                    rootService.playerActionService.advancedResearch(card)
                }

            }

        }
    }
    /** Wirft die gewählte Handkarte ab und zeigt die gezogenen Karten an. */
    private fun startStrategy(game: FacultyGame, handIndex: Int) {
        val card = game.faculties[game.facultyAtTurn].handCards[handIndex]
        drawnChoices = rootService.playerActionService.startAdjustStrategy(card)
        // Der Service aktualisiert die GUI schon beim Start, aber vor dieser Zuweisung.
        render()
    }

    /** Behält die gewählte gezogene Karte und beendet die Aktion. */
    private fun finishStrategy(choiceIndex: Int) {
        val keepCard = drawnChoices[choiceIndex]
        drawnChoices = emptyList()
        rootService.playerActionService.finishAdjustStrategy(keepCard)
    }

    /** Zeichnet den Spieltisch nach einer Aktion neu. */
    override fun refreshAfterAction() {
        render()
    }

    /** Zeichnet den aktuellen Spielzustand inklusive gezogener Karten. */
    private fun render() {
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        scene.render(
            GameTableStateMapper.from(
                game,
                availableActions(
                    game,
                    rootService.playerActionService.isAdjustingStrategy
                ),
                drawnChoices = drawnChoices
            )
        )
    }
}