package gui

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
import tools.aqua.bgw.animation.DelayAnimation
import tools.aqua.bgw.animation.MovementAnimation
import tools.aqua.bgw.animation.ParallelAnimation
import tools.aqua.bgw.animation.SequentialAnimation
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.Scene
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.CompoundVisual
import tools.aqua.bgw.visual.ImageVisual

/** Covers the native readiness boundary without rebuilding the research table or changing game data. */
class ResearchRetainedRenderTest {
    /** Appending or rolling over literature retains every original face until the actual flight starts. */
    @Test
    fun sourceCardsRemainVisibleUntilReadyAndLiteratureFacesChangeOnlyOnArrival() {
        for (caseIndex in listOf(0, 2)) {
            val state = prepareResearchCase(caseIndex)
            assertResearchStateBeforeReady(state)
            finish(state.ready)
            assertResearchFlightAfterReady(state)
            assertResearchStateAfterArrival(state)
        }
    }

    /**
     * Stores the original game and GUI state needed throughout a research animation test.
     */
    private data class ResearchCaseState(
        val caseIndex: Int,
        val fixture: Fixture,
        val roots: List<ComponentView>,
        val pool: List<ComponentView>,
        val hand: Pane<*>,
        val oldHand: List<GameCardView>,
        val slots: List<GameCardView>,
        val oldFaces: List<*>,
        val oldOpacities: List<Double>,
        val oldPositions: List<Pair<Double, Double>>,
        val oldLiterature: List<ResearchCard>,
        val selected: ResearchCard,
        val drawn: ResearchCard,
        val inventory: List<ResearchCard>,
        val warmup: Label,
        val points: Int,
        val timeline: Animation,
        val ready: DelayAnimation,
        val committed: List<Any>,
        val sounds: List<SoundEffect>
    )

    /**
     * Creates a research test fixture and captures the original GUI and game state.
     *
     * Starts the research action and stores the prepared animations and committed
     * model state for the subsequent readiness and arrival checks.
     */
    private fun prepareResearchCase(caseIndex: Int): ResearchCaseState {
        val fixture = Fixture(caseIndex)
        val roots = fixture.scene.components.toList()
        val pool = fixture.pool()
        val hand = handPane(fixture.scene)
        val oldHand = handCards(fixture.scene)
        val slots = literatureSlots(fixture.scene)
        val oldFaces = slots.map { it.card }
        val oldOpacities = slots.map { it.opacity }
        val oldPositions = slots.map { it.posX to it.posY }
        val oldLiterature = fixture.game.centralLiterature.toList()
        val selected = fixture.active.handCards[1]
        val drawn = fixture.game.drawStack.peek()
        val inventory = allCards(fixture.game)
        val warmup = artworkWarmup(roots)
        val points = fixture.active.actionPoints

        fixture.play(1)

        return ResearchCaseState(
            caseIndex, fixture, roots, pool, hand, oldHand, slots,
            oldFaces, oldOpacities, oldPositions, oldLiterature,
            selected, drawn, inventory, warmup, points,
            requireNotNull(fixture.scene.preparedResearchAnimation),
            readiness(fixture.scene),
            modelContents(fixture.game),
            fixture.sounds.toList()
        )
    }

