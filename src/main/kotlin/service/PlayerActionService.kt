package service

import entity.ResearchCard

/**
 * Service-Klasse für die Spielaktionen der Spieler.
 *
 * @property rootService Referenz auf den [RootService], der die aktuelle Spielinstanz verwaltet.
 */
class PlayerActionService(val rootService: RootService) : AbstractRefreshingService() {

    /** Die gezogenen Karten (1 oder 2), von denen der Spieler bei "Strategie anpassen" eine behält. */
    private var drawnCards: List<ResearchCard> = emptyList()

    /**
     * Ticket #20: Strategie anpassen, Teil 1 (User Story 7).
     *
     * Wirft die ausgewählte Handkarte ab und zieht 2 Karten vom Nachziehstapel.
     * Liegt nur noch eine Karte auf dem Nachziehstapel, wird nur diese gezogen und
     * muss behalten werden. Danach muss [finishAdjustStrategy] aufgerufen werden.
     * Der Aktionspunkt wird erst am Ende der Spielaktion in [finishAdjustStrategy] abgezogen.
     *
     * @param discardCard Handkarte, die abgeworfen wird
     * @return die gezogenen Karten (1 oder 2), aus denen eine behalten wird
     *
     * @throws IllegalStateException wenn kein Spiel läuft, die Aktion bereits gestartet wurde,
     * Aktionspunkte fehlen oder der Nachziehstapel leer ist
     * @throws IllegalArgumentException wenn [discardCard] nicht auf der Hand des Spielers liegt
     */
    fun startAdjustStrategy(discardCard: ResearchCard): List<ResearchCard> {
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        check(drawnCards.isEmpty()) { "Strategie anpassen läuft bereits." }

        val faculty = game.faculties[game.facultyAtTurn]

        // Die Aktion wird bei fehlenden Aktionspunkten oder leerem Nachziehstapel verhindert.
        check(faculty.actionPoints >= 1) { "Nicht genug Aktionspunkte." }
        require(discardCard in faculty.handCards) { "Die Karte liegt nicht auf der Hand." }
        check(game.drawStack.size >= 1) { "Der Nachziehstapel ist leer." }

        // Handkarte abwerfen und 2 Karten ziehen (oder nur 1, wenn nur noch eine da ist).
        // Der Aktionspunkt wird erst am Ende der Spielaktion abgezogen.
        faculty.handCards.remove(discardCard)
        game.discardStack.push(discardCard)
        drawnCards = List(minOf(2, game.drawStack.size)) { game.drawStack.pop() }

        // Danach muss die GUI aktualisiert werden.
        onAllRefreshables { refreshAfterAction() }

        return drawnCards
    }

    /**
     * Ticket #20: Strategie anpassen, Teil 2 (User Story 7).
     *
     * Der Spieler behält eine der gezogenen Karten, die andere (falls vorhanden) wird
     * abgeworfen. Am Ende der Spielaktion wird 1 Aktionspunkt abgezogen.
     *
     * @param keepCard die gezogene Karte, die behalten wird
     *
     * @throws IllegalStateException wenn kein Spiel läuft oder [startAdjustStrategy]
     * nicht vorher aufgerufen wurde
     * @throws IllegalArgumentException wenn [keepCard] keine der gezogenen Karten ist
     */
    fun finishAdjustStrategy(keepCard: ResearchCard) {
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        check(drawnCards.isNotEmpty()) { "Strategie anpassen wurde nicht gestartet." }
        require(drawnCards.any { it === keepCard }) { "Die Karte wurde nicht gezogen." }

        val faculty = game.faculties[game.facultyAtTurn]

        // Eine Karte behalten, die andere (falls vorhanden) abwerfen.
        faculty.handCards.add(keepCard)
        drawnCards.filter { it !== keepCard }.forEach { game.discardStack.push(it) }
        drawnCards = emptyList()

        // Ende der Spielaktion: 1 Aktionspunkt abziehen und GUI aktualisieren.
        faculty.actionPoints -= 1
        onAllRefreshables { refreshAfterAction() }
    }
    /**
     * Ticket #21: Literatur nutzen (User Story 8).
     *
     * Kostet 2 Aktionspunkte. Der Spieler nimmt eine beliebige Karte aus der zentralen
     * Literatur und legt sie auf seinen passenden Stapel (Forschungsgebiet der Karte).
     * Die übrigen Karten rücken lückenlos zusammen, die Reihenfolge bleibt erhalten.
     *
     * @param literatureCard Karte aus der zentralen Literatur
     *
     * @throws IllegalStateException wenn kein Spiel läuft oder Aktionspunkte fehlen
     * @throws IllegalArgumentException wenn [literatureCard] nicht in der zentralen Literatur liegt
     */
    fun useLiterature(literatureCard: ResearchCard) {
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        val faculty = game.faculties[game.facultyAtTurn]

        // Die Aktion wird bei fehlenden Aktionspunkten verhindert.
        check(faculty.actionPoints >= 2) { "Nicht genug Aktionspunkte." }
        require(game.centralLiterature.any { it === literatureCard }) {
            "Die Karte liegt nicht in der zentralen Literatur."
        }

        // 2 AP abziehen, Karte nehmen (die Liste rückt lückenlos zusammen)
        // und auf den passenden Stapel legen.
        faculty.actionPoints -= 2
        game.centralLiterature.remove(literatureCard)
        faculty.researchActivity.getValue(literatureCard.suit).push(literatureCard)
        onAllRefreshables { refreshAfterAction() }
    }
}