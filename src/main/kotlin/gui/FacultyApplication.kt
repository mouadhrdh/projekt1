package gui

import entity.Faculty
import service.Refreshable
import service.RootService
import tools.aqua.bgw.core.BoardGameApplication
import tools.aqua.bgw.core.Color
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

    /** Start menu whose [NewGameScene.onStartGame] is connected during team integration. */
    val startMenuScene = NewGameScene()

    /** Table receiving actual display snapshots and host action callbacks. */
    val gameScene = FacultyGameScene()

    /** Verbindet die Spielansicht mit den gemeinsamen Services. */
    val gameSceneController: GameSceneController

    private val gameoverScene = GameoverScene(
        onNewGameClicked = { showMenuScene(startMenuScene) },
        onQuitClicked = { exit() }
    )

    /** Read-only publication windows share the table's latest display snapshot. */
    private val publicationController = PublicationSceneController(
        gameScene,
        showMenu = { showMenuScene(it, 0) },
        closeMenu = { hideMenuScene(0) }
    )

    /** Whether BGW has confirmed that the table is loaded in its frontend. */
    private var tableVisible = false

    /** Starts a requested presentation once the frontend confirms readiness. */
    private var pendingGameStart: (() -> Unit)? = null

    init {
        loadInterFonts()
        rootService.addRefreshable(this)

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
        }

        background = CompoundVisual(
            ColorVisual(Color("#172C2A")),
            ImageVisual("images/start-decorations.png")
        )

        showMenuScene(startMenuScene)
        gameSceneController = GameSceneController(
            rootService, gameScene, displayState = { state -> showGameTable(state) }
        )
    }

    /** Zeigt die vom Spielservice ermittelte Rangliste als Ergebnisansicht. */
    override fun refreshAfterGameEnd(rangliste: List<Pair<Int, Faculty>>) {
        pendingGameStart = null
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
        publicationController.update(state)
        gameScene.render(state)
        showGameScene(gameScene)
        hideMenuScene(0)
    }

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

    fun onEndTurnClicked() {
        val game = rootService.currentGame ?: return

        game.facultyAtTurn = (game.facultyAtTurn +1) % game.faculties.size

        val currentPlayerName = game.faculties[game.facultyAtTurn].name

        val hotseatScene = HotseatScene(nextPlayerName = currentPlayerName) {
            hideMenuScene()

        }

        showMenuScene(hotseatScene)
    }

}
