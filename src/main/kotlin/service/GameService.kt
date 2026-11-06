package service
import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard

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
    fun startNewGame(playerNames: List<String>, turnOrder: List<String> = playerNames) {
        rootService.currentGame = createGame(playerNames, turnOrder)
    }

    /**
     * Startet eine spielbereite Partie in der gewünschten Reihenfolge. Jede Fakultät erhält
     * fünf Handkarten, sechs Karten bilden die zentrale Literatur, und der Rest bleibt im
     * Nachziehstapel. Die erste Fakultät startet mit zwei Aktionspunkten.
     *
     * @param playerNames Namen von zwei bis vier Spielern.
     * @param turnOrder Spielreihenfolge mit jedem Namen genau einmal.
     * @throws IllegalArgumentException bei ungültigen Namen oder einer ungültigen Reihenfolge.
     */
    fun startPlayableGame(playerNames: List<String>, turnOrder: List<String> = playerNames) {
        val game = createGame(playerNames, turnOrder)
        val deck = CardSuit.entries.flatMap { suit ->
            CardValue.entries.map { value -> ResearchCard(value, suit) }
        }.shuffled()
        deck.forEach { game.drawStack.push(it) }

        repeat(5) {
            game.faculties.forEach { it.handCards.add(game.drawStack.pop()) }
        }
        repeat(6) { game.centralLiterature.add(game.drawStack.pop()) }
        game.faculties.first().resetActionPoints()

        rootService.currentGame = game
        onAllRefreshables { refreshAfterGameStart() }
    }

    /** Validiert die Spielerkonfiguration, bevor der laufende Spielzustand ersetzt wird. */
    private fun createGame(playerNames: List<String>, turnOrder: List<String>): FacultyGame {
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

        return FacultyGame(turnOrder.map { Faculty(it) })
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

    /** Ein laufender Zug kann enden, sobald keine legale Aktion mehr verfügbar ist. */
    fun canEndTurn(): Boolean {
        val game = rootService.currentGame ?: return false
        return game.endgameTurnsLeft != 0 &&
            game.facultyAtTurn in game.faculties.indices &&
            !rootService.playerActionService.isAdjustingStrategy &&
            playableActions(game).isEmpty()
    }

    /** Beendet den Zug der aktiven Fakultät und prüft das Spielende.
     *
     * Ist der Nachziehstapel leer, beginnt die Schlussrunde. Jede andere Fakultät
     * erhält noch genau einen letzten Zug. Anschließend folgt die Schlusswertung.
     *
     * @throws IllegalStateException wenn kein Spiel läuft, die Partie beendet ist,
     * eine Strategieauswahl offen ist oder noch eine legale Aktion verfügbar ist.
     *
     */
    fun endTurn() {
        val game = checkNotNull(rootService.currentGame)

        check(game.endgameTurnsLeft != 0) {
            "Das Spiel ist bereits beendet"
        }
        check(!rootService.playerActionService.isAdjustingStrategy) { "Schließe zuerst Strategie anpassen ab." }
        check(canEndTurn()) { "Verbrauche zuerst deine verbleibenden Aktionspunkte." }

        if(game.endgameTurnsLeft == -1) {
            if(game.drawStack.isEmpty()) {
                game.endgameTurnsLeft = game.faculties.size - 1
            }
        } else {
            game.endgameTurnsLeft--
        }

        if(game.endgameTurnsLeft == 0) {
            calculateFinalScore()
            val ranking = determineWinners()
            onAllRefreshables {
                refreshAfterGameEnd(ranking)
            }
            return
        }
        game.nextFaculty()
        startTurn()
    }

    /**
     * Startet einen neuen Spielzug für die aktuell aktive Fakultät.
     *
     * Setzt die Aktionspunkte der aktiven Fakultät zurück und informiert
     * alle registrierten Refreshables darüber, dass sich der Spielzug geändert hat.
     *
     * @throws IllegalStateException wenn kein aktiver Zug gestartet werden kann.
     */
    fun startTurn() {
        val game = checkNotNull(rootService.currentGame)
        check(game.endgameTurnsLeft != 0) { "Das Spiel ist bereits beendet" }
        check(!rootService.playerActionService.isAdjustingStrategy) { "Schließe zuerst Strategie anpassen ab." }
        game.faculties[game.facultyAtTurn].resetActionPoints()
        onAllRefreshables { refreshAfterTurnChange() }
    }

}
