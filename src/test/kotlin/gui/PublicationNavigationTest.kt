package gui

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import gui.preview.publicationPreviewGame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ImageVisual

/**
 * Exercises publication navigation with real BGW widgets and detached game data.
 *
 * The menu host is captured rather than opening a native window. Pixel rendering
 * and the visible table behind the overlay are checked in the local preview.
 */
class PublicationNavigationTest {
    /** Every populated pile routes the correct player and the tops of distinct groups. */
    @Test
    fun eachPlayerPileOpensItsOwnPublications() {
        val state = GameTableStateMapper.from(publicationPreviewGame())
        val host = Host(state)

        state.players.take(3).forEachIndexed { index, player ->
            host.open(index)

            val overview = assertIs<PublicationOverviewScene>(host.current)
            assertTrue(labels(overview).contains("Publizierte Karten - ${player.name}"))
            assertTrue(labels(overview).contains(
                overviewSummaryText(player.publications.size, player.publications.sumOf { it.size })
            ))
            assertEquals(player.publications.map { imagePath(it.last()) }, imagePaths(overview))

            overview.clickClose()
            assertNull(host.current)
        }

        assertEquals(3, host.closes)
    }

    /** Selecting a publication preserves its boundaries and back returns to all groups. */
    @Test
    fun selectedGroupOpensOnlyItsCardsAndBackRestoresOverview() {
        val state = GameTableStateMapper.from(publicationPreviewGame())
        val host = Host(state)
        host.open(0)
        val overview = assertIs<PublicationOverviewScene>(host.current)

        overview.clickPublication(1)

        val detail = assertIs<PublicationDetailScene>(host.current)
        assertTrue(labels(detail).contains("Publizierte Karten - Spieler 1"))
        assertTrue(labels(detail).contains(detailSummaryText(2, 3)))
        assertEquals(state.players[0].publications[1].map(::imagePath), imagePaths(detail))

        detail.clickBackToOverview()

        val returned = assertIs<PublicationOverviewScene>(host.current)
        assertTrue(labels(returned).contains(overviewSummaryText(3, 13)))
        assertEquals(3, imagePaths(returned).size)
        assertEquals(0, host.closes)
    }

    /** Both close buttons hide only the overlay and keep the same table widgets. */
    @Test
    fun closingOverviewOrDetailPreservesTheRenderedTable() {
        val state = GameTableStateMapper.from(publicationPreviewGame())
        val host = Host(state)
        val originalWidgets = host.scene.components.toList()
        host.open(0)
        assertIs<PublicationOverviewScene>(host.current).clickClose()

        assertNull(host.current)
        assertEquals(1, host.closes)
        assertSameWidgets(originalWidgets, host.scene.components)

        host.open(1)
        assertIs<PublicationOverviewScene>(host.current).clickPublication(0)
        assertIs<PublicationDetailScene>(host.current).clickClose()

        assertNull(host.current)
        assertEquals(2, host.closes)
        assertSameWidgets(originalWidgets, host.scene.components)
        assertEquals(2, state.actionPoints)
        assertEquals(0, state.currentPlayerIndex)
    }

    /** The live table stays below BGW's lock and blur while the publication menu is open. */
    @Test
    fun publicationMenuCoversEveryTableLayer() {
        val state = GameTableStateMapper.from(publicationPreviewGame())
        assertTrue(state.drawCount > 0)
        assertTrue(state.handCards.isNotEmpty())
        val host = Host(state)

        host.open(0)

        assertIs<PublicationOverviewScene>(host.current)
        val raisedLayers = host.scene.components.filter { it.zIndex >= 998 }
        assertTrue(raisedLayers.isEmpty(), "Table layers above the BGW lock: ${raisedLayers.map { it.zIndex }}")
    }

    /** Navigation reads the game without changing cards, AP, turn, points or log. */
    @Test
    fun browsingAllGroupsDoesNotMutateTheGame() {
        val game = publicationPreviewGame()
        val original = modelContents(game)
        val state = GameTableStateMapper.from(game)
        val host = Host(state)

        state.players.take(3).forEachIndexed { playerIndex, player ->
            host.open(playerIndex)
            player.publications.indices.forEach { publicationIndex ->
                assertIs<PublicationOverviewScene>(host.current).clickPublication(publicationIndex)
                assertIs<PublicationDetailScene>(host.current).clickBackToOverview()
            }
            assertIs<PublicationOverviewScene>(host.current).clickClose()
        }

        assertEquals(original, modelContents(game))
    }

