package entity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tools.aqua.bgw.util.Stack

/** Tests für die Klasse FacultyGame*/
class FacultyGameTest {

    /** Erstellt eine Liste von Fakultäten mit automatisch vergebenen Namen
     *
     * @param count Anzahl der zu erstellenden Fakultäten
     * @return Liste der Fakultäten mit den Namen "Fakultät 1", "Fakultät 2" usw.
     */
    private fun faculties(count: Int) : List<Faculty> = List(count) {
        index -> Faculty("Fakultät ${index + 1}")
    }

    /**
     * Prüft, ob ein neues Spiel mit den vorgesehenen Anfangswerten startet.
     */
    @Test
    fun newGameStartsWithInitialValues() {
        val game = FacultyGame(faculties(3))

        assertEquals(0, game.facultyAtTurn)
        assertEquals(-1, game.endgameTurnsLeft)
        assertEquals(3, game.faculties.size)
    }

    /**
     * Prüft, ob zu Beginn eines neuen Spiels alle Kartenstapel leer sind.
     */
    @Test
    fun newGameStartsWithEmptyStacks() {
        val game = FacultyGame(faculties(2))

        assertTrue(game.drawStack.isEmpty())
        assertTrue(game.discardStack.isEmpty())
        assertTrue(game.centralLiterature.isEmpty())
    }

    /**
     * Prüft, ob das Spiellog zu Beginn eines neuen Spiels leer ist.
     */
    @Test
    fun newGameStartsWithEmptyLog() {
        val game = FacultyGame(faculties(2))

        assertTrue(game.log.isEmpty())
    }

    /**
     * Prüft, ob der beim Erstellen des Spiels übergebene Nachziehstapel
     * vom Spiel verwendet wird.
     */
    @Test
    fun gameUsesTheGivenDrawStack() {
        val drawStack = Stack<ResearchCard>()
        drawStack.push(ResearchCard(CardValue.ACE, CardSuit.SPADES))

        val game = FacultyGame(faculties(2), drawStack)

        assertSame(drawStack, game.drawStack)

        /** Prüft, ob die bereits im Nachziehstapel enthaltene Karte
         * weiterhin vorhanden ist.
         */
        assertEquals(1, game.drawStack.size)
    }

    /**
     * Prüft, ob der Zug an die nächste Fakultät weitergegeben wird.
     */
    @Test
    fun nextFacultyMovesToTheFollowingFaculty() {
        val game = FacultyGame(faculties(3))

        game.nextFaculty()
        assertEquals(1, game.facultyAtTurn)

        game.nextFaculty()
        assertEquals(2, game.facultyAtTurn)
    }

    /**
     * Prüft, ob nach der letzten Fakultät wieder die erste Fakultät
     * an die Reihe kommt (Beispiel mit zwei Fakultäten).
     */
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