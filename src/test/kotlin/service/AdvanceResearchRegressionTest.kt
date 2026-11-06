package service

import entity.CardSuit
import entity.CardValue
import entity.FacultyGame
import entity.ResearchCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Checks transactional research actions and preservation of all modeled cards. */
class AdvanceResearchRegressionTest {

    /** A full literature transfers its oldest card to discard and notifies only after commit. */
    @Test
    fun fullLiteraturePreservesEveryCardAndRefreshesTheCommittedStateOnce() {
        val root = fixture()
        val game = requireNotNull(root.currentGame)
        val faculty = game.faculties[0]
        val selected = faculty.handCards.first()
        val previousResearch = faculty.researchActivity.getValue(selected.suit).peekAll().toList()
        val previousLiterature = game.centralLiterature.toList()
        val nextLiterature = game.drawStack.peek()
        val previousDrawCount = game.drawStack.size
        val originalCards = allCards(game)
        val observer = Recorder {
            assertEquals(1, faculty.actionPoints)
            assertFalse(faculty.handCards.any { it === selected })
            assertSame(selected, faculty.researchActivity.getValue(selected.suit).peek())
            assertEquals(listOf(selected) + previousResearch,
                faculty.researchActivity.getValue(selected.suit).peekAll())
            assertEquals(previousLiterature.drop(1) + nextLiterature, game.centralLiterature)
            assertSame(previousLiterature.first(), game.discardStack.peek())
            assertEquals(previousDrawCount - 1, game.drawStack.size)
        }
        root.addRefreshable(observer)

        root.playerActionService.advanceResearch(selected)

        assertEquals(1, observer.calls)
        assertEquals(52, originalCards.size)
        assertEquals(originalCards.toSet(), allCards(game).toSet())
        assertEquals(52, allCards(game).size)
    }

    /** Research still completes on an empty deck without removing a full literature's oldest card. */
    @Test
    fun emptyDrawPileKeepsLiteratureAndDiscardUnchanged() {
        val root = fixture()
        val game = requireNotNull(root.currentGame)
        while (!game.drawStack.isEmpty()) game.discardStack.push(game.drawStack.pop())
        val literature = game.centralLiterature.toList()
        val discard = game.discardStack.peekAll().toList()
        val cards = allCards(game).toSet()
        val selected = game.faculties[0].handCards.first()
        val observer = Recorder()
        root.addRefreshable(observer)

        root.playerActionService.advanceResearch(selected)

        assertEquals(literature, game.centralLiterature)
        assertEquals(discard, game.discardStack.peekAll())
        assertEquals(cards, allCards(game).toSet())
        assertSame(selected, game.faculties[0].researchActivity.getValue(selected.suit).peek())
        assertEquals(1, game.faculties[0].actionPoints)
        assertEquals(1, observer.calls)
    }

    /** The matching face of a foreign card is insufficient; ownership uses the exact instance. */
    @Test
    fun equalLookingForeignCardIsRejectedWithoutMutationOrRefresh() {
        val root = fixture()
        val game = requireNotNull(root.currentGame)
        val owned = game.faculties[0].handCards.first()
        val foreign = ResearchCard(owned.value, owned.suit)
        val before = snapshot(game)
        val observer = Recorder()
        root.addRefreshable(observer)

        assertFailsWith<IllegalArgumentException> {
            root.playerActionService.advanceResearch(foreign)
        }

        assertEquals(before, snapshot(game))
        assertEquals(0, observer.calls)
        assertSame(owned, game.faculties[0].handCards.first())
    }

    /** Invalid current-player indices are rejected before any container or AP changes. */
    @Test
    fun invalidActivePlayerIsRejectedWithoutMutation() {
        for (index in listOf(-1, 2)) {
            val root = fixture()
            val game = requireNotNull(root.currentGame)
            val selected = game.faculties[0].handCards.first()
            game.facultyAtTurn = index
            val before = snapshot(game)
            val observer = Recorder()
            root.addRefreshable(observer)

            assertFailsWith<IllegalStateException> {
                root.playerActionService.advanceResearch(selected)
            }

            assertEquals(before, snapshot(game))
            assertEquals(0, observer.calls)
        }
    }

    /** A missing game does not emit an update or start any pending strategy selection. */
    @Test
    fun missingGameIsRejectedWithoutRefresh() {
        val root = RootService()
        val observer = Recorder()
        root.addRefreshable(observer)

        assertFailsWith<IllegalStateException> {
            root.playerActionService.advanceResearch(ResearchCard(CardValue.TWO, CardSuit.SPADES))
        }

        assertEquals(0, observer.calls)
        assertFalse(root.playerActionService.isAdjustingStrategy)
    }

