package service

import entity.Faculty
import entity.ResearchCard

/**
 * Service-Klasse für die Spielaktionen der Spieler.
 *
 * @property rootService Referenz auf den [RootService], der die aktuelle Spielinstanz verwaltet.
 */
class PlayerActionService(val rootService: RootService) : AbstractRefreshingService() {

    /**
     * Hängt eine ausgeführte Spielaktion an das Protokoll des laufenden Spiels an.
     *
     * Das Format lautet `Name: Beschreibung`; ältere Einträge bleiben unverändert
     * vor dem neuen Eintrag stehen. Diese Methode verändert keine Karten,
     * Aktionspunkte oder Zugreihenfolge und löst selbst keinen Refresh aus.
     * Ausführende Aktionsmethoden protokollieren nach ihrer Zustandsänderung und
     * vor dem anschließenden Refresh. Verdeckte Karten müssen dabei geheim bleiben.
     *
     * @param faculty Fakultät, die die beschriebene Aktion ausgeführt hat.
     * @param actionDescription Beschreibung der bereits ausgeführten Aktion.
     * @throws IllegalStateException wenn kein Spiel läuft.
     */
    fun logAction(faculty: Faculty, actionDescription: String) {
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        game.log.add("${faculty.name}: $actionDescription")
    }

    /** Die gezogenen Karten (1 oder 2), von denen der Spieler bei "Strategie anpassen" eine behält. */
    private var drawnCards: List<ResearchCard> = emptyList()

    /**
     * Ticket #20: Strategie anpassen, Teil 1 (User Story 7).
     *
     * Wirft die ausgewählte Handkarte ab und zieht 2 Karten vom Nachziehstapel.
     * Liegt nur noch eine Karte auf dem Nachziehstapel, wird nur diese gezogen und
     * muss behalten werden. Danach muss [finishAdjustStrategy] aufgerufen werden.
     * Der Aktionspunkt wird erst am Ende der Spielaktion in [finishAdjustStrategy] abgezogen.
     * Erst der erfolgreiche Abschluss wird als eine Aktion protokolliert.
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
     * Der Abschluss wird genau einmal vor dem Refresh protokolliert; die
     * Identität der behaltenen Handkarte wird dabei nicht veröffentlicht.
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
        logAction(faculty, "Strategie anpassen")
        onAllRefreshables { refreshAfterAction() }
    }

    /**
     * Ticket #21: Literatur nutzen (User Story 8).
     *
     * Kostet 2 Aktionspunkte. Der Spieler nimmt eine beliebige Karte aus der zentralen
     * Literatur und legt sie auf seinen passenden Stapel (Forschungsgebiet der Karte).
     * Die übrigen Karten rücken lückenlos zusammen, die Reihenfolge bleibt erhalten.
     * Die erfolgreiche Aktion wird vor dem Refresh protokolliert.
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
        logAction(faculty, "Literatur nutzen")
        onAllRefreshables { refreshAfterAction() }
    }

    /**
     * Ticket #24: Gain a new idea.
     *
     * The current faculty draws one card from the draw stack.
     * The action costs one action point.
     * A successful action is logged before refreshing the view, without revealing
     * the identity of the newly drawn private card.
     *
     * @throws IllegalStateException if no game is running,
     * the faculty has insufficient action points,
     * the hand is full, or the draw stack is empty.
     */
    fun gainNewIdea() {
        val game = checkNotNull(rootService.currentGame) {
            "No game is currently running."
        }

        val faculty = game.faculties[game.facultyAtTurn]

        check(faculty.actionPoints >= 1) {
            "Not enough action points."
        }

        check(faculty.handCards.size < 6) {
            "Your hand is already full."
        }

        check(!game.drawStack.isEmpty()) {
            "The draw pile is empty."
        }

        val newCard = game.drawStack.pop()

        faculty.handCards.add(newCard)
        faculty.actionPoints -= 1

        logAction(faculty, "Neue Idee gewinnen")
        onAllRefreshables { refreshAfterAction() }
    }
    /**
     * Führt die Aktion "Forschung vorantreiben" aus.
     *
     * Der Spieler legt eine Forschungskarte aus seiner Hand
     * auf den passenden Forschungsstapel und zieht eine neue
     * Karte für die zentrale Literatur.
     *
     * @param handCard Die Forschungskarte, die ausgespielt werden soll.
     */
    fun advancedResearch(handCard: ResearchCard) {

        // Prüfen, ob ein Spiel läuft.
        val game = checkNotNull(rootService.currentGame) {
            "Es läuft kein Spiel."
        }

        // Aktuellen Spieler bestimmen.
        val faculty: Faculty = game.faculties[game.facultyAtTurn]

        // Prüfen, ob der Spieler noch Aktionspunkte hat.
        check(faculty.actionPoints >= 1) {
            "Nicht genügend Aktionspunkte."
        }

        // Prüfen, ob die Karte auf der Hand des Spielers ist.
        require(faculty.handCards.contains(handCard)) {
            "Die ausgewählte Karte befindet sich nicht auf der Hand."
        }

        // Forschungsstapel mit passendem Symbol finden.
        val researchStack = faculty.researchActivity[handCard.suit]

        requireNotNull(researchStack) {
            "Für dieses Symbol existiert kein Forschungsstapel."
        }

        // Prüfen, ob noch Karten zum Nachziehen vorhanden sind.
        // Diese Prüfung muss vor jeder Änderung des Spielzustands erfolgen.
        check(!game.drawStack.isEmpty()) {
            "Der Nachziehstapel ist leer."
        }

        // Karte aus der Hand entfernen.
        faculty.handCards.remove(handCard)

        // Karte auf den passenden Forschungsstapel legen.
        researchStack.push(handCard)

        // Eine neue Karte vom Nachziehstapel ziehen.
        val newCard = game.drawStack.pop()

        // Die zentrale Literatur soll höchstens sechs Karten enthalten.
        if (game.centralLiterature.size >= 6) {
            game.centralLiterature.removeAt(0)
        }

        // Neue Karte offen zur zentralen Literatur hinzufügen.
        game.centralLiterature.add(newCard)

        // Einen Aktionspunkt abziehen.
        faculty.actionPoints--

        // Aktion im Spielprotokoll speichern.
        logAction(
            faculty,
            "Forschung vorantreiben"
        )

        // GUI über die Änderung des Spielzustands informieren.
        onAllRefreshables {
            refreshAfterAction()
        }
    }

}