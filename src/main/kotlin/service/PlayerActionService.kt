package service
import entity.Faculty

class PlayerActionService(val rootService: RootService) : AbstractRefreshingService() {
    /**
     * Protokolliert eine Aktion der angegebenen Fakultät.
     * Der Eintrag enthält den Namen der Fakultät und die Beschreibung
     * der Aktion. Er wird am Ende des Protokolls hinzugefügt.
     */
    private fun logAction(
        faculty: Faculty,
        actionDescription: String
    ) {
        // Prüft, ob ein Spiel läuft.
        val game = checkNotNull(rootService.currentGame) {
            "Es läuft kein Spiel."
        }

        // Erstellt einen Protokolleintrag mit dem Namen der Fakultät.
        val entry = "${faculty.name}: $actionDescription"

        // Fügt den Eintrag chronologisch am Ende hinzu.
        game.actionLog.add(entry)
    }
}