    /** An unfinished strategy blocks research until its deferred AP payment is complete. */
    @Test
    fun pendingStrategyCannotBeInterruptedByResearch() {
        val root = fixture()
        val game = requireNotNull(root.currentGame)
        val faculty = game.faculties[0]
        val service = root.playerActionService
        assertFalse(service.isAdjustingStrategy)
        val drawn = service.startAdjustStrategy(faculty.handCards.first())
        assertTrue(service.isAdjustingStrategy)
        val selected = faculty.handCards.first()
        val before = snapshot(game)
        val observer = Recorder()
        root.addRefreshable(observer)

        assertFailsWith<IllegalStateException> { service.advanceResearch(selected) }

        assertEquals(before, snapshot(game))
        assertEquals(0, observer.calls)
        assertTrue(service.isAdjustingStrategy)
        service.finishAdjustStrategy(drawn.first())
        assertFalse(service.isAdjustingStrategy)
        assertEquals(1, faculty.actionPoints)
        service.advanceResearch(selected)
        assertEquals(0, faculty.actionPoints)
        assertEquals(2, observer.calls)
    }

    /** Rejection at zero AP leaves every card zone and every other player's data unchanged. */
    @Test
    fun noActionPointsPreservesTheEntireGameAndSendsNoRefresh() {
        val root = fixture(actionPoints = 0)
        val game = requireNotNull(root.currentGame)
        val selected = game.faculties[0].handCards.first()
        val before = snapshot(game)
        val observer = Recorder()
        root.addRefreshable(observer)

        assertFailsWith<IllegalStateException> { root.playerActionService.advanceResearch(selected) }

        assertEquals(before, snapshot(game))
        assertEquals(0, observer.calls)
    }

    /** Two legal moves keep the existing research cards below the newly pushed identities. */
    @Test
    fun repeatedResearchPushesCardsInOrderAndPaysExactlyOneApPerMove() {
        val root = fixture(literatureCount = 0)
        val game = requireNotNull(root.currentGame)
        val faculty = game.faculties[0]
        val first = faculty.handCards[0]
        val second = faculty.handCards[1]
        val pile = faculty.researchActivity.getValue(first.suit)
        val previous = pile.peekAll().toList()
        val observer = Recorder()
        root.addRefreshable(observer)

        root.playerActionService.advanceResearch(first)
        root.playerActionService.advanceResearch(second)

        assertEquals(listOf(second, first) + previous, pile.peekAll())
        assertEquals(0, faculty.actionPoints)
        assertEquals(2, observer.calls)
        assertEquals(2, game.centralLiterature.size)
        assertEquals(52, allCards(game).size)
        assertEquals(52, allCards(game).toSet().size)
    }

    /** A malformed overfull literature is rejected instead of partially moving the selected card. */
    @Test
    fun alreadyOverfullLiteratureIsRejectedAtomically() {
        val root = fixture()
        val game = requireNotNull(root.currentGame)
        game.centralLiterature.add(game.drawStack.pop())
        val selected = game.faculties[0].handCards.first()
        val before = snapshot(game)
        val observer = Recorder()
        root.addRefreshable(observer)

        assertFailsWith<IllegalStateException> { root.playerActionService.advanceResearch(selected) }

        assertEquals(before, snapshot(game))
        assertEquals(0, observer.calls)
    }

    private fun fixture(literatureCount: Int = 6, actionPoints: Int = 2): RootService {
        val root = RootService()
        root.gameService.startNewGame(listOf("Ada", "Ben"))
        val game = requireNotNull(root.currentGame)
        val remaining = CardSuit.entries.flatMap { suit ->
            CardValue.entries.map { ResearchCard(it, suit) }
        }.toMutableList()
        val active = game.faculties[0]
        active.actionPoints = actionPoints
        repeat(5) { active.handCards.add(remaining.removeAt(0)) }
        active.addResearch(remaining.removeAt(0))
        repeat(5) { game.faculties[1].handCards.add(remaining.removeAt(0)) }
        repeat(literatureCount) { game.centralLiterature.add(remaining.removeAt(0)) }
        remaining.forEach(game.drawStack::push)
        return root
    }

    private fun allCards(game: FacultyGame): List<ResearchCard> =
        game.faculties.flatMap { faculty ->
            faculty.handCards + faculty.publications.flatten() +
                faculty.researchActivity.values.flatMap { it.peekAll() }
        } + game.centralLiterature + game.drawStack.peekAll() + game.discardStack.peekAll()

    private fun snapshot(game: FacultyGame): List<Any> = listOf(
        game.facultyAtTurn, game.endgameTurnsLeft,
        game.faculties.map { faculty ->
            listOf(faculty.actionPoints, faculty.researchPoints, faculty.handCards.toList(),
                faculty.publications.map { it.toList() },
                faculty.researchActivity.mapValues { it.value.peekAll().toList() })
        },
        game.centralLiterature.toList(), game.drawStack.peekAll().toList(),
        game.discardStack.peekAll().toList(), game.log.toList()
    )

    private class Recorder(private val afterRefresh: () -> Unit = {}) : Refreshable {
        var calls = 0
            private set

        override fun refreshAfterAction() {
            calls++
            afterRefresh()
        }
    }
}
