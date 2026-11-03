package gui

import entity.Faculty
import tools.aqua.bgw.core.BoardGameApplication
import service.RootService
import service.Refreshable

/**
 * Represents the main application for the SoPra board game.
 * The application initializes the [RootService] and displays the scenes.
 */
class SopraApplication : BoardGameApplication("SoPra Game"), Refreshable {

    /**
     * The root service instance. This is used to call service methods and access the entity layer.
     */
    val rootService: RootService = RootService()

    /**
     * The main game scene displayed in the application.
     */
    private val helloScene = HelloScene()

    private val gameoverScene = GameoverScene(
        onNewGameClicked = { hideMenuScene() },
        onQuitClicked = { exit() }
    )
    /**
     * Das Hotseat overlay für
     */
    /**
     * Initializes the application by displaying the [HelloScene].
     */
    init {
        rootService.addRefreshables(this)
        this.showGameScene(helloScene)




    }


    override fun refreshAfterGameEnd(rangliste: List<Pair<Int, Faculty>>) {
        gameoverScene.showWinners(rangliste)
        this.showMenuScene(gameoverScene)
    }



}

