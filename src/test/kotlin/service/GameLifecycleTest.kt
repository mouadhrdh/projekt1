package service

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Prüft die Verbindung von Spielstart, Aktionen, Zugwechsel und Schlusswertung. */
class GameLifecycleTest {

    /** Der Start-Refresh sieht für jede Spieleranzahl genau ein vollständiges, ausgeteiltes Kartendeck. */
    @Test
    fun startRefreshSeesTheCompleteDeal() {
        val root = RootService()
        val events = mutableListOf<String>()
        root.addRefreshable(object : Refreshable {
            override fun refreshAfterGameStart() {
                val game = checkNotNull(root.currentGame)
                val handCards = game.faculties.flatMap { it.handCards }
                val cards = handCards + game.centralLiterature + game.drawStack.peekAll()

                assertEquals(List(game.faculties.size) { 5 }, game.faculties.map { it.handCards.size })
                assertEquals(6, game.centralLiterature.size)
                assertEquals(46 - game.faculties.size * 5, game.drawStack.size)
                assertEquals(52, cards.size)
                assertEquals(52, cards.map { it.suit to it.value }.toSet().size)
                assertEquals(2, game.faculties.first().actionPoints)
                assertTrue(game.faculties.drop(1).all { it.actionPoints == 0 })
                assertTrue(game.discardStack.isEmpty())
                assertTrue(game.log.isEmpty())
                assertFalse(root.gameService.canEndTurn())
                events.add("start")
            }

            override fun refreshAfterTurnChange() {
                events.add("turn")
            }
        })

        for (count in 2..4) {
            val names = List(count) { "Spieler ${it + 1}" }
            root.gameService.startPlayableGame(names, names.reversed())
            assertEquals(names.reversed(), checkNotNull(root.currentGame).faculties.map { it.name })
        }
        assertEquals(List(3) { "start" }, events)
    }

    /** Bei einem verbleibenden AP blockiert eine bezahlbare Aktion das Zugende. */
    @Test
    fun turnCanEndWithUnusedPointsOnlyWhenNoActionIsAffordable() {
        val root = RootService()
        root.gameService.startNewGame(listOf("Ada", "Ben"))
        val game = checkNotNull(root.currentGame)
        val active = game.faculties.first()
        active.actionPoints = 1
        val handCard = ResearchCard(CardValue.ACE, CardSuit.SPADES)
        active.handCards.add(handCard)
        game.centralLiterature.add(ResearchCard(CardValue.QUEEN, CardSuit.HEARTS))

        assertFalse(root.gameService.canEndTurn())
        assertThrows<IllegalStateException> { root.gameService.endTurn() }
        assertEquals(0, game.facultyAtTurn)
        assertEquals(-1, game.endgameTurnsLeft)
        assertSame(handCard, active.handCards.single())

        active.handCards.clear()
        assertTrue(root.gameService.canEndTurn())
        root.gameService.endTurn()
        assertEquals(1, game.facultyAtTurn)
        assertEquals(2, game.faculties[1].actionPoints)
    }

