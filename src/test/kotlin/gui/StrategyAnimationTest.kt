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
import service.Refreshable
import service.RootService
import tools.aqua.bgw.animation.Animation
import tools.aqua.bgw.animation.FadeAnimation
import tools.aqua.bgw.animation.MovementAnimation
import tools.aqua.bgw.animation.ParallelAnimation
import tools.aqua.bgw.animation.SequentialAnimation
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ImageVisual

/** Exercises strategy presentation through the same controls used by a player. */
class StrategyAnimationTest {

    /** Opening commits the discard and draw once, while its choices stay locked until arrival. */
    @Test
    fun choosingAHandCardOpensAnAnimatedChoiceWithoutSpendingThePointYet() {
        val fixture = fixture()
        val discarded = fixture.active.handCards[1]
        val originalHand = fixture.active.handCards.toList()
        val originalDeck = fixture.game.drawStack.peekAll().toList()

        val animation = openChoice(fixture, handIndex = 1)

        assertEquals(originalHand.filter { it !== discarded }, fixture.active.handCards)
        assertSame(discarded, fixture.game.discardStack.peekOrNull())
        assertEquals(originalDeck.take(2), fixture.root.playerActionService.strategyChoices)
        assertEquals(originalDeck.drop(2), fixture.game.drawStack.peekAll())
        assertEquals(2, fixture.active.actionPoints)
        assertEquals(0, fixture.game.log.size)
        assertEquals(1, fixture.refreshes)
        assertFalse(fixture.root.gameService.canEndTurn())
        val offered = choiceCards(fixture)
        assertEquals(2, offered.size)
        assertTrue(offered.all { it.isDisabled })
        val committed = snapshot(fixture)

        offered.forEach(::click)
        click(actionButton(fixture.scene))

        assertEquals(committed, snapshot(fixture))
        assertSame(animation, fixture.scene.preparedStrategyAnimation)
        val flights = movements(animation)
        assertEquals(1, flights.count { it.fromY in 789.0..797.0 && it.toX == 771.0 && it.toY == 459.0 })
        assertEquals(2, flights.count { it.toY == 335.0 })
        assertTrue(flights.all { it.componentView is Label })
        assertTrue(animations(animation).filterIsInstance<FadeAnimation<*>>().any {
            it.fromOpacity == 0.0 && it.toOpacity == 1.0 && it.duration > 0
        })

        finish(animation)

        assertNull(fixture.scene.preparedStrategyAnimation)
        assertEquals(committed, snapshot(fixture))
        assertTrue(choiceCards(fixture).all { !it.isDisabled && it.isVisible && it.opacity == 1.0 })
        assertEquals(1, fixture.refreshes)
    }

    /** Either offered card can fly to a full hand; the other flies to discard and AP/log update once. */
    @Test
    fun eitherChoiceAnimatesToTheCorrectDestinationAndCannotBeChosenTwice() {
        for (keepIndex in 0..1) {
            val fixture = fixture(handCount = 6)
            val opening = openChoice(fixture)
            finish(opening)
            val choices = fixture.root.playerActionService.strategyChoices
            val offered = choiceCards(fixture)
            val kept = choices[keepIndex]
            val rejected = choices[1 - keepIndex]

            click(offered[keepIndex])

            val arrival = requireNotNull(fixture.scene.preparedStrategyAnimation)
            assertNotSame(opening, arrival)
            assertEquals(6, fixture.active.handCards.size)
            assertSame(kept, fixture.active.handCards.last())
            assertSame(rejected, fixture.game.discardStack.peekOrNull())
            assertTrue(fixture.root.playerActionService.strategyChoices.isEmpty())
            assertEquals(1, fixture.active.actionPoints)
            assertEquals(1, fixture.game.log.size)
            assertEquals(2, fixture.refreshes)
            val flights = movements(arrival).filter { it.fromY in 327.0..335.0 }
            assertEquals(2, flights.size)
            val toHand = flights.single { it.toY == 797.0 }
            val toDiscard = flights.single { it.toX == 771.0 && it.toY == 459.0 }
            assertEquals(artwork(kept), (toHand.componentView.visual as ImageVisual).path)
            assertEquals(artwork(rejected), (toDiscard.componentView.visual as ImageVisual).path)
            val committed = snapshot(fixture)

            offered.forEach(::click)
            finish(opening)

            assertEquals(committed, snapshot(fixture))
            assertSame(arrival, fixture.scene.preparedStrategyAnimation)

            finish(arrival)
            finish(arrival)

            assertNull(fixture.scene.preparedStrategyAnimation)
            assertEquals(committed, snapshot(fixture))
            assertEquals(fixture.active.handCards.map(::face), handCards(fixture.scene).map { it.card })
            assertTrue(handCards(fixture.scene).all { it.opacity == 1.0 })
            assertEquals(2, fixture.refreshes)
        }
    }

