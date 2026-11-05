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
     * Whether a strategy adjustment is waiting for its retained card.
     *
     * Other player actions must wait until [finishAdjustStrategy] completes.
     * Reading this property does not change the game or notify refreshables.
     */
    val isAdjustingStrategy: Boolean
        get() = drawnCards.isNotEmpty()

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
     * Advances the active player's research using one exact hand-card instance.
     *
     * The card is removed from the active hand and pushed onto the research
     * pile matching its suit. The action consumes one AP. If the draw pile
     * contains a card, its top card becomes the newest central literature.
     * When the literature already has six cards, its oldest card is moved to
     * the discard pile first. An empty draw pile does not prevent research;
     * in that case the literature and discard pile remain unchanged.
     *
     * All preconditions are checked before cards or AP change. Exactly one
     * [Refreshable.refreshAfterAction] notification is sent to each registered
     * refreshable after success; rejected requests send no notification.
     *
     * @param researchCard The actual card instance held by the active player;
     * a different instance with the same suit and value is not accepted.
     * @throws IllegalStateException If no game is running, its active-player
     * index is invalid, a strategy adjustment is pending, fewer than one AP
     * remains, or the central literature already exceeds six cards.
     * @throws IllegalArgumentException If [researchCard] does not belong to
     * the active player's hand.
     */
    fun advanceResearch(researchCard: ResearchCard) {
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        val faculty = checkNotNull(game.faculties.getOrNull(game.facultyAtTurn)) {
            "Der aktive Spieler ist ungültig."
        }
        check(!isAdjustingStrategy) { "Schließe zuerst Strategie anpassen ab." }
        check(faculty.actionPoints >= 1) { "Nicht genug Aktionspunkte." }
        check(game.centralLiterature.size <= 6) {
            "Die zentrale Literatur darf höchstens sechs Karten enthalten."
        }
        val handIndex = faculty.handCards.indexOfFirst { it === researchCard }
        require(handIndex >= 0) {
            "Die Karte befindet sich nicht auf der Hand des Spielers."
        }
        val researchPile = faculty.researchActivity.getValue(researchCard.suit)

        faculty.handCards.removeAt(handIndex)
        researchPile.push(researchCard)
        faculty.actionPoints -= 1

        if (!game.drawStack.isEmpty()) {
            if (game.centralLiterature.size == 6) {
                game.discardStack.push(game.centralLiterature.removeAt(0))
            }
            game.centralLiterature.add(game.drawStack.pop())
        }

        onAllRefreshables { refreshAfterAction() }
    }
}
