package gui

import entity.CardSuit
import entity.FacultyGame
import entity.ResearchCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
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

/**
 * Verifies native research timelines and their handover to stable table widgets.
 *
 * Completion events are delivered explicitly without sleeping or opening a
 * window. These checks cover routing, component identities and cancellation;
 * perceived frame rate remains part of the native Windows preview check.
 */
class ResearchAnimationTest {

    /** The first accepted move uses warmed leaf artwork and keeps the static table mounted. */
    @Test
    fun acceptedResearchMovesFacesWithoutRebuildingTheTable() {
        val fixture = Fixture()
        fixture.warmUp()
        val roots = fixture.scene.components.toList()
        val pool = fixture.spritePool()
        val originalHand = fixture.handViews()
        val selected = fixture.active.handCards.first()
        val drawn = fixture.game.drawStack.peek()

        fixture.play(0)

        val animation = assertNotNull(fixture.scene.preparedResearchAnimation)
        val movement = movements(animation)
        assertTrue(movement.isNotEmpty())
        assertTrue(animation.duration in 1..300)
        assertSameWidgets(roots, fixture.scene.components)
        assertSameWidgets(pool, fixture.spritePool())
        movement.forEach {
            assertTrue(it.componentView is Label)
            assertTrue(it.persist)
            assertTrue(it.componentView in pool)
        }
        val handFlight = movement.single { imagePath(it.componentView) == imagePath(selected) }
        assertTrue(handFlight.fromY in 789.0..797.0)
        assertTrue(handFlight.toY < handFlight.fromY)
        val drawFlight = movement.single { imagePath(it.componentView) == imagePath(drawn) }
        assertEquals(658.0, drawFlight.fromX)
        assertEquals(459.0, drawFlight.fromY)
        assertEquals(378.0 + 3 * 77, drawFlight.toX)
        assertEquals(293.0, drawFlight.toY)
        assertEquals(1, fixture.refreshes)
        val committed = modelContents(fixture.game)

        finish(animation)

        assertNull(fixture.scene.preparedResearchAnimation)
        assertSameWidgets(roots, fixture.scene.components)
        assertSameWidgets(pool, fixture.spritePool())
        assertEquals(originalHand.drop(1), fixture.handViews())
        assertTrue(fixture.handViews().all { it.posY + handPane(fixture.scene).posY == 797.0 })
        assertTrue(fixture.labels().contains("Aktionspunkte: 1 / 2"))
        assertTrue(fixture.labels().contains("Handkarten von Ruaya (3/6)"))
        assertEquals(committed, modelContents(fixture.game))
        assertEquals(1, fixture.refreshes)
        finish(animation)
        assertEquals(committed, modelContents(fixture.game))
    }

    /** Removed hand positions are rebound and the next action reuses the same animation pool. */
    @Test
    fun removingAMiddleCardRetainsSurvivorsAndRebindsTheirTargets() {
        val fixture = Fixture()
        fixture.warmUp()
        val pool = fixture.spritePool()
        val initialViews = fixture.handViews()
        val originalCards = fixture.active.handCards.toList()

        fixture.play(1)
        finish(assertNotNull(fixture.scene.preparedResearchAnimation))

        assertEquals(listOf(initialViews[0], initialViews[2], initialViews[3]), fixture.handViews())
        assertSame(originalCards[1], fixture.active.researchActivity.getValue(CardSuit.HEARTS).peek())
        fixture.play(1)
        val second = assertNotNull(fixture.scene.preparedResearchAnimation)
        assertTrue(movements(second).all { it.componentView in pool })
        finish(second)

        assertSame(originalCards[2], fixture.active.researchActivity.getValue(CardSuit.DIAMONDS).peek())
        assertEquals(listOf(initialViews[0], initialViews[3]), fixture.handViews())
        assertSameWidgets(pool, fixture.spritePool())
        assertEquals(0, fixture.active.actionPoints)
        assertEquals(2, fixture.refreshes)
        assertTrue(fixture.button().isDisabled)
    }

