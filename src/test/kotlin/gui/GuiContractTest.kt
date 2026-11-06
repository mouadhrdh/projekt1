package gui

import entity.CardSuit
import entity.CardValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import tools.aqua.bgw.animation.Animation
import tools.aqua.bgw.animation.ComponentAnimation
import tools.aqua.bgw.animation.MovementAnimation
import tools.aqua.bgw.animation.ParallelAnimation
import tools.aqua.bgw.animation.SequentialAnimation
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.components.uicomponents.TextField
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.CompoundVisual
import tools.aqua.bgw.visual.ImageVisual

/**
 * Checks the GUI contract using real BGW components without opening a window.
 *
 * These checks cover input feedback, callback availability and privacy-safe
 * startup preparation. They do not play frontend animations or check pixels.
 */
class GuiContractTest {

    /** Restarting shows an opaque setup screen over the previous table. */
    @Test
    fun setupBackgroundCoversThePreviousTable() {
        val menu = NewGameScene()
        val background = assertIs<CompoundVisual>(menu.background)
        val base = assertIs<ColorVisual>(background.children.first())

        assertEquals(1.0, menu.backgroundOpacity)
        assertEquals(1.0, base.color.alpha)
        assertEquals(1.0, base.transparency)
    }

    /** Editing actual fields updates duplicate feedback and start availability. */
    @Test
    fun duplicateNameFeedbackFollowsFieldEdits() {
        val menu = NewGameScene()
        val fields = menu.components.filterIsInstance<TextField>()
        val start = menu.components.filterIsInstance<Button>().single {
            it.text == "Spiel starten"
        }
        val hint = menu.components.filterIsInstance<Label>().single {
            it.text == "Die Spielernamen müssen unterschiedlich sein."
        }
        var starts = 0
        menu.onStartGame = { _, _ -> starts++ }

        assertFalse(hint.isVisible)
        listOf(" Ada ", "Ben", "Clara", "Dora").forEachIndexed { index, name ->
            fields[index].text = name
        }
        assertFalse(start.isDisabled)
        assertFalse(hint.isVisible)

        fields[1].text = "Ada"

        assertTrue(hint.isVisible)
        assertTrue(start.isDisabled)

        fields[1].text = " Ben "

        assertFalse(hint.isVisible)
        assertFalse(start.isDisabled)
        assertEquals(0, starts)
    }

    /** Supplied legal actions still require their corresponding host callback. */
    @Test
    fun unboundActionsStayDisabledUntilTheirHandlerIsConnected() {
        val scene = FacultyGameScene()
        scene.render(table())

        GameAction.entries.forEach { action ->
            assertTrue(actionButton(scene, action).isDisabled)
        }

        scene.onGainIdea = {}

        GameAction.entries.forEach { action ->
            assertEquals(
                action != GameAction.GAIN_IDEA,
                actionButton(scene, action).isDisabled
            )
        }

        scene.onGainIdea = null

        assertTrue(actionButton(scene, GameAction.GAIN_IDEA).isDisabled)
    }

    /** Another submission requires a fresh render or an explicit rejection message. */
    @Test
    fun repeatedSubmissionsWaitForRefreshOrActionError() {
        val scene = FacultyGameScene()
        var requests = 0
        scene.onGainIdea = { requests++ }
        scene.render(table())
        val firstButton = actionButton(scene, GameAction.GAIN_IDEA)

        click(firstButton)
        click(firstButton)

        assertEquals(1, requests)
        assertTrue(firstButton.isDisabled)

        scene.showActionError("Die Aktion ist nicht erlaubt.")

        assertFalse(firstButton.isDisabled)
        assertTrue(scene.components.filterIsInstance<Label>().any {
            it.text == "Die Aktion ist nicht erlaubt."
        })
        click(firstButton)
        assertEquals(2, requests)
        assertTrue(firstButton.isDisabled)

        scene.render(table())
        val refreshedButton = actionButton(scene, GameAction.GAIN_IDEA)

        assertFalse(refreshedButton.isDisabled)
        click(refreshedButton)
        assertEquals(3, requests)
    }

