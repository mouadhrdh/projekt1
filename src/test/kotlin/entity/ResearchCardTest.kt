package entity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertFalse

/** Test für Klasse ResearchCard*/
class ResearchCardTest {

    /** Prüft, dass zwei separat erzeugte Karten mit demselben Wert und derselben Farbe
     * nicht als gleich gelten.
     */
    @Test
    fun cardsWithSameValueAndSuitAreNotEqual() {
        val a = ResearchCard(CardValue.ACE, CardSuit.SPADES)
        val b = ResearchCard(CardValue.ACE, CardSuit.SPADES)
        assertNotEquals(a, b)
    }

    /** Prüft, ob 2 Karten mit der gleichen Farbe und anderen Werten verschieden sind*/
    @Test
    fun cardsWithDifferentValueAreNotEqual() {
        val a = ResearchCard(CardValue.ACE, CardSuit.SPADES)
        val b = ResearchCard(CardValue.TWO, CardSuit.SPADES)
        assertNotEquals(a, b)
    }

    /** Prüft, ob 2 Karten mit dem gleichen Wert und anderen farben verschieden sind*/
    @Test
    fun cardsWithDifferentSuitsAreNotEqual() {
        val a = ResearchCard(CardValue.TWO, CardSuit.SPADES)
        val b = ResearchCard(CardValue.TWO, CardSuit.HEARTS)
        assertNotEquals(a, b)
    }

    /** Prüft, ob die Karte die Werte die ihr beim erzeugen übergeben wurde, speichert*/
    @Test
    fun cardsKeepsItsValueAndSuit() {
        val card = ResearchCard(CardValue.KING, CardSuit.CLUBS)
        assertEquals(CardValue.KING, card.value)
        assertEquals(CardSuit.CLUBS, card.suit)
    }

    /** Tetstet, dass beim Entfernen einer ausgewählten Karte genau diese Karteninstanz
     * aus der Hand entfernt wird, auch wenn eine andere Karte denselben Wert
     * und dieselbe Farbe besitzt
     */
    @Test
    fun testRemoveSelectedCard() {
        val card1 = ResearchCard(CardValue.ACE, CardSuit.HEARTS)
        val card2 = ResearchCard(CardValue.ACE, CardSuit.HEARTS)

        val handCards = mutableListOf(card1, card2)

        handCards.remove(card2)

        assertEquals(1, handCards.size)
        assertSame(card1, handCards[0])
        assertFalse(handCards.contains(card2))
    }
}