    /** A full literature row shifts left while its oldest face travels to the discard pile. */
    @Test
    fun fullLiteratureAnimatesOverflowAndCommitsWithoutLosingCards() {
        val fixture = Fixture(caseIndex = 2)
        fixture.warmUp()
        val roots = fixture.scene.components.toList()
        val oldLiterature = fixture.game.centralLiterature.toList()
        val oldViews = literatureViews(fixture.scene)
        val drawn = fixture.game.drawStack.peek()

        fixture.play(0)

        val animation = assertNotNull(fixture.scene.preparedResearchAnimation)
        val movement = movements(animation)
        val overflow = movement.single { imagePath(it.componentView) == imagePath(oldLiterature.first()) }
        assertEquals(378.0, overflow.fromX)
        assertEquals(293.0, overflow.fromY)
        assertEquals(771.0, overflow.toX)
        assertEquals(459.0, overflow.toY)
        val draw = movement.single { imagePath(it.componentView) == imagePath(drawn) }
        assertEquals(378.0 + 5 * 77, draw.toX)
        assertEquals(293.0, draw.toY)
        assertSame(oldLiterature.first(), fixture.game.discardStack.peek())
        val committed = modelContents(fixture.game)

        finish(animation)

        assertSameWidgets(roots, fixture.scene.components)
        assertEquals(oldLiterature.drop(1) + drawn, fixture.game.centralLiterature)
        assertEquals(6, literatureViews(fixture.scene).size)
        assertTrue(oldViews.all { it in literatureViews(fixture.scene) })
        assertEquals(fixture.game.centralLiterature.map(::face), literatureViews(fixture.scene).map { it.card })
        assertTrue(fixture.labels().contains("Aktionspunkte: 0 / 2"))
        assertEquals(committed, modelContents(fixture.game))
        assertEquals(52, allCards(fixture.game).size)
        assertEquals(52, allCards(fixture.game).toSet().size)
    }

    /** No synthetic draw or literature movement is presented when the authoritative deck is empty. */
    @Test
    fun emptyDeckMovesOnlyTheHandAndKeepsTheLiteratureAndDiscard() {
        val fixture = Fixture(caseIndex = 3)
        fixture.warmUp()
        val literature = fixture.game.centralLiterature.toList()
        val discarded = fixture.game.discardStack.peekAll()
        val literatureWidgets = literatureViews(fixture.scene)

        fixture.play(0)
        val animation = assertNotNull(fixture.scene.preparedResearchAnimation)

        assertTrue(movements(animation).none { it.fromX == 658.0 && it.fromY == 459.0 })
        assertTrue(movements(animation).none { it.fromY == 293.0 })
        finish(animation)

        assertEquals(literature, fixture.game.centralLiterature)
        assertEquals(discarded, fixture.game.discardStack.peekAll())
        assertEquals(literatureWidgets, literatureViews(fixture.scene))
        assertEquals(3, fixture.active.handCards.size)
        assertEquals(1, fixture.active.actionPoints)
    }

    /** While an accepted action is in flight another click cannot submit another action. */
    @Test
    fun movingCardsLockInputUntilTheCurrentAnimationFinishes() {
        val fixture = Fixture()
        fixture.warmUp()
        val originalViews = fixture.handViews()
        fixture.play(0)
        val first = assertNotNull(fixture.scene.preparedResearchAnimation)
        val committed = modelContents(fixture.game)

        assertTrue(fixture.button().isDisabled)
        click(fixture.button())
        originalViews.forEach { it.onCardClicked?.invoke(it.card) }

        assertSame(first, fixture.scene.preparedResearchAnimation)
        assertEquals(committed, modelContents(fixture.game))
        assertEquals(1, fixture.refreshes)
        finish(first)
        assertFalse(fixture.button().isDisabled)
        assertEquals(committed, modelContents(fixture.game))
    }

    /** A newer turn invalidates a retained completion event from the old player's flight. */
    @Test
    fun aNewSnapshotCannotBeOverwrittenByAStaleCompletion() {
        val fixture = Fixture()
        fixture.warmUp()
        fixture.play(0)
        val old = assertNotNull(fixture.scene.preparedResearchAnimation)

        fixture.game.facultyAtTurn = 1
        fixture.controller.refreshAfterAction()
        val newRoots = fixture.scene.components.toList()
        val state = modelContents(fixture.game)
        val labels = fixture.labels()

        assertNull(fixture.scene.preparedResearchAnimation)
        finish(old)

        assertSameWidgets(newRoots, fixture.scene.components)
        assertEquals(labels, fixture.labels())
        assertTrue(fixture.labels().contains("Handkarten von Ibrahim (4/6)"))
        assertEquals(state, modelContents(fixture.game))
    }

