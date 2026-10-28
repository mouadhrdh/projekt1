package entity

import tools.aqua.bgw.util.Stack

class FacultyGame(val faculties : MutableList<Faculty>) {

    var facultyAtTurn : Int = 0

    var endgameTurnsLeft : Int = -1

    var drawStack : Stack<ResearchCard> = Stack()

    var discardStack : Stack<ResearchCard> = Stack()

    var centralLiterature : MutableList<ResearchCard> = mutableListOf()

    fun nextFaculty() : Unit {

    }
}