    /** Selecting one action preserves unrelated visuals instead of remapping unchanged widgets. */
    @Test
    fun selectingActionPreservesUnrelatedVisuals() {
        val scene = FacultyGameScene()
        val state = table()
        scene.onGainIdea = {}
        scene.onTargetSelected = { _, _ -> }
        scene.render(state)
        val selectedButton = actionButton(scene, GameAction.ADJUST_STRATEGY)
        val selectedVisual = selectedButton.visual
        val otherButton = actionButton(scene, GameAction.GAIN_IDEA)
        val otherVisual = otherButton.visual
        val researchCaption = scene.components.filterIsInstance<Label>().first {
            it.text == "♠ KI"
        }
        val centerX = researchCaption.posX + researchCaption.width / 2
        val centerY = researchCaption.posY + researchCaption.height / 2
        val research = scene.components.filterIsInstance<Button>().single {
            centerX >= it.posX && centerX <= it.posX + it.width &&
                    centerY >= it.posY && centerY <= it.posY + it.height
        }
        val researchVisual = research.visual
        val card = componentTree(scene.components).filterIsInstance<GameCardView>().single {
            it.card == state.handCards.single()
        }
        val cardVisuals = card.components.map { it.visual }

        click(selectedButton)

        assertFalse(selectedVisual === selectedButton.visual)
        assertSame(otherVisual, otherButton.visual)
        assertSame(researchVisual, research.visual)
        card.components.forEachIndexed { index, component ->
            assertSame(cardVisuals[index], component.visual)
        }
    }

    /** Preparation removes old private cards and actions before movement begins. */
    @Test
    fun preparingGameStartClearsOldHandFacesBeforeTheSceneIsShown() {
        val scene = FacultyGameScene()
        val state = table()
        scene.onGainIdea = {}
        scene.onTargetSelected = { _, _ -> }
        scene.render(state)
        assertTrue(componentTree(scene.components).filterIsInstance<GameCardView>().any {
            it.card == state.handCards.single()
        })
        var finishes = 0

        scene.prepareGameStart(state) { finishes++ }

        val preparedFaces = componentTree(scene.components).filterIsInstance<GameCardView>()
        assertTrue(preparedFaces.none { it.isVisible && it.opacity > 0.0 })
        assertTrue(preparedFaces.any { it.card == state.literature.single() })
        assertTrue(scene.components.filterIsInstance<Button>().isEmpty())
        assertEquals(0, finishes)
    }

    /** Each card has one mounted nonpersistent movement, limiting full-scene completion updates. */
    @Test
    fun preparedTimelineReferencesOnlyMountedComponents() {
        val scene = FacultyGameScene()
        val state = table()
        scene.prepareGameStart(state)
        val timeline = requireNotNull(scene.preparedStartAnimation)
        val mounted = componentTree(scene.components)
        val targets = animationTree(timeline).filterIsInstance<ComponentAnimation<*>>()

        assertTrue(targets.isNotEmpty())
        targets.forEach { animation ->
            assertTrue(mounted.any { it === animation.componentView })
        }
        assertEquals(GameStartPresentation(state).steps.size, targets.size)
        assertTrue(targets.all { it is MovementAnimation<*> && !it.persist })
        assertTrue(componentTree(scene.components).filterIsInstance<GameCardView>().all {
            (!it.isVisible || it.opacity == 0.0) && it.isDisabled
        })
    }

    /** Literature travels face up while the complete action menu stays visible but read-only. */
    @Test
    fun preparedLiteratureFliesFaceUpWithReadOnlyActionNames() {
        val state = table(literature = listOf(CardFaceState(CardSuit.HEARTS, CardValue.TEN)))
        val scene = FacultyGameScene()
        scene.onGainIdea = {}
        scene.onTargetSelected = { _, _ -> }
        scene.prepareGameStart(state)
        val movements = animationTree(requireNotNull(scene.preparedStartAnimation))
            .filterIsInstance<MovementAnimation<*>>()
        val literatureMove = movements.zip(GameStartPresentation(state).steps)
            .single { (_, step) -> step.literatureIndex != null }.first
        val mover = literatureMove.componentView as Label
        val face = requireNotNull(mover.visual as? ImageVisual)
        assertEquals("images/card-faces/hearts-ten.svg", face.path)
        val faceArtwork = svgArtwork(face.path)
        assertTrue(faceArtwork.contains("<title>10 hearts</title>"))
        assertTrue(faceArtwork.contains("<path "))
        val settled = componentTree(scene.components).filterIsInstance<GameCardView>().single {
            it.card == state.literature.single()
        }
        assertEquals(settled.posX, literatureMove.toX)
        assertEquals(settled.posY, literatureMove.toY)

        val captions = GameAction.entries.map { it.caption }
        val panel = scene.components.filterIsInstance<Label>().single { label ->
            captions.all { it in label.text }
        }
        assertTrue(panel.isVisible && panel.opacity > 0 && panel.isDisabled)
        assertNull(panel.onMouseClicked)
        assertTrue(scene.components.filterIsInstance<Button>().isEmpty())
        val panelImage = requireNotNull(panel.visual as? ImageVisual)
        assertEquals("images/preparation-actions.svg", panelImage.path)
        assertTrue(svgArtwork(panelImage.path).contains("<path "))
    }

