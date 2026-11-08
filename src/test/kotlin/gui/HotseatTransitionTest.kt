package gui

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import service.RootService
import tools.aqua.bgw.animation.ParallelAnimation
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent

/** Checks repeatable handover entrances, guarded input and the private-hand boundary. */
class HotseatTransitionTest {

    /** Ready stays silent until the current shown entrance finishes and original widget geometry returns. */
    @Test
    fun readyWaitsForTheShownEntranceAndThenForwardsOneClick() {
        val events = mutableListOf<String>()
        val scene = HotseatScene("Ada") { events += "ready" }
        scene.soundFeedback = { events += it.name }
        val originalRoots = scene.components.toList()
        val originalGeometry = originalRoots.map(::geometry)
        scene.prepareEntrance()
        val entrance = requireNotNull(scene.preparedEntranceAnimation)
        val transientRoots = scene.components.filter { it !in originalRoots }
        assertTrue(transientRoots.isNotEmpty())
        assertTrue(transientRoots.all { !it.isVisible || it.opacity == 0.0 })
        assertTrue(scene.readyButton.isDisabled)

        click(scene.readyButton)
        finish(entrance)

        assertTrue(events.isEmpty())
        assertTrue(scene.readyButton.isDisabled)
        assertSame(entrance, scene.preparedEntranceAnimation)
        show(scene)
        click(scene.readyButton)
        assertTrue(events.isEmpty())
        assertTrue(scene.readyButton.isDisabled)

        finish(entrance)
        finish(entrance)

        assertNull(scene.preparedEntranceAnimation)
        assertFalse(scene.readyButton.isDisabled)
        assertSameWidgets(originalRoots, scene.components)
        assertEquals(originalGeometry, originalRoots.map(::geometry))
        assertTrue(events.isEmpty())

        click(scene.readyButton)

        assertEquals(listOf("CLICK", "ready"), events)
        hide(scene)
    }

    /** Every new handover invalidates earlier callbacks without accumulating ghosts or restoring an old name. */
    @Test
    fun repeatedHandoversIgnoreStaleCompletionsAndDuplicateShownEvents() {
        var readyCalls = 0
        val scene = HotseatScene("Ada") { readyCalls++ }
        val originalRoots = scene.components.toList()
        scene.prepareEntrance()
        val first = requireNotNull(scene.preparedEntranceAnimation)
        val firstPreparedCount = scene.components.size
        show(scene)
        hide(scene)
        assertNull(scene.preparedEntranceAnimation)
        assertTrue(scene.readyButton.isDisabled)
        assertSameWidgets(originalRoots, scene.components)

        scene.setNextPlayer("Ben")
        scene.prepareEntrance()
        val second = requireNotNull(scene.preparedEntranceAnimation)
        val secondRoots = scene.components.toList()
        assertNotSame(first, second)
        assertEquals(firstPreparedCount, scene.components.size)
        show(scene)
        show(scene)
        assertSame(second, scene.preparedEntranceAnimation)
        assertSameWidgets(secondRoots, scene.components)

        finish(first)
        click(scene.readyButton)

        assertSame(second, scene.preparedEntranceAnimation)
        assertTrue(scene.readyButton.isDisabled)
        assertEquals(0, readyCalls)
        assertTrue(scene.components.filterIsInstance<Label>().any { it.text == "Ben ist dran" })
        assertFalse(scene.components.filterIsInstance<Label>().any { it.text == "Ada ist dran" })

        finish(second)
        finish(second)
        finish(first)

        assertNull(scene.preparedEntranceAnimation)
        assertFalse(scene.readyButton.isDisabled)
        assertSameWidgets(originalRoots, scene.components)
        scene.setNextPlayer("Clara")
        scene.prepareEntrance()
        val third = requireNotNull(scene.preparedEntranceAnimation)
        finish(second)
        assertSame(third, scene.preparedEntranceAnimation)
        assertTrue(scene.readyButton.isDisabled)
        show(scene)
        show(scene)
        finish(third)
        assertSameWidgets(originalRoots, scene.components)
        assertTrue(scene.components.filterIsInstance<Label>().any { it.text == "Clara ist dran" })
        click(scene.readyButton)
        assertEquals(1, readyCalls)
        hide(scene)
    }

