package service

import entity.CardSuit
import entity.Faculty
import entity.FacultyGame

 /**
 * Service-Klasse für den Spielablauf (Spielstart, Zugwechsel, Spielende).

 */
class GameService(private val rootService: RootService) : AbstractRefreshingService() {

    /**
     * Ticket #14: Spieler konfigurieren (User Story 1).
     * @param playerNames Namen der Spieler (2 bis 4, nicht leer, eindeutig)
     *
     * @throws IllegalArgumentException wenn die Spieleranzahl nicht zwischen
     * 2 und 4 liegt, ein Name leer ist oder ein Name doppelt vorkommt
     */
    fun startNewGame(playerNames: List<String>) {
        // Das Spiel darf nur mit 2 bis 4 Spielern gestartet werden.
        require(playerNames.size in 2..4) { "Es müssen 2 bis 4 Spieler teilnehmen." }

        // Jeder Spieler muss anhand seines Namens erkennbar sein:
        // Namen dürfen nicht leer sein ...
        require(playerNames.all { it.isNotBlank() }) { "Spielernamen dürfen nicht leer sein." }

        // ... und müssen eindeutig sein.
        require(playerNames.toSet().size == playerNames.size) { "Spielernamen müssen eindeutig sein." }

        // Pro Spielername wird eine Fakultät erstellt.
        val faculties = playerNames.map { Faculty(it) }.toMutableList()

        // Neues Spiel erzeugen und im RootService speichern.
        rootService.currentGame = FacultyGame(faculties)
    }

     /**
      * Ermittelt die finale Platzierung (Rangliste) aller teilnehmenden Fakultäten
      * basierend auf ihren erreichten Forschungspunkten.
      *
      * Die Spieler werden absteigend nach Punkten sortiert. Bei Punktegleichstand
      * erhalten die entsprechenden Spieler exakt denselben Rang.
      *
      * @return Eine sortierte Liste aus Paaren bestehend aus der Platzierung (Rang)
      *         und der zugehörigen Fakultät. Gibt eine leere Liste zurück, falls momentan
      *         kein Spiel aktiv ist.
      */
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

     /**
      * Berechnet die abschließende Wertung für alle Fakultäten am Ende des Spiels.
      * Berücksichtigt dabei Mehrheiten in den Teilgebieten, breite Aufstellungen,
      * Forschungsschwerpunkte sowie noch unpublizierte Karten auf den Forschungsstapeln.
      */
     fun calculateFinalScore () {
         val game= checkNotNull(rootService.currentGame)

         // jeden spieler durchgehen
         for (faculty in game.faculties) {

             // jeden Teilgebiet durchgehen
             for (suit in CardSuit.values()) {

                 //rausfinden, wie viele karten in diesen Gebiet er publiziert hat
                 val myPublishedCount = faculty.publications.count { it.suit == suit }

                 //rausfinden, wie viele Karten die anderen publiziert haben
                 val allPublishedCounts = game.faculties
                     .map { f -> f.publications.count { it.suit == suit } }
                     .filter { it > 0 }

                 val rankedCounts = allPublishedCounts.distinct().sortedDescending()

                 // +5 punkte für am meisten publizierten karten und +2 für zweitmeisten
                 if (myPublishedCount > 0) {
                     if (rankedCounts.isNotEmpty() && myPublishedCount == rankedCounts[0]) {
                         faculty.researchPoints += 5
                     }
                      else if (rankedCounts.size > 1 && myPublishedCount == rankedCounts[1]) {
                         faculty.researchPoints += 2
                      }


                 }

                 //falls ein spieler mindestens 8 karten in diesen Gebiet publiziert hat
                 if (myPublishedCount >= 8){
                     faculty.researchPoints += 4
                 }
             }

             //falls der Spieler in alle Gebiete publiziert hat
             val hasPublishedInAllSuits = CardSuit.values().all { suit ->
                 faculty.publications.any { it.suit == suit }
             }

             if (hasPublishedInAllSuits) {
                 faculty.researchPoints += 3
             }

             //falls der Spieler noch unpublizierte Karten hat
             var unpublishedCardCount = 0
             for (suit in CardSuit.values()) {
                 val stack = faculty.researchActivity[suit]
                 if (stack != null) {
                     unpublishedCardCount += stack.size
                 }
             }
             faculty.researchPoints += unpublishedCardCount
         }

         val sortedFaculties = game.faculties.sortedByDescending { it.researchPoints }

         val rangliste: List<Pair<Int,Faculty>> = sortedFaculties.mapIndexed { index, faculty ->
             Pair(index + 1, faculty)
         }

         onAllRefreshables { refreshAfterGameEnd(rangliste) }
     }

 }