    /** Animated cards stay below an isolated first root instead of reusing static control nodes. */
    @Test
    fun animationLayerIsIsolatedFromStaticControlsAcrossCompletion() {
        val scene = FacultyGameScene()
        val state = table()
        scene.render(state)
        val restingLayer = scene.components.first() as Pane<*>
        // Hidden cached leaf sprites avoid mounting and decoding work on the first action.
        assertTrue(restingLayer.components.all { it is Label && it.isDisabled })
        assertTrue(restingLayer.opacity == 0.0 ||
            componentTree(restingLayer.components).all { !it.isVisible || it.opacity == 0.0 })

        scene.prepareGameStart(state)
        val timeline = requireNotNull(scene.preparedStartAnimation)
        val preparedLayer = scene.components.first() as Pane<*>
        val descendants = componentTree(preparedLayer.components)
        val targets = animationTree(timeline).filterIsInstance<ComponentAnimation<*>>()
        val staticLabels = scene.components.filterIsInstance<Label>()

        assertTrue(preparedLayer.isDisabled)
        assertTrue(targets.isNotEmpty())
        targets.forEach { animation ->
            assertTrue(descendants.any { it === animation.componentView })
            assertFalse(scene.components.any { it === animation.componentView })
            assertFalse(staticLabels.any { it === animation.componentView })
        }

        requireNotNull(timeline.onFinished).invoke(AnimationFinishedEvent())

        val finishedLayer = scene.components.first() as Pane<*>
        assertTrue(finishedLayer.components.all { it is Label && it.isDisabled })
        assertTrue(finishedLayer.opacity == 0.0 ||
            componentTree(finishedLayer.components).all { !it.isVisible || it.opacity == 0.0 })
        assertTrue(finishedLayer.isDisabled)
        assertTrue(scene.components.filterIsInstance<Label>().none { label ->
            targets.any { it.componentView === label }
        })
    }

    /** Arrival callbacks keep stable targets and cannot rewind a completed startup table. */
    @Test
    fun arrivalsKeepMountedComponentsAndCannotRewindAfterCompletion() {
        val scene = FacultyGameScene()
        val state = table()
        scene.onGainIdea = {}
        scene.onTargetSelected = { _, _ -> }
        var finishes = 0
        scene.prepareGameStart(state) { finishes++ }
        val timeline = requireNotNull(scene.preparedStartAnimation)
        val originalComponents = scene.components
        val originalTree = componentTree(originalComponents)
        val animatedLabels = animationTree(timeline)
            .filterIsInstance<ComponentAnimation<*>>()
            .map { it.componentView }
            .filterIsInstance<Label>()
            .distinct()
        val layer = scene.components.first() as Pane<*>
        val settledBacks = layer.components.filterIsInstance<Label>().filter { back ->
            (back.visual as? ImageVisual)?.path == "images/hand-back.svg" &&
                    animatedLabels.none { it === back }
        }
        assertTrue(animatedLabels.isNotEmpty())
        assertEquals(state.players.sumOf { it.handCount }, settledBacks.size)
        assertTrue(settledBacks.all { !it.isVisible })
        val arrivals = animationTree(timeline).drop(1).mapNotNull { it.onFinished }
        assertTrue(arrivals.isNotEmpty())

        // Simulate native completion notifications without playing any UI animation.
        arrivals.forEach { onArrival ->
            onArrival(AnimationFinishedEvent())
            assertEquals(originalComponents, scene.components)
            assertEquals(originalTree, componentTree(scene.components))
        }
        assertEquals(0, finishes)
        assertTrue(animatedLabels.all { !it.isVisible })
        assertTrue(settledBacks.all { it.isVisible })

        requireNotNull(timeline.onFinished).invoke(AnimationFinishedEvent())

        assertEquals(1, finishes)
        assertNull(scene.preparedStartAnimation)
        val finishedComponents = scene.components
        assertFalse(actionButton(scene, GameAction.GAIN_IDEA).isDisabled)

        // A delayed arrival must not restore an earlier, noninteractive snapshot.
        arrivals.first()(AnimationFinishedEvent())
        scene.onGainIdea = {}
        requireNotNull(timeline.onFinished).invoke(AnimationFinishedEvent())

        assertEquals(1, finishes)
        assertEquals(finishedComponents, scene.components)
        assertFalse(actionButton(scene, GameAction.GAIN_IDEA).isDisabled)
    }