    /** A real turn change keeps private cards hidden during entrance and only the valid Ready callback reveals them. */
    @Test
    fun theNextPlayersHandRemainsPrivateUntilTheCurrentHandoverIsConfirmed() {
        val root = RootService()
        val game = FacultyGame(listOf(Faculty("Ada"), Faculty("Ben"))).apply {
            faculties[0].handCards += ResearchCard(CardValue.ACE, CardSuit.HEARTS)
            faculties[1].handCards += ResearchCard(CardValue.KING, CardSuit.CLUBS)
            drawStack.push(ResearchCard(CardValue.QUEEN, CardSuit.SPADES))
        }
        root.currentGame = game
        val table = FacultyGameScene()
        val controller = GameSceneController(root, table)
        controller.refreshAfterAction()
        root.gameService.endTurn()
        assertEquals(1, game.facultyAtTurn)
        val hidden = requireNotNull(controller.tableState(false))
        assertTrue(hidden.handCards.isEmpty())
        assertTrue(hidden.drawnChoices.isEmpty())
        assertTrue(hidden.availableActions.isEmpty())
        assertFalse(hidden.canEndTurn)
        table.renderHandover(hidden)
        val committed = snapshot(game)
        var confirmations = 0
        val scene = HotseatScene("Ben") {
            confirmations++
            table.render(requireNotNull(controller.tableState()))
        }
        scene.prepareEntrance()
        val cancelled = requireNotNull(scene.preparedEntranceAnimation)
        show(scene)
        assertTrue(handViews(table).isEmpty())
        click(scene.readyButton)
        assertEquals(0, confirmations)
        hide(scene)
        scene.prepareEntrance()
        val entrance = requireNotNull(scene.preparedEntranceAnimation)
        show(scene)

        finish(cancelled)
        click(scene.readyButton)

        assertTrue(handViews(table).isEmpty())
        assertEquals(0, confirmations)
        assertEquals(committed, snapshot(game))

        finish(entrance)

        assertTrue(handViews(table).isEmpty())
        assertEquals(0, confirmations)
        assertEquals(committed, snapshot(game))

        click(scene.readyButton)

        assertEquals(1, confirmations)
        assertEquals(listOf(CardFaceState(CardSuit.CLUBS, CardValue.KING)), handViews(table).map { it.card })
        assertEquals(committed, snapshot(game))
        hide(scene)
    }

    private data class Geometry(
        val x: Double, val y: Double, val width: Double, val height: Double,
        val scaleX: Double, val scaleY: Double, val rotation: Double, val opacity: Double, val visible: Boolean
    )

    private data class ModelSnapshot(
        val turn: Int,
        val hands: List<List<ResearchCard>>,
        val actionPoints: List<Int>,
        val researchPoints: List<Int>,
        val research: List<Map<CardSuit, List<ResearchCard>>>,
        val publications: List<List<List<ResearchCard>>>,
        val deck: List<ResearchCard>,
        val discard: List<ResearchCard>,
        val log: List<String>
    )

    private companion object {
        fun show(scene: HotseatScene) = requireNotNull(scene.onSceneShown).invoke()
        fun hide(scene: HotseatScene) = requireNotNull(scene.onSceneHidden).invoke()

        fun click(button: Button) {
            requireNotNull(button.onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
        }

        fun finish(animation: ParallelAnimation) {
            requireNotNull(animation.onFinished).invoke(AnimationFinishedEvent())
        }

        fun geometry(view: ComponentView) = Geometry(
            view.posX, view.posY, view.width, view.height, view.scaleX, view.scaleY,
            view.rotation, view.opacity, view.isVisible
        )

        fun assertSameWidgets(expected: List<ComponentView>, actual: List<ComponentView>) {
            assertEquals(expected.size, actual.size)
            expected.indices.forEach { assertSame(expected[it], actual[it]) }
        }

        fun handViews(scene: FacultyGameScene): List<GameCardView> = scene.components.filterIsInstance<Pane<*>>()
            .single { it.posY == 794.0 }.components.filterIsInstance<GameCardView>()

        fun snapshot(game: FacultyGame) = ModelSnapshot(
            turn = game.facultyAtTurn,
            hands = game.faculties.map { it.handCards.toList() },
            actionPoints = game.faculties.map { it.actionPoints },
            researchPoints = game.faculties.map { it.researchPoints },
            research = game.faculties.map { faculty ->
                faculty.researchActivity.mapValues { it.value.peekAll() }
            },
            publications = game.faculties.map { faculty -> faculty.publications.map { it.toList() } },
            deck = game.drawStack.peekAll(),
            discard = game.discardStack.peekAll(),
            log = game.log.toList()
        )
    }
}
