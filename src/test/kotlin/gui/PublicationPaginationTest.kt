package gui

import entity.CardSuit
import entity.CardValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ImageVisual

/** Checks bounded publication pages and card visibility using actual scene widgets. */
class PublicationPaginationTest {

    /** A complete 52-card deck can produce at most 26 groups of at least two cards. */
    @Test
    fun allTwentySixGroupsRemainReachableWithTheirOriginalIndices() {
        val scene = PublicationOverviewScene("Ada", groups(26))
        val selected = mutableListOf<Int>()
        scene.onPublicationSelected = { selected += it }
        val captions = mutableListOf<String>()

        repeat(3) {
            assertInsideScene(scene)
            captions += groupLabels(scene)
            val tiles = scene.components.filterIsInstance<Button>().filter { it.text.isEmpty() }
            tiles.forEach(::click)
            scene.clickNextPage()
        }

        assertEquals((1..26).map { "Publikation $it" }, captions)
        assertEquals((0..25).toList(), selected)
        assertTrue(labels(scene).contains("Seite 3 / 3"))
        assertEquals(2, groupLabels(scene).size)
    }

    /** The standard three-group preview retains its original dimensions and close button. */
    @Test
    fun smallOverviewsDoNotShowPageControlsOrChangeTheirLayout() {
        val scene = PublicationOverviewScene("Ada", groups(3))

        assertEquals(370, PublicationLayout.overviewPanelHeight(3))
        assertEquals(3, groupLabels(scene).size)
        assertEquals(listOf("", "", "", "Schließen"),
            scene.components.filterIsInstance<Button>().map { it.text })
        assertInsideScene(scene)
    }

    /** Pages never grow beyond two rows, including the partially filled last page. */
    @Test
    fun everySupportedGroupCountFitsWithoutClippingHeaderCardsOrFooter() {
        for (count in 0..26) {
            val scene = PublicationOverviewScene("Ada", groups(count))
            repeat(PublicationLayout.pageCount(count)) {
                assertInsideScene(scene)
                val close = scene.components.filterIsInstance<Button>().single { it.text == "Schließen" }
                val tiles = scene.components.filterIsInstance<Button>().filter { it.text.isEmpty() }
                assertTrue(tiles.size <= 12)
                assertTrue(tiles.all { it.posY + it.height < close.posY })
                scene.clickNextPage()
            }
        }
    }

    /** Invalid page requests do not rebuild the current page or skip groups. */
    @Test
    fun previousAndNextAreClampedAtThePageBoundaries() {
        val scene = PublicationOverviewScene("Ada", groups(13))
        val initial = scene.components.toList()

        assertTrue(button(scene, "Zurück").isDisabled)
        assertFalse(button(scene, "Weiter").isDisabled)
        scene.clickPreviousPage()
        initial.indices.forEach { assertSame<Any>(initial[it], scene.components[it]) }

        click(button(scene, "Weiter"))

        assertEquals(listOf("Publikation 13"), groupLabels(scene))
        assertFalse(button(scene, "Zurück").isDisabled)
        assertTrue(button(scene, "Weiter").isDisabled)
        val last = scene.components.toList()
        scene.clickNextPage()
        last.indices.forEach { assertSame<Any>(last[it], scene.components[it]) }

        click(button(scene, "Zurück"))

        assertEquals((1..12).map { "Publikation $it" }, groupLabels(scene))
        assertTrue(labels(scene).contains("Seite 1 / 2"))
    }

    /** Queued events from buttons removed during a page change cannot skip or open another page. */
    @Test
    fun replacedPageButtonsAndTilesIgnoreTheirRetainedHandlers() {
        val scene = PublicationOverviewScene("Ada", groups(26))
        val oldNext = button(scene, "Weiter")
        val oldTile = scene.components.filterIsInstance<Button>().first { it.text.isEmpty() }
        val selected = mutableListOf<Int>()
        scene.onPublicationSelected = { selected += it }

        click(oldNext)
        val secondPage = scene.components.toList()
        click(oldNext)
        click(oldTile)

        assertTrue(labels(scene).contains("Seite 2 / 3"))
        assertTrue(selected.isEmpty())
        secondPage.indices.forEach { assertSame<Any>(secondPage[it], scene.components[it]) }
        click(button(scene, "Weiter"))
        assertTrue(labels(scene).contains("Seite 3 / 3"))
    }

    /** Back navigation can restore its page; invalid requested pages remain bounded. */
    @Test
    fun initialPageRestoresAGroupPageAndClampsInvalidRequests() {
        val second = PublicationOverviewScene("Ada", groups(26), initialPage = 1)
        val last = PublicationOverviewScene("Ada", groups(26), initialPage = 100)
        val first = PublicationOverviewScene("Ada", groups(26), initialPage = -1)

        assertTrue(labels(second).contains("Seite 2 / 3"))
        assertEquals((13..24).map { "Publikation $it" }, groupLabels(second))
        assertTrue(labels(last).contains("Seite 3 / 3"))
        assertEquals(listOf("Publikation 25", "Publikation 26"), groupLabels(last))
        assertTrue(labels(first).contains("Seite 1 / 3"))
    }

    /** Even the largest same-suit publication keeps all thirteen card faces inside its panel. */
    @Test
    fun aThirteenCardPublicationFitsInsideTheDetailWindow() {
        val cards = CardValue.entries.map { CardFaceState(CardSuit.SPADES, it) }
        val scene = PublicationDetailScene("Ada", 1, cards)
        val faces = scene.components.filterIsInstance<Label>().filter { it.visual is ImageVisual }

        assertEquals(13, faces.size)
        assertInsideScene(scene)
        assertTrue(faces.all {
            it.posX >= PUBLICATION_PANEL_LEFT + PublicationLayout.PANEL_MARGIN &&
                    it.posX + it.width <= PUBLICATION_PANEL_LEFT + PUBLICATION_PANEL_WIDTH -
                    PublicationLayout.PANEL_MARGIN
        })
        assertTrue(faces.zipWithNext().all { (left, right) -> left.posX < right.posX })
    }

    private fun groups(count: Int): List<List<CardFaceState>> {
        val deck = CardSuit.entries.flatMap { suit ->
            CardValue.entries.map { CardFaceState(suit, it) }
        }
        return deck.chunked(2).take(count)
    }

    private fun groupLabels(scene: MenuScene): List<String> =
        labels(scene).filter { it.startsWith("Publikation ") }

    private fun labels(scene: MenuScene): List<String> =
        scene.components.filterIsInstance<Label>().map { it.text }

    private fun button(scene: MenuScene, text: String): Button =
        scene.components.filterIsInstance<Button>().single { it.text == text }

    private fun click(button: Button) {
        requireNotNull(button.onMouseClicked).invoke(
            MouseEvent(MouseButtonType.LEFT_BUTTON, button.posX, button.posY)
        )
    }

    private fun assertInsideScene(scene: MenuScene) {
        assertTrue(scene.components.all {
            it.posX >= 0 && it.posY >= 0 &&
                    it.posX + it.width <= PUBLICATION_SCENE_WIDTH &&
                    it.posY + it.height <= PUBLICATION_SCENE_HEIGHT
        }, "Header, cards and footer must fit inside the scene")
    }
}