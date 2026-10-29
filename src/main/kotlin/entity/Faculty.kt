package entity

import tools.aqua.bgw.util.Stack

/*Fakultät, also ein Spieler
* @property name Name der Fakultät
*/
class Faculty(val name : String) {

    /*verbleibende Aktionspunkte*/
    var actionPoints : Int = 0

    /*durch Publikationen erzielte Forschungspunkte*/
    var researchPoints : Int = 0

    /*die offenen Publikationsstapel jeder Fakultät*/
    var researchActivity : Map<CardSuit, Stack<ResearchCard>> = CardSuit.values().associateWith{ Stack<ResearchCard>() }

    /*Handkarten (max. 6)*/
    val handCards : MutableList<ResearchCard> = mutableListOf()

    /*Publikationsstapel, offen für alle*/
    val publications : MutableList<ResearchCard> = mutableListOf()

    /*Setzt AP für einen neuen Zug zurück*/
    fun resetActionPoints() : Unit {
        actionPoints = 2
    }

    /*Legt die Karte offen auf den Stapel ihres Teilgebiets*/
    fun addResearch(researchCard : ResearchCard) : Unit {
        researchActivity.getValue(researchCard.suit).push(researchCard)
    }
}