    /**
     * Verifies that the original cards remain visible while the research
     * animation is waiting for its readiness event.
     *
     * Also checks the committed action points, research activity, refresh count
     * and protection against additional clicks.
     */
    private fun assertResearchStateBeforeReady(state: ResearchCaseState) {
        val fixture = state.fixture

        assertEquals(16, state.ready.duration)
        assertFalse(state.timeline.isRunning)
        assertEquals(0.0, fixture.layer().opacity)
        assertEquals(1.0, state.hand.opacity)
        assertTrue(state.oldHand.all { it.opacity == 1.0 && it.isDisabled })
        assertEquals(-5.0, state.oldHand[1].posY)
        assertEquals(state.oldFaces, state.slots.map { it.card })
        assertEquals(state.oldOpacities, state.slots.map { it.opacity })
        assertEquals(state.oldPositions, state.slots.map { it.posX to it.posY })
        assertTrue(state.warmup.visual is ColorVisual)
        assertEquals(0.0, (state.warmup.visual as ColorVisual).transparency)
        assertEquals(state.points - 1, fixture.active.actionPoints)
        assertSame(
            state.selected,
            fixture.active.researchActivity.getValue(state.selected.suit).peek()
        )
        assertEquals(1, fixture.refreshes)
        assertEquals(1, fixture.game.log.size)

        click(actionButton(fixture.scene))
        state.oldHand.forEach(::click)

        assertEquals(state.committed, modelContents(fixture.game))
    }

    /**
     * Verifies the research card movements after the readiness event.
     *
     * Checks the retained literature faces, animation durations, flight positions,
     * sprite pool and deck mask while the animation is running.
     */
    private fun assertResearchFlightAfterReady(state: ResearchCaseState) {
        val fixture = state.fixture
        val slots = state.slots

        assertTrue(state.timeline.isRunning)
        assertEquals(1.0, fixture.layer().opacity)
        assertEquals(0.0, state.hand.opacity)
        assertEquals(state.oldFaces, slots.map { it.card })
        assertEquals(state.oldPositions, slots.map { it.posX to it.posY })

        if (state.caseIndex == 2) {
            assertTrue(slots.all { it.opacity == 0.0 })
        } else {
            assertEquals(state.oldOpacities, slots.map { it.opacity })
        }

        val flights = movements(state.timeline)
        assertEquals(if (state.caseIndex == 2) 11 else 5, flights.size)
        assertTrue(flights.all {
            it.componentView is Label && it.componentView in state.pool && it.persist
        })
        assertTrue(flights.all { it.duration == 280 })

        val played = flights.single {
            imagePath(it.componentView) == imagePath(state.selected)
        }
        assertEquals(789.0, played.fromY)

        val draw = flights.single {
            imagePath(it.componentView) == imagePath(state.drawn)
        }
        assertEquals(658.0, draw.fromX)
        assertEquals(459.0, draw.fromY)
        assertEquals(1000, draw.componentView.zIndex)
        assertEquals(2000, deckMask(state.pool).zIndex)
        assertEquals(1.0, deckMask(state.pool).opacity)

        finish(state.ready)
        assertSame(state.timeline, fixture.scene.preparedResearchAnimation)
        assertEquals(0.0, state.hand.opacity)
    }

    /**
     * Completes the research animation and verifies the final game and GUI state.
     *
     * Checks the updated literature, retained widgets, sound feedback and
     * preservation of all 52 cards after the animation has finished.
     */
    private fun assertResearchStateAfterArrival(state: ResearchCaseState) {
        val fixture = state.fixture

        finish(state.timeline)
        finish(state.timeline)
        finish(state.ready)

        assertResearchSettled(
            fixture,
            state.roots,
            state.pool,
            state.oldHand.filterIndexed { index, _ -> index != 1 }
        )

        val expectedLiterature = if (state.caseIndex == 2) {
            state.oldLiterature.drop(1) + state.drawn
        } else {
            state.oldLiterature + state.drawn
        }

        assertEquals(expectedLiterature, fixture.game.centralLiterature)
        assertEquals(
            fixture.game.centralLiterature.map(::face),
            visibleLiterature(fixture.scene).map { it.card }
        )
        assertTrue(state.slots.all { it in literatureSlots(fixture.scene) })
        assertEquals(state.committed, modelContents(fixture.game))
        assertEquals(state.sounds, fixture.sounds)
        assertEquals(1, fixture.sounds.count { it == SoundEffect.CARD_MOVE })
        assertEquals(state.inventory.toSet(), allCards(fixture.game).toSet())
        assertEquals(52, allCards(fixture.game).size)
    }

