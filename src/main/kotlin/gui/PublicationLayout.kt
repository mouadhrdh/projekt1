package gui

import kotlin.math.max
import kotlin.math.min
/**
 * Berechnet Größen und Positionen der Publikationsansichten S06a und S06b.
 *
 * Das Objekt enthält nur Rechnungen und keine BGW-Komponenten. Dadurch lässt es sich testen,
 * ohne dass eine Oberfläche gestartet werden muss. Alle Koordinaten sind absolut im
 * virtuellen Koordinatensystem der Szene.
 */
internal object PublicationLayout {

    /** Breite einer Veröffentlichungs-Kachel. */
    const val TILE_WIDTH = 104

    /** Höhe einer Veröffentlichungs-Kachel. */
    const val TILE_HEIGHT = 176

    /** Abstand zwischen zwei Kacheln. */
    const val TILE_GAP = 14

    /** Anzahl der Kacheln pro Zeile. */
    const val TILES_PER_ROW = 6

    /** Maximal zwei Kachelzeilen halten das gesamte Panel innerhalb der Szene. */
    const val ROWS_PER_PAGE = 2

    /** Anzahl der Veröffentlichungen auf einer Seite. */
    const val PUBLICATIONS_PER_PAGE = TILES_PER_ROW * ROWS_PER_PAGE

    /** Abstand vom oberen Rand des Panels bis zur ersten Kachelzeile. */
    const val GRID_TOP = 110

    /** Platz unter den Kacheln für die Schaltfläche "Schließen". */
    const val FOOTER_HEIGHT = 84

    /** Abstand zwischen Panelrand und Titel bzw. Schaltflächen. */
    const val PANEL_MARGIN = 30

    /** Feste Höhe des Panels der Einzelansicht. */
    const val DETAIL_PANEL_HEIGHT = 360

    /** Bevorzugter Abstand zwischen zwei Karten, solange alle nebeneinander passen. */
    const val CARD_GAP = 14

    /** Abstand vom oberen Rand des Panels der Einzelansicht bis zum Hintergrund hinter den Karten. */
    const val CARD_AREA_TOP = 110

    /** Höhe des Hintergrunds hinter den Karten. */
    const val CARD_AREA_HEIGHT = 140

    /** Abstand vom oberen Rand des Panels der Einzelansicht bis zu den Karten. */
    const val CARD_TOP = 132

    /** Innenabstand zwischen dem Kartenbereich und der ersten bzw. letzten Karte. */
    const val CARD_AREA_PADDING = 20

    /**
     * Berechnet die sichtbaren Kachelzeilen, mindestens eine und höchstens zwei.
     *
     * @param publicationCount Anzahl der Veröffentlichungen.
     * @return Anzahl der Zeilen.
     */
    fun rowCount(publicationCount: Int): Int =
        max(1, min(ROWS_PER_PAGE, (publicationCount + TILES_PER_ROW - 1) / TILES_PER_ROW))

    /** Anzahl der Seiten, auch für eine leere Übersicht mindestens eine. */
    fun pageCount(publicationCount: Int): Int =
        max(1, (publicationCount + PUBLICATIONS_PER_PAGE - 1) / PUBLICATIONS_PER_PAGE)

    /**
     * Berechnet die Höhe des Übersichts-Panels für höchstens zwei sichtbare Zeilen.
     *
     * @param publicationCount Anzahl der Veröffentlichungen.
     * @return Höhe des Panels in virtuellen Koordinaten.
     */
    fun overviewPanelHeight(publicationCount: Int): Int {
        val rows = rowCount(publicationCount)
        return GRID_TOP + rows * TILE_HEIGHT + (rows - 1) * TILE_GAP + FOOTER_HEIGHT
    }

    /**
     * Berechnet den linken Rand einer Kachel.
     *
     * Die Kacheln stehen linksbündig in einem waagerecht zentrierten Block.
     *
     * @param index Index (ab 0) der Veröffentlichung.
     * @param publicationCount Anzahl aller Veröffentlichungen.
     * @return Linker Rand der Kachel.
     */
    fun tileX(index: Int, publicationCount: Int): Int {
        val columns = max(1, min(publicationCount, TILES_PER_ROW))
        val blockWidth = columns * TILE_WIDTH + (columns - 1) * TILE_GAP
        val startX = PUBLICATION_PANEL_LEFT + (PUBLICATION_PANEL_WIDTH - blockWidth) / 2
        return startX + (index % TILES_PER_ROW) * (TILE_WIDTH + TILE_GAP)
    }

    /**
     * Berechnet den oberen Rand einer Kachel.
     *
     * @param index Index (ab 0) der Veröffentlichung.
     * @param publicationCount Anzahl aller Veröffentlichungen.
     * @return Oberer Rand der Kachel.
     */
    fun tileY(index: Int, publicationCount: Int): Int =
        publicationPanelTop(overviewPanelHeight(publicationCount)) + GRID_TOP +
                (index / TILES_PER_ROW) * (TILE_HEIGHT + TILE_GAP)

    /**
     * Berechnet den Abstand zwischen den linken Rändern zweier benachbarter Karten.
     *
     * Der Abstand schrumpft bei vielen Karten, bis sie sich überlappen.
     *
     * @param cardCount Anzahl der Karten der Veröffentlichung.
     * @return Abstand in virtuellen Koordinaten, 0 bei höchstens einer Karte.
     */
    fun cardStep(cardCount: Int): Int {
        if (cardCount <= 1) return 0
        val available = PUBLICATION_PANEL_WIDTH - 2 * (PANEL_MARGIN + CARD_AREA_PADDING)
        return min(
            PUBLICATION_CARD_WIDTH + CARD_GAP,
            (available - PUBLICATION_CARD_WIDTH) / (cardCount - 1)
        )
    }

    /**
     * Berechnet den linken Rand der ersten Karte, sodass die Kartenreihe waagerecht zentriert ist.
     *
     * @param cardCount Anzahl der Karten der Veröffentlichung.
     * @return Linker Rand der ersten Karte.
     */
    fun cardRowStartX(cardCount: Int): Int {
        val rowWidth = PUBLICATION_CARD_WIDTH + cardStep(cardCount) * max(0, cardCount - 1)
        return PUBLICATION_PANEL_LEFT + (PUBLICATION_PANEL_WIDTH - rowWidth) / 2
    }

    /**
     * Berechnet den oberen Rand der Karten in der Einzelansicht.
     *
     * @return Oberer Rand der Karten.
     */
    fun cardY(): Int = publicationPanelTop(DETAIL_PANEL_HEIGHT) + CARD_TOP
}
