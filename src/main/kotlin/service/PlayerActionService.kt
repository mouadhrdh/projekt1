package service

import entity.CardSuit
import entity.ResearchCard
import kotlin.collections.none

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
     * Publiziert die Karten eines Forschungsstapels für die aktive Fakultät in einem bestimmten Teilgebiet.
     * Überprüft die Voraussetzungen (Aktionspunkte und Kartenanzahl), verschiebt die Karten auf den
     * Publikationsstapel, berechnet die Punkte inklusive eventuellem Erstpublikations-Bonus (+1) und zieht die Aktionspunkte ab.
     *
     * @param suit Die Farbe des Teilgebiets (CardSuit), dessen Forschungsstapel publiziert werden soll.
     */

    fun publishResearch(suit: CardSuit){
        val game = checkNotNull(rootService.currentGame) { "Es läuft kein Spiel." }
        val faculty = game.faculties[game.facultyAtTurn]

        //überprüfen, ob der Spieler spielen darf
        check(faculty.actionPoints >= 2) { "Nicht genug Aktionspunkte." }

        val researchStack = checkNotNull(faculty.researchActivity[suit]) { "Forschungsgebiet existiert nicht." }
        val cardCount = researchStack.size
        check(cardCount >= 2) { "Der Forschungsstapel muss mindestens 2 Karten enthalten." }

        //überprüfen, ob das die erste Publikation ist
        val isFirstPublication = game.faculties.none { otherFaculty ->
            otherFaculty.publications.flatten().any { it.suit == suit }
        }

        // Karten verschieben
        // wir nehmen alle Karten nacheinander herunter
        // und packen sie in eine Liste

        val cardsToPublish = mutableListOf<ResearchCard>()
        while (researchStack.size > 0) {
            cardsToPublish.add(researchStack.pop())
        }
        faculty.publications.add(cardsToPublish.toList())

        //punkte berechnen
        val basePoints = when (cardCount) {
            2 -> 3
            3 -> 5
            4 -> 7
            else -> 9
        }

        val totalPoints = basePoints + if (isFirstPublication) 1 else 0
        faculty.researchPoints += totalPoints

        //Aktionspunkte abziehen
        faculty.actionPoints -= 2
        onAllRefreshables { refreshAfterAction() }

    }













}