    /** A rejected native start may settle immediately, but a delayed readiness event must remain inert afterward. */
    @Test
    fun completionBeforeReadinessRotatesOrAppendsLiteratureExactlyOnce() {
        for (caseIndex in listOf(0, 2)) {
            val fixture = Fixture(caseIndex)
            val roots = fixture.scene.components.toList()
            val pool = fixture.pool()
            val oldHand = handCards(fixture.scene)
            fixture.play(0)
            val timeline = requireNotNull(fixture.scene.preparedResearchAnimation)
            val ready = readiness(fixture.scene)
            val committed = modelContents(fixture.game)

            finish(timeline)
            val settled = literatureSlots(fixture.scene).map { it.card to (it.posX to it.posY) }
            finish(ready)
            finish(ready)
            finish(timeline)

            assertResearchSettled(fixture, roots, pool, oldHand.drop(1))
            assertEquals(settled, literatureSlots(fixture.scene).map { it.card to (it.posX to it.posY) })
            assertEquals(fixture.game.centralLiterature.map(::face), visibleLiterature(fixture.scene).map { it.card })
            assertEquals(committed, modelContents(fixture.game))
            assertEquals(1, fixture.refreshes)
            assertEquals(1, fixture.sounds.count { it == SoundEffect.CARD_MOVE })
        }
    }

    /** Both a pending and a started rollover are invalidated before a newer snapshot or private handover. */
    @Test
    fun staleReadyAndArrivalCannotRestoreOldHandsOrRotateTheNewLiterature() {
        for (startFlight in listOf(false, true)) {
            for (handover in listOf(false, true)) {
                val fixture = Fixture(2)
                fixture.play(1)
                val timeline = requireNotNull(fixture.scene.preparedResearchAnimation)
                val ready = readiness(fixture.scene)
                if (startFlight) finish(ready)
                if (handover) {
                    fixture.scene.renderHandover(requireNotNull(fixture.controller.tableState(false)))
                } else {
                    fixture.game.facultyAtTurn = 1
                    fixture.controller.refreshAfterAction()
                }
                val roots = fixture.scene.components.toList()
                val layer = fixture.layer()
                val opacity = layer.opacity
                val pool = fixture.pool()
                val faces = literatureSlots(fixture.scene).map { it.card to (it.posX to it.posY) }
                val labels = labels(fixture.scene)
                val committed = modelContents(fixture.game)
                val sounds = fixture.sounds.toList()

                finish(ready)
                finish(ready)
                finish(timeline)
                finish(timeline)

                assertNull(fixture.scene.preparedResearchAnimation)
                assertSameWidgets(roots, fixture.scene.components)
                assertSame(layer, fixture.layer())
                assertEquals(opacity, layer.opacity)
                assertSameWidgets(pool, fixture.pool())
                assertEquals(faces, literatureSlots(fixture.scene).map { it.card to (it.posX to it.posY) })
                assertEquals(labels, labels(fixture.scene))
                assertEquals(committed, modelContents(fixture.game))
                assertEquals(sounds, fixture.sounds)
                assertEquals(1, fixture.refreshes)
                if (handover) assertTrue(handCards(fixture.scene).isEmpty())
            }
        }
    }

