package gui

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import service.Refreshable
import service.RootService
import tools.aqua.bgw.animation.Animation
import tools.aqua.bgw.animation.MovementAnimation
import tools.aqua.bgw.animation.ParallelAnimation
import tools.aqua.bgw.animation.SequentialAnimation
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ImageVisual

/** Guards strategy presentation against rebuilding the table or reparenting popup cards into the hand. */
class StrategyRetainedRenderTest {

    /** Repeated strategy rounds reuse public roots, controls, hand survivors and the complete warmed sprite pool. */
    @Test
    fun bothPhasesAndRepeatedRoundsRetainTheTableAndReuseItsMovers() {
        val fixture = Fixture()
        val roots = fixture.scene.components.toList()

        assertEquals(
            13,
            spritePool(fixture.scene).count {
                imagePath(it)?.startsWith("images/card-faces/") == true
            },
        )

        repeat(2) { round ->
            val oldPoints = runOpeningPhase(fixture)
            runChoicePhase(fixture, round, oldPoints, roots)
        }
    }

    /**
     * Tests the opening phase of a strategy adjustment, including its animation and commit.
     */
    private fun runOpeningPhase(fixture: Fixture): Int {
        val roots = fixture.scene.components.toList()
        val hand = handPane(fixture.scene)
        val pool = spritePool(fixture.scene)
        val literature = literatureViews(fixture.scene)
        val audioButton = fixture.audioButton

        val oldHand = handCards(fixture.scene)
        val oldCards = fixture.active.handCards.toList()
        val oldPoints = fixture.active.actionPoints
        val oldDeckSize = fixture.game.drawStack.size
        val discarded = oldCards[1]

        click(actionButton(fixture.scene, GameAction.ADJUST_STRATEGY))
        click(oldHand[1])

        val opening = requireNotNull(fixture.scene.preparedStrategyAnimation)
        assertTrue(oldHand.all { it.opacity == 1.0 })
        assertEquals(-5.0, oldHand[1].posY)
        assertTrue(oldHand[1] in hand.components)
        assertRetainedRoots(roots, fixture.scene.components)
        assertSame(hand, handPane(fixture.scene))
        assertSameWidgets(pool, spritePool(fixture.scene))
        assertSameWidgets(literature, literatureViews(fixture.scene))
        assertSame(audioButton, fixture.audioButton)
        assertEquals(1, fixture.audioFactoryCalls)
        assertTrue(movements(opening).all {
            it.componentView is Label && it.componentView in pool
        })
        assertEquals(oldPoints, fixture.active.actionPoints)
        assertEquals(oldDeckSize - 2, fixture.game.drawStack.size)
        assertEquals(oldCards.filter { it !== discarded }, fixture.active.handCards)
        assertSame(discarded, fixture.game.discardStack.peek())

        val openingCommit = snapshot(fixture)
        val openingSounds = fixture.sounds.toList()

        finish(opening)
        finish(opening)

        assertEquals(openingCommit, snapshot(fixture))
        assertEquals(openingSounds, fixture.sounds)
        assertSameWidgets(
            oldHand.filterIndexed { index, _ -> index != 1 },
            handCards(fixture.scene),
        )
        assertRetainedRoots(roots, fixture.scene.components)
        assertSameWidgets(pool, spritePool(fixture.scene))

        return oldPoints
    }

