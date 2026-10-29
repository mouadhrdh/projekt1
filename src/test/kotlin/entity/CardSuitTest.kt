package entity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class CardSuitTest {

    fun `toString returns correct symbol`() {
        assertEquals("♣", CardSuit.CLUBS.toString())
        assertEquals("♠", CardSuit.SPADES.toString())
        assertEquals("♥", CardSuit.HEARTS.toString())
        assertEquals("♦", CardSuit.DIAMONDS.toString())
    }
}