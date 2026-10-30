package service

import entity.Faculty

class GameService(private val rootService: RootService) : AbstractRefreshingService() {


    fun determineWinners(): List<Pair<Int, Faculty>>{
        val aktuellesSpiel = rootService.currentGame ?: return emptyList()
        val alleSpieler = aktuellesSpiel.faculties

        val sortierteSpieler = alleSpieler.sortedByDescending() {it.researchPoints} //Spieler nach punkte sortieren

        val rangliste = mutableListOf<Pair<Int,Faculty>>()
        var aktuellerRang = 1

        for (i in sortierteSpieler.indices) { // Liste durchgehen und Ränge zuweisen
            val spieler = sortierteSpieler[i]

            if (i>0) {
                val vorigerSpieler = sortierteSpieler[i-1]

                if (spieler.researchPoints<vorigerSpieler.researchPoints){ //wenn 2 Spieler den selben Rang haben, dann hat der nächste 1 //Rang höher
                    aktuellerRang++
                }
            }

            rangliste.add(Pair(aktuellerRang, spieler))
        }
        return rangliste
    }

}