package service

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
}