    /** A new snapshot supplies new names and groups instead of retained callback data. */
    @Test
    fun aRefreshedTableUsesTheLatestPlayerData() {
        val host = Host(GameTableStateMapper.from(publicationPreviewGame()))
        val newGame = FacultyGame(listOf(Faculty("Ada"), Faculty("Ben")))
        newGame.faculties[0].resetActionPoints()
        newGame.faculties[1].publications += listOf(
            ResearchCard(CardValue.TEN, CardSuit.DIAMONDS),
            ResearchCard(CardValue.JACK, CardSuit.DIAMONDS)
        )
        val refreshed = GameTableStateMapper.from(newGame)

        host.controller.update(refreshed)
        host.scene.render(refreshed)
        host.open(1)

        val overview = assertIs<PublicationOverviewScene>(host.current)
        assertTrue(labels(overview).contains("Publizierte Karten - Ben"))
        assertTrue(labels(overview).contains(overviewSummaryText(1, 2)))
        assertEquals(listOf(imagePath(refreshed.players[1].publications.single().last())),
            imagePaths(overview))
    }

    /** A stale detail cannot close a later overview after Back or after a refresh. */
    @Test
    fun staleMenuCallbacksCannotReplaceOrCloseANewerMenu() {
        val host = Host(GameTableStateMapper.from(publicationPreviewGame()))
        host.open(0)
        val firstOverview = assertIs<PublicationOverviewScene>(host.current)
        firstOverview.clickPublication(0)
        val firstDetail = assertIs<PublicationDetailScene>(host.current)
        firstDetail.clickBackToOverview()
        val currentOverview = assertIs<PublicationOverviewScene>(host.current)

        firstDetail.clickClose()
        firstOverview.clickPublication(2)
        firstOverview.clickClose()

        assertSame(currentOverview, host.current)
        assertEquals(0, host.closes)

        val refreshed = GameTableStateMapper.from(publicationPreviewGame())
        host.controller.update(refreshed)
        host.scene.render(refreshed)
        host.open(1)
        val refreshedOverview = assertIs<PublicationOverviewScene>(host.current)
        currentOverview.clickPublication(0)
        currentOverview.clickClose()

        assertSame(refreshedOverview, host.current)
        assertEquals(0, host.closes)
    }

    /** Empty piles show the local notice rather than opening a blank publications menu. */
    @Test
    fun anEmptyPlayerPileKeepsTheTableAndDoesNotOpenAMenu() {
        val host = Host(GameTableStateMapper.from(publicationPreviewGame()))
        val originalWidgets = host.scene.components.toList()

        host.open(3)

        assertNull(host.current)
        assertEquals(0, host.closes)
        assertNotNull(host.scene.publicationNoticeDelay)
        assertSameWidgets(originalWidgets, host.scene.components)
    }

    /** Display mapping retains separate publications, even two groups of the same suit. */
    @Test
    fun mapperCopiesEachGroupWithoutMergingOrRetainingMutableLists() {
        val game = FacultyGame(listOf(Faculty("Ada"), Faculty("Ben")))
        game.faculties[0].resetActionPoints()
        val firstGroup = mutableListOf(
            ResearchCard(CardValue.TWO, CardSuit.SPADES),
            ResearchCard(CardValue.THREE, CardSuit.SPADES)
        )
        val secondGroup = mutableListOf(
            ResearchCard(CardValue.FIVE, CardSuit.SPADES),
            ResearchCard(CardValue.SEVEN, CardSuit.SPADES)
        )
        game.faculties[0].publications += firstGroup
        game.faculties[0].publications += secondGroup

        val state = GameTableStateMapper.from(game)
        firstGroup.clear()
        secondGroup.clear()
        game.faculties[0].publications.clear()

        assertEquals(listOf(
            listOf(CardFaceState(CardSuit.SPADES, CardValue.TWO),
                CardFaceState(CardSuit.SPADES, CardValue.THREE)),
            listOf(CardFaceState(CardSuit.SPADES, CardValue.FIVE),
                CardFaceState(CardSuit.SPADES, CardValue.SEVEN))
        ), state.players[0].publications)
    }

