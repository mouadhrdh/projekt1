package gui

import entity.CardSuit
import entity.CardValue
import kotlin.math.hypot
import kotlin.math.roundToInt
import tools.aqua.bgw.animation.Animation
import tools.aqua.bgw.animation.DelayAnimation
import tools.aqua.bgw.animation.MovementAnimation
import tools.aqua.bgw.animation.ParallelAnimation
import tools.aqua.bgw.animation.SequentialAnimation
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.Alignment
import tools.aqua.bgw.core.BoardGameScene
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.style.BorderRadius
import tools.aqua.bgw.style.Cursor
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.CompoundVisual
import tools.aqua.bgw.visual.ImageVisual

/**
 * Displays S02, including public player piles and the active player's hand.
 *
 * [render] receives detached display data. This scene never moves game cards,
 * deducts AP, shuffles players or advances a turn.
 */
class FacultyGameScene : BoardGameScene(
    width = 1440,
    height = 900,
    background = ColorVisual(Color("#172C2A"))
) {
    /** Latest display data supplied by the host. */
    private var tableState: GameTableState? = null

    /** Selections that belong to the interface only. */
    private val selection = GameSelectionState()

    /** Last clicked action, including immediate actions without a target mode. */
    private var highlightedAction: GameAction? = null

    /** Prevents another submission until the host provides fresh display data. */
    private var waitingForRefresh = false

    /** Whether the supplied initial deal is being presented. */
    private var isStartingGame = false

    /** Whether this scene has actually submitted a running deal animation. */
    private var dealAnimationRunning = false

    /** Locks input while an already accepted draw is moving into the hand. */
    private var isDrawingCard = false

    /** Whether the draw timeline has been submitted to the frontend. */
    private var drawAnimationRunning = false

    /** Invalidates callbacks belonging to an interrupted presentation. */
    private var presentationVersion = 0

    /** Fully prepared native timeline; every target is mounted before playback. */
    internal var preparedStartAnimation: SequentialAnimation? = null
        private set

    /** Prepared native draw timeline, also accessible to lifecycle tests. */
    internal var preparedDrawAnimation: SequentialAnimation? = null
        private set

    /** Prepared leaf-only research timeline, accessible to lifecycle tests. */
    internal var preparedResearchAnimation: SequentialAnimation? = null
        private set

    /** Invisible first-use preparation, separate from an actual draw. */
    internal var preparedDrawWarmup: SequentialAnimation? = null
        private set

    /** Native animation initialization only needs to finish once per scene. */
    private var drawWarmupFinished = false

    /** Collects a complete frame before attaching it in one root-list update. */
    private var stagedFrame: MutableList<ComponentView>? = null

    /**
     * Unanimated first root, isolating all animated DOM nodes from static UI.
     * Its fixed role prevents BGW's unkeyed rendering from reusing a moving
     * card node as an action border when the table is refreshed.
     */
    private var animationLayer: Pane<ComponentView>? = null

    /** Stable hand group; its component identities survive card draws. */
    private var handLayer: Pane<GameCardView>? = null

    /** Only leaf image labels are animated, avoiding inherited movement on child artwork. */
    private val drawSprites = mutableListOf<Label>()

    /** Six persistent literature slots; unused slots remain transparent and disabled. */
    private val literatureViews = mutableListOf<GameCardView>()

    /** Compact research labels updated without reconstructing any public pile. */
    private val researchPileWidgets = mutableMapOf<GameTarget.Research, ResearchPileWidgets>()

    /** Persistent discard artwork and its empty/count captions. */
    private var discardFace: Label? = null
    private var discardEmptyLabel: Label? = null
    private var discardCountLabel: Label? = null

    /** In-layer deck cover hides only the newly drawn face while hand cards fly above it. */
    private var researchDeckMask: Label? = null

    /** Counter widgets updated in place after a completed draw or research action. */
    private var actionPointsLabel: Label? = null
    private var handTitleLabel: Label? = null
    private var drawCountLabel: Label? = null
    private var lastRoundLabel: Label? = null

    /** Deck artwork remains mounted when the number of visible backs changes. */
    private val deckLayers = mutableListOf<Pair<Int, ComponentView>>()

    /** Card views paired with the target they represent. */
    private val targetCards = mutableListOf<Pair<GameTarget, GameCardView>>()

    /** Research buttons paired with their targets. */
    private val researchButtons = mutableListOf<Pair<GameTarget.Research, Button>>()

    /** Last painted research highlights, preventing redundant full-scene updates. */
    private val researchHighlights = mutableMapOf<GameTarget.Research, Boolean>()

    /** Widgets used to update the action-button colors. */
    private val actionWidgets = mutableMapOf<GameAction, ActionWidgets>()


    /** Publication buttons paired with whether the pile is empty. */

    /** Buttons opening read-only publication views. */

    private val publicationButtons = mutableListOf<Pair<Button, Boolean>>()

    private var publicationNoticeVersion = 0
    internal var publicationNoticeDelay: DelayAnimation? = null
        private set

    private val emptyPublicationNotice = Pane<Label>(
        posX = 260, posY = 360, width = 480, height = 120,
        visual = fill("#BFAA89", 8)
    ).apply {
        isVisible = false
        isDisabled = true
        zIndex = TABLE_FOREGROUND_Z
        add(
            Label(
                posX = 2, posY = 2, width = 476, height = 116,
                text = "Leerer Stapel",
                font = tableFont(32, "#12352B", Font.FontWeight.BOLD),
                alignment = Alignment.CENTER,
                visual = fill("#F7F1E3", 6)
            ).apply { isDisabled = true }
        )
    }

    /** Optional turn-completion button belonging to the latest render. */
    private var nextButton: Button? = null

    /** Last painted turn-button availability. */
    private var nextButtonDisabled: Boolean? = null

    /** Contextual instructions shown after choosing an action. */
    private val instructionLabel = Label(
        posX = 870, posY = 775, width = 285, height = 58,
        font = tableFont(14, "#C8DFD0"),
        isWrapText = true
    )

    /**
     * Executes the immediate "Neue Ideen gewinnen" request.
     *
     * The host must call [render] after handling the request.
     * When null, the corresponding action stays disabled.
     */
    var onGainIdea: (() -> Unit)? = null
        set(value) {
            field = value
            refreshSelectionStyles()
        }

    /**
     * Receives an action and the hand, literature or research target selected.
     *
     * Target indices refer to the latest [GameTableState]. The host performs
     * rule checks and updates the game, then calls [render].
     */
    var onTargetSelected: ((GameAction, GameTarget) -> Unit)? = null
        set(value) {
            field = value
            refreshSelectionStyles()
        }

    /**
     * Handles "Weiter" when [GameTableState.canEndTurn] permits it.
     *
     * The host controls the actual turn change and hot-seat handover.
     */
    var onEndTurn: (() -> Unit)? = null
        set(value) {
            field = value
            refreshSelectionStyles()
        }

    /**
     * Opens the selected player's read-only publication view.
     *
     * The arguments contain a stable player index and a copied card list.
     * Viewing publications must not consume AP or advance the turn.
     */
    var onPublicationsRequested: ((Int, List<List<CardFaceState>>) -> Unit)? = null
        set(value) {
            field = value
            refreshSelectionStyles()
        }

    /** Öffnet einen öffentlichen Forschungsstapel per Rechtsklick oder ohne ausgewählte Aktion. */
    internal var onResearchRequested: ((String, CardSuit, List<CardFaceState>) -> Unit)? = null
        set(value) {
            field = value
            refreshSelectionStyles()
        }

    /**
     * Displays a fresh snapshot and clears the previous input selection.
     *
     * Player seats depend on participant count, never on whose turn it is.

     * Successful idea and research requests animate only their accepted service
     * transition, using persistent leaf artwork above the unchanged table.

     * A new host snapshot interrupts any unfinished initial-deal presentation.
     * A successful idea-button request animates its one newly appended card.

     * Other snapshots interrupt any unfinished card presentation.
     * @param state Valid display data supplied by the host.
     */
    fun render(state: GameTableState) {
        dismissPublicationNotice()
        val previous = tableState
        val drawRequested = waitingForRefresh && highlightedAction == GameAction.GAIN_IDEA
        val handIndex = (selection.selectedTarget as? GameTarget.Hand)?.index
        val isResearchTransition =
            waitingForRefresh && highlightedAction == GameAction.ADVANCE_RESEARCH
        val research = if (isResearchTransition && previous != null && handIndex != null) {
            ResearchTransition.from(previous, state, handIndex)
        } else null
        if (research != null) {
            animateResearch(research)
        } else if (drawRequested && previous != null && isSingleCardDraw(previous, state)) {
            animateCardDraw(state)
        } else {
            cancelGameStart()
            cancelCardPresentation()
            renderFrame(state)
        }
    }

    /** Hides the raised draw-pile artwork so it cannot overlap the Hotseat menu. */
    internal fun renderHandover(state: GameTableState) {
        cancelGameStart()
        cancelCardPresentation()
        renderFrame(state, showDrawPile = false)
    }

    /**
     * Warms the shared draw/research animation engine without changing game data.
     *
     * Call from the host's [onSceneShown] when displaying a static initial table.
     * An animated initial deal already exercises the same animation engine.
     * All temporary movements stay invisible and input becomes available once
     * initialization completes. Repeated calls after completion have no effect.
     */
    fun warmUpDrawAnimation() {
        val state = tableState ?: return

        if (drawWarmupFinished || isBusyPresenting()) return

        val isBusy = isStartingGame || isDrawingCard || waitingForRefresh
        if (drawWarmupFinished || isBusy) return

        val layer = animationLayer ?: return
        addWarmUpSprites(state, layer)
        val version = presentationVersion
        isDrawingCard = true
        refreshSelectionStyles()
        var completed = false
        val complete: () -> Unit = {
            if (!completed && version == presentationVersion) {
                completed = true
                finishWarmUp()
            }
        }
        val timeline = warmUpTimeline(complete)
        preparedDrawWarmup = timeline
        val ready = DelayAnimation(32).apply {
            onFinished = { playUnlessStale(version, timeline, complete) }
        }
        drawAnimationRunning = true
        if (!playAnimation(ready)) complete()
    }

    /** Whether a deal, a draw or a pending host refresh already blocks input. */
    private fun isBusyPresenting(): Boolean = isStartingGame || isDrawingCard || waitingForRefresh

    /** Creates the invisible sprites that the warm-up movement uses. */
    private fun addWarmUpSprites(state: GameTableState, layer: Pane<ComponentView>) {
        while (drawSprites.size < 13) {
            val index = drawSprites.size
            val face = state.handCards.getOrNull(index) ?: CardFaceState(CardSuit.SPADES, CardValue.TWO)
            val sprite = literatureMover(658.0, 459.0, face).apply { opacity = 0.0 }
            drawSprites += sprite
            layer.add(sprite)
        }
    }

    /** Builds the one-millisecond timeline that only initializes the animation engine. */
    private fun warmUpTimeline(complete: () -> Unit): SequentialAnimation {
        return SequentialAnimation(
            ParallelAnimation(drawSprites.map { sprite ->
                MovementAnimation(
                    componentView = sprite, fromX = sprite.posX, toX = sprite.posX,
                    fromY = sprite.posY, toY = sprite.posY, duration = 1, persist = false
                )
            }),
            DelayAnimation(1)
        ).apply { onFinished = { complete() } }
    }

    /** Marks the warm-up as done and gives the input back. */
    private fun finishWarmUp() {
        drawWarmupFinished = true
        preparedDrawWarmup = null
        drawAnimationRunning = false
        isDrawingCard = false
        refreshSelectionStyles()
    }

    /** Plays the timeline unless a newer presentation replaced this one; completes if it cannot play. */
    private fun playUnlessStale(version: Int, timeline: SequentialAnimation, complete: () -> Unit) {
        if (version == presentationVersion && !playAnimation(timeline)) complete()
    }

    /**
     * Presents an already initialized game's cards one at a time.
     *
     * Call this after the scene has been shown, for example in [onSceneShown].
     * The host creates the game and supplies its actual display snapshot.
     * This method only animates copied display data: it never shuffles,
     * distributes entity cards, changes AP or starts a service-layer turn.
     * All inputs and private hand faces stay unavailable until completion.
     *
     * @param state Actual display state after the service initialized the game.
     * @param dealingOrder Player indices in the service's dealing order.
     * @param onFinished Called once when the final snapshot is displayed.
     * It is not called when [render] interrupts the animation.
     * @throws IllegalArgumentException if the order is not a permutation of
     * the player indices or the active player's hand count is inconsistent.
     */
    fun animateGameStart(
        state: GameTableState,
        dealingOrder: List<Int> = state.players.indices.toList(),
        onFinished: () -> Unit = {}
    ) {
        prepareGameStart(state, dealingOrder, onFinished).invoke()
    }

    /**
     * Clears any old hand faces before a startup table becomes visible.
     *
     * The returned one-shot callback starts movement after [onSceneShown].
     * This separates privacy-safe preparation from frontend readiness.
     * A subsequent [render] or preparation invalidates that callback.
     *
     * @param state Actual state of an initialized game.
     * @param dealingOrder Stable player indices in the supplied dealing order.
     * @param onFinished Invoked once after the requested presentation completes.
     * @return A callback to invoke when the prepared scene is ready.
     * @throws IllegalArgumentException if order or active hand data is invalid.
     */
    fun prepareGameStart(
        state: GameTableState,
        dealingOrder: List<Int> = state.players.indices.toList(),
        onFinished: () -> Unit = {}
    ): () -> Unit {
        val presentation = GameStartPresentation(state, dealingOrder)
        cancelGameStart()
        cancelCardPresentation()
        val version = presentationVersion
        isStartingGame = presentation.steps.isNotEmpty()
        var completed = false
        val complete: () -> Unit = {
            if (!completed && version == presentationVersion) {
                completed = true
                dealAnimationRunning = false
                isStartingGame = false
                preparedStartAnimation = null
                renderFrame(presentation.finalState)
                onFinished()
            }
        }
        var prepared: SequentialAnimation? = null
        renderFrame(presentation.initialState) {
            if (presentation.steps.isNotEmpty()) {
                prepared = prepareDealTimeline(presentation, version, complete)
            }
        }
        val timeline = prepared
        preparedStartAnimation = timeline
        var started = false
        return fun() {
            if (started || version != presentationVersion) return
            started = true
            if (timeline == null) {
                complete()
            } else {
                // A target-free frontend round trip also protects an already
                // visible scene whose prepared components have just changed.
                val ready = DelayAnimation(120).apply {
                    this.onFinished = {
                        if (version == presentationVersion && !playAnimation(timeline)) {
                            complete()
                        }
                    }
                }
                dealAnimationRunning = true
                if (!playAnimation(ready)) complete()
            }
        }
    }

    /**
     * Displays a rejected action and enables another selection.
     *
     * Use this when a service rejects a request without changing the game.
     * If game data changed, supply the resulting snapshot through [render].
     *
     * @param message Player-facing explanation provided by the host.
     */
    fun showActionError(message: String) {
        if (isStartingGame) return
        waitingForRefresh = false
        selection.reset()
        highlightedAction = null
        instructionLabel.text = message
        refreshSelectionStyles()
    }

    /** Hides the empty-pile notice and invalidates its timeout. */
    fun dismissPublicationNotice() {
        publicationNoticeVersion++
        publicationNoticeDelay = null
        if (emptyPublicationNotice.isVisible) emptyPublicationNotice.isVisible = false
    }

    private fun requestPublications(playerIndex: Int) {
        if (isStartingGame || isDrawingCard || waitingForRefresh) return
        val player = tableState?.players?.getOrNull(playerIndex) ?: return
        if (player.publications.all { it.isEmpty() }) {
            showEmptyPublicationNotice()
        } else {
            val callback = onPublicationsRequested ?: return
            dismissPublicationNotice()
            callback(playerIndex, player.publications.map { it.toList() })
        }
    }

    private fun showEmptyPublicationNotice() {
        publicationNoticeVersion++
        val version = publicationNoticeVersion
        if (!emptyPublicationNotice.isVisible) emptyPublicationNotice.isVisible = true
        val timeout = DelayAnimation(3000).apply {
            onFinished = {
                if (version == publicationNoticeVersion) dismissPublicationNotice()
            }
        }
        publicationNoticeDelay = timeout
        if (!playAnimation(timeout)) dismissPublicationNotice()
    }

    /** Builds a frame off-screen and commits its complete root list once. */
    private fun renderFrame(
        state: GameTableState,
        showDrawPile: Boolean = true,
        beforeCommit: () -> Unit = {}
    ) {
        resetFrameState(state)

        val components = mutableListOf<ComponentView>()
        stagedFrame = components

        try {
            prepareFrameLayers(state)
            drawFrameContent(state, showDrawPile)
            beforeCommit()
            refreshSelectionStyles()
        } finally {
            stagedFrame = null
        }

        clearComponents()
        addComponents(components)
    }

    /**
     * Resets all temporary frame and selection state before rendering.
     */
    private fun resetFrameState(state: GameTableState) {
        dismissPublicationNotice()
        tableState = state
        selection.reset()
        highlightedAction = null
        waitingForRefresh = false

        targetCards.clear()
        researchButtons.clear()
        researchHighlights.clear()
        researchPileWidgets.clear()
        literatureViews.clear()

        discardFace = null
        discardEmptyLabel = null
        discardCountLabel = null
        researchDeckMask = null

        actionWidgets.clear()
        publicationButtons.clear()
        nextButton = null
        nextButtonDisabled = null

        deckLayers.clear()
        drawSprites.clear()
        instructionLabel.text = ""
    }

    /**
     * Prepares the animation layer and invisible card sprites.
     */
    private fun prepareFrameLayers(state: GameTableState) {
        val layer = Pane<ComponentView>(
            posX = 0, posY = 0, width = 1440, height = 900,
            visual = ColorVisual.TRANSPARENT
        ).apply {
            zIndex = TABLE_HAND_AND_DRAW_Z
            isDisabled = true
        }
        animationLayer = layer

        prepareCardSprites(state, layer)
        prepareHandLayer()
        warmCardArtwork()
    }

    /**
     * Creates invisible card sprites at their actual animation start positions.
     */
    private fun prepareCardSprites(
        state: GameTableState,
        layer: Pane<ComponentView>
    ) {
        val knownFaces = state.handCards + state.literature

        repeat(13) { index ->
            val face = knownFaces.getOrNull(index)
                ?: CardFaceState(CardSuit.SPADES, CardValue.TWO)

            val position = when {
                index < state.handCards.size ->
                    handCardX(index, state.handCards.size) to 797.0

                index < knownFaces.size ->
                    literatureCardX(index - state.handCards.size) to 293.0

                else -> 658.0 to 459.0
            }

            val sprite = literatureMover(
                position.first,
                position.second,
                face
            ).apply {
                opacity = 0.0
                zIndex = 3000
            }

            drawSprites += sprite
            layer.add(sprite)
        }

        val mask = image(
            657.0, 455.0, 69.0, 100.0, "card-back.png"
        ).apply {
            zIndex = 2000
            opacity = 0.0
        }

        researchDeckMask = mask
        layer.add(mask)

        addFrameComponents(layer)
    }

    /**
     * Creates the layer containing the player's hand.
     */
    private fun prepareHandLayer() {
        val hand = Pane<GameCardView>(
            posX = 365, posY = 794, width = 480, height = 102,
            visual = ColorVisual.TRANSPARENT
        ).apply {
            zIndex = TABLE_HAND_AND_DRAW_Z
        }

        handLayer = hand
        addFrameComponents(hand)
    }

    /**
     * Warms the same face artwork used during draws before the first click.
     */
    private fun warmCardArtwork() {
        addFrameComponents(
            Label(
                width = 1,
                height = 1,
                text = "",
                visual = CompoundVisual(
                    CardSuit.entries.flatMap { suit ->
                        CardValue.entries.map { value ->
                            ImageVisual(
                                "images/card-faces/" +
                                        "${suit.name.lowercase()}-" +
                                        "${value.name.lowercase()}.svg"
                            )
                        }
                    }
                )
            ).apply {
                opacity = 0.0
                isDisabled = true
            }
        )
    }

    /**
     * Draws all game elements into the staged frame.
     */
    private fun drawFrameContent(
        state: GameTableState,
        showDrawPile: Boolean
    ) {
        drawTable()
        drawHeader(state)
        drawPlayers(state)
        drawLiterature(state)
        drawDrawAndDiscardPiles(state, showDrawPile)
        drawHand(state)

        if (isStartingGame) {
            drawPreparedActions()
        } else {
            drawActions()
        }

        drawDrawnChoices(state)
        addFrameComponents(instructionLabel)

        if (!isStartingGame) {
            drawEndTurnButton(state)
        }

        addFrameComponents(emptyPublicationNotice)
    }

    /**
     * Creates the button used to finish the current turn.
     */
    private fun drawEndTurnButton(state: GameTableState) {
        val next = Button(
            posX = 937,
            posY = 833,
            width = 185,
            height = 45,
            text = "Weiter",
            font = tableFont(
                18,
                "#12352B",
                Font.FontWeight.SEMI_BOLD
            ),
            visual = fill("#FFC83D", 8, true)
        )

        next.isDisabled = !state.canEndTurn || onEndTurn == null
        next.isVisible = state.canEndTurn
        next.onMouseClicked = {
            if (tableState?.canEndTurn == true) {
                submit(onEndTurn)
            }
        }

        nextButton = next
        addFrameComponents(next)
    }


    /** Adds to the pending frame instead of remapping the live scene after each widget. */
    private fun addFrameComponents(vararg components: ComponentView) {
        val pending = checkNotNull(stagedFrame) { "Components must be drawn inside a frame." }
        pending.addAll(components)
    }

    /** Cancels stale startup callbacks when a newer host snapshot arrives. */
    private fun cancelGameStart() {
        presentationVersion++
        val wasPlaying = dealAnimationRunning
        dealAnimationRunning = false
        isStartingGame = false
        preparedStartAnimation = null
        if (wasPlaying) stopAllAnimations()
    }

    /** Cancels stale presentation callbacks when a newer host snapshot arrives. */
    private fun cancelCardPresentation() {
        presentationVersion++
        val wasPlaying = dealAnimationRunning || drawAnimationRunning
        dealAnimationRunning = false
        drawAnimationRunning = false
        isStartingGame = false
        isDrawingCard = false
        preparedStartAnimation = null
        preparedDrawAnimation = null
        preparedResearchAnimation = null
        preparedDrawWarmup = null
        if (wasPlaying) stopAllAnimations()
    }

    /** Only presents a completed service update; it never draws or spends AP. */
    private fun isSingleCardDraw(before: GameTableState, after: GameTableState): Boolean {
        if (
            before.currentPlayerIndex != after.currentPlayerIndex ||
            before.players.size != after.players.size
        ) return false

        if (
            after.handCards.size != before.handCards.size + 1 ||
            after.handCards.dropLast(1) != before.handCards
        ) return false

        if (
            after.drawCount != before.drawCount - 1 ||
            after.actionPoints != before.actionPoints - 1
        ) return false

        if (
            after.literature != before.literature ||
            after.discardCount != before.discardCount ||
            after.discardTop != before.discardTop
        ) return false

        return before.players.indices.all { index ->
            val old = before.players[index]
            val new = after.players[index]
            val added = if (index == before.currentPlayerIndex) 1 else 0

            old.name == new.name &&
                    new.handCount == old.handCount + added &&
                    old.research == new.research &&
                    old.publications == new.publications
        }
    }

    /** Animates only leaf artwork while keeping all table and hand components mounted. */
    private fun animateCardDraw(after: GameTableState) {
        cancelCardPresentation()
        val version = presentationVersion
        isDrawingCard = true
        waitingForRefresh = false
        highlightedAction = null
        selection.reset()
        val hand = requireNotNull(handLayer)
        val layer = requireNotNull(animationLayer)
        prepareDrawLayer(layer)
        val previousViews = hand.components.toList()
        addDrawnCardView(hand, after)
        val views = hand.components.toList()
        val movements = drawMovements(after, previousViews, hand, layer)
        hideReplacedArtwork(after, previousViews)
        instructionLabel.text = ""
        refreshSelectionStyles()
        var completed = false
        val complete: () -> Unit = {
            if (!completed && version == presentationVersion) {
                completed = true
                settleCardDraw(after, hand, views, layer)
            }
        }
        val timeline = SequentialAnimation(
            ParallelAnimation(movements)
        ).apply { onFinished = { complete() } }
        preparedDrawAnimation = timeline
        layer.opacity = 1.0
        val ready = DelayAnimation(32).apply {
            onFinished = { playUnlessStale(version, timeline, complete) }
        }
        drawAnimationRunning = true
        if (!playAnimation(ready)) complete()
    }

    /** Hides the animation layer and the deck mask until the draw movement starts. */
    private fun prepareDrawLayer(layer: Pane<ComponentView>) {
        if (layer.opacity != 0.0) layer.opacity = 0.0
        if (layer.zIndex != TABLE_HAND_AND_DRAW_Z) layer.zIndex = TABLE_HAND_AND_DRAW_Z
        researchDeckMask?.let { if (it.opacity != 0.0) it.opacity = 0.0 }
    }

    /** Mounts the real card view of the newly drawn card, still invisible and disabled. */
    private fun addDrawnCardView(hand: Pane<GameCardView>, after: GameTableState) {
        val cardToX = handCardX(after.handCards.lastIndex, after.handCards.size) - hand.posX
        val cardToY = 797.0 - hand.posY
        val mover = GameCardView(
            cardToX, cardToY, after.handCards.last()
        ).apply {
            opacity = 0.0
            isDisabled = true
            onCardClicked = { chooseTarget(GameTarget.Hand(after.handCards.lastIndex)) }
        }
        hand.add(mover)
        targetCards += GameTarget.Hand(after.handCards.lastIndex) to mover
    }

    /** Creates one movement per hand card; the new card starts at the draw pile. */
    private fun drawMovements(
        after: GameTableState,
        previousViews: List<GameCardView>,
        hand: Pane<GameCardView>,
        layer: Pane<ComponentView>
    ): List<MovementAnimation<*>> {
        return after.handCards.mapIndexed { index, card ->
            val fromX = if (index < previousViews.size) hand.posX + previousViews[index].posX else 658.0
            val fromY = if (index < previousViews.size) hand.posY + previousViews[index].posY else 459.0
            val sprite = drawSpriteFor(index, card, fromX, fromY, layer)
            MovementAnimation(
                componentView = sprite, fromX = fromX, fromY = fromY,
                toX = handCardX(index, after.handCards.size), toY = 797,
                duration = 240, persist = true
            )
        }
    }

    /** Reuses a prepared sprite for the card, or creates one if there are too few. */
    private fun drawSpriteFor(
        index: Int,
        card: CardFaceState,
        fromX: Double,
        fromY: Double,
        layer: Pane<ComponentView>
    ): Label {
        if (index >= drawSprites.size) {
            return literatureMover(fromX, fromY, card).also {
                drawSprites += it
                layer.add(it)
            }
        }
        return drawSprites[index].apply {
            posX = fromX
            posY = fromY
            val path = "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"
            if ((visual as? ImageVisual)?.path != path) visual = ImageVisual(path)
            if (zIndex != 3000) zIndex = 3000
            opacity = 1.0
        }
    }

    /** Hides unused sprites and the old hand views while the sprites are flying. */
    private fun hideReplacedArtwork(after: GameTableState, previousViews: List<GameCardView>) {
        drawSprites.drop(after.handCards.size).forEach { if (it.opacity != 0.0) it.opacity = 0.0 }
        previousViews.forEach { if (it.opacity != 0.0) it.opacity = 0.0 }
    }

    /** Shows the real hand again at the final positions and updates the counters. */
    private fun settleCardDraw(
        after: GameTableState,
        hand: Pane<GameCardView>,
        views: List<GameCardView>,
        layer: Pane<ComponentView>
    ) {
        // Update just the hand positions, never reconstruct the scene.
        views.forEachIndexed { index, view ->
            val x = handCardX(index, after.handCards.size) - hand.posX
            if (view.posX != x) view.posX = x
            if (view.opacity != 1.0) view.opacity = 1.0
        }
        layer.opacity = 0.0
        drawAnimationRunning = false
        isDrawingCard = false
        preparedDrawAnimation = null
        tableState = after
        updateCardCounters(after)
        refreshSelectionStyles()
    }
    /** Presents only a validated, completed service update; the model is never changed here. */
    private fun animateResearch(transition: ResearchTransition) {
        cancelCardPresentation()
        val version = presentationVersion
        val hand = requireNotNull(handLayer)
        val layer = requireNotNull(animationLayer)
        val previousHand = hand.components.toList()
        if (previousHand.size != transition.before.handCards.size || literatureViews.size < 6) {
            renderFrame(transition.after)
            return
        }
        isDrawingCard = true
        waitingForRefresh = false
        highlightedAction = null
        layer.opacity = 0.0
        if (layer.zIndex != TABLE_FOREGROUND_Z) layer.zIndex = TABLE_FOREGROUND_Z
        val movements = researchMovements(transition, previousHand)
        hideResearchArtwork(transition, previousHand)
        prepareResearchLiterature(transition)
        selection.reset()
        instructionLabel.text = ""
        refreshSelectionStyles()
        var completed = false
        val complete: () -> Unit = {
            if (!completed && version == presentationVersion) {
                completed = true
                settleResearch(transition, previousHand[transition.handIndex])
            }
        }
        val timeline = SequentialAnimation(ParallelAnimation(movements)).apply {
            onFinished = { complete() }
        }
        preparedResearchAnimation = timeline
        val ready = DelayAnimation(16).apply {
            onFinished = { playUnlessStale(version, timeline, complete) }
        }
        drawAnimationRunning = true
        layer.opacity = 1.0
        if (!playAnimation(ready)) complete()
    }

    /** Hides the real hand and literature cards while their copies fly. */
    private fun hideResearchArtwork(transition: ResearchTransition, previousHand: List<GameCardView>) {
        previousHand.forEach { if (it.opacity != 0.0) it.opacity = 0.0 }
        if (transition.discardedLiterature != null) {
            literatureViews.take(transition.before.literature.size).forEach {
                if (it.opacity != 0.0) it.opacity = 0.0
            }
        }
    }

    /** Uses one native parallel timeline for the hand, literature and optional outgoing oldest card. */
    private fun researchMovements(
        transition: ResearchTransition,
        previousHand: List<GameCardView>
    ): List<Animation> {
        val before = transition.before
        val after = transition.after
        val discarded = transition.discardedLiterature
        val plannedCards = before.handCards +
                (if (discarded == null) emptyList() else before.literature) +
                listOfNotNull(transition.drawnCard)
        val flight = SpriteFlight(drawSprites, plannedCards)
        moveResearchHand(flight, transition, previousHand)
        if (discarded != null) moveLiteratureLeft(flight, before)
        transition.drawnCard?.let { card ->
            flight.move(card, 658.0, 459.0, literatureCardX(after.literature.lastIndex), 293.0, aboveDeck = false)
        }
        flight.hideUnused()
        researchDeckMask?.let { mask ->
            val opacity = if (transition.drawnCard == null) 0.0 else 1.0
            if (mask.opacity != opacity) mask.opacity = opacity
        }
        return flight.movements
    }

    /** Moves the played card to its research pile and closes the gap in the hand. */
    private fun moveResearchHand(
        flight: SpriteFlight,
        transition: ResearchTransition,
        previousHand: List<GameCardView>
    ) {
        val hand = requireNotNull(handLayer)
        val before = transition.before
        val seat = stableSeats(before.players.size)[before.currentPlayerIndex]
        val pile = pilePosition(seat, SUITS.indexOf(transition.card.suit), false)
        previousHand.forEachIndexed { index, view ->
            val remainingIndex = if (index < transition.handIndex) index else index - 1
            val toX = if (index == transition.handIndex) pile.first.toDouble()
            else handCardX(remainingIndex, transition.after.handCards.size)
            val toY = if (index == transition.handIndex) pile.second - 12.0 else 797.0
            flight.move(before.handCards[index], hand.posX + view.posX, hand.posY + view.posY, toX, toY)
        }
    }

    /** Moves the oldest literature card to the discard pile and the others one slot to the left. */
    private fun moveLiteratureLeft(flight: SpriteFlight, before: GameTableState) {
        before.literature.forEachIndexed { index, card ->
            val toX = if (index == 0) 771.0 else literatureCardX(index - 1)
            val toY = if (index == 0) 459.0 else 293.0
            flight.move(card, literatureCardX(index), 293.0, toX, toY)
        }
    }

    /** Hands out the prepared sprites of one research flight and records their movements. */
    private class SpriteFlight(sprites: List<Label>, plannedCards: List<CardFaceState>) {
        private val unused = sprites.toMutableList()
        private val remainingPaths = plannedCards.groupingBy { facePath(it) }.eachCount().toMutableMap()

        /** The movements created so far, to be played in parallel. */
        val movements = mutableListOf<Animation>()

        private fun facePath(card: CardFaceState) =
            "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"

        /** Flies the card's artwork from one position to another. */
        fun move(
            card: CardFaceState,
            fromX: Double,
            fromY: Double,
            toX: Double,
            toY: Double,
            aboveDeck: Boolean = true
        ) {
            val path = facePath(card)
            reservePath(path)
            val sprite = takeSprite(path, fromX, fromY)
            if (sprite.posX != fromX) sprite.posX = fromX
            if (sprite.posY != fromY) sprite.posY = fromY
            if ((sprite.visual as? ImageVisual)?.path != path) sprite.visual = ImageVisual(path)
            val level = if (aboveDeck) 3000 else 1000
            if (sprite.zIndex != level) sprite.zIndex = level
            if (sprite.opacity != 1.0) sprite.opacity = 1.0
            movements += MovementAnimation(
                componentView = sprite, fromX = fromX, fromY = fromY,
                toX = toX, toY = toY, duration = 280, persist = true
            )
        }

        /** Hides every sprite that no card needed. */
        fun hideUnused() {
            unused.forEach { if (it.opacity != 0.0) it.opacity = 0.0 }
        }

        private fun reservePath(path: String) {
            val remaining = requireNotNull(remainingPaths[path]) - 1
            if (remaining == 0) remainingPaths.remove(path) else remainingPaths[path] = remaining
        }

        private fun takeSprite(path: String, fromX: Double, fromY: Double): Label {
            val matching = unused.filter { (it.visual as? ImageVisual)?.path == path }
            val sprite = matching.firstOrNull { it.posX == fromX && it.posY == fromY }
                ?: matching.firstOrNull()
                // Never overwrite artwork still reserved for a later card in this same flight.
                ?: unused.first { isFree(it) }
            unused.remove(sprite)
            return sprite
        }

        private fun isFree(candidate: Label): Boolean {
            val candidatePath = (candidate.visual as? ImageVisual)?.path
            val reserved = candidatePath?.let { remainingPaths[it] } ?: 0
            return unused.count { (it.visual as? ImageVisual)?.path == candidatePath } > reserved
        }
    }

    /** Changes just the new face while its retained slot is still covered by the flying artwork. */
    private fun prepareResearchLiterature(transition: ResearchTransition) {
        val drawn = transition.drawnCard ?: return
        if (transition.discardedLiterature != null) {
            val oldest = literatureViews.removeAt(0)
            literatureViews.add(oldest)
        }
        val destination = literatureViews[transition.after.literature.lastIndex]
        if (destination.card != drawn) destination.card = drawn
    }

    /** Commits retained widgets after the client-side flight, without rebuilding any scene roots. */
    private fun settleResearch(transition: ResearchTransition, playedView: GameCardView) {
        val after = transition.after
        val hand = requireNotNull(handLayer)
        hand.remove(playedView)
        targetCards.removeAll { it.first is GameTarget.Hand }
        hand.components.forEachIndexed { index, view ->
            val x = handCardX(index, after.handCards.size) - hand.posX
            if (view.posX != x) view.posX = x
            if (view.opacity != 1.0) view.opacity = 1.0
            val target = GameTarget.Hand(index)
            view.onCardClicked = { chooseTarget(target) }
            targetCards += target to view
        }
        if (transition.drawnCard != null) settleLiterature(after)
        val target = GameTarget.Research(after.currentPlayerIndex, transition.card.suit)
        researchPileWidgets[target]?.let { widgets ->
            val cards = after.players[after.currentPlayerIndex].research[transition.card.suit].orEmpty()
            val top = cards.last()
            widgets.top.text = top.value.toString() + top.suit
            widgets.count.text = "${cards.size} Karten"
            if (widgets.count.posY != widgets.y + 48.0) widgets.count.posY = widgets.y + 48.0
        }
        if (transition.discardedLiterature != null) {
            discardFace?.let { face ->
                val card = requireNotNull(after.discardTop)
                val path = "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"
                if ((face.visual as? ImageVisual)?.path != path) face.visual = ImageVisual(path)
                if (face.opacity != 1.0) face.opacity = 1.0
            }
            discardEmptyLabel?.let { if (it.opacity != 0.0) it.opacity = 0.0 }
            discardCountLabel?.let {
                it.text = "${after.discardCount} Karten"
                if (it.opacity != 1.0) it.opacity = 1.0
            }
        }
        tableState = after
        updateCardCounters(after)
        // One nonanimated parent-opacity change hides all movers without thirteen scene mappings.
        animationLayer?.opacity = 0.0
        drawAnimationRunning = false
        isDrawingCard = false
        preparedResearchAnimation = null
        refreshSelectionStyles()
    }

    /** Rebinds surviving literature cards and rotates the former oldest slot into the new rightmost one. */
    private fun settleLiterature(after: GameTableState) {
        targetCards.removeAll { it.first is GameTarget.Literature }
        literatureViews.forEachIndexed { index, view ->
            val x = literatureCardX(index)
            if (view.posX != x) view.posX = x
            val visible = index < after.literature.size
            val opacity = if (visible) 1.0 else 0.0
            if (view.opacity != opacity) view.opacity = opacity
            if (visible) {
                val target = GameTarget.Literature(index)
                view.onCardClicked = { chooseTarget(target) }
                targetCards += target to view
            } else {
                if (!view.isDisabled) view.isDisabled = true
                view.onCardClicked = null
            }
        }
    }

    /** Updates only counters and flags supplied by the accepted service snapshot. */
    private fun updateCardCounters(after: GameTableState) {
        actionPointsLabel?.text = "Aktionspunkte: ${after.actionPoints} / 2"
        handTitleLabel?.text = "Handkarten von ${after.players[after.currentPlayerIndex].name} " +
            "(${after.handCards.size}/6)"
        drawCountLabel?.let {
            val value = "${after.drawCount} Karten"
            if (it.text != value) it.text = value
        }
        lastRoundLabel?.let {
            val value = if (after.lastRound) "Schlussrunde" else ""
            if (it.text != value) it.text = value
        }
        deckLayers.forEach { (minimum, view) ->
            val visible = after.drawCount >= minimum
            if (view.isVisible != visible) view.isVisible = visible
        }
        nextButton?.let { if (it.isVisible != after.canEndTurn) it.isVisible = after.canEndTurn }
    }

    /** Shared literature slot coordinates for static cards and native leaf artwork. */
    private fun literatureCardX(index: Int): Double = 378.0 + index * 77

    /**
     * Prepares one client-side timeline with stable targets for the whole deal.
     *
     * Each card has one movement at its final size and angle. Future cards wait
     * underneath the deck cover, avoiding fade, scale and rotation updates.
     * Arrivals hand off to stable targets during a short client-side pause.
     * The action panel stays visible without interactive controls during the deal.
     */
    private fun prepareDealTimeline(
        presentation: GameStartPresentation,
        version: Int,
        onFinished: () -> Unit
    ): SequentialAnimation {
        val animations = mutableListOf<Animation>()
        val layer = requireNotNull(animationLayer)
        presentation.steps.forEach { step ->
            val destination = dealDestination(step, presentation.finalState)
            val settled: ComponentView
            val mover = if (step.playerIndex != null) {
                val count = presentation.finalState.players[step.playerIndex].handCount
                val seat = stableSeats(presentation.finalState.players.size)[step.playerIndex]
                val position = step.cardIndex + (5.0 - count) / 2.0
                val angle = hiddenHandAngle(seat, position)
                val center = hiddenHandCenter(seat, step.cardIndex, count)
                settled = hiddenHandBack(center.first, center.second, angle).apply {
                    isVisible = false
                }
                hiddenHandBack(690.0, 507.0, angle)
            } else {
                val index = requireNotNull(step.literatureIndex)
                settled = GameCardView(
                    378.0 + index * 77, 293.0, presentation.finalState.literature[index]
                ).apply {
                    opacity = 0.0
                    isDisabled = true
                }
                literatureMover(658.0, 459.0, presentation.finalState.literature[index])
            }
            layer.add(mover)
            layer.add(settled)
            val duration = (hypot(
                destination.first - mover.posX, destination.second - mover.posY
            ) / 1.05).roundToInt().coerceIn(370, 550)
            val movement = MovementAnimation(
                componentView = mover,
                fromX = mover.posX, fromY = mover.posY,
                toX = destination.first, toY = destination.second,
                duration = duration, persist = false
            )
            movement.onFinished = {
                if (version == presentationVersion && isStartingGame) {
                    mover.isVisible = false
                    if (settled is GameCardView) settled.opacity = 1.0 else settled.isVisible = true
                    tableState = step.state
                }
            }
            animations += movement
            animations += DelayAnimation(350)
        }
        return SequentialAnimation(animations).apply {
            this.onFinished = { onFinished() }
        }
    }

    /** Uses final fan positions so previously dealt cards never jump between rounds. */
    private fun dealDestination(step: GameStartStep, finalState: GameTableState): Pair<Double, Double> {
        val literatureIndex = step.literatureIndex
        if (literatureIndex != null) return (378.0 + literatureIndex * 77) to 293.0
        val playerIndex = requireNotNull(step.playerIndex)
        val seat = stableSeats(finalState.players.size)[playerIndex]
        val count = finalState.players[playerIndex].handCount
        val center = hiddenHandCenter(seat, step.cardIndex, count)
        return (center.first - 15.0) to (center.second - 22.5)
    }

    /** Uses cached face artwork matching the final card without adding child components. */
    private fun literatureMover(x: Double, y: Double, card: CardFaceState): Label {
        return Label(
            posX = x, posY = y, width = 64, height = 96, text = "",
            visual = ImageVisual(
                "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"
            )
        ).apply { isDisabled = true }
    }

    /**
     * Shows the disabled action panel as cached artwork during preparation.
     * Transparent native text keeps the same captions available to text readers.
     */
    private fun drawPreparedActions() {
        addFrameComponents(Label(
            posX = 1220, posY = 119, width = 192, height = 716,
            text = "Spielaktionen\n" + GameAction.entries.joinToString("\n") {
                "${it.caption}: ${it.cost} AP"
            },
            font = Font(size = 14, color = Color(0, 0, 0, 0), family = "Inter"),
            isWrapText = true,
            visual = ImageVisual("images/preparation-actions.svg")
        ).apply { isDisabled = true })
    }

    /** Draws concentric ellipses without the cropping caused by image-cover scaling. */
    private fun drawTable() {
        addFrameComponents(
            Label(
                posX = 53.34, posY = 66.0, width = 1076.0, height = 691.59,
                text = "", visual = ColorVisual(Color("#9B7B4F")).apply {
                    style.borderRadius = BorderRadius.FULL
                }
            ).apply { isDisabled = true },
            Label(
                posX = 64.84, posY = 78.14, width = 1053.0, height = 667.31,
                text = "", visual = ColorVisual(Color("#118558")).apply {
                    style.borderRadius = BorderRadius.FULL
                }
            ).apply { isDisabled = true },
            Label(
                posX = 1200, posY = 104, width = 232, height = 764,
                text = "", visual = fill("#223B38", 20)
            )
        )
    }

    /** Shows the game title, active player, AP and optional final-round status. */
    private fun drawHeader(state: GameTableState) {
        addFrameComponents(
            Label(
                posX = 8, posY = 16, width = 650, height = 36,
                text = "Exzellente Informatik-Forschung",
                font = tableFont(28, weight = Font.FontWeight.BOLD),
                alignment = Alignment.CENTER_LEFT
            ),
            text(
                790, 23, 355, 32,
                if (isStartingGame) "Karten werden verteilt …" else
                    "Am Zug: " + state.players[state.currentPlayerIndex].name,
                tableFont(20, "#FFC83D", Font.FontWeight.BOLD)
            ),
            text(
                1200, 23, 232, 35,
                if (isStartingGame) "Spiel wird vorbereitet" else
                    "Aktionspunkte: " + state.actionPoints + " / 2",
                tableFont(20, weight = Font.FontWeight.BOLD)
            ).also { actionPointsLabel = it },
            text(
                1200, 63, 232, 26,
                if (state.lastRound) "Schlussrunde" else "",
                tableFont(16, "#FFC83D", Font.FontWeight.SEMI_BOLD)
            ).also { lastRoundLabel = it }
        )
    }

    /** Displays player identities, public piles and opponents' card backs. */
    private fun drawPlayers(state: GameTableState) {
        val seats = stableSeats(state.players.size)
        state.players.forEachIndexed { playerIndex, player ->
            val seat = seats[playerIndex]
            val active = !isStartingGame && playerIndex == state.currentPlayerIndex
            drawPlayerLabel(seat, player.name, active)
            if (!isStartingGame) drawPlayerPiles(playerIndex, player, seat)
            if (!active) drawHiddenHand(seat, player.handCount)
        }
    }

    /** Top-left corner of the player marker for the given seat. */
    private fun circlePosition(seat: Int): Pair<Int, Int> = when (seat) {
        0 -> 538 to 708
        1 -> 21 to 343
        2 -> 538 to 47
        else -> 1084 to 343
    }

    /** Draws the player marker and the player's name. */
    private fun drawPlayerLabel(seat: Int, name: String, active: Boolean) {
        val circle = circlePosition(seat)
        addFrameComponents(
            image(
                circle.first.toDouble(), circle.second.toDouble(), 64.0, 64.0,
                if (active) "player-active.png" else "player-inactive.png"
            )
        )
        val besideCircle = seat == 0 || seat == 2
        val nameWidth = if (besideCircle) 145 else 106
        val nameHeight = if (besideCircle) 40 else 36
        val nameX = if (besideCircle) circle.first + 76 else circle.first + 32 - nameWidth / 2
        val nameY = if (besideCircle) circle.second + (64 - nameHeight) / 2 else
            circle.second - nameHeight - 12
        addFrameComponents(
            text(
                nameX, nameY, nameWidth, nameHeight,
                name,
                tableFont(24, if (active) "#FFC83D" else "#F8FFF9", Font.FontWeight.BOLD)
            ).apply {
                alignment = if (besideCircle) Alignment.CENTER_LEFT else Alignment.CENTER
                isWrapText = false
            }
        )
    }

    /** Draws the four research piles and the publication pile of one player. */
    private fun drawPlayerPiles(playerIndex: Int, player: PlayerTableState, seat: Int) {
        SUITS.forEachIndexed { suitIndex, suit ->
            val position = pilePosition(seat, suitIndex, false)
            val cards = player.research[suit].orEmpty()
            val target = GameTarget.Research(playerIndex, suit)
            val button = pile(
                position.first, position.second,
                suitCaption(suit), cards, researchTarget = target
            ) { event -> onResearchPileClicked(target, event) }
            researchButtons += target to button
        }
        val publicationPosition = pilePosition(seat, 0, true)
        val publication = pile(
            publicationPosition.first, publicationPosition.second,
            "Publ.", player.publications.flatten(), publication = true
        ) {
            requestPublications(playerIndex)
        }
        publicationButtons += publication to player.publications.all { it.isEmpty() }
    }

    /** Right click or no chosen action inspects the pile; otherwise it is the chosen target. */
    private fun onResearchPileClicked(target: GameTarget.Research, event: MouseEvent) {
        when (event.button) {
            MouseButtonType.RIGHT_BUTTON -> inspectResearch(target)
            MouseButtonType.LEFT_BUTTON -> if (selection.selectedAction == null) {
                inspectResearch(target)
            } else {
                chooseTarget(target)
            }
            else -> Unit
        }
    }
    /** Draws the shared literature from oldest on the left to newest on the right. */
    private fun drawLiterature(state: GameTableState) {
        addFrameComponents(
            text(378, 258, 127, 28, "Literatur",
                tableFont(16, weight = Font.FontWeight.BOLD)).apply {
                alignment = Alignment.CENTER_LEFT
            },
            text(
                378, 397, 280, 25, "Älteste links · Neueste rechts",
                tableFont(12, "#F8FFF9", Font.FontWeight.BOLD)
            ).apply { alignment = Alignment.CENTER_LEFT }
        )
        val slotCount = if (!isStartingGame &&
            (state.handCards.isNotEmpty() || state.literature.isNotEmpty())) 6 else state.literature.size
        val unusedFace = CardSuit.entries.asSequence().flatMap { suit ->
            CardValue.entries.asSequence().map { CardFaceState(suit, it) }
        }.first { it !in state.handCards && it !in state.literature }
        repeat(slotCount) { index ->
            val card = state.literature.getOrNull(index)
            val view = GameCardView(378.0 + index * 77, 293.0, card ?: unusedFace).apply {
                opacity = if (card == null) 0.0 else 1.0
                isDisabled = card == null
                if (card != null) onCardClicked = { chooseTarget(GameTarget.Literature(index)) }
            }
            literatureViews += view
            if (card != null) targetCards += GameTarget.Literature(index) to view
            addFrameComponents(view)
        }
    }

    /** Displays deck counts, card backs and the visible discard card. */
    private fun drawDrawAndDiscardPiles(state: GameTableState, showDrawPile: Boolean) {
        addFrameComponents(
            text(627, 425, 120, 27, "Nachziehstapel", tableFont(12)),
            text(746, 425, 118, 27, "Ablagestapel", tableFont(12))
        )
        addBorderedBox(635, 447, 104, 116, "#22463B", "#7AC7B0", 12)
        addBorderedBox(751, 447, 104, 116, "#22463B", "#7AC7B0", 12)
        drawDeck(state, showDrawPile)
        drawDiscard(state)
    }

    /** Displays the stacked card backs of the draw pile and its counter. */
    private fun drawDeck(state: GameTableState, showDrawPile: Boolean) {
        addBorderedBox(651, 459, 64, 96, "#155E75", "#F7F1E3", 8).forEach {
            it.isVisible = showDrawPile && state.drawCount > 1
            deckLayers += 2 to it
        }
        addBorderedBox(654, 459, 64, 96, "#1D83A6", "#F7F1E3", 8).forEach {
            it.isVisible = showDrawPile && state.drawCount > 2
            deckLayers += 3 to it
        }
        val deckCover = image(657.0, 455.0, 69.0, 100.0, "card-back.png").apply {
            zIndex = TABLE_DECK_Z
            isVisible = showDrawPile && state.drawCount > 0
        }
        addFrameComponents(deckCover)
        deckLayers += 1 to deckCover
        val counter = text(
            635, 563, 112, 20,
            if (isStartingGame) "wird verteilt" else state.drawCount.toString() + " Karten",
            tableFont(12, "#C8DFD0")
        )
        drawCountLabel = counter
        addFrameComponents(counter)
    }

    /** Displays the visible discard card or the empty-pile caption. */
    private fun drawDiscard(state: GameTableState) {
        val discard = state.discardTop
        val face = literatureMover(
            771.0, 459.0, discard ?: CardFaceState(CardSuit.SPADES, CardValue.ACE)
        ).apply { opacity = if (discard == null) 0.0 else 1.0 }
        discardFace = face
        val empty = text(751, 480, 104, 55, "0 Karten", tableFont(12)).apply {
            opacity = if (discard == null) 1.0 else 0.0
        }
        discardEmptyLabel = empty
        val count = text(751, 563, 112, 20, state.discardCount.toString() + " Karten",
            tableFont(12, "#C8DFD0")).apply { opacity = if (discard == null) 0.0 else 1.0 }
        discardCountLabel = count
        addFrameComponents(face, empty, count)
    }

    /** Shows the active hand with its title aligned to the box below the player marker. */
    private fun drawHand(state: GameTableState) {
        addBorderedBox(365, 794, 480, 102, "#22463B", "#7AC7B0", 12)
        addFrameComponents(
            Label(
                posX = 365, posY = 774, width = 480, height = 18,
                text = if (isStartingGame) "Handkarten werden verdeckt verteilt" else "Handkarten von " +
                        state.players[state.currentPlayerIndex].name +
                        " (" + state.handCards.size + "/6)",
                font = tableFont(14),
                alignment = Alignment.TOP_LEFT
            ).also { handTitleLabel = it }
        )
        if (isStartingGame) return
        val occupiedWidth = state.handCards.size * 64 +
                (state.handCards.size - 1).coerceAtLeast(0) * 10
        val firstX = 596.0 - occupiedWidth / 2.0
        val hand = requireNotNull(handLayer)
        state.handCards.forEachIndexed { index, card ->
            val target = GameTarget.Hand(index)
            val view = GameCardView(
                handCardX(index, state.handCards.size) - hand.posX,
                797.0 - hand.posY, card
            ).apply { onCardClicked = { chooseTarget(target) } }
            targetCards += target to view
            hand.add(view)
        }
    }

    /** Shows the cards the player can keep during a strategy adjustment. */
    private fun drawDrawnChoices(state: GameTableState) {
        val choices = state.drawnChoices
        if (choices.isEmpty()) return

        addBorderedBox(341, 235, 500, 220, "#12352B", "#7AC7B0", 12)
        addFrameComponents(
            text(
                341, 250, 500, 34, "Eine Karte zum Behalten anklicken",
                tableFont(18, weight = Font.FontWeight.BOLD)
            ).apply { alignment = Alignment.CENTER }
        )
        val occupiedWidth = choices.size * 64 + (choices.size - 1) * 30
        val firstX = 591.0 - occupiedWidth / 2.0
        choices.forEachIndexed { index, card ->
            val target = GameTarget.Drawn(index)
            val view = GameCardView(firstX + index * 94, 335.0, card)
            view.onCardClicked = {
                val callback = onTargetSelected
                if (callback != null) submit { callback(GameAction.ADJUST_STRATEGY, target) }
            }
            targetCards += target to view
            addFrameComponents(view)
        }
    }

    /** Shares the exact centered hand slots between static cards and the draw. */
    private fun handCardX(index: Int, count: Int): Double {
        val occupiedWidth = count * 64 + (count - 1).coerceAtLeast(0) * 10
        return 596.0 - occupiedWidth / 2.0 + index * 74
    }

    /** Creates the six action buttons and their cost captions. */
    private fun drawActions() {
        addFrameComponents(
            text(1220, 119, 192, 34, "Spielaktionen",
                tableFont(18, weight = Font.FontWeight.BOLD))
        )
        GameAction.entries.forEachIndexed { index, action ->
            val x = 1220
            val y = ACTION_TOPS[index]
            val border = Label(
                posX = x, posY = y, width = 192, height = 84,
                text = "", visual = fill("#7AC7B0", 12)
            ).apply { isDisabled = true }
            val button = Button(
                posX = x + 1, posY = y + 1, width = 190, height = 82,
                text = "", visual = fill("#315E50", 11, true)
            )
            val caption = text(
                x + 8, y + 14, 176, 44, action.caption,
                tableFont(14, weight = Font.FontWeight.BOLD)
            )
            val cost = text(
                x + 8, y + 61, 176, 17, action.cost.toString() + " AP",
                tableFont(12, "#C8DFD0")
            )
            button.onMouseClicked = { chooseAction(action) }
            actionWidgets[action] = ActionWidgets(border, button, caption, cost)
            addFrameComponents(border, button, caption, cost)
        }
    }

    /** Selects an enabled mode, or forwards the immediate idea action. */
    private fun chooseAction(action: GameAction) {
        val state = tableState ?: return
        val isBlocked = isStartingGame || isDrawingCard || waitingForRefresh ||
                !hasActionHandler(action)
        if (isBlocked ||
            !selection.selectAction(action, state.availableActions)) {
            return
        }
        highlightedAction = action
        instructionLabel.text = action.hint
        if (action == GameAction.GAIN_IDEA) {
            submit(onGainIdea)
        } else {
            refreshSelectionStyles()
        }
    }

    /** Highlights a valid UI target and forwards it to the host if connected. */
    private fun chooseTarget(target: GameTarget) {
        val state = tableState ?: return
        val isBlocked = isStartingGame || isDrawingCard || waitingForRefresh ||
                onTargetSelected == null
        if (isBlocked ||
            !selection.selectTarget(target, state)) return
        val action = selection.selectedAction ?: return
        val callback = onTargetSelected ?: return
        submit { callback(action, target) }
    }

    /** Zeigt nur den aktuellen Snapshot und verändert keine Spielauswahl. */
    private fun inspectResearch(target: GameTarget.Research) {
        val state = tableState ?: return
        if (isStartingGame || isDrawingCard || waitingForRefresh) return
        val player = state.players[target.playerIndex]
        val cards = player.research.getValue(target.suit)
        if (cards.isNotEmpty()) onResearchRequested?.invoke(player.name, target.suit, cards)
    }

    /** Blocks repeated submissions until the next render; exceptions remain visible. */
    private fun submit(callback: (() -> Unit)?) {
        if (callback == null) return
        if( isStartingGame || isDrawingCard || waitingForRefresh) return
        waitingForRefresh = true
        refreshSelectionStyles()
        try {
            callback()
        } catch (error: IllegalStateException) {
            waitingForRefresh = false
            refreshSelectionStyles()
            throw error
        } catch (error: IllegalArgumentException) {
            waitingForRefresh = false
            refreshSelectionStyles()
            throw error
        }
    }

    /** Updates highlights and interactive states without changing game data. */
    private fun refreshSelectionStyles() {
        val state = tableState ?: return
        val busy = isBusyPresenting()
        refreshActionStyles(state, busy)
        refreshCardStyles(busy)
        refreshResearchStyles(state, busy)
        refreshPublicationStyles(busy)
        refreshNextButton(state, busy)
    }

    /** Repaints the action buttons whose enabled or selected state changed. */
    private fun refreshActionStyles(state: GameTableState, busy: Boolean) {
        actionWidgets.forEach { (action, widgets) ->
            val available = action in state.availableActions
            val enabled = !busy && available && hasActionHandler(action)
            val selected = available && highlightedAction == action
            val style = ActionStyle(enabled, selected)
            if (widgets.style != style) {
                widgets.style = style
                paintActionWidgets(widgets, enabled, selected)
            }
        }
    }

    /** Applies the colors of one action button for its enabled and selected state. */
    private fun paintActionWidgets(widgets: ActionWidgets, enabled: Boolean, selected: Boolean) {
        val ink = actionInk(enabled, selected)
        widgets.border.visual = fill(
            if (enabled || selected) "#7AC7B0" else "#556F63", 12
        )
        widgets.button.visual = fill(actionButtonColor(enabled, selected), 11, true)
        widgets.button.isDisabled = !enabled
        widgets.caption.font = tableFont(14, ink, Font.FontWeight.BOLD)
        widgets.cost.font = tableFont(
            12, if (!enabled || selected) ink else "#C8DFD0"
        )
    }

    /** Text color of an action button. */
    private fun actionInk(enabled: Boolean, selected: Boolean): String = when {
        selected -> "#12352B"
        !enabled -> "#93AEA2"
        else -> "#F8FFF9"
    }

    /** Background color of an action button. */
    private fun actionButtonColor(enabled: Boolean, selected: Boolean): String = when {
        selected -> "#FFC83D"
        !enabled -> "#284238"
        else -> "#315E50"
    }

    /** Marks the selected hand, literature or drawn card and locks input while busy. */
    private fun refreshCardStyles(busy: Boolean) {
        val disabled = busy || onTargetSelected == null
        targetCards.forEach { (target, view) ->
            view.isSelected = selection.selectedTarget == target
            if (view.isDisabled != disabled) view.isDisabled = disabled
        }
    }

    /** Updates the research pile buttons: lock state and the highlight of the chosen pile. */
    private fun refreshResearchStyles(state: GameTableState, busy: Boolean) {
        researchButtons.forEach { (target, button) ->
            val canInspect = onResearchRequested != null &&
                    state.players[target.playerIndex].research.getValue(target.suit).isNotEmpty()
            val disabled = busy || (onTargetSelected == null && !canInspect)
            if (button.isDisabled != disabled) button.isDisabled = disabled
            val selected = selection.selectedTarget == target
            if (researchHighlights[target] != selected) {
                researchHighlights[target] = selected
                button.visual = fill(if (selected) "#FFC83D" else "#315E50", 6, true)
            }
        }
    }

    /** Locks the publication buttons while busy or when no host callback can open them. */
    private fun refreshPublicationStyles(busy: Boolean) {
        publicationButtons.forEach { (button, isEmpty) ->
            val disabled = busy || (!isEmpty && onPublicationsRequested == null)
            if (button.isDisabled != disabled) button.isDisabled = disabled
        }
    }

    /** Repaints the "Weiter" button when its availability changed. */
    private fun refreshNextButton(state: GameTableState, busy: Boolean) {
        val button = nextButton ?: return
        val disabled = busy || !state.canEndTurn || onEndTurn == null
        if (nextButtonDisabled == disabled) return
        nextButtonDisabled = disabled
        button.isDisabled = disabled
        button.visual = fill(if (disabled) "#284238" else "#FFC83D", 8, true)
        button.font = tableFont(
            18, if (disabled) "#93AEA2" else "#12352B", Font.FontWeight.SEMI_BOLD
        )
    }

    /** Requires a host callback before an action can be submitted. */
    private fun hasActionHandler(action: GameAction): Boolean =
        if (action == GameAction.GAIN_IDEA) onGainIdea != null else onTargetSelected != null

    /** Draws a compact public pile, keeping its current top card readable. */
    @Suppress("LongParameterList")
    private fun pile(
        x: Int, y: Int, caption: String, cards: List<CardFaceState>,
        publication: Boolean = false,
        researchTarget: GameTarget.Research? = null,
        onClick: (MouseEvent) -> Unit
    ): Button {
        val border = Label(
            posX = x, posY = y, width = 64, height = 72,
            text = "", visual = fill(if (publication) "#FFC83D" else "#7AC7B0", 8)
        ).apply { isDisabled = true }
        val button = Button(
            posX = x + 2, posY = y + 2, width = 60, height = 68,
            text = "", visual = fill(if (publication) "#705821" else "#315E50", 6, true)
        )
        val top = cards.lastOrNull()
        val topLabel = text(
            x + 2, y + 24, 60, 21,
            if (top == null) "" else top.value.toString() + top.suit,
            tableFont(16, weight = Font.FontWeight.BOLD)
        )
        val countLabel = text(
            x + 1, y + (if (top == null) 28 else 48), 62, 20,
            cards.size.toString() + " Karten",
            tableFont(10, weight = Font.FontWeight.BOLD)
        )
        if (researchTarget != null) {
            researchPileWidgets[researchTarget] = ResearchPileWidgets(topLabel, countLabel, y)
        }
        addFrameComponents(
            border,
            button,
            text(x + 6, y + 4, 54, 18, caption,
                tableFont(10, weight = Font.FontWeight.BOLD)).apply {
                alignment = Alignment.CENTER_LEFT
            },
            topLabel,
            countLabel
        )
        button.onMouseClicked = onClick
        return button
    }

    /** Returns the Figma pile position for a fixed seat. */
    private fun pilePosition(seat: Int, suitIndex: Int, publication: Boolean): Pair<Int, Int> =
        when (seat) {
            0 -> (410 + (if (publication) 4 else suitIndex) * 77) to 600
            1 -> 163 to (222 + (if (publication) 4 else suitIndex) * 77)
            2 -> (412 + (if (publication) 4 else suitIndex) * 77) to 143
            else -> 950 to (if (publication) 226 else 534 - suitIndex * 77)
        }

    /**
     * Displays private hands with the rounded miniature cards from the design.
     * The corner radius remains eight pixels instead of shrinking with the PNG.
     */
    private fun drawHiddenHand(seat: Int, count: Int) {
        repeat(count) { index ->
            val step = index + (5.0 - count) / 2.0
            val center = hiddenHandCenter(seat, index, count)
            val angle = hiddenHandAngle(seat, step)
            addFrameComponents(hiddenHandBack(center.first, center.second, angle))
        }
    }

    /**
     * Uses the cached SVG miniature with the original pattern, an eight-pixel
     * corner radius and a one-pixel cream outline. The image needs no per-frame
     * canvas decoding or extra child components.
     */
    private fun hiddenHandBack(centerX: Double, centerY: Double, angle: Double): Label =
        Label(
            posX = centerX - 15, posY = centerY - 22.5,
            width = 30, height = 45,
            text = "", visual = ImageVisual("images/hand-back.svg")
        ).apply {
            isDisabled = true
            rotation = angle
        }

    /** Places each fan beside its marker, clear of the player name and table rim. */
    private fun hiddenHandCenter(seat: Int, index: Int, count: Int): Pair<Double, Double> {
        val step = index + (5.0 - count) / 2.0
        return when (seat) {
            0 -> (508.0 - 3.25 * step) to (701.5 + 4.0 * step)
            1 -> (106.0 - 3.5 * step) to (412.0 + 4.0 * step)
            2 -> (516.0 - 3.25 * step) to (107.0 - 4.0 * step)
            else -> (1079.0 - 3.25 * step) to (433.0 - 4.0 * step)
        }
    }

    /**
     * Points the bottom fan's narrow lower ends toward its player marker.
     * Keeps the left fan's backmost card leaning in the direction of the design.
     * Interpolation preserves centered layouts when the hand has fewer cards.
     */
    private fun hiddenHandAngle(seat: Int, position: Double): Double = when {
        seat == 0 -> -fanAngle(position)
        seat != 1 -> fanAngle(position)
        position < 1.0 -> -105.0 + 45.0 * position
        else -> -75.0 + 15.0 * position
    }

    /** Interpolates the five reference angles for hands containing zero to six cards. */
    private fun fanAngle(step: Double): Double = when {
        step < 1.0 -> 10.0 + 20.0 * step
        step <= 3.0 -> 30.0 + 15.0 * (step - 1.0)
        else -> 60.0 + 20.0 * (step - 3.0)
    }

    /** Adds a bordered rounded rectangle using two supported BGW visuals. */
    @Suppress("LongParameterList")
    private fun addBorderedBox(
        x: Int, y: Int, width: Int, height: Int,
        color: String, border: String, radius: Int
    ): List<Label> {
        val layers = listOf(
            Label(
                posX = x, posY = y, width = width, height = height,
                text = "", visual = fill(border, radius)
            ).apply { isDisabled = true },
            Label(
                posX = x + 1, posY = y + 1,
                width = width - 2, height = height - 2,
                text = "", visual = fill(color, radius - 1)
            ).apply { isDisabled = true }
        )
        layers.forEach { addFrameComponents(it) }
        return layers
    }

    /** Creates a non-interactive label for static or dynamic text. */
    private fun text(
        x: Int, y: Int, width: Int, height: Int, value: String, font: Font
    ): Label = Label(
        posX = x, posY = y, width = width, height = height,
        text = value, font = font, isWrapText = true
    ).apply { isDisabled = true }

    /** Creates an image label backed by a local classpath resource. */
    private fun image(
        x: Double, y: Double, width: Double, height: Double, fileName: String
    ): Label = Label(
        posX = x, posY = y, width = width, height = height,
        text = "", visual = ImageVisual("images/" + fileName)
    ).apply { isDisabled = true }

    /** Creates a rounded fill, optionally with a pointer cursor. */
    private fun fill(
        color: String, radius: Int, clickable: Boolean = false
    ): ColorVisual = ColorVisual(Color(color)).apply {
        style.borderRadius = BorderRadius(radius)
        if (clickable) style.cursor = Cursor.POINTER
    }

    /** Creates a font using the bundled Inter family. */
    private fun tableFont(
        size: Int, color: String = "#F8FFF9",
        weight: Font.FontWeight = Font.FontWeight.NORMAL
    ): Font = Font(size = size, color = Color(color), family = "Inter", fontWeight = weight)

    /** Display names corresponding to the four research areas. */
    private fun suitCaption(suit: CardSuit): String = when (suit) {
        CardSuit.SPADES -> "♠ KI"
        CardSuit.HEARTS -> "♥ IT-Sich."
        CardSuit.DIAMONDS -> "♦ SE"
        CardSuit.CLUBS -> "♣ Theorie"
    }

    /** Effective action appearance; unchanged values require no GUI mutation. */
    private data class ActionStyle(val enabled: Boolean, val selected: Boolean)

    /** The background and text layers belonging to an action button. */
    private data class ActionWidgets(
        val border: Label,
        val button: Button,
        val caption: Label,
        val cost: Label,
        var style: ActionStyle? = null
    )

    /** Compact research widgets whose positions survive accepted actions. */
    private data class ResearchPileWidgets(val top: Label, val count: Label, val y: Int)

    private companion object {
        // Keep table roots below BGW's input lock (998), blur (999), and menu (1000).
        const val TABLE_HAND_AND_DRAW_Z = 100
        const val TABLE_DECK_Z = 200
        const val TABLE_FOREGROUND_Z = 300

        /** Shared action positions for the disabled preparation panel and live controls. */
        val ACTION_TOPS = listOf(158, 276, 395, 517, 634, 751)

        /** Research-area order in the storyboard. */
        val SUITS = listOf(
            CardSuit.SPADES, CardSuit.HEARTS, CardSuit.DIAMONDS, CardSuit.CLUBS
        )
    }
}
