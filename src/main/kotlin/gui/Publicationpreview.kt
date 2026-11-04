package gui.preview

import entity.CardSuit
import entity.CardValue
import gui.CardFaceState
import gui.PublicationDetailScene
import gui.PublicationOverviewScene
import tools.aqua.bgw.core.BoardGameApplication
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual

/**
 * Startet die eigenständige S06-Vorschau, ohne ein Spiel zu erzeugen oder zu verändern.
 *
 * Sie liegt in einem eigenen Paket, damit sie sich nicht mit dem Einstiegspunkt der Tisch-Vorschau überschneidet.
 * Sie kann gelöscht werden, sobald S06a und S06b mit der Application verbunden sind.
 */
fun main() {
    PublicationPreviewApplication().show()
}

/**
 * Erzeugt eine Beispielkarte.
 *
 * @param value Kartenwert.
 * @param suit Kartenfarbe.
 * @return Die Beispielkarte.
 */
private fun card(value: CardValue, suit: CardSuit) = CardFaceState(suit = suit, value = value)

/**
 * Zeigt S06a und S06b mit Beispieldaten, unabhängig von Services und Spieltisch.
 *
 * Die Callbacks wechseln nur zwischen den beiden Szenen, genau wie es später die Application tut.
 */
private class PublicationPreviewApplication : BoardGameApplication(
    "S06 – Publikationen-Vorschau", width = 1440, height = 900
) {

    /** Name, der in den Titeln erscheint. */
    private val playerName = "Spieler 1"

    /** Beispiel-Veröffentlichungen mit zwei, drei und acht Karten. */
    private val publications = listOf(
        listOf(card(CardValue.TWO, CardSuit.SPADES), card(CardValue.THREE, CardSuit.SPADES)),
        listOf(
            card(CardValue.FOUR, CardSuit.HEARTS),
            card(CardValue.NINE, CardSuit.HEARTS),
            card(CardValue.KING, CardSuit.HEARTS)
        ),
        listOf(
            card(CardValue.ACE, CardSuit.CLUBS), card(CardValue.TWO, CardSuit.CLUBS),
            card(CardValue.THREE, CardSuit.CLUBS), card(CardValue.FOUR, CardSuit.CLUBS),
            card(CardValue.FIVE, CardSuit.CLUBS), card(CardValue.SIX, CardSuit.CLUBS),
            card(CardValue.SEVEN, CardSuit.CLUBS), card(CardValue.EIGHT, CardSuit.CLUBS)
        )
    )

    init {
        loadInterFonts()
        background = ColorVisual(Color("#172C2A"))
        showOverview()
    }

    /** Zeigt S06a. "Schließen" blendet das Menü wieder aus. */
    private fun showOverview() {
        val overview = PublicationOverviewScene(playerName, publications)
        overview.onClose = { hideMenuScene(0) }
        overview.onPublicationSelected = { index -> showDetail(index) }
        showMenuScene(overview)
    }

    /**
     * Zeigt S06b für eine Veröffentlichung.
     *
     * @param index Index (ab 0) der Veröffentlichung.
     */
    private fun showDetail(index: Int) {
        val detail = PublicationDetailScene(playerName, index + 1, publications[index])
        detail.onBackToOverview = { showOverview() }
        detail.onClose = { hideMenuScene(0) }
        showMenuScene(detail)
    }

    /**
     * Registriert die gebündelten Inter-Schriften wie die Produktiv-Application.
     *
     * @throws IllegalArgumentException wenn eine Schriftdatei fehlt.
     */
    private fun loadInterFonts() {
        val fonts = listOf(
            "Inter-Regular.woff2" to Font.FontWeight.NORMAL,
            "Inter-SemiBold.woff2" to Font.FontWeight.SEMI_BOLD,
            "Inter-Bold.woff2" to Font.FontWeight.BOLD
        )
        fonts.forEach { (fileName, weight) ->
            val path = "Fonts/$fileName"
            requireNotNull(javaClass.classLoader.getResource(path)) {
                "Missing font resource: $path"
            }
            BoardGameApplication.loadFont(path, "Inter", weight)
        }
    }
}