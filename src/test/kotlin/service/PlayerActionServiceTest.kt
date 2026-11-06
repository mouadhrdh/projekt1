package service

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class PlayerActionServiceTest {
    // Erstellt ein neues Spiel mit zwei Fakultäten.
    private fun setupGame(): RootService {
        val rootService = RootService()
        rootService.gameService.startNewGame(listOf("Alice", "Bob"))
        return rootService
    }

    @Test
    fun testGainNewIdeaSuccessfully() {
        val rootService = setupGame()
        val game = rootService.currentGame!!
        val faculty = game.faculties[game.facultyAtTurn]

        // Bereitet eine gültige Aktion und eine leere Hand vor.
        faculty.actionPoints = 1
        faculty.handCards.clear()

        // Legt eine bekannte Karte oben auf den Nachziehstapel.
        val card = ResearchCard(CardValue.ACE, CardSuit.SPADES)
        game.drawStack.push(card)

        // Führt die Aktion aus.
        rootService.playerActionService.gainNewIdea()

        // Prüft, ob ein Aktionspunkt verbraucht wurde.
        assertEquals(0, faculty.actionPoints)

        // Prüft, ob die gezogene Karte der Hand hinzugefügt wurde.

/**
 * Testklasse für den PlayerActionService.
 * Testet die Aktion "Strategie anpassen" (Ticket #20).
 */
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

    @Test
    fun testGainNewIdeaWithoutActionPoints() {
        val rootService = setupGame()
        val game = rootService.currentGame!!
        val faculty = game.faculties[game.facultyAtTurn]

        // Ohne Aktionspunkte darf die Aktion nicht ausgeführt werden.
        faculty.actionPoints = 0
        faculty.handCards.clear()

        assertThrows<IllegalStateException> {
            rootService.playerActionService.gainNewIdea()
        }

        // Prüft, dass Hand und Aktionspunkte unverändert bleiben.
        assertEquals(0, faculty.actionPoints)
        assertTrue(faculty.handCards.isEmpty())
    }

    @Test
    fun testGainNewIdeaWithFullHand() {
        val rootService = setupGame()
        val game = rootService.currentGame!!
        val faculty = game.faculties[game.facultyAtTurn]

        // Füllt die Hand mit sechs Karten.
        faculty.actionPoints = 1
        faculty.handCards.clear()

        repeat(6) {
            faculty.handCards.add(
                ResearchCard(CardValue.TWO, CardSuit.CLUBS)
            )
        }

        // Eine weitere Karte darf nicht gezogen werden.
        assertThrows<IllegalStateException> {
            rootService.playerActionService.gainNewIdea()
        }

        // Prüft, dass die Aktion keine Änderungen verursacht hat.
        assertEquals(1, faculty.actionPoints)
        assertEquals(6, faculty.handCards.size)
    }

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






}