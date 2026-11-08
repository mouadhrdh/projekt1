package service

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import tools.aqua.bgw.util.Stack

/** Prüft defensive Aktionsgrenzen, Viererpublikationen und die Registrierung optionaler Rückmeldungen. */
class ServiceCoverageCompletionTest {

    /** Ein fehlender gegnerischer Forschungsbereich darf weder Karten noch Aktionspunkte verändern. */
    @Test
    fun missingOpponentResearchRejectsSabotageWithoutChanges() {
        val fixture = createFixture()
        removeResearchArea(fixture.game.faculties[1], CardSuit.CLUBS)
        val before = snapshot(fixture.game)

        val exception = assertThrows<IllegalArgumentException> {
            fixture.root.playerActionService.stopCompetition(1, CardSuit.CLUBS)
        }

        assertEquals("Für dieses Kartensymbol existiert kein Forschungsstapel.", exception.message)
        assertUnchanged(fixture, before)
    }

    /** Ein ungültiger aktiver Index muss das Publizieren vor jeder Zustandsänderung abbrechen. */
    @Test
    fun invalidActivePlayerRejectsPublicationWithoutChanges() {
        val fixture = createFixture()
        fixture.game.facultyAtTurn = fixture.game.faculties.size
        val before = snapshot(fixture.game)

        val exception = assertThrows<IllegalStateException> {
            fixture.root.playerActionService.publishResearch(CardSuit.CLUBS)
        }

        assertEquals("Der aktive Spieler ist ungültig.", exception.message)
        assertUnchanged(fixture, before)
    }

    /** Auch ein fehlender eigener Forschungsbereich darf keine unvollständige Publikation erzeugen. */
    @Test
    fun missingOwnResearchRejectsPublicationWithoutChanges() {
        val fixture = createFixture()
        removeResearchArea(fixture.game.faculties.first(), CardSuit.CLUBS)
        val before = snapshot(fixture.game)

        val exception = assertThrows<IllegalStateException> {
            fixture.root.playerActionService.publishResearch(CardSuit.CLUBS)
        }

        assertEquals("Forschungsgebiet existiert nicht.", exception.message)
        assertUnchanged(fixture, before)
    }

    /** Vier Karten ergeben sieben Basispunkte; nur die weltweit erste Publikation erhält den Bonus. */
    @Test
    fun fourCardPublicationPreservesOrderAndAppliesTheGlobalBonus() {
        for (hasPreviousPublication in listOf(false, true)) {
            val fixture = createFixture()
            val game = fixture.game
            val active = game.faculties.first()
            val opponent = game.faculties[1]
            val suit = CardSuit.CLUBS
            val cards = listOf(CardValue.SEVEN, CardValue.EIGHT, CardValue.NINE, CardValue.TEN)
                .map { ResearchCard(it, suit) }
            cards.forEach { active.addResearch(it) }
            if (hasPreviousPublication) {
                val previous = listOf(ResearchCard(CardValue.TWO, suit), ResearchCard(CardValue.THREE, suit))
                opponent.publications.add(previous)
            }
            val inventoryBefore = cardInventory(game)
            val publicationsBefore = active.publications.toList()
            val opponentBefore = facultySnapshot(opponent)
            val logBefore = game.log.toList()

            fixture.root.playerActionService.publishResearch(suit)

            assertEquals(0, active.actionPoints)
            assertEquals(9 + 7 + if (hasPreviousPublication) 0 else 1, active.researchPoints)
            assertTrue(active.researchActivity.getValue(suit).isEmpty())
            assertEquals(publicationsBefore + listOf(cards), active.publications)
            assertEquals(opponentBefore, facultySnapshot(opponent))
            assertEquals(inventoryBefore, cardInventory(game))
            assertEquals(logBefore + "Ada: Forschung publizieren", game.log)
            assertEquals(listOf("action"), fixture.observer.events)
            assertEquals(0, game.facultyAtTurn)
        }
    }

    /** Ein Listener nur für Aktionen bleibt bei Spielstart und Spielende dank der Standardmethoden verwendbar. */
    @Test
    fun optionalStartAndEndCallbacksAreSafeDuringTheGameLifecycle() {
        val root = RootService()
        var actionCount = 0
        root.addRefreshable(object : Refreshable {
            /** Zählt ausschließlich die ausdrücklich abonnierte Spieleraktion. */
            override fun refreshAfterAction() {
                actionCount++
            }
        })

        assertDoesNotThrow { root.gameService.startPlayableGame(listOf("Ada", "Ben")) }
        val game = checkNotNull(root.currentGame)
        assertEquals(listOf(5, 5), game.faculties.map { it.handCards.size })
        root.playerActionService.gainNewIdea()
        assertEquals(1, actionCount)
        game.faculties.first().actionPoints = 0
        game.endgameTurnsLeft = 1
        val inventoryBefore = cardInventory(game)
        val logBefore = game.log.toList()

        assertDoesNotThrow { root.gameService.endTurn() }

        assertEquals(0, game.endgameTurnsLeft)
        assertEquals(1, actionCount)
        assertEquals(inventoryBefore, cardInventory(game))
        assertEquals(logBefore, game.log)
        assertEquals(2, root.gameService.determineWinners().size)
    }

    /** Die Sammelregistrierung erreicht beide Services genau einmal; leere Aufrufe lassen sie unverändert. */
    @Test
    fun bulkRegistrationNotifiesEachListenerOnceForBothServices() {
        val root = RootService()
        val first = RecordingRefreshable()
        val second = RecordingRefreshable()
        root.addRefreshables()
        root.addRefreshables(first, second)
        root.addRefreshables()

        root.gameService.startPlayableGame(listOf("Ada", "Ben"))

        assertEquals(listOf("start"), first.events)
        assertEquals(listOf("start"), second.events)
        root.playerActionService.gainNewIdea()

        assertEquals(listOf("start", "action"), first.events)
        assertEquals(listOf("start", "action"), second.events)
        val active = checkNotNull(root.currentGame).faculties.first()
        assertEquals(6, active.handCards.size)
        assertEquals(1, active.actionPoints)
    }