    /** Drawing the last card offers only that card and never fabricates a second discard flight. */
    @Test
    fun theFinalDeckCardCanBeKeptWithOnePointAndNoRejectedCard() {
        val fixture = fixture(drawCount = 1, actionPoints = 1)
        val drawn = requireNotNull(fixture.game.drawStack.peekOrNull())
        val discarded = fixture.active.handCards.first()
        val opening = openChoice(fixture)
        assertEquals(1, movements(opening).count { it.toY == 335.0 })
        finish(opening)
        assertEquals(1, choiceCards(fixture).size)

        click(choiceCards(fixture).single())

        val arrival = requireNotNull(fixture.scene.preparedStrategyAnimation)
        val flights = movements(arrival).filter { it.fromY in 327.0..335.0 }
        assertEquals(1, flights.size)
        assertEquals(797.0, flights.single().toY)
        assertSame(drawn, fixture.active.handCards.last())
        assertEquals(listOf(discarded), fixture.game.discardStack.peekAll())
        assertTrue(fixture.game.drawStack.isEmpty())
        assertEquals(0, fixture.active.actionPoints)
        assertEquals(1, fixture.game.log.size)
        assertTrue(fixture.scene.components.filterIsInstance<Button>().single { it.text == "Weiter" }.isDisabled)
        val committed = snapshot(fixture)

        finish(arrival)

        assertEquals(committed, snapshot(fixture))
        assertTrue(fixture.root.gameService.canEndTurn())
        assertTrue(fixture.scene.components.filterIsInstance<Button>().any {
            it.text == "Weiter" && !it.isDisabled
        })
    }

    /** An action rejected after the selection screen was rendered must not begin a timeline. */
    @Test
    fun aServiceRejectionKeepsTheCardsAndDoesNotAnimate() {
        val fixture = fixture()
        click(actionButton(fixture.scene))
        fixture.active.actionPoints = 0
        val before = snapshot(fixture)

        click(handCards(fixture.scene).first())

        assertNull(fixture.scene.preparedStrategyAnimation)
        assertEquals(before, snapshot(fixture))
        assertEquals(0, fixture.refreshes)
        assertTrue(fixture.scene.components.filterIsInstance<Label>().any {
            it.text == "Nicht genug Aktionspunkte."
        })
    }

    /** Refreshes created outside the GUI do not impersonate a player's strategy click. */
    @Test
    fun externalServiceChangesAndUnchangedRefreshesRemainImmediate() {
        val fixture = fixture()
        val before = snapshot(fixture)
        fixture.scene.onTargetSelected = { _, _ -> fixture.controller.refreshAfterAction() }
        click(actionButton(fixture.scene))
        click(handCards(fixture.scene).first())
        assertNull(fixture.scene.preparedStrategyAnimation)
        assertEquals(before, snapshot(fixture))

        fixture.root.playerActionService.startAdjustStrategy(fixture.active.handCards.first())

        assertNull(fixture.scene.preparedStrategyAnimation)
        assertEquals(2, choiceCards(fixture).size)
        assertTrue(choiceCards(fixture).all { !it.isDisabled })
    }

    /** A cancelled opening or arrival cannot reveal private cards after a handover render. */
    @Test
    fun staleCompletionsCannotReplaceTheHandoverOrChangeTheGame() {
        for (finishing in listOf(false, true)) {
            val fixture = fixture()
            val opening = openChoice(fixture)
            val cancelled = if (finishing) {
                finish(opening)
                click(choiceCards(fixture).first())
                requireNotNull(fixture.scene.preparedStrategyAnimation)
            } else {
                opening
            }
            fixture.scene.renderHandover(requireNotNull(fixture.controller.tableState(false)))
            val hiddenRoots = fixture.scene.components.toList()
            val before = snapshot(fixture)
            assertNull(fixture.scene.preparedStrategyAnimation)
            assertTrue(handCards(fixture.scene).isEmpty())

            finish(cancelled)

            assertNull(fixture.scene.preparedStrategyAnimation)
            assertEquals(before, snapshot(fixture))
            assertEquals(hiddenRoots.size, fixture.scene.components.size)
            hiddenRoots.forEachIndexed { index, component -> assertSame(component, fixture.scene.components[index]) }
            assertTrue(handCards(fixture.scene).isEmpty())
        }
    }

