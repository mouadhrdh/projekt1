package gui

import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.Alignment
import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.util.Font

/**
 * Zeigt S06b, die Karten einer einzelnen Publikation nebeneinander
 *
 * "Zur Übersicht" ruft [onBackToOverview] auf, "Schließen" ruft [onClose] auf
 * Die Szene zeigt nur daten an, sie ändert weder das SPiel noch die AP
 *
 * Passen die Karten nicht mit Abstand nebeneinander, überlappen sie leicht,
 * sodass von jeder Karte der linke Rand mit Wert und Farbe sichtbar bleibt
 *
 * @param playerName Name des SPielers, dem die Publikation gehört
 * @param publicationNumber Nummer der Publikation, ab 1
 * @param cards Karten der Publikation, unterste Karte zuerst
 */
class PublicationDetailScene(
    private val playerName: String,
    private val publicationNumber: Int,
    private val cards: List<CardFaceState>
) : MenuScene(
    width = PUBLICATION_SCENE_WIDTH,
    height = PUBLICATION_SCENE_HEIGHT,
    background = publicationScrim()
) {

    /** Optional click feedback connected by the application before this menu is shown. */
    internal var soundFeedback: (SoundEffect) -> Unit = {}

    /** Oberer rand des sichtbaren panels */
    private val panelTop = publicationPanelTop(PublicationLayout.DETAIL_PANEL_HEIGHT)

    /** wird aufgerufen, wenn der Spieler "Zur Übersicht" anklickt*/
    var onBackToOverview: (() -> Unit)? = null

    /** wird aufgerufen, wenn der Spieler "Schließen" anklickt*/
    var onClose: (() -> Unit)? = null

    init {
        backgroundOpacity = 1.0
        addComponents(publicationPanel(PublicationLayout.DETAIL_PANEL_HEIGHT))
        addHeader()
        addCards()
        addButtons()
    }

    /** Verarbeitet einen Klick auf "Zur Übersicht".
     *
     * Der Klick-Handler der Schaltfläche ruft diese Funktion auf. Tests können sie direkt aufrufen,
     * ohne ein Mausereignis zu erzeugen.
     */
    internal fun clickBackToOverview() {
        val callback = onBackToOverview ?: return
        soundFeedback(SoundEffect.CLICK)
        callback()
    }

    /** Verarbeitet einen Klick auf "Schließen"; auch Tests rufen sie direkt auf. */
    internal fun clickClose() {
        val callback = onClose ?: return
        soundFeedback(SoundEffect.CLICK)
        callback()
    }

    /** Fügt den titel und die Zusammenfassung mit der nummer der publikation und ihrer Kartenanzahl hinzu*/
    private fun addHeader() {
        addComponents(
            Label(
                posX = PUBLICATION_PANEL_LEFT + PublicationLayout.PANEL_MARGIN, posY = panelTop + 24,
                width = PUBLICATION_PANEL_WIDTH - 2 * PublicationLayout.PANEL_MARGIN, height = 36,
                text = "Publizierte Karten - $playerName",
                font = publicationFont(24, weight = Font.FontWeight.BOLD),
                alignment = Alignment.CENTER_LEFT
            ).apply { isDisabled = true },
            publicationText(
                PUBLICATION_PANEL_LEFT + PublicationLayout.PANEL_MARGIN, panelTop + 64,
                PUBLICATION_PANEL_WIDTH - 2 * PublicationLayout.PANEL_MARGIN, 24,
                detailSummaryText(publicationNumber, cards.size),
                publicationFont(14, "#C8DFD0"),
                Alignment.CENTER_LEFT
            )
        )
    }

    /**
     * Fügt den helleren Hintergrund und die Karten hinzu, waagerecht zentriert
     *
     * Später hinzugefügte Karten liegen oben, die zuletzt gelegte Karte liegt also rechts ganz vorn
     */
    private fun addCards() {
        addComponents(
            Label(
                posX = PUBLICATION_PANEL_LEFT + PublicationLayout.PANEL_MARGIN,
                posY = panelTop + PublicationLayout.CARD_AREA_TOP,
                width = PUBLICATION_PANEL_WIDTH - 2 * PublicationLayout.PANEL_MARGIN,
                height = PublicationLayout.CARD_AREA_HEIGHT,
                text = "",
                visual = publicationFill("#1B302E", 12)
            ).apply { isDisabled = true }
        )
        val step = PublicationLayout.cardStep(cards.size)
        val startX = PublicationLayout.cardRowStartX(cards.size)
        cards.forEachIndexed { index, card ->
            addComponents(publicationCardImage(startX + index * step, PublicationLayout.cardY(), card))
        }
    }

    /** Fügt "Zur Übersicht" unten links und "schließen" unten rechts im Panel hinzu*/
    private fun addButtons() {
        val buttonTop = panelTop + PublicationLayout.DETAIL_PANEL_HEIGHT - 70
        val back = Button(
            posX = PUBLICATION_PANEL_LEFT + PublicationLayout.PANEL_MARGIN,
            posY = buttonTop,
            width = 190, height = 48,
            text = "Zur Übersicht",
            font = publicationFont(18, weight = Font.FontWeight.SEMI_BOLD),
            visual = publicationFill("#315E50", 8, true)
        )
        back.onMouseClicked = { clickBackToOverview() }

        val close = Button(
            posX = PUBLICATION_PANEL_LEFT + PUBLICATION_PANEL_WIDTH - PublicationLayout.PANEL_MARGIN - 170,
            posY = buttonTop,
            width = 170, height = 48,
            text = "Schließen",
            font = publicationFont(18, "#12352B", Font.FontWeight.SEMI_BOLD),
            visual = publicationFill("#FFC83D", 8, true)
        )
        close.onMouseClicked = { clickClose() }

        addComponents(back, close)
    }
}
