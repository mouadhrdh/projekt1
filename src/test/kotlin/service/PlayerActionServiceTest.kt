package service

import entity.Faculty
import entity.FacultyGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class PlayerActionServiceTest {


    @Test
    fun testActionLogStoresEntry() {
        // Erstellt eine Fakultät und ein Spiel.
        val faculty = Faculty("Alice")
        val game = FacultyGame(mutableListOf(faculty))

        // Fügt einen Protokolleintrag hinzu.
        game.actionLog.add("${faculty.name}: Forschung vorantreiben")

        // Prüft, ob der Eintrag gespeichert wurde.
        assertEquals(1, game.actionLog.size)
        assertEquals(
            "Alice: Forschung vorantreiben",
            game.actionLog[0]
        )
    }

    @Test
    fun testActionLogPreservesChronologicalOrder() {
        // Erstellt eine Fakultät und ein Spiel.
        val faculty = Faculty("Alice")
        val game = FacultyGame(mutableListOf(faculty))

        // Fügt zwei Aktionen nacheinander hinzu.
        game.actionLog.add("${faculty.name}: Erste Aktion")
        game.actionLog.add("${faculty.name}: Zweite Aktion")

        // Prüft die Anzahl der Einträge.
        assertEquals(2, game.actionLog.size)

        // Prüft die chronologische Reihenfolge.
        assertEquals("Alice: Erste Aktion", game.actionLog[0])
        assertEquals("Alice: Zweite Aktion", game.actionLog[1])
    }

    @Test
    fun testActionLogCanBeCleared() {
        // Erstellt ein Spiel mit einem Protokolleintrag.
        val faculty = Faculty("Alice")
        val game = FacultyGame(mutableListOf(faculty))
        game.actionLog.add("${faculty.name}: Erste Aktion")

        // Leert das Protokoll.
        game.actionLog.clear()

        // Prüft, ob das Protokoll leer ist.
        assertEquals(0, game.actionLog.size)
    }
}