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

/**
 * Exercises the production table with sample display data, independently of services.
 *
 * Preview callbacks only explain the clicked request; they never simulate a rule
 * or change a game. This entry point is not used by the production MainKt.
 */
private class GameTablePreviewApplication : BoardGameApplication(
    "S02 – Spieltisch-Vorschau", width = 1440, height = 900
) {
    init {
        checkResources()
        loadPreviewFonts()
        background = ColorVisual(Color("#172C2A"))
        val scene = FacultyGameScene()
        val initialState = initialPreviewState()
        scene.onGainIdea = {
            scene.showActionError("Vorschau: Anfrage zum Ziehen einer Karte empfangen.")
        }
        scene.onTargetSelected = { action, _ ->
            scene.showActionError("Vorschau: Auswahl für „${action.caption}“ empfangen.")
        }
        val ready = scene.prepareGameStart(initialState)
        scene.onSceneShown = { ready() }
        scene.onSceneHidden = { scene.dismissPublicationNotice() }
        showGameScene(scene)
    }

    /** Reports missing Figma exports before constructing image visuals. */
    private fun checkResources() {
        val imageNames = listOf(
            "player-inactive.png", "player-active.png", "card-back.png", "hand-back.svg",
            "preparation-actions.svg"
        ) + CardSuit.entries.flatMap { suit ->
            val name = suit.name.lowercase()
            CardValue.entries.map { value -> "card-faces/$name-${value.name.lowercase()}.svg" }
        }
        val missing = imageNames.filter {
            javaClass.classLoader.getResource("images/$it") == null
        }
        require(missing.isEmpty()) {
            "Missing S02 images in src/main/resources/images: ${missing.joinToString()}. " +
                    "Install the GUI image resources, including hand-back.svg."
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

/**
 * Returns sample view data matching S02; no unfinished entity is constructed.
 */
private fun initialPreviewState(): GameTableState {
    return GameTableState(
        players = createPreviewPlayers(),
        currentPlayerIndex = 0,
        handCards = createPreviewHand(),
        literature = createPreviewLiterature(),
        drawCount = 26,
        discardCount = 0,
        discardTop = null,
        actionPoints = 2,
        lastRound = false,
        availableActions = setOf(
            GameAction.ADVANCE_RESEARCH,
            GameAction.GAIN_IDEA,
            GameAction.ADJUST_STRATEGY,
            GameAction.USE_LITERATURE,
            GameAction.STOP_COMPETITION
        )
    )
}

/**
 * Creates the sample players displayed in the preview.
 */
private fun createPreviewPlayers(): List<PlayerTableState> {
    return listOf(
        PlayerTableState(
            name = "Spieler 1",
            handCount = 5,
            research = emptyMap(),
            publications = emptyList()
        ),
        PlayerTableState(
            name = "Spieler 2",
            handCount = 5,
            research = mapOf(
                CardSuit.SPADES to listOf(
                    CardFaceState(CardSuit.SPADES, CardValue.FIVE),
                    CardFaceState(CardSuit.SPADES, CardValue.SEVEN)
                ),
                CardSuit.HEARTS to listOf(
                    CardFaceState(CardSuit.HEARTS, CardValue.THREE)
                )
            ),
            publications = emptyList()
        ),
        PlayerTableState(
            name = "Spieler 3",
            handCount = 5,
            research = mapOf(
                CardSuit.DIAMONDS to listOf(
                    CardFaceState(CardSuit.DIAMONDS, CardValue.FOUR),
                    CardFaceState(CardSuit.DIAMONDS, CardValue.EIGHT)
                )
            ),
            publications = emptyList()
        ),
        PlayerTableState(
            name = "Spieler 4",
            handCount = 5,
            research = emptyMap(),
            publications = emptyList()
        )
    )
}

/**
 * Creates the sample hand cards for the preview.
 */
private fun createPreviewHand(): List<CardFaceState> {
    return listOf(
        CardFaceState(CardSuit.SPADES, CardValue.TWO),
        CardFaceState(CardSuit.HEARTS, CardValue.FIVE),
        CardFaceState(CardSuit.DIAMONDS, CardValue.JACK),
        CardFaceState(CardSuit.CLUBS, CardValue.EIGHT),
        CardFaceState(CardSuit.SPADES, CardValue.QUEEN)
    )
}

/**
 * Creates the sample literature cards for the preview.
 */
private fun createPreviewLiterature(): List<CardFaceState> {
    return listOf(
        CardFaceState(CardSuit.SPADES, CardValue.ACE),
        CardFaceState(CardSuit.HEARTS, CardValue.SEVEN),
        CardFaceState(CardSuit.DIAMONDS, CardValue.KING),
        CardFaceState(CardSuit.CLUBS, CardValue.THREE),
        CardFaceState(CardSuit.SPADES, CardValue.NINE),
        CardFaceState(CardSuit.HEARTS, CardValue.QUEEN)
    )
}