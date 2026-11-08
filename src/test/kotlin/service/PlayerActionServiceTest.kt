package service


import entity.CardSuit
import entity.CardValue
import entity.Faculty

import entity.ResearchCard
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

/** Tests für die Spielaktionen im PlayerActionService. */
class PlayerActionServiceTest {

    /** Startet ein Spiel, gibt dem Spieler am Zug 5 Handkarten und legt 5 Karten auf den Nachziehstapel. */
    private fun setupGame(rootService: RootService, actionPoints: Int = 2): Faculty {
        rootService.gameService.startNewGame(listOf("Alice", "Bob"))
        val game = rootService.currentGame!!
        val faculty = game.faculties[game.facultyAtTurn]
        faculty.actionPoints = actionPoints
        repeat(5) { faculty.handCards.add(ResearchCard(CardValue.TWO, CardSuit.CLUBS)) }
        repeat(5) { game.drawStack.push(ResearchCard(CardValue.ACE, CardSuit.SPADES)) }
        return faculty
    }


    /**
     * Testet den normalen, erfolgreichen Ablauf der Aktion
     * "Konkurrenz ausbremsen".
     *
     * Die aktive Fakultät hat 2 Aktionspunkte und der Gegner
     * besitzt eine Karte auf dem ausgewählten Forschungsstapel.
     * Die Aktion muss erfolgreich ausgeführt werden:
     * - Beide Aktionspunkte werden verbraucht.
     * - Die Karte wird vom Forschungsstapel entfernt.
     * - Die entfernte Karte wird auf den Ablagestapel gelegt.
     */
    @Test
    fun testStopCompetitionSuccessfully() {
        val rootService = RootService()
        val current = setupGame(rootService)
        val game = rootService.currentGame!!

        // Ermittelt den Gegner.
        val opponentIndex = (game.facultyAtTurn + 1) % game.faculties.size
        val opponent = game.faculties[opponentIndex]

        // Legt eine Karte auf den Forschungsstapel des Gegners.
        val card = ResearchCard(CardValue.KING, CardSuit.HEARTS)
        opponent.researchActivity.getValue(CardSuit.HEARTS).push(card)

        // Führt die Aktion aus.
        rootService.playerActionService.stopCompetition(
            opponentIndex,
            CardSuit.HEARTS
        )

        // Prüft, ob die Aktionspunkte korrekt reduziert wurden.
        assertEquals(0, current.actionPoints)

        // Prüft, ob die Karte aus dem Forschungsstapel entfernt wurde.
        assertTrue(
            opponent.researchActivity.getValue(CardSuit.HEARTS).isEmpty()
        )

        // Prüft, ob die entfernte Karte auf dem Ablagestapel liegt.
        assertEquals(card, game.discardStack.pop())
    }

    /**
     * Testet, dass "Konkurrenz ausbremsen" nicht ausgeführt werden kann,
     * wenn die aktive Fakultät nicht genügend Aktionspunkte besitzt.
     */
    @Test
    fun testStopCompetitionWithoutEnoughActionPoints() {
        val rootService = RootService()
        val current = setupGame(rootService, actionPoints = 1)
        val game = rootService.currentGame!!

        // Ermittelt den Gegner.
        val opponentIndex = (game.facultyAtTurn + 1) % game.faculties.size
        val opponent = game.faculties[opponentIndex]

        // Bereitet einen nicht leeren Forschungsstapel vor.
        val card = ResearchCard(CardValue.KING, CardSuit.HEARTS)
        opponent.researchActivity.getValue(CardSuit.HEARTS).push(card)

        // Erwartet eine Ausnahme wegen zu weniger Aktionspunkte.
        assertThrows<IllegalStateException> {
            rootService.playerActionService.stopCompetition(
                opponentIndex,
                CardSuit.HEARTS
            )
        }

        // Stellt sicher, dass der Spielzustand unverändert bleibt.
        assertEquals(1, current.actionPoints)
        assertEquals(
            card,
            opponent.researchActivity.getValue(CardSuit.HEARTS).pop()
        )
    }

