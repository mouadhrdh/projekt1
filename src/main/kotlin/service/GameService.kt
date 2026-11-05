package service

class GameService(private val rootService: RootService) : AbstractRefreshingService() {

    /** Beendet den Zug der aktiven Fakultät und prüft das Spielende
     *
     * Ist der Nachziehstapel leer, beginnt die Schlussrunde. Jede Fakultät
     * erhält noch genau einen letzten Zug. Anschließend wird die Schlusswertug durchgeführt
     *
     * @throws IllegalStateException wenn kein Spiel läuft oder das Spiel bereits beendet ist
     *
     */
    fun endTurn() {
        val game = checkNotNull(rootService.currentGame)

        check(game.endgameTurnsLeft != 0) {
            "Das Spiel ist bereits beendet"
        }

        if(game.endgameTurnsLeft == -1) {
            if(game.drawStack.isEmpty()) {
                game.endgameTurnsLeft = game.faculties.size - 1
            }
        } else {
            game.endgameTurnsLeft--
        }

        if(game.endgameTurnsLeft == 0) {
            calculateFinalScore()
            determineWinners()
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
     * @throws IllegalStateException wenn aktuell kein Spiel läuft.
     */
    fun startTurn() {
        val game = checkNotNull(rootService.currentGame)
        game.faculties[game.facultyAtTurn].resetActionPoints()
        onAllRefreshables { refreshAfterTurnChange() }
    }
}