    /**
     * Tests choosing a strategy card, including its animation and final retained table state.
     */
    private fun runChoicePhase(
        fixture: Fixture,
        round: Int,
        oldPoints: Int,
        roots: List<ComponentView>) {
        val hand = handPane(fixture.scene)
        val pool = spritePool(fixture.scene)
        val literature = literatureViews(fixture.scene)
        val audioButton = fixture.audioButton
        val originalInventory = inventory(fixture)

        val survivingHand = handCards(fixture.scene)
        val choices = choiceCards(fixture.scene)
        val chosenIndex = round % 2
        val offeredEntities = fixture.root.playerActionService.strategyChoices
        val kept = offeredEntities[chosenIndex]
        val rejected = offeredEntities[1 - chosenIndex]

        click(choices[chosenIndex])

        val arrival = requireNotNull(fixture.scene.preparedStrategyAnimation)
        assertTrue(survivingHand.all { it.opacity == 1.0 })
        assertTrue(choices.all { it.opacity == 1.0 })
        assertEquals(327.0, choices[chosenIndex].posY)
        assertRetainedRoots(roots, fixture.scene.components)
        assertSame(hand, handPane(fixture.scene))
        assertSameWidgets(pool, spritePool(fixture.scene))
        assertTrue(movements(arrival).all {
            it.componentView is Label && it.componentView in pool
        })
        assertSame(kept, fixture.active.handCards.last())
        assertSame(rejected, fixture.game.discardStack.peek())
        assertEquals(oldPoints - 1, fixture.active.actionPoints)
        assertEquals(round + 1, fixture.game.log.size)
        assertEquals((round + 1) * 2, fixture.refreshes)

        val arrivalCommit = snapshot(fixture)
        val arrivalSounds = fixture.sounds.toList()

        finish(arrival)
        finish(arrival)

        assertEquals(arrivalCommit, snapshot(fixture))
        assertEquals(arrivalSounds, fixture.sounds)
        assertNull(fixture.scene.preparedStrategyAnimation)
        assertSameWidgets(roots, fixture.scene.components)
        assertSameWidgets(pool, spritePool(fixture.scene))
        assertSameWidgets(literature, literatureViews(fixture.scene))
        assertSameWidgets(survivingHand, handCards(fixture.scene).dropLast(1))
        assertFalse(handCards(fixture.scene).last() in choices)
        assertEquals(
            fixture.active.handCards.map(::face),
            handCards(fixture.scene).map { it.card },
        )
        assertSame(audioButton, fixture.audioButton)
        assertEquals(1, fixture.audioFactoryCalls)
        assertEquals(
            (round + 1) * 2,
            fixture.sounds.count { it == SoundEffect.CARD_MOVE },
        )
        assertEquals(originalInventory.size, inventory(fixture).size)
        assertEquals(originalInventory.toSet(), inventory(fixture).toSet())
    }

    /** A chosen card is a real hand widget with the hand's resting baseline and its own rebound target index. */
    @Test
    fun theKeptCardCanBeSelectedForResearchWithoutJumpingBackToThePopupBaseline() {
        val fixture = Fixture()
        val oldHand = handCards(fixture.scene)
        click(actionButton(fixture.scene, GameAction.ADJUST_STRATEGY))
        click(oldHand[1])
        assertTrue(oldHand.all { it.opacity == 1.0 })
        assertEquals(-5.0, oldHand[1].posY)
        finish(requireNotNull(fixture.scene.preparedStrategyAnimation))
        val choices = choiceCards(fixture.scene)
        val kept = fixture.root.playerActionService.strategyChoices.first()
        click(choices.first())
        assertTrue(choices.all { it.opacity == 1.0 })
        assertEquals(327.0, choices.first().posY)
        finish(requireNotNull(fixture.scene.preparedStrategyAnimation))
        val hand = handPane(fixture.scene)
        val arrived = handCards(fixture.scene).last()
        assertFalse(arrived in choices)
        assertSame(hand, arrived.parent)
        assertEquals(3.0, arrived.posY)
        assertEquals(face(kept), arrived.card)
        val restingX = hand.posX + arrived.posX

        click(actionButton(fixture.scene, GameAction.ADVANCE_RESEARCH))
        click(arrived)

        val research = requireNotNull(fixture.scene.preparedResearchAnimation)
        val flight = movements(research).single { imagePath(it.componentView) == imagePath(kept) }
        assertEquals(restingX, flight.fromX)
        assertEquals(789.0, flight.fromY)
        assertSame(kept, fixture.active.researchActivity.getValue(kept.suit).peek())
        assertEquals(0, fixture.active.actionPoints)
        assertEquals(2, fixture.game.log.size)
        val committed = snapshot(fixture)
        finish(research)
        assertEquals(committed, snapshot(fixture))
    }

