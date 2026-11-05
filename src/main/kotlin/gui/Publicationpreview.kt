package gui.preview

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import gui.FacultyApplication
import gui.GameTableStateMapper

/**
 * Starts the real table/publication GUI with a deterministic preview fixture.
 *
 * The sample game belongs only to this entry point. The production application
 * receives actual service snapshots through showGameTable or showGameStart.
 * Other game actions stay disabled here so this preview only inspects cards.
 */
fun main() {
    val application = FacultyApplication()
    val game = publicationPreviewGame()
    application.rootService.currentGame = game
    application.showGameTable(GameTableStateMapper.from(game))
    application.show()
}

/**
 * Creates a four-player, 52-card fixture for testing the publication windows.
 *
 * Player 1 has three groups (2, 3 and 8 cards), player 2 one group of two,
 * player 3 one group of three, and player 4 no publications. Every card occurs
 * in exactly one zone. This is preview data, never a production game setup.
 */
fun publicationPreviewGame(): FacultyGame {
    val remaining = CardSuit.entries.flatMap { suit ->
        CardValue.entries.map { value -> ResearchCard(value = value, suit = suit) }
    }.toMutableList()
    val players = (1..4).map { Faculty("Spieler $it") }

    fun take(suit: CardSuit, vararg values: CardValue): List<ResearchCard> =
        values.map { value ->
            val index = remaining.indexOfFirst { it.suit == suit && it.value == value }
            check(index >= 0) { "The preview must not use a card twice." }
            remaining.removeAt(index)
        }

    players[0].publications += take(CardSuit.SPADES, CardValue.TWO, CardValue.THREE)
    players[0].publications += take(CardSuit.HEARTS, CardValue.FOUR, CardValue.NINE, CardValue.KING)
    players[0].publications += take(
        CardSuit.CLUBS, CardValue.ACE, CardValue.TWO, CardValue.THREE, CardValue.FOUR,
        CardValue.FIVE, CardValue.SIX, CardValue.SEVEN, CardValue.EIGHT
    )
    players[1].publications += take(CardSuit.DIAMONDS, CardValue.TWO, CardValue.THREE)
    players[2].publications += take(
        CardSuit.DIAMONDS, CardValue.FOUR, CardValue.FIVE, CardValue.SIX
    )
    take(CardSuit.SPADES, CardValue.FIVE, CardValue.SEVEN).forEach(players[1]::addResearch)
    take(CardSuit.HEARTS, CardValue.TWO, CardValue.THREE).forEach(players[2]::addResearch)
    players[0].handCards += take(CardSuit.SPADES, CardValue.FOUR)
    players[0].handCards += take(CardSuit.HEARTS, CardValue.FIVE)
    players[0].handCards += take(CardSuit.DIAMONDS, CardValue.JACK)
    players[0].handCards += take(CardSuit.CLUBS, CardValue.TEN)
    players[0].handCards += take(CardSuit.SPADES, CardValue.QUEEN)
    players[0].resetActionPoints()

    return FacultyGame(players).apply {
        centralLiterature += take(CardSuit.SPADES, CardValue.ACE)
        centralLiterature += take(CardSuit.HEARTS, CardValue.SEVEN)
        centralLiterature += take(CardSuit.DIAMONDS, CardValue.KING)
        centralLiterature += take(CardSuit.CLUBS, CardValue.NINE)
        centralLiterature += take(CardSuit.SPADES, CardValue.NINE)
        centralLiterature += take(CardSuit.HEARTS, CardValue.QUEEN)
        players.drop(1).forEach { player ->
            repeat(5) { player.handCards += remaining.removeAt(0) }
        }
        remaining.forEach(drawStack::push)
    }
}