    /** Warmup initializes invisible leaf movements once without drawing or spending AP. */
    @Test
    fun invisibleWarmupPreparesTheFirstFlightWithoutChangingTheGame() {
        val fixture = Fixture()
        val initial = modelContents(fixture.game)
        fixture.scene.warmUpDrawAnimation()
        val warmup = assertNotNull(fixture.scene.preparedDrawWarmup)
        val pool = fixture.spritePool()

        assertTrue(pool.size >= 13)
        movements(warmup).forEach {
            assertTrue(it.componentView is Label)
            assertEquals(0.0, it.componentView.opacity)
            assertEquals(it.fromX, it.toX)
            assertEquals(it.fromY, it.toY)
        }
        assertTrue(fixture.button().isDisabled)
        click(fixture.button())
        fixture.handViews().forEach { it.onCardClicked?.invoke(it.card) }
        fixture.scene.warmUpDrawAnimation()
        assertSame(warmup, fixture.scene.preparedDrawWarmup)
        assertEquals(initial, modelContents(fixture.game))
        assertEquals(0, fixture.refreshes)

        finish(warmup)
        assertNull(fixture.scene.preparedDrawWarmup)
        assertFalse(fixture.button().isDisabled)
        fixture.scene.warmUpDrawAnimation()
        assertNull(fixture.scene.preparedDrawWarmup)
        assertSameWidgets(pool, fixture.spritePool())
        assertEquals(initial, modelContents(fixture.game))
        assertEquals(0, fixture.refreshes)
    }

    /** The active player's stable seat, rather than the shared hand area, chooses the destination. */
    @Test
    fun theFlightTargetsTheCorrectPileForANonBottomActivePlayer() {
        val fixture = Fixture(activeIndex = 2)
        fixture.warmUp()
        val selected = fixture.active.handCards.first()
        fixture.play(0)
        val flight = movements(assertNotNull(fixture.scene.preparedResearchAnimation))
            .single { imagePath(it.componentView) == imagePath(selected) }
        val suitIndex = listOf(CardSuit.SPADES, CardSuit.HEARTS, CardSuit.DIAMONDS, CardSuit.CLUBS)
            .indexOf(selected.suit)
        val pileX = 412.0 + suitIndex * 77
        val pileY = 143.0

        assertTrue(flight.toX + flight.componentView.width / 2 in pileX..pileX + 64)
        assertTrue(flight.toY + flight.componentView.height / 2 in pileY..pileY + 72)
    }

    /** A service refresh without a corresponding GUI selection uses the ordinary snapshot render. */
    @Test
    fun aProgrammaticResearchRefreshDoesNotInventACardFlight() {
        val fixture = Fixture()
        val card = fixture.active.handCards.first()

        fixture.root.playerActionService.advanceResearch(card)

        assertNull(fixture.scene.preparedResearchAnimation)
        assertTrue(fixture.labels().contains("Aktionspunkte: 1 / 2"))
        assertEquals(3, fixture.handViews().size)
        assertEquals(1, fixture.refreshes)
    }

    /** The existing idea presentation makes a research-hidden sprite layer visible again. */
    @Test
    fun anIdeaDrawAfterResearchRevealsItsMoversWithoutOldResearchGhosts() {
        val root = RootService()
        val game = researchPreviewGame()
        root.currentGame = game
        val scene = FacultyGameScene()
        var displayed: GameTableState? = null
        val controller = GameSceneController(root, scene) { state ->
            val view = tableWith(state, actions = state.availableActions + GameAction.GAIN_IDEA)
            displayed = view
            scene.render(view)
        }
        scene.onGainIdea = {
            val before = requireNotNull(displayed)
            val drawnFace = face(game.drawStack.peek())
            val players = before.players.mapIndexed { index, player ->
                if (index == before.currentPlayerIndex) {
                    PlayerTableState(player.name, player.handCount + 1, player.research, player.publications)
                } else player
            }
            // The host supplies an accepted draw snapshot; this API check invents no service method.
            scene.render(tableWith(
                before, players = players, hand = before.handCards + drawnFace,
                drawCount = before.drawCount - 1, actionPoints = before.actionPoints - 1,
                actions = emptySet()
            ))
        }
        controller.refreshAfterAction()
        scene.warmUpDrawAnimation()
        scene.preparedDrawWarmup?.let(::finish)
        click(researchButton(scene))
        val playedView = handPane(scene).components.filterIsInstance<GameCardView>().first()
        requireNotNull(playedView.onCardClicked).invoke(playedView.card)
        finish(assertNotNull(scene.preparedResearchAnimation))
        val layer = scene.components.first() as Pane<*>
        assertEquals(0.0, layer.opacity)
        val committedModel = modelContents(game)

        click(actionButton(scene, GameAction.GAIN_IDEA))

        val draw = assertNotNull(scene.preparedDrawAnimation)
        assertSame(layer, scene.components.first())
        assertEquals(1.0, layer.opacity)
        val movers = movements(draw).map { it.componentView }.toSet()
        assertTrue(movers.isNotEmpty())
        assertTrue(movers.all { it in layer.components && it.opacity > 0.0 })
        assertTrue(layer.components.filter { it.opacity > 0.0 }.all { it in movers })
        assertEquals(committedModel, modelContents(game))
        finish(draw)
        assertEquals(committedModel, modelContents(game))
        assertTrue(scene.components.filterIsInstance<Label>().any {
            it.text == "Handkarten von Ruaya (4/6)"
        })
    }