    /** Full hands and the final deck card still use actual choice handlers and the same thirteen mover identities. */
    @Test
    fun maximumHandsAndOneOrTwoChoicesKeepCorrectOriginsAndServiceEffects() {
        for (drawCount in 1..2) {
            val fixture = Fixture(handCount = 6, drawCount = drawCount)
            val roots = fixture.scene.components.toList()
            val pool = spritePool(fixture.scene)
            val discarded = fixture.active.handCards.first()
            val oldDiscardSize = fixture.game.discardStack.size
            val oldHand = handCards(fixture.scene)
            click(actionButton(fixture.scene, GameAction.ADJUST_STRATEGY))
            click(oldHand.first())
            val opening = requireNotNull(fixture.scene.preparedStrategyAnimation)
            assertTrue(oldHand.all { it.opacity == 1.0 })
            assertEquals(-5.0, oldHand.first().posY)
            val discardFlight = movements(opening).single { imagePath(it.componentView) == imagePath(discarded) }
            assertEquals(789.0, discardFlight.fromY)
            assertEquals(771.0, discardFlight.toX)
            assertEquals(459.0, discardFlight.toY)
            assertEquals(drawCount, movements(opening).count { it.toY == 335.0 })
            assertSameWidgets(pool, spritePool(fixture.scene))
            finish(opening)
            val choices = choiceCards(fixture.scene)
            assertEquals(drawCount, choices.size)
            val chosenIndex = drawCount - 1
            val kept = fixture.root.playerActionService.strategyChoices[chosenIndex]

            click(choices[chosenIndex])

            val arrival = requireNotNull(fixture.scene.preparedStrategyAnimation)
            assertTrue(choices.all { it.opacity == 1.0 })
            assertEquals(327.0, choices[chosenIndex].posY)
            val selectedFlight = movements(arrival).single { imagePath(it.componentView) == imagePath(kept) }
            assertEquals(327.0, selectedFlight.fromY)
            assertEquals(797.0, selectedFlight.toY)
            assertTrue(movements(arrival).all { it.componentView in pool })
            assertEquals(6, fixture.active.handCards.size)
            assertSame(kept, fixture.active.handCards.last())
            assertEquals(oldDiscardSize + drawCount, fixture.game.discardStack.size)
            assertEquals(0, fixture.game.drawStack.size)
            assertEquals(1, fixture.active.actionPoints)
            assertEquals(1, fixture.game.log.size)
            assertEquals(2, fixture.refreshes)
            val committed = snapshot(fixture)

            finish(arrival)

            assertEquals(committed, snapshot(fixture))
            assertSameWidgets(roots, fixture.scene.components)
            assertSameWidgets(pool, spritePool(fixture.scene))
            assertTrue(choiceCards(fixture.scene).isEmpty())
            assertTrue(handCards(fixture.scene).all { it.posY == 3.0 && it.opacity == 1.0 })
            assertFalse(handCards(fixture.scene).last() in choices)
            assertEquals(2, fixture.sounds.count { it == SoundEffect.CARD_MOVE })
        }
    }

    private class Fixture(handCount: Int = 4, drawCount: Int = 6) {
        val root = RootService()
        val game = FacultyGame(listOf(Faculty("Ada"), Faculty("Ben"))).apply {
            faculties.forEach { it.actionPoints = 2 }
            repeat(handCount) { faculties[0].handCards += ResearchCard(CardValue.entries[it], CardSuit.SPADES) }
            faculties[1].handCards += ResearchCard(CardValue.ACE, CardSuit.DIAMONDS)
            repeat(drawCount) { drawStack.push(ResearchCard(CardValue.entries[it + 6], CardSuit.HEARTS)) }
            repeat(6) { centralLiterature += ResearchCard(CardValue.entries[it], CardSuit.CLUBS) }
        }
        val active = game.faculties[0]
        val scene = FacultyGameScene()
        val controller = GameSceneController(root, scene)
        val sounds = mutableListOf<SoundEffect>()
        lateinit var audioButton: Button
        var audioFactoryCalls = 0
        var refreshes = 0

        init {
            root.currentGame = game
            scene.soundFeedback = { sounds += it }
            scene.onEndTurn = root.gameService::endTurn
            scene.audioControlFactory = {
                audioFactoryCalls++
                Button(posX = 1368, posY = 844, width = 48, height = 44, text = "Audio probe")
                    .also { audioButton = it }
            }
            controller.refreshAfterAction()
            scene.warmUpDrawAnimation()
            scene.preparedDrawWarmup?.let(::finish)
            root.addRefreshable(object : Refreshable {
                override fun refreshAfterAction() { refreshes++ }
            })
            assertTrue(sounds.isEmpty())
        }
    }

