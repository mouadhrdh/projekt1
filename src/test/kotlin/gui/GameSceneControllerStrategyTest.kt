package gui

import entity.CardSuit
import entity.CardValue
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import service.RootService

/** Testet, dass die Controller-Reihenfolge bei "Strategie anpassen" stimmt. */
class GameSceneControllerStrategyTest {

    private val drawnA = ResearchCard(CardValue.KING, CardSuit.HEARTS)
    private val drawnB = ResearchCard(CardValue.ACE, CardSuit.CLUBS)

    /** Startet ein Spiel mit einer Handkarte und zwei Karten im Nachziehstapel. */
    private fun setup(
        onDisplay: (GameTableState) -> Unit = {}
    ): Pair<RootService, FacultyGameScene> {
        val rootService = RootService()
        rootService.gameService.startNewGame(listOf("Alice", "Bob"))
        val game = checkNotNull(rootService.currentGame)
        val faculty = game.faculties[game.facultyAtTurn]
        faculty.actionPoints = 2
        faculty.handCards.add(ResearchCard(CardValue.TWO, CardSuit.SPADES))
        game.drawStack.push(drawnA)
        game.drawStack.push(drawnB)
        val scene = FacultyGameScene()
        GameSceneController(rootService, scene) { state ->
            onDisplay(state)
            scene.render(state)
        }
        return rootService to scene
    }

    /** Liefert die Karten, die die Szene gerade anzeigt. */
    private fun shown(scene: FacultyGameScene): List<CardFaceState> =
        scene.components.filterIsInstance<GameCardView>().map { it.card }

    /** Nach dem Klick auf die Handkarte zeigt die Szene beide gezogenen Karten. */
    @Test
    fun startShowsBothDrawnCards() {
        val snapshots = mutableListOf<GameTableState>()
        val (_, scene) = setup { snapshots += it }

        requireNotNull(scene.onTargetSelected)
            .invoke(GameAction.ADJUST_STRATEGY, GameTarget.Hand(0))

        assertTrue(CardFaceState(CardSuit.HEARTS, CardValue.KING) in shown(scene))
        assertTrue(CardFaceState(CardSuit.CLUBS, CardValue.ACE) in shown(scene))
        val choosing = snapshots.single()
        assertEquals(2, choosing.drawnChoices.size)
        assertTrue(choosing.availableActions.isEmpty())
        assertEquals(false, choosing.canEndTurn)
    }

    /** Nach der Auswahl wird 1 Aktionspunkt abgezogen und die Auswahl ist beendet. */
    @Test
    fun finishKeepsOneCardAndCostsOneActionPoint() {
        val (rootService, scene) = setup()
        val callback = requireNotNull(scene.onTargetSelected)

        callback.invoke(GameAction.ADJUST_STRATEGY, GameTarget.Hand(0))
        callback.invoke(GameAction.ADJUST_STRATEGY, GameTarget.Drawn(0))

        val game = checkNotNull(rootService.currentGame)
        val faculty = game.faculties[game.facultyAtTurn]
        assertEquals(1, faculty.actionPoints)
        assertEquals(1, faculty.handCards.size)
    }
}
