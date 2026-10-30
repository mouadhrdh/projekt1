package entity

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue

class FacultyTest {

    /** Prüft, ob ein neuer Spieler ohne AP, ohne Handkarten und ohne Publikationen startet */
    @Test
    fun newFacultyStartsWithInitialValues() {
        val faculty = Faculty("Alice")

        assertEquals("Alice", faculty.name)

        /** Prüft, ob AP = 0 */
        assertEquals(0, faculty.actionPoints)

        /** Prüft, ob Publikationspunkte = 0*/
        assertEquals(0, faculty.researchPoints)

        /** Prüft, ob keine Handkarten*/
        assertTrue(faculty.handCards.isEmpty())

        /** Prüft, ob Publikationsstapel leer sind */
        assertTrue(faculty.publications.isEmpty())
    }

    /** Prüft, ob alle Forschungsstapel leer sind*/
    @Test
    fun newFacultyHasAnEmptyStackForEverySuit() {
        val faculty = Faculty("Alice")

        // Prüft, ob alle benötigten Kartenfarben als Schlüssel vorhanden sind
        assertEquals(CardSuit.entries.toSet(), faculty.researchActivity.keys)

        //Prüft, ob jeder zugehörige Stapel leer ist
        for(suit in CardSuit.entries) {
            assertTrue(faculty.researchActivity.getValue(suit).isEmpty())
        }
    }

    /** Prüft, ob addResearch die karte auf den richtigen Publikationsstapel legt*/
    @Test
    fun addResearchPutsCardOnStackOfItsSuit() {
        val faculty = Faculty("Alice")
        val card = ResearchCard(CardValue.FIVE, CardSuit.DIAMONDS)

        faculty.addResearch(card)

        assertEquals(listOf(card), faculty.researchActivity.getValue(CardSuit.DIAMONDS).peekAll())
    }

    /** Prüft, dass nur der Stapel der passenden Farbe geändert wird */
    @Test
    fun addResearchLeavesOtherStacksUntouched() {
        val faculty = Faculty("Alice")

        faculty.addResearch(ResearchCard(CardValue.FIVE, CardSuit.DIAMONDS))

        for(suit in CardSuit.entries.filter { it != CardSuit.DIAMONDS}) {
            assertTrue(faculty.researchActivity.getValue(suit).isEmpty())
        }
    }

    /** Prüft dass die zuletzt gelegte Karte ganz oben liegt*/
    @Test
    fun addResearchPlacesNewestCardOnTop() {
        val faculty = Faculty("Dortmund")
        val first = ResearchCard(CardValue.TWO, CardSuit.SPADES)
        val second = ResearchCard(CardValue.NINE, CardSuit.SPADES)

        faculty.addResearch(first)
        faculty.addResearch(second)

        val stack = faculty.researchActivity.getValue(CardSuit.SPADES)
        assertEquals(2, stack.size)

        // Prüft, dass es dasselbe Objekt ist, nicht nur eine gleiche Karte
        assertSame(second, stack.peek()) // peek() oberste Karte ansehen
    }

    /** Prüft, ob zu Beginn der Spieler 2 AP erhält */
    @Test
    fun resetActionPointsSetsTwoFromZero() {
        val faculty = Faculty("Alice")

        faculty.resetActionPoints()

        assertEquals(2, faculty.actionPoints)
    }

    /** Prüft, ob nach dem verbrauchen der AP, der Spieler neue bekommt*/
    @Test
    fun resetActionPointsRestoresSpentPoints() {
        val faculty = Faculty("Alice")
        faculty.resetActionPoints()
        faculty.actionPoints -= 2

        faculty.resetActionPoints()

        assertEquals(2, faculty.actionPoints)
    }

    /** Prüft, ob nur die AP zurückgesetzt werden und nicht die Forschungspunkte*/
    @Test
    fun resetActionPointsDoesNotTouchResearchPoints() {
        val faculty = Faculty("Alice")
        faculty.researchPoints = 7

        faculty.resetActionPoints()

        assertEquals(7, faculty.researchPoints)
    }
}