    /**
     * Testet, dass "Konkurrenz ausbremsen" nicht ausgeführt werden kann,
     * wenn der ausgewählte Forschungsstapel des Gegners leer ist.
     */
    @Test
    fun testStopCompetitionWithEmptyStack() {
        val rootService = RootService()
        val current = setupGame(rootService)
        val game = rootService.currentGame!!

        // Ermittelt den Gegner.
        val opponentIndex = (game.facultyAtTurn + 1) % game.faculties.size
        val opponent = game.faculties[opponentIndex]

        // Leert den ausgewählten Forschungsstapel.
        while (!opponent.researchActivity.getValue(CardSuit.HEARTS).isEmpty()) {
            opponent.researchActivity.getValue(CardSuit.HEARTS).pop()
        }

        // Erwartet eine Ausnahme, weil keine Karte entfernt werden kann.
        assertThrows<IllegalStateException> {
            rootService.playerActionService.stopCompetition(
                opponentIndex,
                CardSuit.HEARTS
            )
        }

        // Bei einer ungültigen Aktion dürfen keine Punkte verloren gehen.
        assertEquals(2, current.actionPoints)
    }

    /**
     * Testet, dass eine Fakultät nicht ihre eigene Forschung
     * mit der Aktion "Konkurrenz ausbremsen" auswählen kann.
     */
    @Test
    fun testCannotStopSelf() {
        val rootService = RootService()
        val current = setupGame(rootService)
        val game = rootService.currentGame!!

        // Die eigene Fakultät darf nicht als Gegner ausgewählt werden.
        assertThrows<IllegalArgumentException> {
            rootService.playerActionService.stopCompetition(
                game.facultyAtTurn,
                CardSuit.HEARTS
            )
        }

        // Prüft, dass keine Aktionspunkte abgezogen wurden.
        assertEquals(2, current.actionPoints)
    }

    /**
     * Testet, dass ein ungültiger Spielerindex abgelehnt wird.
     *
     * Sowohl ein negativer Index als auch ein Index außerhalb
     * des gültigen Bereichs müssen eine IllegalArgumentException
     * auslösen.
     */
    @Test
    fun testInvalidPlayerIndex() {
        val rootService = RootService()
        val current = setupGame(rootService)
        val game = rootService.currentGame!!

        // Ein negativer Spielerindex ist ungültig.
        assertThrows<IllegalArgumentException> {
            rootService.playerActionService.stopCompetition(
                -1,
                CardSuit.HEARTS
            )
        }

        // Prüft, dass keine Aktionspunkte abgezogen wurden.
        assertEquals(2, current.actionPoints)

        // Ein Index außerhalb des gültigen Bereichs ist ebenfalls ungültig.
        val invalidIndex = game.faculties.size

        assertThrows<IllegalArgumentException> {
            rootService.playerActionService.stopCompetition(
                invalidIndex,
                CardSuit.HEARTS
            )
        }

        // Auch hier dürfen keine Aktionspunkte abgezogen werden.
        assertEquals(2, current.actionPoints)
    }


    private fun setupGame(): RootService {
        val rootService = RootService()
        rootService.gameService.startNewGame(listOf("Alice", "Bob"))
        return rootService
    }


    /** Prüft Teil 1: Handkarte wird abgeworfen und 2 Karten gezogen, der AP wird noch nicht abgezogen. */
    @Test
    fun testStartAdjustStrategy() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!
        val discardCard = faculty.handCards[0]

        val drawn = rootService.playerActionService.startAdjustStrategy(discardCard)

