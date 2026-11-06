package gui

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard

/** Starts the production research GUI with a deterministic local test game. */
object IbrahimResearchPreview {
    /**
     * Opens the shared application, table and research controller.
     *
     * @param args Optional test-case number from zero to four; defaults to zero.
     * @throws IllegalArgumentException if the supplied test case is invalid.
     */
    @JvmStatic
    fun main(args: Array<String>) {
        require(args.size <= 1) { "Bitte höchstens einen Prüffall von 0 bis 4 angeben." }
        val caseIndex = if (args.isEmpty()) 0 else requireNotNull(args[0].toIntOrNull()) {
            "Der Prüffall muss eine Zahl von 0 bis 4 sein."
        }
        val game = researchPreviewGame(caseIndex)
        val application = FacultyApplication()
        application.rootService.currentGame = game
        application.gameSceneController.refreshAfterAction()
        application.show()
    }
}

/**
 * Creates a complete, uniquely allocated 52-card fixture for the research action.
 *
 * The active hand contains 2 spades, 3 hearts, 4 diamonds and 5 clubs. All four
 * players have four hand cards. The normal draw order begins with 8 spades,
 * 9 hearts, 10 diamonds and jack of clubs. Every card belongs to exactly one
 * hand, research pile, literature, draw pile or discard pile.
 *
 * Cases: 0 = empty research and 2 AP; 1 = an existing spades pile;
 * 2 = existing hearts/diamonds research, 1 AP and six literature cards;
 * 3 = an empty draw pile; 4 = no AP. Other cases start with three literature
 * cards. These fixtures are only used by this preview, not by normal game setup.
 *
 * @param caseIndex Test-case number from zero to four.
 * @return A new game with four players and a single complete deck.
 * @throws IllegalArgumentException if [caseIndex] is outside zero to four.
 */
fun researchPreviewGame(caseIndex: Int = 0): FacultyGame {
    require(caseIndex in 0..4) { "Der Prüffall muss zwischen 0 und 4 liegen." }
    val remaining = CardSuit.entries.flatMap { suit ->
        CardValue.entries.map { value -> ResearchCard(value, suit) }
    }.toMutableList()

    fun take(value: CardValue, suit: CardSuit): ResearchCard {
        val index = remaining.indexOfFirst { it.value == value && it.suit == suit }
        check(index >= 0) { "Eine Vorschaukarte darf nur einmal vergeben werden." }
        return remaining.removeAt(index)
    }

    val players = listOf("Ruaya", "Ibrahim", "Gabi", "Mouadh").map(::Faculty)
    players.forEach { it.resetActionPoints() }
    val active = players.first()
    active.handCards.addAll(listOf(
        take(CardValue.TWO, CardSuit.SPADES), take(CardValue.THREE, CardSuit.HEARTS),
        take(CardValue.FOUR, CardSuit.DIAMONDS), take(CardValue.FIVE, CardSuit.CLUBS)
    ))
    if (caseIndex == 1) active.addResearch(take(CardValue.SIX, CardSuit.SPADES))
    if (caseIndex == 2) {
        active.addResearch(take(CardValue.SIX, CardSuit.HEARTS))
        active.addResearch(take(CardValue.SEVEN, CardSuit.DIAMONDS))
        active.actionPoints = 1
    }
    if (caseIndex == 4) active.actionPoints = 0

    val game = FacultyGame(players)
    game.centralLiterature.addAll(listOf(
        take(CardValue.ACE, CardSuit.CLUBS), take(CardValue.QUEEN, CardSuit.HEARTS),
        take(CardValue.KING, CardSuit.DIAMONDS)
    ))
    if (caseIndex == 2) game.centralLiterature.addAll(listOf(
        take(CardValue.SIX, CardSuit.CLUBS), take(CardValue.SEVEN, CardSuit.SPADES),
        take(CardValue.EIGHT, CardSuit.DIAMONDS)
    ))
    val nextDraws = listOf(
        take(CardValue.EIGHT, CardSuit.SPADES), take(CardValue.NINE, CardSuit.HEARTS),
        take(CardValue.TEN, CardSuit.DIAMONDS), take(CardValue.JACK, CardSuit.CLUBS)
    )
    players.drop(1).forEach { player ->
        repeat(4) { player.handCards.add(remaining.removeAt(0)) }
    }
    if (caseIndex == 3) {
        (remaining + nextDraws).forEach(game.discardStack::push)
    } else {
        remaining.forEach(game.drawStack::push)
        nextDraws.asReversed().forEach(game.drawStack::push)
    }
    return game
}
