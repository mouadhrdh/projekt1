package service


class PlayerActionService(val rootService: RootService) : AbstractRefreshingService() {

    /**
     * Zieht eine neue Forschungskarte vom Nachziehstapel
     * Die gezogene Karte wird der Hand der aktiven Fakultät hinzugefügt.
     * Die Aktion kostet einen Aktionspunkt und ist nur möglich,
     * wenn die Hand weniger als sechs Karten enthält.
     */
    fun gainNewIdea() {
        // Prüft, ob gerade ein Spiel läuft.
        val game = checkNotNull(rootService.currentGame) {
            "Es läuft kein Spiel."
        }

        // Ermittelt die Fakultät, die gerade am Zug ist.
        val faculty = game.faculties[game.facultyAtTurn]

        // Prüft, ob mindestens ein Aktionspunkt verfügbar ist.
        check(faculty.actionPoints >= 1) {
            "Nicht genügend Aktionspunkte."
        }

        // Verhindert, dass die Handkartenbegrenzung überschritten wird.
        check(faculty.handCards.size < 6) {
            "Die Hand ist bereits voll."
        }

        // Prüft, ob noch Karten gezogen werden können.
        check(!game.drawStack.isEmpty()) {
            "Der Nachziehstapel ist leer."
        }

        // Zieht die oberste Karte vom Nachziehstapel.
        val newCard = game.drawStack.pop()

        // Fügt die gezogene Karte der Hand hinzu.
        faculty.handCards.add(newCard)

        // Zieht einen Aktionspunkt ab.
        faculty.actionPoints--
    }
}