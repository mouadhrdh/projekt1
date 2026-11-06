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
     * Ticket #15: Spielreihenfolge auswählen (User Story 2).
     * @param playerNames Namen der Spieler (2 bis 4, nicht leer, eindeutig)
     * @param turnOrder gewünschte Spielreihenfolge (jeder Spieler genau einmal),
     * Standard ist die Reihenfolge von [playerNames]
     *
     * @throws IllegalArgumentException wenn die Spieleranzahl nicht zwischen
     * 2 und 4 liegt, ein Name leer ist oder ein Name doppelt vorkommt
     * oder die Reihenfolge nicht jeden Spieler genau einmal enthält
     */
    fun startNewGame(playerNames: List<String>, turnOrder: List<String> = playerNames) { // #15
        // Das Spiel darf nur mit 2 bis 4 Spielern gestartet werden.
        require(playerNames.size in 2..4) { "Es müssen 2 bis 4 Spieler teilnehmen." }

        // Jeder Spieler muss anhand seines Namens erkennbar sein:
        // Namen dürfen nicht leer sein ...
        require(playerNames.all { it.isNotBlank() }) { "Spielernamen dürfen nicht leer sein." }

        // ... und müssen eindeutig sein.
        require(playerNames.toSet().size == playerNames.size) { "Spielernamen müssen eindeutig sein." }

        // #15: Jeder Spieler kommt in der gewünschten Reihenfolge genau einmal vor.
        require(turnOrder.size == playerNames.size && turnOrder.toSet() == playerNames.toSet()) {
            "Die Reihenfolge muss jeden Spieler genau einmal enthalten."
        }

        // Pro Spielername wird eine Fakultät erstellt (#15: in der gewünschten Reihenfolge).
        val faculties = turnOrder.map { Faculty(it) }.toMutableList() // #15

        // Neues Spiel erzeugen und im RootService speichern.
        rootService.currentGame = FacultyGame(faculties)
    }

    /**
     * Ordnet die Fakultäten nach ihren bereits berechneten Forschungspunkten.
     * Gleiche Punktzahlen erhalten denselben Rang. Die nächste unterschiedliche
     * Punktzahl erhält den darauffolgenden Rang.
     *
     * @return Rang und Fakultät für jeden Spieler oder eine leere Liste ohne Spiel.
     */
    fun determineWinners(): List<Pair<Int, Faculty>> {
        val game = rootService.currentGame ?: return emptyList()
        val sortedFaculties = game.faculties.sortedByDescending { it.researchPoints }
        var rank = 0
        var previousPoints: Int? = null
        return sortedFaculties.map { faculty ->
            if (faculty.researchPoints != previousPoints) {
                rank++
                previousPoints = faculty.researchPoints
            }
            rank to faculty
        }
    }
        /** Berechnet die zusätzlichen Forschungspunkte am Spielende. */
    fun calculateFinalScore() {
        val game = checkNotNull(rootService.currentGame)

        for (faculty in game.faculties) {
            val publishedCards = faculty.publications.flatten()

            for (suit in CardSuit.entries) {
                val myPublishedCount = publishedCards.count { it.suit == suit }
                val rankedCounts = game.faculties
                    .map { other ->
                        other.publications.sumOf { group ->
                            group.count { it.suit == suit }
                        }
                    }
                    .filter { it > 0 }
                    .distinct()
                    .sortedDescending()

                if (myPublishedCount == rankedCounts.firstOrNull()) {
                    faculty.researchPoints += 5
                } else if (myPublishedCount == rankedCounts.getOrNull(1)) {
                    faculty.researchPoints += 2
                }

                if (myPublishedCount >= 8) {
                    faculty.researchPoints += 4
                }
            }

            if (CardSuit.entries.all { suit -> publishedCards.any { it.suit == suit } }) {
                faculty.researchPoints += 3
            }

            faculty.researchPoints += faculty.researchActivity.values.sumOf { it.size }
        }
    }
}
