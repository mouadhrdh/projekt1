package entity

import tools.aqua.bgw.util.Stack

/*Der gesamte Spielzustand
* @property faculties die teilnehmenden Fakultäten, in Spielreihenfolge
* @property drawStack der Nachziehstapel
*/
class FacultyGame(val faculties : MutableList<Faculty>, val drawStack : Stack<ResearchCard> = Stack()) {

    /*Index der Fakultät, die gerade dran ist*/
    var facultyAtTurn : Int = 0

    /*Verbleibende Züge bis zum Spielende, solange noch kein Spiel angefangen hat -1*/
    var endgameTurnsLeft : Int = -1

    /*Ablagestapel*/
    val discardStack : Stack<ResearchCard> = Stack()

    /*Zentrale Literatur, älteste Karte steht vorne, die neueste am Ende*/
    val centralLiterature : MutableList<ResearchCard> = mutableListOf()

    /*Log aller Spielaktionen, ältester Eintrag zuerst*/
    val log : MutableList<String> = mutableListOf()

    /*nächsten Spieler im Uhrzeigersinn bestimmen*/
    fun nextFaculty() {
        facultyAtTurn = (facultyAtTurn + 1) % faculties.size

    }
}