package gui

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue
import service.Refreshable
import service.RootService
import tools.aqua.bgw.animation.SequentialAnimation
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent

/** Verifies service-backed research through actual table widgets without opening a window. */
class ResearchControllerTest {

    /** A hand click moves one exact card, spends one AP and displays the new literature. */
    @Test
    fun aResearchClickUpdatesTheModelAndAllDisplayedZones() {
        val fixture = Fixture()
        val moved = fixture.active.handCards.first()
        val drawn = fixture.game.drawStack.peek()
        var notifications = 0
        fixture.root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() { notifications++ }
        })

        fixture.playFirstCard()

        assertEquals(3, fixture.active.handCards.size)
        assertSame(moved, fixture.active.researchActivity.getValue(moved.suit).peek())
        assertEquals(1, fixture.active.actionPoints)
        assertEquals(2, fixture.game.drawStack.size)
        assertSame(drawn, fixture.game.centralLiterature.last())
        assertEquals(1, notifications)
        assertTrue(fixture.labels().contains("Aktionspunkte: 1 / 2"))
        assertTrue(fixture.labels().contains("Handkarten von Ada (3/6)"))
        assertEquals(3, fixture.handViews().size)
        val faces = allComponents(fixture.scene.components).filterIsInstance<GameCardView>().map { it.card }
        assertTrue(faces.contains(CardFaceState(drawn.suit, drawn.value)))
    }

    /** Exactly two selected cards can be submitted with two AP; the third button press is ignored. */
    @Test
    fun twoActionsConsumeTwoPointsAndThenDisableResearch() {
        val fixture = Fixture()
        fixture.playFirstCard()
        fixture.playFirstCard()
        val handAfterTwo = fixture.active.handCards.toList()

        assertEquals(0, fixture.active.actionPoints)
        assertEquals(2, fixture.active.handCards.size)
        assertTrue(fixture.researchButton().isDisabled)
        click(fixture.researchButton())
        fixture.handViews().first().onCardClicked?.invoke(fixture.handViews().first().card)

        assertEquals(handAfterTwo, fixture.active.handCards)
        assertEquals(0, fixture.active.actionPoints)
    }

    /** A rejected request releases the actual submission lock so another valid request can succeed. */
    @Test
    fun aServiceRejectionReportsFeedbackAndAllowsAnotherSelection() {
        val fixture = Fixture()
        val hand = fixture.active.handCards.toList()
        fixture.active.actionPoints = 0

        fixture.playFirstCard()

        assertEquals(hand, fixture.active.handCards)
        assertTrue(fixture.labels().contains("Nicht genug Aktionspunkte."))
        assertFalse(fixture.researchButton().isDisabled)
        fixture.active.actionPoints = 1
        fixture.playFirstCard()
        assertEquals(3, fixture.active.handCards.size)
        assertEquals(0, fixture.active.actionPoints)
    }

    /** A stale hand index or wrong target is rejected without touching cards or AP. */
    @Test
    fun invalidTargetAndIndexDoNotMutateTheGame() {
        val fixture = Fixture()
        val hand = fixture.active.handCards.toList()
        val callback = requireNotNull(fixture.scene.onTargetSelected)

        callback(GameAction.ADVANCE_RESEARCH, GameTarget.Hand(99))
        assertTrue(fixture.labels().contains("Die ausgewählte Handkarte ist nicht mehr verfügbar."))
        callback(GameAction.ADVANCE_RESEARCH, GameTarget.Literature(0))
        assertTrue(fixture.labels().contains("Wähle eine Handkarte für Forschung vorantreiben."))
        callback(GameAction.USE_LITERATURE, GameTarget.Hand(0))
        assertTrue(fixture.labels().contains("Diese Aktion ist noch nicht mit der Service-Schicht verbunden."))

        assertEquals(hand, fixture.active.handCards)
        assertEquals(2, fixture.active.actionPoints)
        assertTrue(fixture.active.researchActivity.values.all { it.isEmpty() })
        fixture.playFirstCard()
        assertEquals(3, fixture.active.handCards.size)
    }

    /** Missing game and invalid active index produce feedback instead of index exceptions. */
    @Test
    fun missingOrInvalidCurrentGameIsReported() {
        val fixture = Fixture()
        val callback = requireNotNull(fixture.scene.onTargetSelected)
        fixture.root.currentGame = null

        callback(GameAction.ADVANCE_RESEARCH, GameTarget.Hand(0))
        assertTrue(fixture.labels().contains("Es läuft kein Spiel."))
        fixture.controller.refreshAfterAction()
        assertTrue(fixture.labels().contains("Es läuft kein Spiel."))
        fixture.root.currentGame = fixture.game
        fixture.game.facultyAtTurn = 5
        callback(GameAction.ADVANCE_RESEARCH, GameTarget.Hand(0))
        assertTrue(fixture.labels().contains("Der aktive Spieler ist nicht verfügbar."))
        fixture.controller.refreshAfterAction()
        assertTrue(fixture.labels().contains("Der aktive Spieler ist nicht verfügbar."))

        assertEquals(4, fixture.active.handCards.size)
        assertEquals(2, fixture.active.actionPoints)
    }

    /** Strategy's intermediate refresh disables research until its card choice is finished. */
    @Test
    fun anUnfinishedStrategyDisablesTheResearchAction() {
        val fixture = Fixture()
        val drawn = fixture.root.playerActionService.startAdjustStrategy(fixture.active.handCards.first())

        assertTrue(fixture.root.playerActionService.isAdjustingStrategy)
        assertTrue(fixture.researchButton().isDisabled)
        assertFalse(GameAction.ADVANCE_RESEARCH in availableActions(fixture.game, isAdjustingStrategy = true))

        fixture.root.playerActionService.finishAdjustStrategy(drawn.first())

        assertFalse(fixture.root.playerActionService.isAdjustingStrategy)
        assertFalse(fixture.researchButton().isDisabled)
        assertEquals(1, fixture.active.actionPoints)
    }

    /** Availability reads only the active player and handles unavailable model indices safely. */
    @Test
    fun availabilityHandlesTurnChangesAndInsufficientResources() {
        val fixture = Fixture()
        assertTrue(GameAction.ADVANCE_RESEARCH in availableActions(fixture.game))
        fixture.game.facultyAtTurn = 1
        assertFalse(GameAction.ADVANCE_RESEARCH in availableActions(fixture.game))
        fixture.game.facultyAtTurn = 0
        fixture.active.handCards.clear()
        assertFalse(GameAction.ADVANCE_RESEARCH in availableActions(fixture.game))
        fixture.game.facultyAtTurn = -1
        assertTrue(availableActions(fixture.game).isEmpty())
    }

    /** A host receives exactly the same state after a refresh and can update other shared views. */
    @Test
    fun anApplicationHostReceivesFreshStateExactlyOncePerAction() {
        val root = RootService()
        val game = game()
        root.currentGame = game
        val scene = FacultyGameScene()
        val snapshots = mutableListOf<GameTableState>()
        val controller = GameSceneController(root, scene) { state ->
            snapshots += state
            scene.render(state)
        }
        controller.refreshAfterAction()
        snapshots.clear()

        click(actionButton(scene))
        val hand = handViews(scene).first()
        hand.onCardClicked?.invoke(hand.card)

        assertEquals(1, snapshots.size)
        assertEquals(1, snapshots.single().actionPoints)
        assertEquals(3, snapshots.single().handCards.size)
        assertEquals(3, game.faculties[0].handCards.size)
        game.facultyAtTurn = 1
        controller.refreshAfterAction()
        assertEquals(1, snapshots.last().currentPlayerIndex)
        assertEquals("Ben", snapshots.last().players[1].name)
    }

    /** Display failures after a committed action propagate instead of pretending the move was rejected. */
    @Test
    fun aDisplayFailureAfterCommitIsNotSwallowedAsARuleRejection() {
        val root = RootService()
        val game = game()
        root.currentGame = game
        val scene = FacultyGameScene()
        var failDisplay = false
        val controller = GameSceneController(root, scene) { state ->
            if (failDisplay) throw IllegalStateException("Display failure after commit")
            scene.render(state)
        }
        controller.refreshAfterAction()
        val moved = game.faculties[0].handCards.first()
        failDisplay = true
        click(actionButton(scene))
        val hand = handViews(scene).first()

        val error = assertFailsWith<IllegalStateException> {
            requireNotNull(hand.onCardClicked).invoke(hand.card)
        }

        assertEquals("Display failure after commit", error.message)
        assertEquals(3, game.faculties[0].handCards.size)
        assertSame(moved, game.faculties[0].researchActivity.getValue(moved.suit).peek())
        assertEquals(1, game.faculties[0].actionPoints)
    }

    /** Holds a real model and scene, initialized through the controller's normal refresh. */
    private class Fixture {
        val root = RootService()
        val game = game()
        val active = game.faculties.first()
        val scene = FacultyGameScene()
        val controller = GameSceneController(root, scene)

        init {
            root.currentGame = game
            controller.refreshAfterAction()
        }

        fun playFirstCard() {
            click(researchButton())
            val card = handViews().first()
            requireNotNull(card.onCardClicked).invoke(card.card)
            scene.preparedResearchAnimation?.let(::finish)
        }

        fun researchButton(): Button = actionButton(scene)
        fun handViews(): List<GameCardView> = handViews(scene)
        fun labels(): List<String> = scene.components.filterIsInstance<Label>().map { it.text }
    }

    private companion object {
        fun finish(animation: SequentialAnimation) {
            requireNotNull(animation.onFinished).invoke(AnimationFinishedEvent())
        }

        fun game(): FacultyGame {
            val active = Faculty("Ada")
            active.resetActionPoints()
            active.handCards += listOf(
                ResearchCard(CardValue.TWO, CardSuit.SPADES),
                ResearchCard(CardValue.THREE, CardSuit.HEARTS),
                ResearchCard(CardValue.FOUR, CardSuit.DIAMONDS),
                ResearchCard(CardValue.FIVE, CardSuit.CLUBS)
            )
            return FacultyGame(listOf(active, Faculty("Ben"))).apply {
                listOf(CardValue.EIGHT, CardValue.NINE, CardValue.TEN).forEach {
                    drawStack.push(ResearchCard(it, CardSuit.CLUBS))
                }
                centralLiterature += ResearchCard(CardValue.ACE, CardSuit.HEARTS)
            }
        }

        fun actionButton(scene: FacultyGameScene): Button {
            val caption = scene.components.filterIsInstance<Label>().single {
                it.text == GameAction.ADVANCE_RESEARCH.caption
            }
            val centerX = caption.posX + caption.width / 2
            val centerY = caption.posY + caption.height / 2
            return scene.components.filterIsInstance<Button>().single {
                centerX >= it.posX && centerX <= it.posX + it.width &&
                    centerY >= it.posY && centerY <= it.posY + it.height
            }
        }

        fun handViews(scene: FacultyGameScene): List<GameCardView> = scene.components
            .filterIsInstance<Pane<*>>().filter { it.posX == 365.0 && it.posY == 794.0 }
            .flatMap { it.components.filterIsInstance<GameCardView>() }

        fun allComponents(components: List<ComponentView>): List<ComponentView> = components.flatMap {
            listOf(it) + if (it is Pane<*>) allComponents(it.components) else emptyList()
        }

        fun click(button: Button) {
            requireNotNull(button.onMouseClicked).invoke(
                MouseEvent(MouseButtonType.LEFT_BUTTON, button.posX, button.posY)
            )
        }
    }
}