    /** An empty deck invents no flight; drawing the final card stays covered at the deck and enables the final turn. */
    @Test
    fun emptyAndFinalDrawsPreserveDeckProtectionAndEnableWeiterOnlyAfterArrival() {
        for (lastDraw in listOf(false, true)) {
            val fixture = Fixture(if (lastDraw) 0 else 3, lastDraw = lastDraw, actionPoints = 1)
            val roots = fixture.scene.components.toList()
            val pool = fixture.pool()
            val oldHand = handCards(fixture.scene)
            val oldLiterature = fixture.game.centralLiterature.toList()
            val oldDiscard = fixture.game.discardStack.peekAll()
            val drawn = fixture.game.drawStack.peekOrNull()
            fixture.play(0)
            val timeline = requireNotNull(fixture.scene.preparedResearchAnimation)
            val ready = readiness(fixture.scene)
            val flights = movements(timeline)
            val committed = modelContents(fixture.game)
            assertEquals(0, fixture.active.actionPoints)
            assertTrue(fixture.game.drawStack.isEmpty())
            assertEquals(0.0, fixture.layer().opacity)
            assertTrue(nextButton(fixture.scene).isDisabled)
            assertEquals(if (lastDraw) 1.0 else 0.0, deckMask(pool).opacity)
            assertEquals(if (lastDraw) 1 else 0, flights.count { it.fromX == 658.0 && it.fromY == 459.0 })
            assertTrue(flights.none { it.fromY == 293.0 })

            finish(ready)
            assertEquals(1.0, fixture.layer().opacity)
            assertEquals(0.0, handPane(fixture.scene).opacity)
            assertTrue(nextButton(fixture.scene).isDisabled)
            finish(timeline)
            finish(ready)

            assertResearchSettled(fixture, roots, pool, oldHand.drop(1))
            assertEquals(if (drawn == null) oldLiterature else oldLiterature + drawn,
                fixture.game.centralLiterature)
            assertEquals(oldDiscard, fixture.game.discardStack.peekAll())
            assertTrue(labels(fixture.scene).contains("Schlussrunde"))
            assertTrue(nextButton(fixture.scene).isVisible)
            assertFalse(nextButton(fixture.scene).isDisabled)
            assertEquals(committed, modelContents(fixture.game))
            assertEquals(1, fixture.refreshes)
            assertEquals(1, fixture.game.log.size)
        }
    }

    private class Fixture(caseIndex: Int, lastDraw: Boolean = false, actionPoints: Int? = null) {
        val root = RootService()
        val game = researchPreviewGame(caseIndex).apply {
            if (lastDraw) while (drawStack.size > 1) discardStack.push(drawStack.pop())
            if (actionPoints != null) faculties.first().actionPoints = actionPoints
        }
        val active = game.faculties.first()
        val scene = FacultyGameScene()
        val controller = GameSceneController(root, scene)
        val sounds = mutableListOf<SoundEffect>()
        var refreshes = 0

        init {
            root.currentGame = game
            scene.soundFeedback = { sounds += it }
            scene.onEndTurn = root.gameService::endTurn
            controller.refreshAfterAction()
            scene.warmUpDrawAnimation()
            scene.preparedDrawWarmup?.let(::finish)
            root.addRefreshable(object : Refreshable {
                override fun refreshAfterAction() { refreshes++ }
            })
        }

        fun layer(): Pane<*> = scene.components.first() as Pane<*>
        fun pool(): List<ComponentView> = layer().components.toList()
        fun play(index: Int) {
            click(actionButton(scene))
            click(handCards(scene)[index])
        }
    }

