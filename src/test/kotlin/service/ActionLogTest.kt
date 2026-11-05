package service

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

/** Prüft das echte Aktionsprotokoll und dessen Anbindung an ausgeführte Spielaktionen. */
class ActionLogTest {

    /** Einträge behalten Beschreibung, ausführende Fakultät und Aufrufreihenfolge. */
    @Test
    fun loggingPreservesActorsDescriptionsAndChronologicalOrder() {
        val fixture = fixture()
        val first = fixture.game.faculties[0]
        val second = fixture.game.faculties[1]

        fixture.root.playerActionService.logAction(second, "Forschung publizieren")
        fixture.root.playerActionService.logAction(first, "Neue Idee gewinnen")

        assertEquals(
            listOf("Ibrahim: Forschung publizieren", "Ruaya: Neue Idee gewinnen"),
            fixture.game.log
        )
        assertEquals(0, fixture.game.facultyAtTurn)
    }

    /** Gleiche nacheinander ausgeführte Aktionen werden nicht zusammengefasst. */
    @Test
    fun repeatedDescriptionsRemainSeparateEntries() {
        val fixture = fixture()
        repeat(2) {
            fixture.root.playerActionService.logAction(fixture.active, "Neue Idee gewinnen")
        }

        assertEquals(List(2) { "Ruaya: Neue Idee gewinnen" }, fixture.game.log)
    }

