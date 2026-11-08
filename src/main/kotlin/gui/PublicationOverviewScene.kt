package gui

import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.Alignment
import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.util.Font

/**
 * Zeigt S06a, die Übersicht aller Publikationen eines Spielers
 *
 * Jede Publikation erscheint als eigener Stapel mit ihrer Kartenanzahl.
 * Ein Klick auf einen Stapel meldet seinen Index über [onPublicationSelected],
 * "Schließen" ruft [onClose] auf
 * Die Szene zeigt nur Daten an: Sie ändert weder das Spiel noch die Aktionspunkte
 *
 * Bis zu zwölf Gruppen passen auf eine Seite; weitere Gruppen bleiben über die Seitennavigation erreichbar
 *
 * @param playerName Name des Spielers, dessen Publikationen gezeigt werden
 * @param publications Publikationen, älteste zuerst, jede als Liste ihrer Karten
 * @param initialPage Gewünschte Seite ab null; wird auf vorhandene Seiten begrenzt
 */
class PublicationOverviewScene(
    private val playerName : String,
    private val publications: List<List<CardFaceState>>,
    initialPage: Int = 0
) : MenuScene(
    width = PUBLICATION_SCENE_WIDTH,
    height = PUBLICATION_SCENE_HEIGHT,
    background = publicationScrim()
) {

    /** Optional click feedback connected by the application before this menu is shown. */
    internal var soundFeedback: (SoundEffect) -> Unit = {}

    /** Höhe des sichtbaren Panels*/
    private val panelHeight = PublicationLayout.overviewPanelHeight(publications.size)

    /** Oberer Rand des sichtbaren panels*/
    private val panelTop = publicationPanelTop(panelHeight)

    /** Index der aktuell sichtbaren Seite, ab null. */
    private var pageIndex = initialPage.coerceIn(
        0, PublicationLayout.pageCount(publications.size) - 1
    )

    /** Wird mit dem Index (ab 0) der angeklckten Publikation aufgerufen*/
    var onPublicationSelected: ((Int) -> Unit)? = null

    /** Wird aufgerufen, wenn der Spieler "Schließen" klickt*/
    var onClose: (() -> Unit)? = null

    init {
        backgroundOpacity = 1.0
        renderPage()
    }

    /** Baut nur die Veröffentlichungskacheln und ihre Navigation neu auf. */
    private fun renderPage() {
        clearComponents()
        addComponents(publicationPanel(panelHeight))
        addHeader()
        addTiles()
        addPageButtons()
        addCloseButton()
    }

    /** Zeigt die nächste Seite, sofern noch Veröffentlichungen folgen. */
    internal fun clickNextPage() {
        if (pageIndex + 1 >= PublicationLayout.pageCount(publications.size)) return
        soundFeedback(SoundEffect.CLICK)
        pageIndex++
        renderPage()
    }

    /** Zeigt die vorige Seite, sofern die erste Seite noch nicht erreicht ist. */
    internal fun clickPreviousPage() {
        if (pageIndex == 0) return
        soundFeedback(SoundEffect.CLICK)
        pageIndex--
        renderPage()
    }

    /**
     * Verarbeitet einen Klick auf den Stapel einer Veröffentlichung
     *
     * Die Klick-Handler der Kacheln rufen diese Funktion auf. Tests können sie direkt aufrufen,
     * ohne ein Mausereignis zu erzeugen
     *
     * @param index Index (ab 0) der angeklickten Veröffentlichung
     */
    internal fun clickPublication(index: Int) {
        if (index !in publications.indices) return
        val callback = onPublicationSelected ?: return
        soundFeedback(SoundEffect.CLICK)
        callback(index)
    }

    /** Verarbeitet einen Klick auf "Schließen"; auch Tests rufen sie direkt auf. */
    internal fun clickClose() {
        val callback = onClose ?: return
        soundFeedback(SoundEffect.CLICK)
        callback()
    }
    /** Fügt den Titel und die Zusammenfassung mit der anzahl der Veröffentlichungen und Karten hinzu*/
    private fun addHeader() {
        val totalCards = publications.sumOf { it.size }
        addComponents(
            Label(
                posX = PUBLICATION_PANEL_LEFT + PublicationLayout.PANEL_MARGIN, posY = panelTop + 24,
                width = PUBLICATION_PANEL_WIDTH - 2 * PublicationLayout.PANEL_MARGIN, height = 36,
                text = "Publizierte Karten - $playerName",
                font = publicationFont(24, weight = Font.FontWeight.BOLD),
                alignment = Alignment.CENTER_LEFT
            ).apply { isDisabled = true },
            publicationText(
                PUBLICATION_PANEL_LEFT + PublicationLayout.PANEL_MARGIN,panelTop + 64,
                PUBLICATION_PANEL_WIDTH - 2 * PublicationLayout.PANEL_MARGIN, 24,
                overviewSummaryText(publications.size, totalCards),
                publicationFont(14, "#C8DFD0"),
                Alignment.CENTER_LEFT
            )
        )
    }

    /** Fügt pro Publikation eine Kachel hinzu, linksbündig in einem waagerechten zentrierten Block*/
    private fun addTiles() {
        val first = pageIndex * PublicationLayout.PUBLICATIONS_PER_PAGE
        val last = minOf(first + PublicationLayout.PUBLICATIONS_PER_PAGE, publications.size)
        val visibleCount = last - first
        for (index in first until last) {
            val localIndex = index - first
            addTile(
                index, publications[index],
                x = PublicationLayout.tileX(localIndex, visibleCount),
                y = PublicationLayout.tileY(localIndex, publications.size)
            )
        }
    }

    /**
     * Fügt die Kachel einer Publikation hinzu, anklickbare Fläche, Titel, Stapel und Kartenanzahl
     *
     * Die komponenten werden in der Reihenfolge hinzugefügt, in der sie übereinanderliegen
     * Zwei versetzte Ebenen hinter der obersten Karte zeigen, dass die Kachel einen Stapel darstellt
     *
     * @param index Index (ab 0) der Publikation
     * @param cards Karten der Publikation; die letzte Karte ist die sichtbare oberste Karte
     * @param x Linker Rand der Kachel
     * @param y oberer rand der Kachel
     */
    private fun addTile(index: Int, cards: List<CardFaceState>, x: Int, y: Int) {
        val tile = Button(
            posX = x, posY = y, width = PublicationLayout.TILE_WIDTH, height = PublicationLayout.TILE_HEIGHT,
            text = "", visual = publicationFill("#315E50", 10, true)
        )
        val tilePage = pageIndex
        tile.onMouseClicked = {
            if (pageIndex == tilePage) clickPublication(index)
        }

        val cardX = x + (PublicationLayout.TILE_WIDTH - PUBLICATION_CARD_WIDTH) / 2
        val cardY = y + 40
        addComponents(
            tile,
            publicationText(
                x, y + 8, PublicationLayout.TILE_WIDTH, 22, "Publikation ${index + 1}",
                publicationFont(12, weight = Font.FontWeight.BOLD)
            ),
            Label(
                posX = cardX + 8, posY = cardY - 8,
                width = PUBLICATION_CARD_WIDTH, height = PUBLICATION_CARD_HEIGHT,
                text = "", visual = publicationFill("#155E75", 8)
            ).apply { isDisabled = true },
            Label(
                posX = cardX + 4, posY = cardY - 4,
                width = PUBLICATION_CARD_WIDTH, height = PUBLICATION_CARD_HEIGHT,
                text = "", visual = publicationFill("#1D83A6", 8)
            ).apply { isDisabled = true }
        )
        cards.lastOrNull()?.let { addComponents(publicationCardImage(cardX, cardY, it)) }
        addComponents(
            publicationText(
                x, y + 146, PublicationLayout.TILE_WIDTH, 22, cardCountText(cards.size),
                publicationFont(12, "#C8DFD0", Font.FontWeight.BOLD)
            )
        )
    }

    /** Zeigt Seitenwechsel nur dann, wenn mehr als zwölf Gruppen vorhanden sind. */
    private fun addPageButtons() {
        val pages = PublicationLayout.pageCount(publications.size)
        if (pages <= 1) return
        val left = PUBLICATION_PANEL_LEFT + PublicationLayout.PANEL_MARGIN
        val top = panelTop + panelHeight - 70
        val previous = Button(
            posX = left, posY = top, width = 100, height = 48,
            text = "Zurück",
            font = publicationFont(16, weight = Font.FontWeight.SEMI_BOLD),
            visual = publicationFill("#315E50", 8, true)
        )
        val renderedPage = pageIndex
        previous.isDisabled = pageIndex == 0
        previous.onMouseClicked = {
            if (pageIndex == renderedPage) clickPreviousPage()
        }
        val next = Button(
            posX = left + 222, posY = top, width = 100, height = 48,
            text = "Weiter",
            font = publicationFont(16, weight = Font.FontWeight.SEMI_BOLD),
            visual = publicationFill("#315E50", 8, true)
        )
        next.isDisabled = pageIndex + 1 == pages
        next.onMouseClicked = {
            if (pageIndex == renderedPage) clickNextPage()
        }
        addComponents(
            previous,
            publicationText(
                left + 106, top, 110, 48, "Seite ${pageIndex + 1} / $pages",
                publicationFont(14, "#C8DFD0")
            ),
            next
        )
    }

    /** Fügt die Schaltfläche "Schließen" in der unteren rechten Ecke des Panels hinzu */
    private fun addCloseButton() {
        val close = Button(
            posX = PUBLICATION_PANEL_LEFT + PUBLICATION_PANEL_WIDTH - PublicationLayout.PANEL_MARGIN - 170,
            posY = panelTop + panelHeight - 70,
            width = 170, height = 48,
            text = "Schließen",
            font = publicationFont(18, "#12352B", Font.FontWeight.SEMI_BOLD),
            visual = publicationFill("#FFC83D", 8, true)
        )
        close.onMouseClicked = { clickClose() }
        addComponents(close)
    }
}
