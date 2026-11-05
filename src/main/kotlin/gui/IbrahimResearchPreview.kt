package gui

import entity.CardSuit
import entity.CardValue
import entity.ResearchCard
import service.RootService
import tools.aqua.bgw.core.BoardGameApplication
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual

/** Isolierter Sichttest für die echte Aktion "Forschung vorantreiben". */
object IbrahimResearchPreview {
    @JvmStatic
    fun main(args: Array<String>) {
        IbrahimResearchPreviewApplication(args.firstOrNull()?.toIntOrNull() ?: 0).show()
    }
}

private class IbrahimResearchPreviewApplication(initialCase: Int) :
    BoardGameApplication("Forschung vorantreiben – Vorschau", width = 1440, height = 900) {

    private val rootService = RootService()
    private val scene = FacultyGameScene()
    private val controller = GameSceneController(rootService, scene)

    init {
        loadInterFonts()
        background = ColorVisual(Color("#172C2A"))
        seedPreviewGame(Math.floorMod(initialCase, 3))
        controller.refreshAfterAction()
        showGameScene(scene)
    }

    /**
     * Prüffälle:
     * 0 = 4 Handkarten, 2 AP, leere Forschung;
     * 1 = vorhandener Forschungsstapel für Spades;
     * 2 = nur 1 AP und mehrere Forschungsstapel.
     */
    private fun seedPreviewGame(caseIndex: Int) {
        rootService.gameService.startNewGame(listOf("Ruaya", "Ibrahim", "Gabi", "Mouadh"))
        val game = checkNotNull(rootService.currentGame)
        game.faculties.forEach { it.resetActionPoints() }
        val active = game.faculties.first()

        active.handCards.addAll(
            listOf(
                ResearchCard(CardValue.TWO, CardSuit.SPADES),
                ResearchCard(CardValue.THREE, CardSuit.HEARTS),
                ResearchCard(CardValue.FOUR, CardSuit.DIAMONDS),
                ResearchCard(CardValue.FIVE, CardSuit.CLUBS)
            )
        )

        if (caseIndex == 1) {
            active.addResearch(ResearchCard(CardValue.SIX, CardSuit.SPADES))
        }
        if (caseIndex == 2) {
            active.addResearch(ResearchCard(CardValue.SIX, CardSuit.HEARTS))
            active.addResearch(ResearchCard(CardValue.SEVEN, CardSuit.DIAMONDS))
            active.actionPoints = 1
        }

        val drawCards = listOf(
            ResearchCard(CardValue.EIGHT, CardSuit.SPADES),
            ResearchCard(CardValue.NINE, CardSuit.HEARTS),
            ResearchCard(CardValue.TEN, CardSuit.DIAMONDS),
            ResearchCard(CardValue.JACK, CardSuit.CLUBS)
        )
        drawCards.forEach { game.drawStack.push(it) }

        game.centralLiterature.addAll(
            listOf(
                ResearchCard(CardValue.ACE, CardSuit.CLUBS),
                ResearchCard(CardValue.QUEEN, CardSuit.HEARTS),
                ResearchCard(CardValue.KING, CardSuit.DIAMONDS)
            )
        )

        val usedCards = (active.handCards + game.drawStack.peekAll() + game.centralLiterature +
            active.publications.flatten()).map { it.value to it.suit }.toSet()
        val remainingCards = CardSuit.entries.flatMap { suit ->
            CardValue.entries.filter { value -> (value to suit) !in usedCards }
                .map { value -> ResearchCard(value, suit) }
        }.iterator()
        game.faculties.drop(1).forEach { faculty ->
            repeat(4) { faculty.handCards.add(remainingCards.next()) }
        }

        println(
            "Prüffall $caseIndex: ${active.handCards.size} Handkarten, " +
                "${active.actionPoints} AP, ${game.drawStack.size} Karten im Nachziehstapel, " +
                "${game.centralLiterature.size} Literaturkarten."
        )
    }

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
