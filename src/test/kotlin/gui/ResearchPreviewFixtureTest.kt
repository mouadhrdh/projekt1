package gui

import entity.CardSuit
import entity.CardValue
import entity.FacultyGame
import entity.ResearchCard
import java.util.Collections
import java.util.IdentityHashMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Checks that each preview starts from one complete, independently allocated deck. */
class ResearchPreviewFixtureTest {

    /** Every scenario accounts for all 52 cards without duplicate faces or shared identities. */
    @Test
    fun everyCaseContainsOneCompleteDeck() {
        (0..4).forEach { caseIndex ->
            val game = researchPreviewGame(caseIndex)
            val cards = cardsIn(game)
            val identities = Collections.newSetFromMap(IdentityHashMap<ResearchCard, Boolean>())
            identities.addAll(cards)

            assertEquals(52, cards.size, "All cards must occupy a zone in case $caseIndex.")
            assertEquals(52, identities.size, "Each entity must occupy exactly one zone.")
            assertEquals(52, cards.map { it.suit to it.value }.toSet().size)
            assertEquals(4, game.faculties.size)
            assertTrue(game.faculties.all { it.handCards.size == 4 })
            assertTrue(game.faculties.all { it.publications.isEmpty() })
            assertEquals(0, game.facultyAtTurn)
            assertEquals(if (caseIndex == 2) 6 else 3, game.centralLiterature.size)
            assertEquals(when (caseIndex) { 2 -> 1; 4 -> 0; else -> 2 }, game.faculties[0].actionPoints)
            val researchCount = game.faculties.sumOf { faculty ->
                faculty.researchActivity.values.sumOf { it.size }
            }
            assertEquals(when (caseIndex) { 1 -> 1; 2 -> 2; else -> 0 }, researchCount)
            assertEquals(when (caseIndex) { 1 -> 32; 2 -> 28; 3 -> 0; else -> 33 }, game.drawStack.size)
            assertEquals(if (caseIndex == 3) 33 else 0, game.discardStack.size)
        }
    }

    /** Declared next draws are stable so the local test instructions are reproducible. */
    @Test
    fun populatedDeckCasesHaveTheDocumentedDrawOrder() {
        val expected = listOf(
            CardSuit.SPADES to CardValue.EIGHT,
            CardSuit.HEARTS to CardValue.NINE,
            CardSuit.DIAMONDS to CardValue.TEN,
            CardSuit.CLUBS to CardValue.JACK
        )
        listOf(0, 1, 2, 4).forEach { caseIndex ->
            val game = researchPreviewGame(caseIndex)
            assertEquals(expected, game.drawStack.peekAll(4).map { it.suit to it.value })
        }
    }

    /** Reopening a case creates new entities rather than retaining changes from an earlier run. */
    @Test
    fun repeatedFactoriesDoNotShareMutableCardsOrContainers() {
        val first = researchPreviewGame(1)
        val second = researchPreviewGame(1)
        val secondCards = cardsIn(second)

        assertFalse(cardsIn(first).any { left -> secondCards.any { it === left } })
        first.faculties[0].handCards.clear()
        first.faculties[0].actionPoints = 0
        first.centralLiterature.clear()

        assertEquals(4, second.faculties[0].handCards.size)
        assertEquals(2, second.faculties[0].actionPoints)
        assertEquals(3, second.centralLiterature.size)
        assertEquals(52, cardsIn(second).size)
    }

    /** Invalid case identifiers are rejected instead of silently running another scenario. */
    @Test
    fun invalidCasesAreRejected() {
        listOf(-1, 5, Int.MIN_VALUE, Int.MAX_VALUE).forEach { caseIndex ->
            assertFailsWith<IllegalArgumentException> { researchPreviewGame(caseIndex) }
        }
    }

    private fun cardsIn(game: FacultyGame): List<ResearchCard> =
        game.faculties.flatMap { faculty ->
            faculty.handCards + faculty.publications.flatten() +
                faculty.researchActivity.values.flatMap { it.peekAll() }
        } + game.centralLiterature + game.drawStack.peekAll() + game.discardStack.peekAll()
}
