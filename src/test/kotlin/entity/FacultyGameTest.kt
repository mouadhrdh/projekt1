package entity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tools.aqua.bgw.util.Stack

class FacultyGameTest {

    /** Hilfsfunktion: erzeugt Fakultäten mit den Namen "Fakultät 1", "Fakultät 2",... */
    private fun faculties(count: Int) : List<Faculty> = List(count) {
        index -> Faculty("Fakultät ${index + 1}")
    }

    /** Prüft, ob ein neues Spiel bei Fakultät 0 und Spielende und, ob das Spielende noch nicht eingeleitet ist */
    @Test
    fun newGameStartsWithInitialValues() {
        val game = FacultyGame(faculties(3))

        assertEquals(0, game.facultyAtTurn)
        assertEquals(-1, game.endgameTurnsLeft)
        assertEquals(3, game.faculties.size)
    }

    /** Prüft, ob am Anfang des Spiels alle Stapel leer sind*/
    @Test
    fun newGameStartsWithEmptyStacks() {
        val game = FacultyGame(faculties(2))

        assertTrue(game.drawStack.isEmpty())
        assertTrue(game.discardStack.isEmpty())
        assertTrue(game.centralLiterature.isEmpty())
    }

    /** Prüft, ob Log am Anfang leer */
    @Test
    fun newGameStartsWithEmptyLog() {
        val game = FacultyGame(faculties(2))

        assertTrue(game.log.isEmpty())
    }

    /** Prüft, ob das Spiel den übergebenen Nachziehstapel verwendet */
    @Test
    fun gameUsesTheGivenDrawStack() {
        val drawStack = Stack<ResearchCard>()
        drawStack.push(ResearchCard(CardValue.ACE, CardSuit.SPADES))

        val game = FacultyGame(faculties(2), drawStack)

        assertSame(drawStack, game.drawStack)

        //Prüft, ob die karte die sich bereits auf dem Stapel befindet, weiterhin vorhanden ist
        assertEquals(1, game.drawStack.size)
    }

    /** Prüft, ob der Zug an die nächste Fakultät gegeben wird */
    @Test
    fun nextFacultyMovesToTheFollowingFaculty() {
        val game = FacultyGame(faculties(3))

        game.nextFaculty()
        assertEquals(1, game.facultyAtTurn)

        game.nextFaculty()
        assertEquals(2, game.facultyAtTurn)
    }

    /** Nach der letzten Fakultät beginnt die Runde wieder bei 0;
     * Prüfung mit 2 Fakultäten */
    @Test
    fun nextFacultyWrapsAroundTheLastFaculty() {
        val game = FacultyGame(faculties(2))

        game.nextFaculty()
        game.nextFaculty()

        assertEquals(0, game.facultyAtTurn)
    }

    /** Nach der letzten Fakultät beginnt die Runde wieder bei 0;
     * Prüfung mit 4 Fakultäten */
    @Test
    fun nextFacultyWrapsAroundWithFourFaculties() {
        val game = FacultyGame(faculties(4))

        repeat(4) { game.nextFaculty() }

        assertEquals(0, game.facultyAtTurn)
    }

    /** Prüft, ob das Log die Reihenfolge behält (ältester Eintrag zuerst) */
    @Test
    fun logKeepsEntriesInTheOrderTheyWereAdded() {
        val game = FacultyGame(faculties(2))

        game.log.add("Fakultät 1: erster Eintrag")
        game.log.add("Fakultät 2: zweiter Eintrag")

        assertEquals(listOf("Fakultät 1: erster Eintrag", "Fakultät 2: zweiter Eintrag"), game.log.toList())
    }

    /** Prüft, ob nach dem Entfernen einer beliebigen Karte aus der Literatur die restlichen Karten zusammenrücken */
    @Test
    fun centralLiteratureKeepsOrderWhenACardIsRemoved() {
        val game = FacultyGame(faculties(2))
        val a = ResearchCard(CardValue.ACE, CardSuit.SPADES)
        val b = ResearchCard(CardValue.TWO, CardSuit.DIAMONDS)
        val c = ResearchCard(CardValue.THREE, CardSuit.CLUBS)
        game.centralLiterature.addAll(listOf(a, b, c))

        game.centralLiterature.remove(b)

        assertEquals(listOf(a, c), game.centralLiterature.toList())
    }
}