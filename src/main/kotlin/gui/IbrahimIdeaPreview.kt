package gui

import entity.CardSuit
import entity.CardValue
import entity.ResearchCard
import service.RootService
import tools.aqua.bgw.core.BoardGameApplication
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual

/** Startet einen isolierten Sichttest mit echten Spielaktionen und festen Beispieldaten. */
object IbrahimIdeaPreview {
    /** @param args Optionaler Prüffall von 0 bis 3. */
    @JvmStatic
    fun main(args: Array<String>) {
        IbrahimIdeaPreviewApplication(args.firstOrNull()?.toIntOrNull() ?: 0).show()
    }
}

/** Die Beispieldaten und dieser Startweg gehören ausschließlich zur Vorschau. */
private class IbrahimIdeaPreviewApplication(initialCase: Int) : BoardGameApplication(
    "Neue Ideen gewinnen – Vorschau", width = 1440, height = 900
) {
    private val rootService = RootService()
    private val scene = FacultyGameScene()
    private val controller = GameSceneController(rootService, scene)

    init {
        loadInterFonts()
        background = ColorVisual(Color("#172C2A"))
        seedPreviewGame(Math.floorMod(initialCase, 4))
        controller.refreshAfterAction()
        scene.onSceneShown = { scene.warmUpDrawAnimation() }
        showGameScene(scene)
    }

    /** Initialisiert nur die Vorschau; der Controller verwendet danach den echten Service. */
    private fun seedPreviewGame(caseIndex: Int) {
        rootService.gameService.startNewGame(listOf("Ruaya", "Ibrahim", "Gabi", "Mouadh"))
        val game = checkNotNull(rootService.currentGame)
        game.faculties.forEach { it.resetActionPoints() }
        val active = game.faculties.first()
        val hand = listOf(
            ResearchCard(CardValue.TWO, CardSuit.SPADES),
            ResearchCard(CardValue.THREE, CardSuit.HEARTS),
            ResearchCard(CardValue.FOUR, CardSuit.DIAMONDS),
            ResearchCard(CardValue.FIVE, CardSuit.CLUBS),
            ResearchCard(CardValue.SIX, CardSuit.DIAMONDS)
        )
        val handCount = when (caseIndex) { 1 -> 5; 2 -> 2; else -> 4 }
        active.handCards.addAll(hand.take(handCount))
        if (caseIndex == 3) active.actionPoints = 0

        val drawCards = listOf(
            ResearchCard(CardValue.SEVEN, CardSuit.SPADES),
            ResearchCard(CardValue.EIGHT, CardSuit.HEARTS),
            ResearchCard(CardValue.NINE, CardSuit.DIAMONDS),
            ResearchCard(CardValue.TEN, CardSuit.CLUBS)
        )
        drawCards.take(if (caseIndex == 2) 1 else drawCards.size)
            .forEach { game.drawStack.push(it) }

        game.centralLiterature.addAll(listOf(
            ResearchCard(CardValue.ACE, CardSuit.CLUBS),
            ResearchCard(CardValue.SEVEN, CardSuit.HEARTS),
            ResearchCard(CardValue.KING, CardSuit.DIAMONDS),
            ResearchCard(CardValue.THREE, CardSuit.CLUBS),
            ResearchCard(CardValue.NINE, CardSuit.SPADES),
            ResearchCard(CardValue.QUEEN, CardSuit.HEARTS)
        ))
        val usedCards = (active.handCards + game.drawStack.peekAll() +
            active.publications.flatten() + game.centralLiterature)
            .map { it.value to it.suit }.toSet()
        val remainingCards = CardSuit.entries.flatMap { suit ->
            CardValue.entries.filter { value -> (value to suit) !in usedCards }
                .map { value -> ResearchCard(value, suit) }
        }.iterator()
        game.faculties.drop(1).forEach { faculty ->
            repeat(5) { faculty.handCards.add(remainingCards.next()) }
        }
        println("Prüffall $caseIndex: ${active.handCards.size} Handkarten, " +
            "${active.actionPoints} AP, ${game.drawStack.size} Karten im Nachziehstapel.")
    }

    /** Lädt dieselben vorhandenen Inter-Schriften wie die gemeinsame Anwendung. */
    private fun loadInterFonts() {
        listOf(
            "Inter-Regular.woff2" to Font.FontWeight.NORMAL,
            "Inter-SemiBold.woff2" to Font.FontWeight.SEMI_BOLD,
            "Inter-Bold.woff2" to Font.FontWeight.BOLD
        ).forEach { (fileName, weight) ->
            BoardGameApplication.loadFont("Fonts/$fileName", "Inter", weight)
        }
    }
}