    private data class Snapshot(
        val hands: List<List<ResearchCard>>,
        val points: List<Int>,
        val scores: List<Int>,
        val research: List<Map<CardSuit, List<ResearchCard>>>,
        val publications: List<List<List<ResearchCard>>>,
        val literature: List<ResearchCard>,
        val deck: List<ResearchCard>,
        val discard: List<ResearchCard>,
        val choices: List<ResearchCard>,
        val turn: Int,
        val endgame: Int,
        val log: List<String>
    )

    private companion object {
        fun click(button: Button) {
            requireNotNull(button.onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
        }

        fun click(card: GameCardView) {
            requireNotNull(card.components.last().onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
        }

        fun finish(animation: SequentialAnimation) {
            requireNotNull(animation.onFinished).invoke(AnimationFinishedEvent())
        }

        fun movements(animation: Animation): List<MovementAnimation<*>> = when (animation) {
            is MovementAnimation<*> -> listOf(animation)
            is SequentialAnimation -> animation.animations.flatMap(::movements)
            is ParallelAnimation -> animation.animations.flatMap(::movements)
            else -> emptyList()
        }

        fun handPane(scene: FacultyGameScene): Pane<*> = scene.components.filterIsInstance<Pane<*>>()
            .single { it.posY == 794.0 }
        fun handCards(scene: FacultyGameScene): List<GameCardView> = handPane(scene).components
            .filterIsInstance<GameCardView>()
        fun spritePool(scene: FacultyGameScene): List<ComponentView> = (scene.components.first() as Pane<*>)
            .components.toList()
        fun literatureViews(scene: FacultyGameScene): List<GameCardView> = scene.components
            .filterIsInstance<GameCardView>().filter { it.posY == 293.0 }.sortedBy { it.posX }
        fun choiceCards(scene: FacultyGameScene): List<GameCardView> = scene.components
            .filterIsInstance<GameCardView>().filter { it.posY in 327.0..335.0 }.sortedBy { it.posX }
        fun imagePath(view: ComponentView): String? = (view.visual as? ImageVisual)?.path
        fun imagePath(card: ResearchCard): String =
            "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"
        fun face(card: ResearchCard) = CardFaceState(card.suit, card.value)

        fun actionButton(scene: FacultyGameScene, action: GameAction): Button {
            val label = scene.components.filterIsInstance<Label>().single { it.text == action.caption }
            val x = label.posX + label.width / 2
            val y = label.posY + label.height / 2
            return scene.components.filterIsInstance<Button>().single { button ->
                x in button.posX..button.posX + button.width && y in button.posY..button.posY + button.height
            }
        }

        fun assertRetainedRoots(expected: List<ComponentView>, actual: List<ComponentView>) {
            assertSameWidgets(expected, actual.filter { view -> expected.any { it === view } })
        }

        fun assertSameWidgets(expected: List<ComponentView>, actual: List<ComponentView>) {
            assertEquals(expected.size, actual.size)
            expected.indices.forEach { assertSame(expected[it], actual[it]) }
        }

        fun inventory(fixture: Fixture): List<ResearchCard> = fixture.game.faculties.flatMap { faculty ->
            faculty.handCards + faculty.researchActivity.values.flatMap { it.peekAll() } +
                faculty.publications.flatten()
        } + fixture.game.centralLiterature + fixture.game.drawStack.peekAll() + fixture.game.discardStack.peekAll() +
            fixture.root.playerActionService.strategyChoices

        fun snapshot(fixture: Fixture) = Snapshot(
            hands = fixture.game.faculties.map { it.handCards.toList() },
            points = fixture.game.faculties.map { it.actionPoints },
            scores = fixture.game.faculties.map { it.researchPoints },
            research = fixture.game.faculties.map { faculty ->
                faculty.researchActivity.mapValues { it.value.peekAll() }
            },
            publications = fixture.game.faculties.map { faculty -> faculty.publications.map { it.toList() } },
            literature = fixture.game.centralLiterature.toList(),
            deck = fixture.game.drawStack.peekAll(),
            discard = fixture.game.discardStack.peekAll(),
            choices = fixture.root.playerActionService.strategyChoices,
            turn = fixture.game.facultyAtTurn,
            endgame = fixture.game.endgameTurnsLeft,
            log = fixture.game.log.toList()
        )
    }
}