    /** The demonstration contains one complete deck with no duplicated or missing cards. */
    @Test
    fun previewUsesFourPlayersAndOneCompleteDeck() {
        val game = publicationPreviewGame()
        val cards = game.faculties.flatMap { faculty ->
            faculty.handCards + faculty.publications.flatten() +
                    faculty.researchActivity.values.flatMap { it.peekAll() }
        } + game.centralLiterature + game.drawStack.peekAll() + game.discardStack.peekAll()

        assertEquals(4, game.faculties.size)
        assertTrue(game.faculties.all { it.handCards.size == 5 })
        assertEquals(listOf(2, 3, 8), game.faculties[0].publications.map { it.size })
        assertEquals(listOf(2), game.faculties[1].publications.map { it.size })
        assertEquals(listOf(3), game.faculties[2].publications.map { it.size })
        assertTrue(game.faculties[3].publications.isEmpty())
        assertEquals(6, game.centralLiterature.size)
        assertEquals(4, game.drawStack.size)
        assertEquals(52, cards.size)
        assertEquals(52, cards.toSet().size)
        assertEquals(52, cards.map { it.suit to it.value }.toSet().size)
        assertEquals(2, game.faculties[game.facultyAtTurn].actionPoints)
    }

    /** Returning from a later publication restores that page rather than jumping to page one. */
    @Test
    fun backFromDetailRestoresTheSelectedOverviewPage() {
        val groups = CardSuit.entries.flatMap { suit ->
            CardValue.entries.chunked(2).filter { it.size == 2 }.map { values ->
                values.map { CardFaceState(suit, it) }
            }
        }
        val state = GameTableState(
            players = listOf(
                PlayerTableState("Ada", 0, publications = groups),
                PlayerTableState("Ben", 0)
            ),
            currentPlayerIndex = 0,
            handCards = emptyList(), literature = emptyList(),
            drawCount = 4, discardCount = 0, discardTop = null,
            actionPoints = 2
        )
        val host = Host(state)
        host.open(0)
        val firstPage = assertIs<PublicationOverviewScene>(host.current)
        firstPage.clickNextPage()
        firstPage.clickPublication(13)

        val detail = assertIs<PublicationDetailScene>(host.current)
        assertTrue(labels(detail).contains(detailSummaryText(14, 2)))
        assertEquals(groups[13].map(::imagePath), imagePaths(detail))
        detail.clickBackToOverview()

        val returned = assertIs<PublicationOverviewScene>(host.current)
        assertTrue(labels(returned).contains("Seite 2 / 2"))
        assertTrue(labels(returned).contains("Publikation 14"))
        assertFalse(labels(returned).contains("Publikation 1"))
        assertEquals(0, host.closes)
    }

    /** Captures the host menu operations while using the actual table and button handlers. */
    private class Host(state: GameTableState) {
        val scene = FacultyGameScene()
        var current: MenuScene? = null
        var closes = 0
        val controller = PublicationSceneController(scene, { current = it }, {
            current = null
            closes++
        })

        init {
            controller.update(state)
            scene.render(state)
        }

        fun open(playerIndex: Int) {
            val caption = scene.components.filterIsInstance<Label>()
                .filter { it.text == "Publ." }[playerIndex]
            val centerX = caption.posX + caption.width / 2
            val centerY = caption.posY + caption.height / 2
            val button = scene.components.filterIsInstance<Button>().single {
                centerX >= it.posX && centerX <= it.posX + it.width &&
                        centerY >= it.posY && centerY <= it.posY + it.height
            }
            assertFalse(button.isDisabled)
            requireNotNull(button.onMouseClicked).invoke(
                MouseEvent(MouseButtonType.LEFT_BUTTON, button.posX, button.posY)
            )
        }
    }

    private fun labels(scene: MenuScene): List<String> =
        scene.components.filterIsInstance<Label>().map { it.text }

    private fun imagePaths(scene: MenuScene): List<String> =
        scene.components.filterIsInstance<Label>().mapNotNull {
            (it.visual as? ImageVisual)?.path
        }

    private fun imagePath(card: CardFaceState): String =
        "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"

    private fun assertSameWidgets(expected: List<Any>, actual: List<Any>) {
        assertEquals(expected.size, actual.size)
        expected.indices.forEach { assertSame(expected[it], actual[it]) }
    }

    /** Copies mutable containers but retains each card identity for detecting entity replacement. */
    private fun modelContents(game: FacultyGame): List<Any> = listOf(
        game.facultyAtTurn,
        game.endgameTurnsLeft,
        game.faculties.map { faculty ->
            listOf(
                faculty.name,
                faculty.actionPoints,
                faculty.researchPoints,
                faculty.handCards.toList(),
                faculty.publications.map { it.toList() },
                faculty.researchActivity.mapValues { it.value.peekAll() }
            )
        },
        game.centralLiterature.toList(),
        game.drawStack.peekAll(),
        game.discardStack.peekAll(),
        game.log.toList()
    )
}