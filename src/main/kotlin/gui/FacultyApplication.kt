package gui

import entity.Faculty
import service.Refreshable
import service.RootService
import tools.aqua.bgw.core.BoardGameApplication
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.CompoundVisual
import tools.aqua.bgw.visual.ImageVisual

/**
 * Initializes the application services and displays its scenes.
 *
 * The interface uses a virtual coordinate system of 1440 by 900
 * pixels. The decorative background fills the application window.
 */
class FacultyApplication : BoardGameApplication(
    "Exzellente Informatik-Forschung",
    width = 1440,
    height = 900
), Refreshable {

    /** Shared access to the application services. */
    val rootService = RootService()

    /** One reusable audio session follows the player through menus and new games. */
    private val gameAudio = GameAudio()

    private val audioControls = AudioControls(gameAudio)

    /** Start menu for configuring a new game. */
    val startMenuScene = NewGameScene()

    /** Table receiving actual display snapshots and host action callbacks. */
    val gameScene = FacultyGameScene()

    /** Verbindet die Spielansicht mit den gemeinsamen Services. */
    val gameSceneController: GameSceneController

    /** Application-wide artwork also fills the margins outside the fitted game scene. */
    private val normalApplicationBackground = CompoundVisual(
        ColorVisual(Color("#172C2A")),
        ImageVisual("images/start-decorations-clean.svg")
    )

    /** The same dimming used by card-inspection menus, extended to the window margins. */
    private val dimmedApplicationBackground = CompoundVisual(
        normalApplicationBackground.copy().children + publicationScrim()
    )

    private val gameoverScene = GameoverScene(
        onNewGameClicked = {
            setTableOverlayBackground(false)
            showMenuScene(startMenuScene)
        },
        onQuitClicked = {
            gameAudio.close()
            exit()
        }
    )

    private var handoverPending = false

    private val hotseatScene = HotseatScene(onReadyClicked = ::confirmHandover)

    /** Read-only publication windows share the table's latest display snapshot. */
    private val publicationController = PublicationSceneController(
        gameScene,
        showMenu = ::showTableOverlay,
        closeMenu = ::closeTableOverlay
    )

    /** Whether BGW has confirmed that the table is loaded in its frontend. */
    private var tableVisible = false

    /** Starts a requested presentation once the frontend confirms readiness. */
    private var pendingGameStart: (() -> Unit)? = null

    init {
        loadInterFonts()
        rootService.addRefreshable(this)
        onWindowClosed = {
            gameScene.dismissLastRoundNotice()
            gameAudio.close()
        }

        startMenuScene.soundFeedback = gameAudio::play
        hotseatScene.soundFeedback = gameAudio::play
        gameScene.soundFeedback = gameAudio::play
        gameScene.audioControlFactory = audioControls::createButton
        gameoverScene.soundFeedback = gameAudio::play
        gameoverScene.stopSoundFeedback = gameAudio::stop
        startMenuScene.addComponents(audioControls.createButton())
        hotseatScene.addComponents(audioControls.createButton())
        gameoverScene.addComponents(audioControls.createButton())

        gameScene.onSceneShown = {
            tableVisible = true
            val start = pendingGameStart
            pendingGameStart = null
            if (start != null) {
                start()
            } else {
                gameScene.warmUpDrawAnimation()
            }
        }
        gameScene.onSceneHidden = {
            tableVisible = false
            gameScene.dismissPublicationNotice()
            gameScene.dismissLastRoundNotice()
        }

        setTableOverlayBackground(false)

        gameSceneController = GameSceneController(
            rootService, gameScene,
            displayState = { state -> if (!handoverPending) showGameTable(state) }
        )
        startMenuScene.onStartGame = { names, shuffleOrder ->
            rootService.gameService.startPlayableGame(names, if (shuffleOrder) names.shuffled() else names)
        }
        gameScene.onEndTurn = ::onEndTurnClicked
        gameScene.onResearchRequested = { playerName, suit, cards ->
            showTableOverlay(ResearchPileScene(playerName, suit, cards, ::closeTableOverlay))
        }
        showMenuScene(startMenuScene)
    }

    /** Startet die Kartenanimation erst, wenn der Service die Partie vollständig vorbereitet hat. */
    override fun refreshAfterGameStart() {
        handoverPending = false
        gameSceneController.tableState()?.let { showGameStart(it) }
    }

    /** Blendet beim Zugwechsel alle privaten Karten bis zur Bestätigung aus. */
    override fun refreshAfterTurnChange() {
        val state = gameSceneController.tableState(showActiveHand = false) ?: return
        setTableOverlayBackground(false)
        handoverPending = true
        pendingGameStart = null
        publicationController.update(state)
        gameScene.renderHandover(state)
        hotseatScene.setNextPlayer(state.players[state.currentPlayerIndex].name)
        hotseatScene.prepareEntrance()
        showMenuScene(hotseatScene, 0)
    }

    private fun confirmHandover() {
        if (!handoverPending) return
        val state = gameSceneController.tableState() ?: return
        handoverPending = false
        showGameTable(state)
    }

    /** Zeigt die vom Spielservice ermittelte Rangliste als Ergebnisansicht. */
    override fun refreshAfterGameEnd(rangliste: List<Pair<Int, Faculty>>) {
        gameScene.dismissLastRoundNotice()
        setTableOverlayBackground(false)
        handoverPending = false
        pendingGameStart = null
        gameSceneController.tableState(showActiveHand = false)?.let(::renderTable)
        gameoverScene.showWinners(rangliste)
        showMenuScene(gameoverScene)
    }

    /**
     * Shows the current game data supplied by the integration layer.
     *
     * This method does not initialize a game or execute an action.
     * Use it after a service refresh, including when an earlier deal must
     * be interrupted by a newer snapshot.
     *
     * @param state Current, detached data for the active game.
     */
    fun showGameTable(state: GameTableState) {
        pendingGameStart = null
        renderTable(state)
        showGameScene(gameScene)
        hideMenuScene(0)
        setTableOverlayBackground(false)
    }

    private fun renderTable(state: GameTableState) {
        publicationController.update(state)
        gameScene.render(state)
    }

    private fun showTableOverlay(scene: MenuScene) {
        if (!tableAllowsOverlay()) return
        when (scene) {
            is PublicationOverviewScene -> scene.soundFeedback = gameAudio::play
            is PublicationDetailScene -> scene.soundFeedback = gameAudio::play
            is ResearchPileScene -> scene.soundFeedback = gameAudio::play
        }
        setTableOverlayBackground(true)
        showMenuScene(scene, 0)
    }

    private fun closeTableOverlay() {
        if (!tableAllowsOverlay()) return
        hideMenuScene(0)
        setTableOverlayBackground(false)
    }

    /** Applies the card-menu scrim to letterbox margins without dimming the table twice. */
    private fun setTableOverlayBackground(dimmed: Boolean) {
        val desired = if (dimmed) dimmedApplicationBackground else normalApplicationBackground
        if (background !== desired) background = desired
    }

    private fun tableAllowsOverlay(): Boolean = !handoverPending &&
        rootService.currentGame?.let { it.endgameTurnsLeft != 0 } == true

    /**
     * Shows the service's initialized game with a sequential visual deal.
     *
     * The host must create the actual game first, then map its state.
     * Cards are only animated here; no game entities or AP are changed.
     * The scene's load event is awaited when the table is first opened.
     *
     * @param state Actual display data after game initialization.
     * @param dealingOrder Player indices in the service's dealing order.
     * @param onFinished Called once the final table and first turn are visible.
     * @throws IllegalArgumentException if order or active hand data is invalid.
     */
    fun showGameStart(
        state: GameTableState,
        dealingOrder: List<Int> = state.players.indices.toList(),
        onFinished: () -> Unit = {}
    ) {
        val start = gameScene.prepareGameStart(state, dealingOrder, onFinished)
        publicationController.update(state)
        hideMenuScene(0)
        setTableOverlayBackground(false)
        if (tableVisible) {
            pendingGameStart = null
            start()
        } else {
            pendingGameStart = start
            showGameScene(gameScene)
        }
    }

    /**
     * Registers the bundled Inter fonts used by the interface.
     *
     * @throws IllegalArgumentException if a font resource is missing.
     */
    private fun loadInterFonts() {
        val fonts = listOf(
            "Inter-Regular.woff2" to Font.FontWeight.NORMAL,
            "Inter-SemiBold.woff2" to Font.FontWeight.SEMI_BOLD,
            "Inter-Bold.woff2" to Font.FontWeight.BOLD
        )

        fonts.forEach { (fileName, weight) ->
            val path = "Fonts/$fileName"

            requireNotNull(javaClass.classLoader.getResource(path)) {
                "Missing font resource: $path"
            }

            BoardGameApplication.loadFont(path, "Inter", weight)
        }
    }

    /** Gibt den Zug über den Service ab, sofern er beendet werden kann. */
    fun onEndTurnClicked() {
        if (handoverPending) return
        if (!rootService.gameService.canEndTurn()) {
            gameScene.showActionError("Der Spielzug kann noch nicht beendet werden.")
            return
        }
        rootService.gameService.endTurn()
    }
}