    /** A delayed startup callback cannot replace a newer host snapshot. */
    @Test
    fun staleStartCallbackDoesNotRestoreOldStateAfterRender() {
        val scene = FacultyGameScene()
        val oldState = table()
        var finishes = 0
        val delayedStart = scene.prepareGameStart(oldState) { finishes++ }
        val freshCard = CardFaceState(CardSuit.HEARTS, CardValue.KING)
        val freshState = table(activeIndex = 1, hand = listOf(freshCard))

        scene.render(freshState)
        val freshComponents = scene.components
        delayedStart()

        assertEquals(0, finishes)
        assertEquals(freshComponents, scene.components)
        val shownCards = componentTree(scene.components).filterIsInstance<GameCardView>().map { it.card }
        assertTrue(freshCard in shownCards)
        assertFalse(oldState.handCards.single() in shownCards)
        assertTrue(scene.components.filterIsInstance<Label>().any {
            it.text == "Am Zug: Ben"
        })
    }

    /** A presentation without cards completes only once, after the ready callback. */
    @Test
    fun emptyPresentationReadyCallbackFinishesExactlyOnce() {
        val scene = FacultyGameScene()
        var finishes = 0
        val ready = scene.prepareGameStart(table(hand = emptyList(), literature = emptyList())) {
            finishes++
        }

        assertEquals(0, finishes)

        ready()
        ready()

        assertEquals(1, finishes)
        assertTrue(componentTree(scene.components).filterIsInstance<GameCardView>().isEmpty())
    }

    /**
     * Finds an action through its visible caption, without fixed pixel values.
     *
     * The button contains the caption center; separate text layers are used
     * by the scene to keep the native BGW button style consistent.
     */
    private fun actionButton(scene: FacultyGameScene, action: GameAction): Button {
        val caption = scene.components.filterIsInstance<Label>().single {
            it.text == action.caption
        }
        val centerX = caption.posX + caption.width / 2
        val centerY = caption.posY + caption.height / 2
        return scene.components.filterIsInstance<Button>().single {
            centerX >= it.posX && centerX <= it.posX + it.width &&
                    centerY >= it.posY && centerY <= it.posY + it.height
        }
    }

    /** Invokes the native click handler, including attempts while submission is pending. */
    private fun click(button: Button) {
        requireNotNull(button.onMouseClicked).invoke(
            MouseEvent(MouseButtonType.LEFT_BUTTON, button.posX, button.posY)
        )
    }

    /** Lists native animations, including nested sequential and parallel children. */
    private fun animationTree(animation: Animation): List<Animation> =
        listOf(animation) + when (animation) {
            is SequentialAnimation -> animation.animations.flatMap(::animationTree)
            is ParallelAnimation -> animation.animations.flatMap(::animationTree)
            else -> emptyList()
        }

    /** Includes pane children when checking whether a native target is mounted. */
    private fun componentTree(components: List<ComponentView>): List<ComponentView> =
        components.flatMap { component ->
            listOf(component) + if (component is Pane<*>) {
                componentTree(component.components)
            } else {
                emptyList()
            }
        }

    /** Reads the actual outlined artwork referenced by a native image visual. */
    private fun svgArtwork(path: String): String =
        requireNotNull(javaClass.classLoader.getResourceAsStream(path)).bufferedReader().use {
            it.readText()
        }

    /** Builds display data only; no service, entity game or BGW application is started. */
    private fun table(
        activeIndex: Int = 0,
        hand: List<CardFaceState> = listOf(CardFaceState(CardSuit.SPADES, CardValue.ACE)),
        literature: List<CardFaceState> = listOf(CardFaceState(CardSuit.CLUBS, CardValue.TWO))
    ): GameTableState = GameTableState(
        players = listOf(
            PlayerTableState("Ada", hand.size),
            PlayerTableState("Ben", hand.size)
        ),
        currentPlayerIndex = activeIndex,
        handCards = hand,
        literature = literature,
        drawCount = 49,
        discardCount = 0,
        discardTop = null,
        actionPoints = 2,
        availableActions = GameAction.entries.toSet()
    )
}

