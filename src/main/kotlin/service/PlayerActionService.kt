package service

import entity.ResearchCard

/**
 * Service-Klasse für die Spielaktionen der Spieler.
 *
 * @property rootService Referenz auf den [RootService], der die aktuelle Spielinstanz verwaltet.
 */
class PlayerActionService(val rootService: RootService) : AbstractRefreshingService() {

    /** Die zwei gezogenen Karten, von denen der Spieler bei "Strategie anpassen" eine behält. */
    private var drawnCards: List<ResearchCard> = emptyList()

    /**
     * Ticket #20: Strategie anpassen, Teil 1 (User Story 7).
     *
     * Kostet 1 Aktionspunkt. Wirft die ausgewählte Handkarte ab und zieht 2 Karten
     * vom Nachziehstapel. Danach muss [finishAdjustStrategy] aufgerufen werden.
     *
     * @param discardCard Handkarte, die abgeworfen wird
     * @return die zwei gezogenen Karten, aus denen eine behalten wird
     *
     * @throws IllegalStateException wenn kein Spiel läuft, die Aktion bereits gestartet wurde,
     * Aktionspunkte fehlen oder der Nachziehstapel weniger als 2 Karten hat
     * @throws IllegalArgumentException wenn [discardCard] nicht auf der Hand des Spielers liegt
     */
    fun startAdjustStrategy(discardCard: ResearchCard): List<ResearchCard> {
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        check(drawnCards.isEmpty()) { "Strategie anpassen läuft bereits." }

        val faculty = game.faculties[game.facultyAtTurn]

        // Die Aktion wird bei fehlenden Aktionspunkten verhindert.
        check(faculty.actionPoints >= 1) { "Nicht genug Aktionspunkte." }
        require(discardCard in faculty.handCards) { "Die Karte liegt nicht auf der Hand." }
        check(game.drawStack.size >= 2) { "Der Nachziehstapel hat zu wenige Karten." }

        // 1 AP abziehen, Handkarte abwerfen, 2 Karten ziehen.
        faculty.actionPoints -= 1
        faculty.handCards.remove(discardCard)
        game.discardStack.push(discardCard)
        drawnCards = List(2) { game.drawStack.pop() }

        return drawnCards
    }

    /**
     * Ticket #20: Strategie anpassen, Teil 2 (User Story 7).
     *
     * Der Spieler behält eine der beiden gezogenen Karten, die andere wird abgeworfen.
     *
     * @param keepCard die gezogene Karte, die behalten wird
     *
     * @throws IllegalStateException wenn kein Spiel läuft oder [startAdjustStrategy]
     * nicht vorher aufgerufen wurde
     * @throws IllegalArgumentException wenn [keepCard] keine der gezogenen Karten ist
     */
    fun finishAdjustStrategy(keepCard: ResearchCard) {
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        check(drawnCards.size == 2) { "Strategie anpassen wurde nicht gestartet." }
        require(drawnCards.any { it === keepCard }) { "Die Karte wurde nicht gezogen." }

        val faculty = game.faculties[game.facultyAtTurn]
        val otherCard = drawnCards.first { it !== keepCard }

        // Eine Karte behalten, die andere abwerfen.
        faculty.handCards.add(keepCard)
        game.discardStack.push(otherCard)
        drawnCards = emptyList()
    }
}