package gui

import entity.CardSuit
import entity.CardValue
import tools.aqua.bgw.core.BoardGameApplication
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual

/** Starts the independent S02 preview without creating or modifying a game. */
fun main() {
    GameTablePreviewApplication().show()
}

/** Displays the game table with sample display data and local selection feedback. */
private class GameTablePreviewApplication : BoardGameApplication(
    "S02 – Spieltisch-Vorschau", width = 1440, height = 900
) {
    init {
        checkResources()
        loadPreviewFonts()
        background = ColorVisual(Color("#172C2A"))
        val scene = FacultyGameScene()
        scene.render(initialPreviewState())
        showGameScene(scene)
    }

    /** Reports missing Figma exports before constructing image visuals. */
    private fun checkResources() {
        val imageNames = listOf(
            "table-rim.png", "table-surface.png", "player-inactive.png",
            "player-active.png", "card-back.png"
        )
        val missing = imageNames.filter {
            javaClass.classLoader.getResource("images/$it") == null
        }
        require(missing.isEmpty()) {
            "Missing S02 images in src/main/resources/images: ${missing.joinToString()}. " +
                "Export the five Figma layers listed in README_DE.md first."
        }
    }

    /** Registers the same bundled Inter fonts as the production start menu. */
    private fun loadPreviewFonts() {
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
}

/** Returns sample view data matching S02; no unfinished entity is constructed. */
private fun initialPreviewState(): GameTableState {
    val players = (1..4).map {
        PlayerTableState(
            name = "Spieler $it", handCount = 5,
            research = emptyMap(), publications = emptyList()
        )
    }
    return GameTableState(
        players = players,
        currentPlayerIndex = 0,
        handCards = listOf(
            CardFaceState(CardSuit.SPADES, CardValue.TWO),
            CardFaceState(CardSuit.HEARTS, CardValue.FIVE),
            CardFaceState(CardSuit.DIAMONDS, CardValue.JACK),
            CardFaceState(CardSuit.CLUBS, CardValue.EIGHT),
            CardFaceState(CardSuit.SPADES, CardValue.QUEEN)
        ),
        literature = listOf(
            CardFaceState(CardSuit.SPADES, CardValue.ACE),
            CardFaceState(CardSuit.HEARTS, CardValue.SEVEN),
            CardFaceState(CardSuit.DIAMONDS, CardValue.KING),
            CardFaceState(CardSuit.CLUBS, CardValue.THREE),
            CardFaceState(CardSuit.SPADES, CardValue.NINE),
            CardFaceState(CardSuit.HEARTS, CardValue.QUEEN)
        ),
        drawCount = 26, discardCount = 0, discardTop = null,
        actionPoints = 2, lastRound = false,
        availableActions = setOf(
            GameAction.ADVANCE_RESEARCH, GameAction.GAIN_IDEA,
            GameAction.ADJUST_STRATEGY, GameAction.USE_LITERATURE
        )
    )
}