    private fun fixture(handCount: Int = 3, drawCount: Int = 3, actionPoints: Int = 2): Fixture {
        val active = Faculty("Ada").apply {
            this.actionPoints = actionPoints
            repeat(handCount) { handCards += ResearchCard(CardValue.entries[it], CardSuit.SPADES) }
        }
        val game = FacultyGame(listOf(active, Faculty("Ben")))
        repeat(drawCount) { game.drawStack.push(ResearchCard(CardValue.entries[it], CardSuit.HEARTS)) }
        val root = RootService().apply { currentGame = game }
        val scene = FacultyGameScene().apply { onEndTurn = root.gameService::endTurn }
        val controller = GameSceneController(root, scene)
        val fixture = Fixture(root, game, active, scene, controller)
        root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() {
                fixture.refreshes++
            }
        })
        controller.refreshAfterAction()
        return fixture
    }

    private fun openChoice(fixture: Fixture, handIndex: Int = 0): SequentialAnimation {
        click(actionButton(fixture.scene))
        click(handCards(fixture.scene)[handIndex])
        return requireNotNull(fixture.scene.preparedStrategyAnimation)
    }

    private fun click(button: Button) {
        requireNotNull(button.onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
    }

    private fun click(card: GameCardView) {
        val hitbox = card.components.last()
        requireNotNull(hitbox.onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
    }

    private fun finish(animation: SequentialAnimation) {
        requireNotNull(animation.onFinished).invoke(AnimationFinishedEvent())
    }

    private fun handCards(scene: FacultyGameScene): List<GameCardView> =
        scene.components.filterIsInstance<Pane<*>>().single { it.posY == 794.0 }
            .components.filterIsInstance<GameCardView>()

    private fun choiceCards(fixture: Fixture): List<GameCardView> =
        fixture.scene.components.filterIsInstance<GameCardView>().filter { it.posY == 335.0 }.sortedBy { it.posX }

    private fun actionButton(scene: FacultyGameScene): Button {
        val caption = scene.components
            .filterIsInstance<Label>()
            .single { it.text == GameAction.ADJUST_STRATEGY.caption }
        val centerX = caption.posX + caption.width / 2
        val centerY = caption.posY + caption.height / 2
        return scene.components.filterIsInstance<Button>().single { button ->
            centerX > button.posX && centerX < button.posX + button.width &&
                centerY > button.posY && centerY < button.posY + button.height
        }
    }

    private fun movements(animation: Animation): List<MovementAnimation<*>> =
        animations(animation).filterIsInstance<MovementAnimation<*>>()

    private fun animations(animation: Animation): List<Animation> = listOf(animation) + when (animation) {
        is SequentialAnimation -> animation.animations.flatMap(::animations)
        is ParallelAnimation -> animation.animations.flatMap(::animations)
        else -> emptyList()
    }

    private fun artwork(card: ResearchCard) =
        "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"

    private fun face(card: ResearchCard) = CardFaceState(card.suit, card.value)

    private fun snapshot(fixture: Fixture) = Snapshot(
        hands = fixture.game.faculties.map { it.handCards.toList() },
        points = fixture.game.faculties.map { it.actionPoints },
        deck = fixture.game.drawStack.peekAll().toList(),
        discard = fixture.game.discardStack.peekAll().toList(),
        choices = fixture.root.playerActionService.strategyChoices,
        turn = fixture.game.facultyAtTurn,
        endgame = fixture.game.endgameTurnsLeft,
        log = fixture.game.log.toList()
    )

    private data class Fixture(
        val root: RootService,
        val game: FacultyGame,
        val active: Faculty,
        val scene: FacultyGameScene,
        val controller: GameSceneController,
        var refreshes: Int = 0
    )

    private data class Snapshot(
        val hands: List<List<ResearchCard>>,
        val points: List<Int>,
        val deck: List<ResearchCard>,
        val discard: List<ResearchCard>,
        val choices: List<ResearchCard>,
        val turn: Int,
        val endgame: Int,
        val log: List<String>
    )
}
