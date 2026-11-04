package gui

import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.Alignment
import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.util.Font

/**
 * Zeigt S06a, die Übersicht aller Publikationen eines Spielers
 *
 * Jede Publikation erscheintt als eigener Stapel mit ihrer Kartenanzahl. Ein Klick auf einen Stapel meldet seinen Index über [onPublicationSelected], "Schließen" ruft [onClose] auf
 * Die Szene zeigt nur Daten an: Sie ändert weder das Spiel noch die Aktionspunkte
 *
 * Für jede Anzeige wird eine neue Szene erzeugt, damit das Panel zur Anzahl der Publikationen passt
 *
 * @param playerName Name des Spielers, dessen Publikationen gezeigt werden
 * @param publications Publikationen, älteste zuerst, jede als Liste ihrer Karten
 */
class PublicationOverviewScene(
    private val playerName : String,
    private val publications: List<List<CardFaceState>>
) : MenuScene(
            width = PUBLICATION_SCENE_WIDTH,
            height = PUBLICATION_SCENE_HEIGHT,
            background = publicationScrim()
        ) {

             /** Höhe des sichtbaren Panels*/
             private val panelHeight = PublicationLayout.overviewPanelHeight(publications.size)

             /** Oberer Rand des sichtbaren panels*/
            private val panelTop = publicationPanelTop(panelHeight)

            /** Wird mit dem Index (ab 0) der angeklckten Publikation aufgerufen*/
            var onPublicationSelected: ((Int) -> Unit)? = null

            /** Wird aufgerufen, wenn der Spieler "Schließen" klickt*/
             var onClose: (() -> Unit)? = null

            init {
                backgroundOpacity = 1.0
                addComponents(publicationPanel(panelHeight))
                addHeader()
                addTiles()
                addCloseButton()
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
                onPublicationSelected?.invoke(index)
            }

            /** Verarbeitet einen Klick auf "Schließen"; auch Tests rufen sie direkt auf. */
             internal fun clickClose() {
                 onClose?.invoke()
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
                        publicationFont(14, "C8DFD0"),
                        Alignment.CENTER_LEFT
                    )
                )
            }

            /** Fügt pro Publikation eine Kachel hinzu, linksbündig in einem waagerechten zentrierten Block*/
            private fun addTiles() {
                publications.forEachIndexed { index, cards ->
                    addTile(
                        index, cards,
                        x = PublicationLayout.tileX(index, publications.size),
                        y = PublicationLayout.tileY(index, publications.size)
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
                tile.onMouseClicked = { clickPublication(index) }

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

