package service


import entity.CardSuit
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard


/**
 * Service-Klasse für die Spielaktionen der Spieler.
 *
 * @property rootService Referenz auf den [RootService], der die aktuelle Spielinstanz verwaltet.
 */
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
        val game = requireActiveGame()
        requireNoPendingStrategy()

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



    /**
     * Hängt eine ausgeführte Spielaktion an das Protokoll des laufenden Spiels an.
     *
     * Das Format lautet `Name: Beschreibung`; ältere Einträge bleiben unverändert
     * vor dem neuen Eintrag stehen. Der Eintrag erscheint außerdem auf der Konsole.
     * Diese Methode verändert keine Karten,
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
        val entry = "${faculty.name}: $actionDescription"
        game.log.add(entry)
        println(entry)
    }

    /** Die gezogenen Karten (1 oder 2), von denen der Spieler bei "Strategie anpassen" eine behält. */
    private var drawnCards: List<ResearchCard> = emptyList()

    /** Ob die Kartenauswahl für Strategie anpassen noch offen ist. */
    val isAdjustingStrategy: Boolean
        get() = drawnCards.isNotEmpty()

    /** Gibt die ausstehenden Karten in der Reihenfolge der angezeigten Auswahl zurück. */
    internal val strategyChoices: List<ResearchCard>
        get() = drawnCards.toList()

    /** Verwirft die ausstehende Auswahl der vorherigen Partie. */
    internal fun resetStrategySelection() {
        drawnCards = emptyList()
    }

    /** Weist Spielaktionen zurück, wenn keine laufende Partie vorhanden ist. */
    private fun requireActiveGame(noGameMessage: String = "Es läuft kein Spiel."): FacultyGame {
        val game = checkNotNull(rootService.currentGame) { noGameMessage }
        check(game.endgameTurnsLeft != 0) { "Das Spiel ist bereits beendet." }
        return game
    }

    /** Schützt den reservierten Aktionspunkt und die ausstehende Kartenauswahl. */
    private fun requireNoPendingStrategy() {
        check(!isAdjustingStrategy) { "Schließe zuerst Strategie anpassen ab." }
    }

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
        val game = requireActiveGame()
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
        val choices = List(minOf(2, game.drawStack.size)) { game.drawStack.pop() }
        drawnCards = choices

        // Danach muss die GUI aktualisiert werden.
        onAllRefreshables { refreshAfterAction() }

        return choices.toList()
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
        val game = requireActiveGame()
        check(drawnCards.isNotEmpty()) { "Strategie anpassen wurde nicht gestartet." }
        require(drawnCards.any { it === keepCard }) { "Die Karte wurde nicht gezogen." }

        val faculty = game.faculties[game.facultyAtTurn]
        check(faculty.actionPoints >= 1) { "Nicht genug Aktionspunkte." }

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
        val game = requireActiveGame()
        requireNoPendingStrategy()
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
        val game = requireActiveGame("No game is currently running.")
        requireNoPendingStrategy()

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
     * Legt eine Handkarte für einen Aktionspunkt auf den passenden Forschungsstapel.
     * Ist der Nachziehstapel nicht leer, kommt seine oberste Karte ans Ende der
     * zentralen Literatur. Bei sechs Literaturkarten wandert die älteste auf
     * den Ablagestapel. Bei leerem Nachziehstapel bleibt die Literatur unverändert.
     *
     * @param handCard Die Forschungskarte, die ausgespielt werden soll.
     * @throws IllegalStateException wenn kein Spiel läuft, ein Aktionspunkt fehlt
     * oder die laufende Strategieauswahl noch nicht abgeschlossen ist.
     * @throws IllegalArgumentException wenn die Karte nicht auf der aktiven Hand liegt.
     */
    fun advancedResearch(handCard: ResearchCard) {
        val game = requireActiveGame()
        val faculty = checkNotNull(game.faculties.getOrNull(game.facultyAtTurn)) {
            "Der aktive Spieler ist ungültig."
        }

        requireNoPendingStrategy()
        check(faculty.actionPoints >= 1) { "Nicht genug Aktionspunkte." }
        check(game.centralLiterature.size <= 6) {
            "Die zentrale Literatur darf höchstens sechs Karten enthalten."
        }

        val handIndex = faculty.handCards.indexOfFirst { it === handCard }
        require(handIndex >= 0) {
            "Die Karte befindet sich nicht auf der Hand des Spielers."
        }
        val researchPile = faculty.researchActivity.getValue(handCard.suit)

        faculty.handCards.removeAt(handIndex)
        researchPile.push(handCard)

        if (!game.drawStack.isEmpty()) {
            if (game.centralLiterature.size == 6) {
                game.discardStack.push(game.centralLiterature.removeAt(0))
            }
            game.centralLiterature.add(game.drawStack.pop())
        }

        faculty.actionPoints -= 1
        logAction(faculty, "Forschung vorantreiben")
        onAllRefreshables { refreshAfterAction() }
    }

    /** Führt „Forschung vorantreiben“ für die ausgewählte Handkarte aus. */
    fun advanceResearch(researchCard: ResearchCard) {
        advancedResearch(researchCard)
    }

    /**
     * Publiziert den Forschungsstapel eines Teilgebiets als eine Kartengruppe.
     * Die Karten behalten ihre Stapelreihenfolge von unten nach oben.
     *
     * Die Aktion kostet zwei AP und erfordert mindestens zwei Karten.
     * Die erste Publikation eines Teilgebiets bringt einen zusätzlichen Punkt.
     *
     * @param suit Teilgebiet des Forschungsstapels.
     * @throws IllegalStateException wenn die Aktion im aktuellen Zustand nicht erlaubt ist.
     */
    fun publishResearch(suit: CardSuit) {
        val game = requireActiveGame()
        val faculty = checkNotNull(game.faculties.getOrNull(game.facultyAtTurn)) {
            "Der aktive Spieler ist ungültig."
        }

        requireNoPendingStrategy()
        check(faculty.actionPoints >= 2) { "Nicht genug Aktionspunkte." }

        val researchStack = checkNotNull(faculty.researchActivity[suit]) {
            "Forschungsgebiet existiert nicht."
        }
        val cardCount = researchStack.size
        check(cardCount >= 2) { "Der Forschungsstapel muss mindestens 2 Karten enthalten." }

        val isFirstPublication = game.faculties.none { otherFaculty ->
            otherFaculty.publications.any { publication -> publication.any { it.suit == suit } }
        }
        val basePoints = when (cardCount) {
            2 -> 3
            3 -> 5
            4 -> 7
            else -> 9
        }

        val publication = List(cardCount) { researchStack.pop() }.reversed()
        faculty.publications.add(publication)
        faculty.researchPoints += basePoints + if (isFirstPublication) 1 else 0
        faculty.actionPoints -= 2

        logAction(faculty, "Forschung publizieren")
        onAllRefreshables { refreshAfterAction() }
    }
}