        assertEquals(2, drawn.size)
        assertEquals(2, faculty.actionPoints)
        assertEquals(4, faculty.handCards.size)
        assertFalse(faculty.handCards.any { it === discardCard })
        assertEquals(1, game.discardStack.size)
        assertEquals(3, game.drawStack.size)
    }

    /** Prüft Teil 2: Eine Karte wird behalten, die andere abgeworfen und 1 AP wird abgezogen. */
    @Test
    fun testFinishAdjustStrategy() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!

        val drawn = rootService.playerActionService.startAdjustStrategy(faculty.handCards[0])
        rootService.playerActionService.finishAdjustStrategy(drawn[1])

        assertEquals(1, faculty.actionPoints)
        assertEquals(5, faculty.handCards.size)
        assertTrue(faculty.handCards.any { it === drawn[1] })
        assertFalse(faculty.handCards.any { it === drawn[0] })
        assertEquals(2, game.discardStack.size)
        assertEquals(3, game.drawStack.size)
    }

    /** Prüft, dass die Aktion ohne Aktionspunkte verhindert wird und nichts verändert. */
    @Test
    fun testStartAdjustStrategyWithoutActionPoints() {
        val rootService = RootService()
        val faculty = setupGame(rootService, actionPoints = 0)

        assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.startAdjustStrategy(faculty.handCards[0])
        }
        assertEquals(5, faculty.handCards.size)
        assertEquals(5, rootService.currentGame!!.drawStack.size)
    }

    /** Prüft, dass eine Karte, die nicht auf der Hand liegt, abgelehnt wird. */
    @Test
    fun testStartAdjustStrategyWithForeignCard() {
        val rootService = RootService()
        val faculty = setupGame(rootService)

        assertThrows(IllegalArgumentException::class.java) {
            rootService.playerActionService.startAdjustStrategy(ResearchCard(CardValue.KING, CardSuit.HEARTS))
        }
        assertEquals(2, faculty.actionPoints)
    }

    /** Prüft: Hat der Nachziehstapel nur noch eine Karte, wird nur diese gezogen und behalten. */
    @Test
    fun testAdjustStrategyWithOneCardLeft() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!
        repeat(4) { game.drawStack.pop() }

        val drawn = rootService.playerActionService.startAdjustStrategy(faculty.handCards[0])
        assertEquals(1, drawn.size)
        rootService.playerActionService.finishAdjustStrategy(drawn[0])

        assertEquals(5, faculty.handCards.size)
        assertEquals(1, faculty.actionPoints)
        assertEquals(1, game.discardStack.size)
        assertEquals(0, game.drawStack.size)
    }

    /** Prüft, dass die Aktion bei leerem Nachziehstapel verhindert wird. */
    @Test
    fun testStartAdjustStrategyWithEmptyDrawStack() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!
        repeat(5) { game.drawStack.pop() }

        assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.startAdjustStrategy(faculty.handCards[0])
        }
        assertEquals(2, faculty.actionPoints)
        assertEquals(5, faculty.handCards.size)
    }

    /** Prüft, dass Teil 2 ohne Teil 1 nicht möglich ist. */
    @Test
    fun testFinishAdjustStrategyWithoutStart() {
        val rootService = RootService()
        setupGame(rootService)

        assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.finishAdjustStrategy(ResearchCard(CardValue.ACE, CardSuit.SPADES))
        }
    }

    /** Prüft, dass nur eine der gezogenen Karten behalten werden darf. */
    @Test
    fun testFinishAdjustStrategyWithWrongCard() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        rootService.playerActionService.startAdjustStrategy(faculty.handCards[0])

        assertThrows(IllegalArgumentException::class.java) {
            rootService.playerActionService.finishAdjustStrategy(ResearchCard(CardValue.KING, CardSuit.HEARTS))
        }
    }

    /** Legt 6 Karten in die zentrale Literatur und gibt sie in dieser Reihenfolge zurück. */
    private fun fillLiterature(rootService: RootService): List<ResearchCard> {
        val cards = List(6) { ResearchCard(CardValue.values()[it], CardSuit.values()[it % 4]) }
        rootService.currentGame!!.centralLiterature.addAll(cards)
        return cards
    }

    /** Prüft: 2 AP werden abgezogen, die Karte liegt auf dem passenden Stapel und die Lücke schließt sich. */
    @Test
    fun testUseLiterature() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!
        val cards = fillLiterature(rootService)
        val chosen = cards[2]

        rootService.playerActionService.useLiterature(chosen)

        assertEquals(0, faculty.actionPoints)
        assertSame(chosen, faculty.researchActivity.getValue(chosen.suit).peek())
        assertEquals(5, game.centralLiterature.size)
        assertEquals(cards.filter { it !== chosen }, game.centralLiterature)
    }

    /** Prüft, dass die Aktion mit nur 1 Aktionspunkt verhindert wird und nichts verändert. */
    @Test
    fun testUseLiteratureWithoutActionPoints() {
        val rootService = RootService()
        val faculty = setupGame(rootService, actionPoints = 1)
        val cards = fillLiterature(rootService)

        assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.useLiterature(cards[0])
        }
        assertEquals(1, faculty.actionPoints)
        assertEquals(6, rootService.currentGame!!.centralLiterature.size)
    }

    /** Prüft, dass eine Karte außerhalb der zentralen Literatur abgelehnt wird. */
    @Test
    fun testUseLiteratureWithForeignCard() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        fillLiterature(rootService)

        assertThrows(IllegalArgumentException::class.java) {
            rootService.playerActionService.useLiterature(ResearchCard(CardValue.ACE, CardSuit.SPADES))
        }
        assertEquals(2, faculty.actionPoints)
    }

    /** Prüft, dass nach "Literatur nutzen" genau einmal refreshAfterAction aufgerufen wird. */
    @Test
    fun testUseLiteratureCallsRefresh() {
        val rootService = RootService()
        setupGame(rootService)
        val cards = fillLiterature(rootService)
        var refreshCount = 0
        rootService.playerActionService.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() {
                refreshCount++
            }
        })

        rootService.playerActionService.useLiterature(cards[0])

        assertEquals(1, refreshCount)
    }


    /**
     * Tests that Neue Idee gewinnen successfully draws a card,
     * adds it to the player's hand and costs one action point.
     */
    @Test
    fun testGainNewIdeaSuccessfully() {
        val rootService = RootService()
        val faculty = setupGame(rootService, actionPoints = 1)

        val game = rootService.currentGame!!

        // Prepare an empty hand.
        faculty.handCards.clear()

        // Put a known card on top of the draw stack.
        val card = ResearchCard(
            CardValue.ACE,
            CardSuit.SPADES
        )
        game.drawStack.push(card)

        // Execute Neue Idee gewinnen.
        rootService.playerActionService.gainNewIdea()

        // One action point was spent.
        assertEquals(0, faculty.actionPoints)

        // The drawn card was added to the hand.

        assertEquals(1, faculty.handCards.size)
        assertTrue(faculty.handCards.contains(card))
    }

    /**
     * Überprüft das Verhalten der Aktion „Neue Idee gewinnen“,
     * wenn der Nachziehstapel leer ist.
     *
     * Dabei wird geprüft, ob:
     * - die Aktion mit einer leeren Nachziehstapel fehlschlägt.
     * - eine IllegalStateException ausgelöst wird.
     * - die Handkarten und Aktionspunkte des Spielers unverändert bleiben.
     */
    @Test
    fun testGainNewIdeaWithEmptyDrawStack() {
        val rootService = setupGame()
        val game = rootService.currentGame!!
        val faculty = game.faculties[game.facultyAtTurn]

        // Bereitet eine gültige Hand und einen Aktionspunkt vor.
        faculty.actionPoints = 1
        faculty.handCards.clear()

        // Entfernt alle Karten vom Nachziehstapel.
        while (!game.drawStack.isEmpty()) {
            game.drawStack.pop()
        }

        // Ohne Nachziehkarten muss die Aktion fehlschlagen.
        assertThrows<IllegalStateException> {
            rootService.playerActionService.gainNewIdea()
        }

        // Prüft, dass weder Hand noch Aktionspunkte verändert wurden.
        assertEquals(1, faculty.actionPoints)
        assertTrue(faculty.handCards.isEmpty())
    }

    /**
     * Tests that Neue Idee gewinnen cannot be performed
     * when the player has no action points.
     */
    @Test
    fun testGainNewIdeaWithoutActionPoints() {
        val rootService = RootService()
        val faculty = setupGame(rootService, actionPoints = 0)

        val game = rootService.currentGame!!

        faculty.handCards.clear()

        val card = ResearchCard(
            CardValue.ACE,
            CardSuit.SPADES
        )
        game.drawStack.push(card)

        // The action should be rejected.
        try {
            rootService.playerActionService.gainNewIdea()
        } catch (_: IllegalStateException) {
            // Expected.
        }

        // No action point was available.
        assertEquals(0, faculty.actionPoints)

        // No card was added to the hand.
        assertEquals(0, faculty.handCards.size)
    }

    /**
     * Tests that Neue Idee gewinnen cannot be performed
     * when the player's hand already contains six cards.
     */
    @Test
    fun testGainNewIdeaWithFullHand() {
        val rootService = RootService()
        val faculty = setupGame(rootService, actionPoints = 1)

        val game = rootService.currentGame!!

        // The setup already creates five cards.
        // Add one more card to reach the hand limit of six.
        faculty.handCards.add(
            ResearchCard(
                CardValue.KING,
                CardSuit.CLUBS
            )
        )

        val handSizeBefore = faculty.handCards.size
        val actionPointsBefore = faculty.actionPoints

        try {
            rootService.playerActionService.gainNewIdea()
        } catch (_: IllegalStateException) {
            // Expected.
        }

        // Nothing should have changed.
        assertEquals(handSizeBefore, faculty.handCards.size)
        assertEquals(actionPointsBefore, faculty.actionPoints)
    }

    /** Prüft, dass "Literatur nutzen" genau einmal ins Protokoll geschrieben wird. */
    @Test
    fun testUseLiteratureIsLogged() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val cards = fillLiterature(rootService)

        rootService.playerActionService.useLiterature(cards[0])

        assertEquals(listOf("${faculty.name}: Literatur nutzen"), rootService.currentGame!!.log)
    }
    /**
     * Prüft, dass die Handkarte ausgespielt wird,
     * eine Karte gezogen wird und 1 AP abgezogen wird.
     */
    @Test
    fun testAdvanceResearchSuccessfully() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!

        val handCard = faculty.handCards[0]
        val initialDrawStackSize = game.drawStack.size
        val initialLiteratureSize = game.centralLiterature.size
        val initialResearchStackSize =
            faculty.researchActivity.getValue(CardSuit.CLUBS).size

        rootService.playerActionService.advancedResearch(handCard)

        assertEquals(1, faculty.actionPoints)
        assertFalse(faculty.handCards.any { it === handCard })
        assertEquals(
            initialResearchStackSize + 1,
            faculty.researchActivity.getValue(CardSuit.CLUBS).size
        )
        assertEquals(initialDrawStackSize - 1, game.drawStack.size)
        assertEquals(
            minOf(initialLiteratureSize + 1, 6),
            game.centralLiterature.size
        )
    }

    /**
     * Prüft, dass die Aktion ohne Aktionspunkte
     * verhindert wird und nichts verändert.
     */
    @Test
    fun testAdvanceResearchWithoutActionPoints() {
        val rootService = RootService()
        val faculty = setupGame(rootService, actionPoints = 0)
        val game = rootService.currentGame!!

        val handCard = faculty.handCards[0]
        val initialHandSize = faculty.handCards.size
        val initialDrawStackSize = game.drawStack.size
        val initialResearchStackSize =
            faculty.researchActivity.getValue(CardSuit.CLUBS).size

        assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.advancedResearch(handCard)
        }

        assertEquals(0, faculty.actionPoints)
        assertEquals(initialHandSize, faculty.handCards.size)
        assertEquals(initialDrawStackSize, game.drawStack.size)
        assertEquals(
            initialResearchStackSize,
            faculty.researchActivity.getValue(CardSuit.CLUBS).size
        )
    }

    /**
     * Prüft, dass eine Karte, die nicht auf der Hand liegt,
     * abgelehnt wird.
     */
    @Test
    fun testAdvanceResearchWithForeignCard() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!

        val foreignCard =
            ResearchCard(CardValue.KING, CardSuit.HEARTS)

        val initialHandSize = faculty.handCards.size
        val initialDrawStackSize = game.drawStack.size

        assertThrows(IllegalArgumentException::class.java) {
            rootService.playerActionService.advancedResearch(foreignCard)
        }

        assertEquals(initialHandSize, faculty.handCards.size)
        assertEquals(initialDrawStackSize, game.drawStack.size)
        assertEquals(2, faculty.actionPoints)
    }

    /** Prüft, dass Forschung bei leerem Nachziehstapel auch ohne Nachziehen möglich ist. */
    @Test
    fun testAdvanceResearchWithEmptyDrawStack() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!
        while (!game.drawStack.isEmpty()) {
            game.drawStack.pop()
        }
        val literatureBefore = fillLiterature(rootService)
        game.discardStack.push(ResearchCard(CardValue.KING, CardSuit.HEARTS))
        val discardBefore = game.discardStack.peekAll().toList()
        val handCard = faculty.handCards[0]
        val initialHandSize = faculty.handCards.size
        val researchStack = faculty.researchActivity.getValue(handCard.suit)
        val initialResearchStackSize = researchStack.size
        val logsAtRefresh = mutableListOf<List<String>>()
        rootService.playerActionService.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() {
                logsAtRefresh += game.log.toList()
            }
        })

        rootService.playerActionService.advancedResearch(handCard)

        assertEquals(initialHandSize - 1, faculty.handCards.size)
        assertFalse(faculty.handCards.any { it === handCard })
        assertEquals(initialResearchStackSize + 1, researchStack.size)
        assertSame(handCard, researchStack.peek())
        assertEquals(1, faculty.actionPoints)
        assertTrue(game.drawStack.isEmpty())
        assertEquals(literatureBefore, game.centralLiterature)
        assertEquals(discardBefore, game.discardStack.peekAll())
        val expectedLog = listOf("${faculty.name}: Forschung vorantreiben")
        assertEquals(expectedLog, game.log)
        assertEquals(listOf(expectedLog), logsAtRefresh)
    }

    /**
     * Prüft, dass bei 6 Karten in der zentralen Literatur
     * die älteste Karte entfernt und die neue hinzugefügt wird.
     */
    @Test
    fun testAdvanceResearchWithFullCentralLiterature() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!

        val literatureBefore = fillLiterature(rootService)
        val oldestCard = literatureBefore.first()
        val drawnCard = game.drawStack.peek()
        val handCard = faculty.handCards[0]
        val initialDiscardSize = game.discardStack.size

        rootService.playerActionService.advancedResearch(handCard)

        assertEquals(initialDiscardSize + 1, game.discardStack.size)
        assertSame(oldestCard, game.discardStack.peek())
        val expectedLiterature = literatureBefore.drop(1) + drawnCard
        assertEquals(expectedLiterature.size, game.centralLiterature.size)
        expectedLiterature.forEachIndexed { index, card ->
            assertSame(card, game.centralLiterature[index])
        }
    }

    /** Verhindert eine zweite Aktion, solange der letzte AP für die Strategie benötigt wird. */
    @Test
    fun testAdvanceResearchWhileAdjustStrategyIsPending() {
        val rootService = RootService()
        val faculty = setupGame(rootService, actionPoints = 1)
        val game = rootService.currentGame!!
        val service = rootService.playerActionService
        fillLiterature(rootService)
        var refreshCount = 0
        service.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() {
                refreshCount++
            }
        })
        val strategyCards = service.startAdjustStrategy(faculty.handCards.first())
        val handBefore = faculty.handCards.toList()
        val researchStack = faculty.researchActivity.getValue(handBefore.first().suit)
        val researchBefore = researchStack.peekAll().toList()
        val drawBefore = game.drawStack.peekAll().toList()
        val discardBefore = game.discardStack.peekAll().toList()
        val literatureBefore = game.centralLiterature.toList()
        val logBefore = game.log.toList()
        assertEquals(1, faculty.actionPoints)
        assertTrue(drawBefore.isNotEmpty())

        assertThrows(IllegalStateException::class.java) {
            service.advancedResearch(handBefore.first())
        }

        assertEquals(1, faculty.actionPoints)
        assertEquals(handBefore, faculty.handCards)
        assertEquals(researchBefore, researchStack.peekAll())
        assertEquals(drawBefore, game.drawStack.peekAll())
        assertEquals(discardBefore, game.discardStack.peekAll())
        assertEquals(literatureBefore, game.centralLiterature)
        assertEquals(logBefore, game.log)
        assertEquals(1, refreshCount)

        service.finishAdjustStrategy(strategyCards.first())

        assertEquals(0, faculty.actionPoints)
        assertSame(strategyCards.first(), faculty.handCards.last())
        assertEquals(logBefore + "${faculty.name}: Strategie anpassen", game.log)
        assertEquals(2, refreshCount)
    }

    /**
     * Testet, ob das Publizieren mit weniger als zwei Karten auf dem Forschungsstapel fehlschlägt.
     * Es wird eine [IllegalStateException] erwartet, da mindestens 2 Karten benötigt werden.
     */
    @Test
    fun testPublishResearchWithNotEnoughCards() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val suit = CardSuit.SPADES

        faculty.researchActivity.getValue(suit).push(ResearchCard(CardValue.ACE, suit))

        val exception = assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.publishResearch(suit)
        }
        assertEquals("Der Forschungsstapel muss mindestens 2 Karten enthalten.", exception.message)
    }

    /**
     * Testet, ob das Publizieren mit unzureichenden Aktionspunkten (weniger als 2) blockiert wird.
     * Es wird eine [IllegalStateException] erwartet.
     */
    @Test
    fun testPublishResearchWithNotEnoughActionPoints() {
        val rootService = RootService()
        val faculty = setupGame(rootService, actionPoints = 1)
        val suit = CardSuit.SPADES

        val stack = faculty.researchActivity.getValue(suit)
        stack.push(ResearchCard(CardValue.ACE, suit))
        stack.push(ResearchCard(CardValue.TWO, suit))

        val exception = assertThrows(IllegalStateException::class.java) {
            rootService.playerActionService.publishResearch(suit)
        }
        assertEquals("Nicht genug Aktionspunkte.", exception.message)
    }

    /**
     * Testet den erfolgreichen Ablauf einer Publikation inklusive Erstpublikations-Bonus.
     * Überprüft den korrekten Abzug der Aktionspunkte, die korrekte Punkteberechnung (Basis + Bonus)
     * und das physische Verschieben der Karten vom Forschungsstapel auf den Publikationsstapel.
     */
    @Test
    fun testPublishResearchFirstPublicationAndMoveCards() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        faculty.researchPoints = 0
        val suit = CardSuit.SPADES
        val card1 = ResearchCard(CardValue.ACE, suit)
        val card2 = ResearchCard(CardValue.TWO, suit)
        val stack = faculty.researchActivity.getValue(suit)
        stack.push(card1)
        stack.push(card2)
        val game = checkNotNull(rootService.currentGame)
        val logBefore = game.log.toList()
        val service = rootService.playerActionService
        var refreshCount = 0
        service.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() {
                refreshCount++
            }
        })

        service.publishResearch(suit)

        assertEquals(0, faculty.actionPoints)
        assertEquals(4, faculty.researchPoints)
        assertTrue(stack.isEmpty())
        assertEquals(1, faculty.publications.size)
        val publication = faculty.publications.single()
        assertEquals(2, publication.size)
        assertSame(card1, publication.first())
        assertSame(card2, publication.last())
        assertEquals(logBefore + "${faculty.name}: Forschung publizieren", game.log)
        assertEquals(1, refreshCount)
    }

    /**
     * Testet eine Publikation, bei der der Erstpublikations-Bonus nicht gewährt wird,
     * da ein gegnerischer Spieler bereits in demselben Teilgebiet publiziert hat.
     * Überprüft, ob ausschließlich die korrekten Basispunkte vergeben werden.
     */
    @Test
    fun testPublishResearchWithoutFirstPublicationBonus() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        val game = rootService.currentGame!!

        val opponent = game.faculties.first { it !== faculty }
        val suit = CardSuit.SPADES
        val existingPublication = listOf(ResearchCard(CardValue.ACE, suit), ResearchCard(CardValue.TWO, suit))
        opponent.publications.add(existingPublication)

        faculty.researchPoints = 0

        repeat(3) {
            faculty.researchActivity.getValue(suit).push(ResearchCard(CardValue.ACE, suit))
        }

        rootService.playerActionService.publishResearch(suit)

        assertEquals(5, faculty.researchPoints)
        assertEquals(1, faculty.publications.size)
        assertEquals(3, faculty.publications.single().size)
        assertSame(existingPublication, opponent.publications.single())
    }

    /**
     * Testet die Publikation einer besonders großen Menge an Karten (hier 5),
     * um den Fallback-Zweig (else) der Punkteberechnung auf die maximalen Basispunkte (9) zu überprüfen.
     */
    @Test
    fun testPublishResearchWithFiveCards() {
        val rootService = RootService()
        val faculty = setupGame(rootService)
        faculty.researchPoints = 0
        val suit = CardSuit.SPADES

        repeat(5) {
            faculty.researchActivity.getValue(suit).push(ResearchCard(CardValue.ACE, suit))
        }

        rootService.playerActionService.publishResearch(suit)

        assertEquals(10, faculty.researchPoints)
    }

    /** Eine offene Strategieauswahl blockiert das Publizieren auch bei zwei AP. */
    @Test
    fun testPublishResearchWhileAdjustStrategyIsPending() {
        val rootService = RootService()
        val faculty = setupGame(rootService, actionPoints = 2)
        val game = checkNotNull(rootService.currentGame)
        val service = rootService.playerActionService
        val suit = CardSuit.SPADES
        val stack = faculty.researchActivity.getValue(suit)
        stack.push(ResearchCard(CardValue.ACE, suit))
        stack.push(ResearchCard(CardValue.TWO, suit))
        val strategyCards = service.startAdjustStrategy(faculty.handCards.first())
        val researchBefore = stack.peekAll().toList()
        val pointsBefore = faculty.researchPoints
        val logBefore = game.log.toList()
        var refreshCount = 0
        service.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() {
                refreshCount++
            }
        })

        val exception = assertThrows(IllegalStateException::class.java) {
            service.publishResearch(suit)
        }

        assertEquals("Schließe zuerst Strategie anpassen ab.", exception.message)
        assertEquals(2, faculty.actionPoints)
        assertEquals(pointsBefore, faculty.researchPoints)
        assertEquals(researchBefore, stack.peekAll())
        assertTrue(faculty.publications.isEmpty())
        assertEquals(logBefore, game.log)
        assertEquals(0, refreshCount)

        service.finishAdjustStrategy(strategyCards.first())

        assertEquals(1, faculty.actionPoints)
        assertEquals(1, refreshCount)
    }
}
