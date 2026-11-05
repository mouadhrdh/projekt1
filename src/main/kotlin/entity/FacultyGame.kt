package entity

import tools.aqua.bgw.util.Stack

/** Der gesamte Spielzustand; Fakultäten, Kartenstapel, Zugreihe und Log
 *
 * @constructor Erzeugt ein Spiel mit den angegebenen Fakultäten und dem angegebenen Nachziehstapel
 *
 * @property faculties die teilnehmenden Fakultäten, in Spielreihenfolge
 *
 * @property drawStack der Nachziehstapel
*/
class FacultyGame(val faculties : List<Faculty>, val drawStack : Stack<ResearchCard> = Stack()) {

    /** Index der Fakultät, die gerade dran ist*/
    var facultyAtTurn : Int = 0

    /** -1 solange das Ende noch nciht eingeleitet ist */
    var endgameTurnsLeft : Int = -1

    /** Ablagestapel*/
    val discardStack : Stack<ResearchCard> = Stack()

    /** Zentrale Literatur, älteste Karte steht vorne, die neueste am Ende*/
    var centralLiterature : MutableList<ResearchCard> = mutableListOf()

    /**
     * Speichert die protokollierten Aktionen in chronologischer Reihenfolge.
     */
    val actionLog: MutableList<String> = mutableListOf()

    /** nächsten Spieler im Uhrzeigersinn bestimmen
     * nach der letzten Fakultät ist wieder die erste an der Reihe
     */
    fun nextFaculty() {
        facultyAtTurn = (facultyAtTurn + 1) % faculties.size
    }
}