package entity

import tools.aqua.bgw.util.Stack

class FacultyGame(val faculties : MutableList<Faculty>) {

    var facultyAtTurn : Int = 0

    var endgameTurnsLeft : Int = -1

    var drawStack : Stack<ResearchCard> = Stack()

    var discardStack : Stack<ResearchCard> = Stack()

    var centralLiterature : MutableList<ResearchCard> = mutableListOf()

    /** Log aller Spielaktionen, ältester Eintrag zuerst*/
    val log : MutableList<String> = mutableListOf()

    fun nextFaculty() : Unit {

    }
}