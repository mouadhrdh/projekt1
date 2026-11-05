package entity

import tools.aqua.bgw.util.Stack

class Faculty(val name: String) {

    var actionPoints : Int = 0

    var researchPoints : Int = 0

    var researchActivity : Map<CardSuit, Stack<ResearchCard>> =
        CardSuit.values().associateWith { Stack<ResearchCard>() }

    val handCards : MutableList<ResearchCard> = mutableListOf()

    var publications : MutableList<List<ResearchCard>> = mutableListOf()

    fun resetActionPoints() : Unit { TODO()}

    fun addResearch(researchCard : ResearchCard) : Unit {TODO()}
}