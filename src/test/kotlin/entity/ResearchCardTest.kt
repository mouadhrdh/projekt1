package entity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class ResearchCardTest {

    /** Prüft, ob 2 getrennt erzeugte Karten mit gleichem wert und gleicher Farbe gleich sind */
    @Test
    fun cardsWithSameValueAndSuitAreEqual() {
        val a = ResearchCard(CardValue.ACE, CardSuit.SPADES)
        val b = ResearchCard(CardValue.ACE, CardSuit.SPADES)
        assertEquals(a, b)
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
}