    /** Real service, scene and controller, with no replacement model mutation in the tests. */
    private class Fixture(caseIndex: Int = 0, activeIndex: Int = 0) {
        val root = RootService()
        val game = researchPreviewGame(caseIndex).apply { facultyAtTurn = activeIndex }
        val active = game.faculties[activeIndex]
        val scene = FacultyGameScene()
        val controller = GameSceneController(root, scene)
        var refreshes = 0

        init {
            root.currentGame = game
            controller.refreshAfterAction()
            root.addRefreshable(object : Refreshable {
                override fun refreshAfterAction() { refreshes++ }
            })
        }

        fun warmUp() {
            scene.warmUpDrawAnimation()
            scene.preparedDrawWarmup?.let(::finish)
        }

        fun play(index: Int) {
            click(button())
            val card = handViews()[index]
            requireNotNull(card.onCardClicked).invoke(card.card)
        }

        fun button(): Button = researchButton(scene)
        fun handViews(): List<GameCardView> = handPane(scene).components.filterIsInstance<GameCardView>()
        fun labels(): List<String> = scene.components.filterIsInstance<Label>().map { it.text }
        fun spritePool(): List<ComponentView> =
            (scene.components.first() as Pane<*>).components.toList()
    }

    private companion object {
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
            .single { it.posX == 365.0 && it.posY == 794.0 }

        fun literatureViews(scene: FacultyGameScene): List<GameCardView> = scene.components
            .filterIsInstance<GameCardView>().filter { it.posY == 293.0 && it.opacity > 0.0 }.sortedBy { it.posX }

        fun researchButton(scene: FacultyGameScene): Button =
            actionButton(scene, GameAction.ADVANCE_RESEARCH)

        fun actionButton(scene: FacultyGameScene, action: GameAction): Button {
            val label = scene.components.filterIsInstance<Label>().single {
                it.text == action.caption
            }
            val x = label.posX + label.width / 2
            val y = label.posY + label.height / 2
            return scene.components.filterIsInstance<Button>().single {
                x in it.posX..it.posX + it.width && y in it.posY..it.posY + it.height
            }
        }

        fun click(button: Button) {
            requireNotNull(button.onMouseClicked).invoke(
                MouseEvent(MouseButtonType.LEFT_BUTTON, button.posX, button.posY)
            )
        }

        fun imagePath(view: ComponentView): String? = (view.visual as? ImageVisual)?.path
        fun imagePath(card: ResearchCard): String =
            "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"
        fun face(card: ResearchCard): CardFaceState = CardFaceState(card.suit, card.value)

        fun tableWith(
            state: GameTableState,
            players: List<PlayerTableState> = state.players,
            hand: List<CardFaceState> = state.handCards,
            drawCount: Int = state.drawCount,
            actionPoints: Int = state.actionPoints,
            actions: Set<GameAction> = state.availableActions
        ): GameTableState = GameTableState(
            players = players, currentPlayerIndex = state.currentPlayerIndex,
            handCards = hand, literature = state.literature,
            drawCount = drawCount, discardCount = state.discardCount, discardTop = state.discardTop,
            actionPoints = actionPoints, lastRound = state.lastRound,
            availableActions = actions, canEndTurn = state.canEndTurn
        )

        fun assertSameWidgets(expected: List<ComponentView>, actual: List<ComponentView>) {
            assertEquals(expected.size, actual.size)
            expected.indices.forEach { assertSame<Any>(expected[it], actual[it]) }
        }

        fun allCards(game: FacultyGame): List<ResearchCard> = game.faculties.flatMap { player ->
            player.handCards + player.publications.flatten() +
                player.researchActivity.values.flatMap { it.peekAll() }
        } + game.centralLiterature + game.drawStack.peekAll() + game.discardStack.peekAll()

        fun modelContents(game: FacultyGame): List<Any> = listOf(
            game.facultyAtTurn, game.endgameTurnsLeft,
            game.faculties.map { player ->
                listOf(player.name, player.actionPoints, player.researchPoints,
                    player.handCards.toList(), player.publications.map { it.toList() },
                    player.researchActivity.mapValues { it.value.peekAll() })
            },
            game.centralLiterature.toList(), game.drawStack.peekAll(),
            game.discardStack.peekAll(), game.log.toList()
        )
    }
}
