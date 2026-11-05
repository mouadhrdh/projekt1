package service

import entity.CardSuit
import entity.Faculty

class PlayerActionService(val rootService: RootService) : AbstractRefreshingService() {
    /**
     * Bremst die Forschung eines gegnerischen Fakultätsmitglieds aus.
     * Dafür werden zwei Aktionspunkte verbraucht und die oberste Karte
     * des ausgewählten Forschungsstapels auf den Ablagestapel gelegt.
     * @param opponentIndex Index der gegnerischen Fakultät, deren Forschung
     * ausgebremst werden soll.
     * @param suit Kartensymbol des Forschungsstapels, von dem die oberste
     * Karte entfernt werden soll
     */
    fun stopCompetition(opponentIndex: Int, suit: CardSuit) {
        // Prüft, ob gerade ein Spiel läuft.
        val game = checkNotNull(rootService.currentGame) {
            "Es läuft kein Spiel."
        }

        // Ermittelt die Fakultät, die gerade am Zug ist.
        val faculty = game.faculties[game.facultyAtTurn]

        // Prüft, ob genügend Aktionspunkte vorhanden sind.
        check(faculty.actionPoints >= 2) {
            "Nicht genügend Aktionspunkte."
        }

        // Prüft, ob der angegebene Spielerindex gültig ist.
        require(opponentIndex in game.faculties.indices) {
            "Ungültiger Spieler."
        }

        // Verhindert, dass die eigene Fakultät ausgewählt wird.
        require(opponentIndex != game.facultyAtTurn) {
            "Du kannst dich nicht selbst ausbremsen."
        }

        // Ermittelt die gegnerische Fakultät.
        val opponent = game.faculties[opponentIndex]

        // Ermittelt den Forschungsstapel mit dem ausgewählten Symbol.
        val researchStack = requireNotNull(
            opponent.researchActivity[suit]
        ) {
            "Für dieses Kartensymbol existiert kein Forschungsstapel."
        }

        // Ein leerer Forschungsstapel kann nicht ausgebremst werden.
        check(!researchStack.isEmpty()) {
            "Der Forschungsstapel ist leer."
        }

        // Entfernt die oberste Karte des gegnerischen Forschungsstapels.
        val removedCard = researchStack.pop()

        // Legt die entfernte Karte auf den Ablagestapel.
        game.discardStack.push(removedCard)

        // Zieht die Kosten der Aktion von den Aktionspunkten ab.
        faculty.actionPoints -= 2

        logAction(faculty, "Konkurrenz ausbremsen")
        onAllRefreshables { refreshAfterAction() }
    }
}