    /** Erzeugt belegte Kartenbereiche, damit abgelehnte Aktionen auf unbeabsichtigte Änderungen geprüft werden. */
    private fun createFixture(): Fixture {
        val root = RootService()
        val active = Faculty("Ada")
        val opponent = Faculty("Ben")
        active.actionPoints = 2
        active.researchPoints = 9
        active.handCards.add(ResearchCard(CardValue.ACE, CardSuit.DIAMONDS))
        active.addResearch(ResearchCard(CardValue.JACK, CardSuit.HEARTS))
        active.publications.add(
            listOf(ResearchCard(CardValue.QUEEN, CardSuit.HEARTS), ResearchCard(CardValue.KING, CardSuit.HEARTS))
        )
        opponent.handCards.add(ResearchCard(CardValue.FIVE, CardSuit.DIAMONDS))
        opponent.addResearch(ResearchCard(CardValue.KING, CardSuit.SPADES))
        val game = FacultyGame(listOf(active, opponent))
        game.drawStack.push(ResearchCard(CardValue.ACE, CardSuit.SPADES))
        game.discardStack.push(ResearchCard(CardValue.TWO, CardSuit.HEARTS))
        game.centralLiterature.add(ResearchCard(CardValue.FOUR, CardSuit.DIAMONDS))
        game.log.add("Vorheriger Eintrag")
        root.currentGame = game
        val observer = RecordingRefreshable()
        root.addRefreshable(observer)
        return Fixture(root, game, observer)
    }

    /** Entfernt absichtlich einen Bereich aus der zugrunde liegenden Map, um beschädigte Zustände zu prüfen. */
    private fun removeResearchArea(faculty: Faculty, suit: CardSuit) {
        val areas = faculty.researchActivity as MutableMap<CardSuit, Stack<ResearchCard>>
        assertNotNull(areas.remove(suit))
    }

    /** Prüft vollständige Zustandsidentität einschließlich Protokoll, AP, Karten und ausbleibender Rückmeldungen. */
    private fun assertUnchanged(fixture: Fixture, before: GameSnapshot) {
        assertSame(fixture.game, fixture.root.currentGame)
        assertEquals(before, snapshot(fixture.game))
        assertTrue(fixture.observer.events.isEmpty())
        assertFalse(fixture.root.playerActionService.isAdjustingStrategy)
    }

    /** Kopiert alle veränderlichen Spielbereiche, statt Referenzen auf veränderliche Listen zu vergleichen. */
    private fun snapshot(game: FacultyGame) = GameSnapshot(
        game.facultyAtTurn,
        game.endgameTurnsLeft,
        game.faculties.map { facultySnapshot(it) },
        game.drawStack.peekAll().toList(),
        game.discardStack.peekAll().toList(),
        game.centralLiterature.toList(),
        game.log.toList()
    )

    /** Hält auch fehlende Forschungsbereiche und die Reihenfolge jeder Publikation unveränderlich fest. */
    private fun facultySnapshot(faculty: Faculty) = FacultySnapshot(
        faculty.actionPoints,
        faculty.researchPoints,
        faculty.handCards.toList(),
        faculty.researchActivity.mapValues { it.value.peekAll().toList() },
        faculty.publications.map { it.toList() }
    )

    /** Zählt Karten über alle Bereiche hinweg, damit Verschieben weder Karten erzeugt noch verliert. */
    private fun cardInventory(game: FacultyGame): Map<ResearchCard, Int> {
        val facultyCards = game.faculties.flatMap { faculty ->
            val research = faculty.researchActivity.values.flatMap { it.peekAll() }
            faculty.handCards + research + faculty.publications.flatten()
        }
        val cards = facultyCards + game.drawStack.peekAll() + game.discardStack.peekAll() + game.centralLiterature
        return cards.groupingBy { it }.eachCount()
    }

    /** Gemeinsamer Spielaufbau und beobachtbare Service-Rückmeldungen. */
    private data class Fixture(val root: RootService, val game: FacultyGame, val observer: RecordingRefreshable)

    /** Unveränderliche Kopie der Bereiche einer Fakultät. */
    private data class FacultySnapshot(
        val actionPoints: Int,
        val researchPoints: Int,
        val handCards: List<ResearchCard>,
        val research: Map<CardSuit, List<ResearchCard>>,
        val publications: List<List<ResearchCard>>
    )

    /** Unveränderliche Kopie des Spielzustands einschließlich aller Kartenbereiche. */
    private data class GameSnapshot(
        val facultyAtTurn: Int,
        val endgameTurnsLeft: Int,
        val faculties: List<FacultySnapshot>,
        val drawCards: List<ResearchCard>,
        val discardedCards: List<ResearchCard>,
        val literature: List<ResearchCard>,
        val log: List<String>
    )

    /** Zeichnet die Benachrichtigungen beider Services in Aufrufreihenfolge auf. */
    private class RecordingRefreshable : Refreshable {
        val events = mutableListOf<String>()

        /** Merkt den vollständig vorbereiteten Spielstart. */
        override fun refreshAfterGameStart() {
            events.add("start")
        }

        /** Merkt eine abgeschlossene Spieleraktion. */
        override fun refreshAfterAction() {
            events.add("action")
        }
    }
}
