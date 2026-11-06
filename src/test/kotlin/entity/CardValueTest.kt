package entity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Tests für das Enum CardValue */
class CardValueTest {

    /** Prüft, ob die Kartenwerte korrekt als Strings dargestellt werden*/
    @Test
    fun toStringReturnsCorrectRepresentation() {
        assertEquals("2", CardValue.TWO.toString())
        assertEquals("10", CardValue.TEN.toString())
        assertEquals("J", CardValue.JACK.toString())
        assertEquals("Q", CardValue.QUEEN.toString())
        assertEquals("K", CardValue.KING.toString())
        assertEquals("A", CardValue.ACE.toString())
    }
}