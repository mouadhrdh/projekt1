package gui

import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.Alignment
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.style.BorderRadius
import tools.aqua.bgw.style.Cursor
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.ImageVisual

/** Breite des virtuellen Koordinatensystems, die alle Szenen teilen*/
internal const val PUBLICATION_SCENE_WIDTH = 1440

/** Höhe des virtuellen oordinatensystems, die alle Szenen teilen*/
internal const val PUBLICATION_SCENE_HEIGHT = 900

/** Breite beider Publikationspanele*/
internal const val PUBLICATION_PANEL_WIDTH = 760

/** Breite einer Karte in den Publikationspanelen*/
internal const val PUBLICATION_CARD_WIDTH = 64

/** Höhe einer Karte in den Publikationspanelen*/
internal const val PUBLICATION_CARD_HEIGHT = 96

/**
 * waagerechte mitte des spieltischs
 *
 * die panels sind über dem Tisch zentriert, damit die Aktionsleiste rechts sichtbar bleibt
 */
private const val TABLE_CENTER_X = 590

/** Linker Rand beider Publikationspanels*/
internal const val PUBLICATION_PANEL_LEFT = TABLE_CENTER_X - PUBLICATION_PANEL_WIDTH / 2

/**
 * Berechnet den oberen Rand eines senkrecht zentrierten Panels
 *
 * @param panelHeight Höhe des Panels
 * @return Oberer rand in virtuellen Koordinaten
 */
internal fun publicationPanelTop(panelHeight: Int): Int =
    (PUBLICATION_SCENE_HEIGHT - panelHeight) / 2

/** Erzeugt den halbtransparenten Szenenhintergund, der den Tisch hinter dem Panel abdunkelt
 *
 * @return Schwarze Füllung mit teilweiser Transparenz
 */
internal fun publicationScrim(): ColorVisual = ColorVisual(Color(0, 0, 0, 140))

/** Erzeugt den Hintergrund eines Publikationspanels mit Rand
 *
 * @param panelHeight Höhe des Panels
 * @return Randebene, gefolgt von der inneren Füllung, in der Reihenfolge, in der sie hinzugef+gt werden
 */
internal fun publicationPanel(panelHeight: Int): List<Label> {
    val top = publicationPanelTop(panelHeight)
    return listOf(
        Label(
            posX = PUBLICATION_PANEL_LEFT, posY = top,
            width = PUBLICATION_PANEL_WIDTH, height = panelHeight,
            text = "", visual = publicationFill("#7AC7B0", 20)
        ).apply { isDisabled = true },
        Label(
            posX = PUBLICATION_PANEL_LEFT + 2, posY = top + 2,
            width = PUBLICATION_PANEL_WIDTH - 4, height = panelHeight - 4,
            text = "", visual = publicationFill("#223B38", 18)
        ).apply { isDisabled = true}
    )
}

/** Erzeugt eine Schrift der gebündelten Familie inter
 *
 * @param size Schriftgröße in virutellen Pixeln
 * @param color Textfarbe als Hexadezimalwert
 * @param weight Schriftstärke
 * @return Die konfigurierte Schrift
 */
internal fun publicationFont(
    size: Int,
    color: String = "#F8FFF9FF",
    weight: Font.FontWeight = Font.FontWeight.NORMAL
) : Font = Font(size = size, color = Color(color), family = "Inter", fontWeight = weight)

/** Erzeugt eine abgerundete Füllung, bei anklickbaren Flächen mit Zeiger Cursor
 *
 * @param color Füllfarbe als Hexadezimalwert
 * @param radius Eckenradius in virtuellen Pixeln
 * @param clickable Ob der Zeiger Cursor angezeigt wird
 * @return die konfigurierte Füllung
 */
internal fun publicationFill(
    color: String,
    radius: Int,
    clickable: Boolean = false
): ColorVisual = ColorVisual(Color(color)).apply {
    style.borderRadius = BorderRadius(radius)
    if (clickable) style.cursor = Cursor.POINTER
}

/** Erzeugt ein nicht anklickbares Textfeld
 *
 * Weil es deaktiviert ist, gehen Klicks an die Komponente darunter weiter, zum Beispiel an einen Stapen Button
 *
 * @param x Linker Rand in virtuellen Koordinaten
 * @param y oberer Rand in virtuellen Koordinaten
 * @param width Breite des Textfelds
 * @param height Höhe des Textfelds
 * @param value Angezeigter Text
 * @param font Schrift des Texts
 * @param alignment Ausrichtung des Texts im Textfeld
 * @preturn Das konfigurierte Textfeld
 */
@Suppress("LongParameterList")
internal fun publicationText(
    x: Int, y: Int, width: Int, height: Int,
    value: String,
    font: Font,
    alignment: Alignment = Alignment.CENTER
): Label = Label(
    posX = x, posY = y, width = width, height = height,
    text = value, font = font, alignment = alignment, isWrapText = true
).apply { isDisabled = true}

/** Erzeugt die Vorderseite einer Karte als Bild
 *
 * Menüszenen nehmen nur einfache UI-Komponenten auf. Deshalb ist die Karte hier ein Bild-Label und keine Kartenansicht
 * Es nutzt diesselben Bilddateien wie die zentrale Literatur
 *
 * @param x linker Rand in virtuellen Koordinaten
 * @param y oberer Rand in virtuellen Koordinaten
 * @param card Anzuzeigende Karte
 * @return das konfigurierte Label
 */
internal fun publicationCardImage(x: Int, y:Int, card: CardFaceState): Label = Label(
    posX = x, posY = y,
    width = PUBLICATION_CARD_WIDTH, height = PUBLICATION_CARD_HEIGHT,
    text = "",
    visual = ImageVisual(
        "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"

    )
).apply { isDisabled = true }

/** Formuliert eine Kartenanzahl in der richtigen Einzahl- oder Mehrzahlform
 *
 * @param count Anzahl der Karten
 * @return Zum Beispiel "1 Karte" oder "5 Karten"
 */
internal fun cardCountText(count: Int) : String =
    "$count ${if (count == 1) "Karte" else "Karten"}"

/**
 * Formuliert die Zusammenfassung unter dem Titel der Übersicht (S06a)
 *
 * @param publicationCount Anzahl der Veröffentlichungen
 * @param totalCards Anzahl aller Karten in allen Veröffentlichungen
 * @return Zum Beispiel "2 Publikationen · 5 Karten"
 */
internal fun overviewSummaryText(publicationCount: Int, totalCards: Int): String {
    val publicationWord = if (publicationCount == 1) "Publikation" else "Publikationen"
    return "$publicationCount $publicationWord · ${cardCountText(totalCards)}"
}

/**
 * Formuliert die Zusammenfassung unter dem Titel der Einzelansicht (S06b)
 *
 * @param publicationNumber Nummer der Veröffentlichung, ab 1
 * @param cardCount Anzahl der Karten dieser Veröffentlichung
 * @return Zum Beispiel "Publikation 1 · 2 Karten"
 */
internal fun detailSummaryText(publicationNumber: Int, cardCount: Int): String =
    "Publikation $publicationNumber · ${cardCountText(cardCount)}"