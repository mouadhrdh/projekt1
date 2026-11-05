package entity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Tests für das Enum CardSuit*/
class CardSuitTest {

    /** Prüft, ob die einzelnen Enum-Werte die richtigen Symbole liefern*/
    @Test
    fun toStringReturnsCorrectSymbol() {
        assertEquals("♣", CardSuit.CLUBS.toString())
        assertEquals("♠", CardSuit.SPADES.toString())
        assertEquals("♥", CardSuit.HEARTS.toString())
        assertEquals("♦", CardSuit.DIAMONDS.toString())
    }
}