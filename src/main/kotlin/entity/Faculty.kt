package entity

import tools.aqua.bgw.util.Stack

/**
 * Fakultät, also ein Spieler
 *
 * Sie besitzt Handkarten, vier offene Forschungsstapel
 * (einen pro Teilgebiet), ihre Veröffentlichungen, AP und Forschungspunkte
 *
 * @constructor Erzeugt eine Fakultät ohne Punkte und ohne Karten
 * @property name Name der Fakultät
 */
class Faculty(val name : String) {

    /** verbleibende Aktionspunkte*/
    var actionPoints : Int = 0

    /** durch Publikationen erzielte Forschungspunkte*/
    var researchPoints : Int = 0

    /** die offenen Forschungsstapel jeder Fakultät*/
    val researchActivity : Map<CardSuit, Stack<ResearchCard>> = CardSuit.entries.associateWith{ Stack<ResearchCard>() }

    /** Handkarten (max. 6)*/
    val handCards : MutableList<ResearchCard> = mutableListOf()

    /** Alle Veröffentlichungen der Fakultät, offen für alle einsehbar
     * Jede Veröffentlichung ist eine eigene Gruppe von Karten, alle aus demselben Teilgebiet */
    val publications : MutableList<List<ResearchCard>> = mutableListOf()

    /** Setzt AP für einen neuen Zug zurück*/
    fun resetActionPoints() {
        actionPoints = 2
    }

    /** Legt die Karte offen auf den Stapel ihres Teilgebiets
     *
     * @param researchCard die Karte die abgelegt wird, ihre farbe bestimmt den Stapel*/
    fun addResearch(researchCard : ResearchCard) {
        researchActivity.getValue(researchCard.suit).push(researchCard)
    }
}