    /** Der Protokollhelfer verändert ausschließlich die Logliste und sendet keinen Refresh. */
    @Test
    fun loggingDoesNotMoveCardsSpendPointsAdvanceTurnsOrRefresh() {
        val fixture = fixture()
        fixture.active.researchActivity.getValue(CardSuit.HEARTS).push(card(8))
        fixture.active.publications.add(listOf(card(9), card(10)))
        fixture.game.centralLiterature.add(card(11))
        fixture.game.discardStack.push(card(12))
        fixture.game.endgameTurnsLeft = 1
        val before = snapshot(fixture.game)
        var refreshes = 0
        fixture.root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() { refreshes++ }
        })

        fixture.root.playerActionService.logAction(fixture.active, "Testaktion")

        assertEquals(before.copy(log = listOf("Ruaya: Testaktion")), snapshot(fixture.game))
        assertEquals(0, refreshes)
    }

    /** Ohne laufendes Spiel meldet der echte Protokollhelfer einen Zustandsfehler. */
    @Test
    fun loggingRequiresARunningGame() {
        val root = RootService()

        assertThrows(IllegalStateException::class.java) {
            root.playerActionService.logAction(Faculty("Ruaya"), "Neue Idee gewinnen")
        }

        assertNull(root.currentGame)
    }

    /** Eine neue Partie erhält ihr eigenes leeres Protokoll. */
    @Test
    fun aNewGameHasAnIndependentEmptyLog() {
        val fixture = fixture()
        fixture.root.playerActionService.logAction(fixture.active, "Alte Aktion")
        val previousGame = fixture.game

        fixture.root.gameService.startNewGame(listOf("Ada", "Ben"))
        val nextGame = requireNotNull(fixture.root.currentGame)

        assertNotSame(previousGame.log, nextGame.log)
        assertEquals(emptyList<String>(), nextGame.log)
        assertEquals(listOf("Ruaya: Alte Aktion"), previousGame.log)
    }

    /** Der Refresh sieht Karte, AP und Logeintrag desselben abgeschlossenen Zugs. */
    @Test
    fun gainLogsTheActualActorBeforeItsSingleRefresh() {
        val fixture = fixture(actionPoints = 1, handSize = 5, activeIndex = 1)
        val chosen = fixture.game.drawStack.peek()
        val previousHand = fixture.active.handCards.toList()
        val otherHand = fixture.game.faculties[0].handCards.toList()
        var refreshes = 0
        fixture.root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() {
                refreshes++
                assertEquals(0, fixture.active.actionPoints)
                assertSame(chosen, fixture.active.handCards.last())
                assertEquals(listOf("Ibrahim: Neue Idee gewinnen"), fixture.game.log)
            }
        })

        fixture.root.playerActionService.gainNewIdea()

        assertEquals(previousHand + chosen, fixture.active.handCards)
        assertEquals(otherHand, fixture.game.faculties[0].handCards)
        assertEquals(1, fixture.game.facultyAtTurn)
        assertEquals(1, refreshes)
    }

    /** Zwei erfolgreiche Ziehaktionen ergeben genau zwei gleichartige Einträge. */
    @Test
    fun successiveGainsEachAppendOneEntry() {
        val fixture = fixture(handSize = 0)

        repeat(2) { fixture.root.playerActionService.gainNewIdea() }

        assertEquals(List(2) { "Ruaya: Neue Idee gewinnen" }, fixture.game.log)
        assertEquals(0, fixture.active.actionPoints)
        assertEquals(2, fixture.active.handCards.size)
    }

    /** AP-Mangel, volle Hand und leerer Stapel erzeugen weder Erfolgseintrag noch Refresh. */
    @Test
    fun rejectedGainsLeaveStateAndExistingLogUnchanged() {
        val cases = listOf(Triple(0, 2, 3), Triple(2, 6, 3), Triple(2, 2, 0))
        for ((actionPoints, handSize, drawSize) in cases) {
            val fixture = fixture(actionPoints, handSize, drawSize)
            fixture.game.log.add("Vorheriger Eintrag")
            val before = snapshot(fixture.game)
            var refreshes = 0
            fixture.root.addRefreshable(object : Refreshable {
                override fun refreshAfterAction() { refreshes++ }
            })

            assertThrows(IllegalStateException::class.java) {
                fixture.root.playerActionService.gainNewIdea()
            }

            assertEquals(before, snapshot(fixture.game))
            assertEquals(0, refreshes)
        }
    }

    /** Der erste Strategieschritt ist noch keine vollständig ausgeführte Aktion. */
    @Test
    fun startingStrategyDoesNotLogACompletedAction() {
        val fixture = fixture()
        var refreshes = 0
        fixture.root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() {
                refreshes++
                assertEquals(emptyList<String>(), fixture.game.log)
            }
        })

        fixture.root.playerActionService.startAdjustStrategy(fixture.active.handCards[0])

        assertEquals(emptyList<String>(), fixture.game.log)
        assertEquals(2, fixture.active.actionPoints)
        assertEquals(1, refreshes)
    }

    /** Beide gültigen Kartenwahlen protokollieren erst den Abschluss und genau einmal. */
    @Test
    fun finishingStrategyLogsOnceBeforeRefreshingCommittedState() {
        for (keepIndex in 0..1) {
            val fixture = fixture()
            val drawn = fixture.root.playerActionService.startAdjustStrategy(fixture.active.handCards[0])
            val kept = drawn[keepIndex]
            var refreshes = 0
            fixture.root.addRefreshable(object : Refreshable {
                override fun refreshAfterAction() {
                    refreshes++
                    assertEquals(1, fixture.active.actionPoints)
                    assertSame(kept, fixture.active.handCards.last())
                    assertEquals(listOf("Ruaya: Strategie anpassen"), fixture.game.log)
                }
            })

            fixture.root.playerActionService.finishAdjustStrategy(kept)

            assertEquals(listOf("Ruaya: Strategie anpassen"), fixture.game.log)
            assertEquals(1, refreshes)
        }
    }

    /** Auch die Sonderregel mit nur einer ziehbaren Karte ergibt einen Abschluss. */
    @Test
    fun strategyWithOneDrawCardLogsOnce() {
        val fixture = fixture(drawSize = 1)
        val drawn = fixture.root.playerActionService.startAdjustStrategy(fixture.active.handCards[0])

        fixture.root.playerActionService.finishAdjustStrategy(drawn.single())

        assertEquals(listOf("Ruaya: Strategie anpassen"), fixture.game.log)
        assertEquals(1, fixture.active.actionPoints)
        assertEquals(0, fixture.game.drawStack.size)
    }

    /** Ungültige Voraussetzungen im ersten Strategieschritt ändern auch das Log nicht. */
    @Test
    fun rejectedStrategyStartsDoNotCreateSuccessEntries() {
        val noPoints = fixture(actionPoints = 0)
        val emptyDeck = fixture(drawSize = 0)
        val foreignCard = fixture()
        val checks: List<Triple<Fixture, ResearchCard, Class<out RuntimeException>>> = listOf(
            Triple(noPoints, noPoints.active.handCards[0], IllegalStateException::class.java),
            Triple(emptyDeck, emptyDeck.active.handCards[0], IllegalStateException::class.java),
            Triple(foreignCard, card(25), IllegalArgumentException::class.java)
        )
        for ((fixture, discarded, exceptionType) in checks) {
            fixture.game.log.add("Vorheriger Eintrag")
            val before = snapshot(fixture.game)

            assertThrows(exceptionType) {
                fixture.root.playerActionService.startAdjustStrategy(discarded)
            }

            assertEquals(before, snapshot(fixture.game))
        }
    }

    /** Ohne gestartete Strategie kann kein Abschluss und damit kein Erfolgseintrag entstehen. */
    @Test
    fun finishingWithoutAStartedStrategyDoesNotLog() {
        val fixture = fixture()
        val before = snapshot(fixture.game)

        assertThrows(IllegalStateException::class.java) {
            fixture.root.playerActionService.finishAdjustStrategy(card(25))
        }

        assertEquals(before, snapshot(fixture.game))
    }

    /** Eine falsche Auswahl erzeugt keinen Eintrag und verhindert die gültige Wiederholung nicht. */
    @Test
    fun aRejectedStrategyChoiceCanBeCorrectedWithoutDuplicateLogs() {
        val fixture = fixture()
        val drawn = fixture.root.playerActionService.startAdjustStrategy(fixture.active.handCards[0])
        val before = snapshot(fixture.game)
        var refreshes = 0
        fixture.root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() { refreshes++ }
        })

        assertThrows(IllegalArgumentException::class.java) {
            fixture.root.playerActionService.finishAdjustStrategy(card(25))
        }
        assertEquals(before, snapshot(fixture.game))
        assertEquals(0, refreshes)

        fixture.root.playerActionService.finishAdjustStrategy(drawn[0])

        assertEquals(listOf("Ruaya: Strategie anpassen"), fixture.game.log)
        assertEquals(1, refreshes)
    }

    /** Derselbe Strategieabschluss kann keinen zweiten Erfolgseintrag erzeugen. */
    @Test
    fun repeatedStrategyFinishDoesNotAppendAnotherEntry() {
        val fixture = fixture()
        val drawn = fixture.root.playerActionService.startAdjustStrategy(fixture.active.handCards[0])
        fixture.root.playerActionService.finishAdjustStrategy(drawn[0])
        val before = snapshot(fixture.game)

        assertThrows(IllegalStateException::class.java) {
            fixture.root.playerActionService.finishAdjustStrategy(drawn[0])
        }

        assertEquals(before, snapshot(fixture.game))
    }

    /** Unterschiedliche reale Aktionen werden in ihrer tatsächlichen Abschlussreihenfolge notiert. */
    @Test
    fun mixedCompletedActionsKeepTheirOrder() {
        val fixture = fixture(handSize = 1, drawSize = 4)
        fixture.root.playerActionService.gainNewIdea()
        val drawn = fixture.root.playerActionService.startAdjustStrategy(fixture.active.handCards[0])

        fixture.root.playerActionService.finishAdjustStrategy(drawn[1])

        assertEquals(
            listOf("Ruaya: Neue Idee gewinnen", "Ruaya: Strategie anpassen"),
            fixture.game.log
        )
        assertEquals(0, fixture.active.actionPoints)
    }

    /** Ein nachträglicher GUI-Fehler lässt den bereits verbuchten Erfolg samt Log bestehen. */
    @Test
    fun aRefreshFailureDoesNotLoseOrDuplicateTheCommittedEntry() {
        val fixture = fixture(actionPoints = 1)
        fixture.root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() { error("Anzeige nicht verfügbar") }
        })

        assertThrows(IllegalStateException::class.java) {
            fixture.root.playerActionService.gainNewIdea()
        }
        assertEquals(listOf("Ruaya: Neue Idee gewinnen"), fixture.game.log)
        assertEquals(0, fixture.active.actionPoints)
        val afterCommit = snapshot(fixture.game)

        assertThrows(IllegalStateException::class.java) {
            fixture.root.playerActionService.gainNewIdea()
        }
        assertEquals(afterCommit, snapshot(fixture.game))
    }

    /** Erstellt ausschließlich feste Prüfdaten; die Tests rufen die echten Services auf. */
    private fun fixture(
        actionPoints: Int = 2,
        handSize: Int = 2,
        drawSize: Int = 3,
        activeIndex: Int = 0
    ): Fixture {
        val root = RootService()
        root.gameService.startNewGame(listOf("Ruaya", "Ibrahim"))
        val game = requireNotNull(root.currentGame)
        game.facultyAtTurn = activeIndex
        val active = game.faculties[activeIndex]
        active.actionPoints = actionPoints
        repeat(handSize) { active.handCards.add(card(it)) }
        repeat(drawSize) { game.drawStack.push(card(13 + it)) }
        return Fixture(root, game, active)
    }

    /** Liefert eine reproduzierbare Kartenidentität für die jeweilige Prüfstelle. */
    private fun card(index: Int) = ResearchCard(
        CardValue.entries[index % CardValue.entries.size],
        CardSuit.entries[(index / CardValue.entries.size) % CardSuit.entries.size]
    )

    /** Kopiert alle öffentlich sichtbaren Spielzonen für Vergleiche ohne Änderungen. */
    private fun snapshot(game: FacultyGame) = Snapshot(
        turn = game.facultyAtTurn,
        endgameTurnsLeft = game.endgameTurnsLeft,
        faculties = game.faculties.map { faculty ->
            listOf(
                faculty.actionPoints, faculty.researchPoints, faculty.handCards.toList(),
                faculty.researchActivity.mapValues { it.value.peekAll() },
                faculty.publications.map { it.toList() }
            )
        },
        draw = game.drawStack.peekAll(),
        discard = game.discardStack.peekAll(),
        literature = game.centralLiterature.toList(),
        log = game.log.toList()
    )

    /** Gemeinsame Referenzen einer isolierten Testpartie. */
    private data class Fixture(val root: RootService, val game: FacultyGame, val active: Faculty)

    /** Unveränderliche Kopie der für das Protokoll relevanten Zustandsdaten. */
    private data class Snapshot(
        val turn: Int,
        val endgameTurnsLeft: Int,
        val faculties: List<List<Any>>,
        val draw: List<ResearchCard>,
        val discard: List<ResearchCard>,
        val literature: List<ResearchCard>,
        val log: List<String>
    )
}