    /** Eine laufende Strategieauswahl hält alle anderen Aktionen und den Zugwechsel an. */
    @Test
    fun pendingStrategyProtectsCardsAndActionPoints() {
        val root = RootService()
        root.gameService.startPlayableGame(listOf("Ada", "Ben"))
        val game = checkNotNull(root.currentGame)
        val active = game.faculties.first()
        val actions = root.playerActionService
        val opponent = game.faculties[1]
        val research = opponent.researchActivity.getValue(CardSuit.HEARTS)
        research.push(ResearchCard(CardValue.KING, CardSuit.HEARTS))
        val actionSnapshots = mutableListOf<Pair<Int, Int>>()
        root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() {
                actionSnapshots.add(active.actionPoints to actions.strategyChoices.size)
            }
        })
        val chosen = actions.startAdjustStrategy(active.handCards.first())
        val drawCount = game.drawStack.size
        val literature = game.centralLiterature.toList()

        assertFalse(root.gameService.canEndTurn())
        assertThrows<IllegalStateException> { root.gameService.endTurn() }
        assertThrows<IllegalStateException> { actions.stopCompetition(1, CardSuit.HEARTS) }
        assertThrows<IllegalStateException> { actions.useLiterature(literature.first()) }
        assertThrows<IllegalStateException> { actions.gainNewIdea() }
        assertEquals(2, active.actionPoints)
        assertEquals(0, game.facultyAtTurn)
        assertEquals(1, research.size)
        assertEquals(drawCount, game.drawStack.size)
        assertEquals(literature, game.centralLiterature)
        assertTrue(game.log.isEmpty())

        actions.finishAdjustStrategy(chosen.first())
        assertSame(chosen.first(), active.handCards.last())
        assertEquals(listOf(2 to 2, 1 to 0), actionSnapshots)
        assertEquals(listOf("Ada: Strategie anpassen"), game.log)
    }

    /** Eine neue Partie übernimmt weder die vorherige Auswahl noch deren Karten. */
    @Test
    fun restartingClearsThePreviousStrategySelection() {
        val root = RootService()
        root.gameService.startPlayableGame(listOf("Ada", "Ben"))
        val previous = checkNotNull(root.currentGame)
        val actions = root.playerActionService
        val drawn = actions.startAdjustStrategy(previous.faculties.first().handCards.first())

        root.gameService.startPlayableGame(listOf("Cem", "Dana"))
        val current = checkNotNull(root.currentGame)

        assertNotSame(previous, current)
        assertFalse(actions.isAdjustingStrategy)
        assertTrue(actions.strategyChoices.isEmpty())
        assertThrows<IllegalStateException> { actions.finishAdjustStrategy(drawn.first()) }
        assertEquals(5, current.faculties.first().handCards.size)
        assertEquals(2, current.faculties.first().actionPoints)
        assertTrue(current.log.isEmpty())
    }

    /** Nach der letzten gezogenen Karte spielen nur die übrigen Fakultäten noch je einen Zug. */
    @Test
    fun lastRoundHandsOffExactlyOnceToEachOtherPlayerThenPublishesFinalRanking() {
        val root = RootService()
        val game = FacultyGame(listOf(Faculty("Ada"), Faculty("Ben"), Faculty("Cem")))
        root.currentGame = game
        game.drawStack.push(ResearchCard(CardValue.ACE, CardSuit.SPADES))
        game.centralLiterature.add(ResearchCard(CardValue.QUEEN, CardSuit.HEARTS))
        game.centralLiterature.add(ResearchCard(CardValue.KING, CardSuit.CLUBS))
        game.faculties[0].actionPoints = 2
        val events = mutableListOf<String>()
        root.addRefreshable(object : Refreshable {
            override fun refreshAfterTurnChange() {
                val active = game.faculties[game.facultyAtTurn]
                assertEquals(2, active.actionPoints)
                events.add(active.name)
            }

            override fun refreshAfterGameEnd(rangliste: List<Pair<Int, Faculty>>) {
                assertEquals(0, game.endgameTurnsLeft)
                assertEquals(1, rangliste.first().second.researchPoints)
                events.add("Ergebnis: ${rangliste.first().second.name}")
            }
        })

        root.playerActionService.gainNewIdea()
        assertFalse(root.gameService.canEndTurn())
        root.playerActionService.advanceResearch(game.faculties[0].handCards.single())
        root.gameService.endTurn()
        repeat(2) {
            root.playerActionService.useLiterature(game.centralLiterature.first())
            root.gameService.endTurn()
        }

        assertEquals(listOf("Ben", "Cem", "Ergebnis: Ada"), events)
        assertFalse(root.gameService.canEndTurn())
        assertThrows<IllegalStateException> { root.gameService.endTurn() }
        assertThrows<IllegalStateException> { root.playerActionService.gainNewIdea() }
        assertEquals(1, game.faculties.first().researchPoints)
    }
}