    private companion object {
        fun finish(animation: Animation) = requireNotNull(animation.onFinished).invoke(AnimationFinishedEvent())
        fun click(button: Button) = requireNotNull(button.onMouseClicked)
            .invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
        fun click(card: GameCardView) = requireNotNull(card.components.last().onMouseClicked)
            .invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
        fun readiness(scene: FacultyGameScene): DelayAnimation {
            val field = Scene::class.java.getDeclaredField("animations").apply { isAccessible = true }
            return (field.get(scene) as Iterable<*>).filterIsInstance<DelayAnimation>()
                .last { it.duration == 16 && it.isRunning }
        }
        fun handPane(scene: FacultyGameScene): Pane<*> = scene.components.filterIsInstance<Pane<*>>()
            .single { it.posX == 365.0 && it.posY == 794.0 }
        fun handCards(scene: FacultyGameScene): List<GameCardView> = handPane(scene).components
            .filterIsInstance<GameCardView>()
        fun literatureSlots(scene: FacultyGameScene): List<GameCardView> = scene.components
            .filterIsInstance<GameCardView>().filter { it.posY == 293.0 }.sortedBy { it.posX }
        fun visibleLiterature(scene: FacultyGameScene): List<GameCardView> = literatureSlots(scene)
            .filter { it.opacity > 0.0 }
        fun labels(scene: FacultyGameScene): List<String> = scene.components.filterIsInstance<Label>().map { it.text }
        fun nextButton(scene: FacultyGameScene): Button = scene.components.filterIsInstance<Button>()
            .single { it.text == "Weiter" }
        fun deckMask(pool: List<ComponentView>): ComponentView = pool.single {
            imagePath(it)?.endsWith("card-back.png") == true
        }
        fun imagePath(view: ComponentView): String? = (view.visual as? ImageVisual)?.path
        fun imagePath(card: ResearchCard): String =
            "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"
        fun face(card: ResearchCard) = CardFaceState(card.suit, card.value)
        fun artworkWarmup(roots: List<ComponentView>): Label = roots.filterIsInstance<Label>().single { label ->
            (label.visual as? CompoundVisual)?.children?.filterIsInstance<ImageVisual>()
                ?.count { it.path.startsWith("images/card-faces/") } == 52
        }
        fun actionButton(scene: FacultyGameScene): Button {
            val caption = scene.components.filterIsInstance<Label>().single {
                it.text == GameAction.ADVANCE_RESEARCH.caption
            }
            val x = caption.posX + caption.width / 2
            val y = caption.posY + caption.height / 2
            return scene.components.filterIsInstance<Button>().single {
                x in it.posX..it.posX + it.width && y in it.posY..it.posY + it.height
            }
        }
        fun movements(animation: Animation): List<MovementAnimation<*>> = when (animation) {
            is MovementAnimation<*> -> listOf(animation)
            is SequentialAnimation -> animation.animations.flatMap(::movements)
            is ParallelAnimation -> animation.animations.flatMap(::movements)
            else -> emptyList()
        }
        fun assertSameWidgets(expected: List<ComponentView>, actual: List<ComponentView>) {
            assertEquals(expected.size, actual.size)
            expected.indices.forEach { assertSame(expected[it], actual[it]) }
        }
        fun assertResearchSettled(
            fixture: Fixture, roots: List<ComponentView>, pool: List<ComponentView>, hand: List<GameCardView>
        ) {
            assertNull(fixture.scene.preparedResearchAnimation)
            assertSameWidgets(roots, fixture.scene.components)
            assertSameWidgets(pool, fixture.pool())
            assertSameWidgets(hand, handCards(fixture.scene))
            assertEquals(1.0, handPane(fixture.scene).opacity)
            assertTrue(handCards(fixture.scene).all { it.opacity == 1.0 && it.posY == 3.0 })
            assertEquals(0.0, fixture.layer().opacity)
        }
        fun allCards(game: FacultyGame): List<ResearchCard> = game.faculties.flatMap { faculty ->
            faculty.handCards + faculty.publications.flatten() +
                faculty.researchActivity.values.flatMap { it.peekAll() }
        } + game.centralLiterature + game.drawStack.peekAll() + game.discardStack.peekAll()
        fun modelContents(game: FacultyGame): List<Any> = listOf(
            game.facultyAtTurn, game.endgameTurnsLeft,
            game.faculties.map { faculty ->
                listOf(faculty.name, faculty.actionPoints, faculty.researchPoints, faculty.handCards.toList(),
                    faculty.researchActivity.mapValues { it.value.peekAll() }, faculty.publications.map { it.toList() })
            },
            game.centralLiterature.toList(), game.drawStack.peekAll(), game.discardStack.peekAll(), game.log.toList()
        )
    }
}
