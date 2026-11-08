package gui

import entity.Faculty
import tools.aqua.bgw.components.StaticComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.core.BoardGameApplication
import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.style.BorderRadius
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.ImageVisual

/** Gemeinsamer BGW-Typ für Labels und Karten-Panes innerhalb einer MenuScene. */
private typealias ResultComponent = StaticComponentView<out StaticComponentView<*>>

/**
 * Zeigt die vom Service berechnete Rangliste im gemeinsamen Kartendesign.
 *
 * Die Szene verändert keine Spieler und berechnet keine Punkte oder Ränge neu.
 * Ihre Größe passt zur FacultyApplication mit 1440 × 900 virtuellen Pixeln.
 *
 * @param onNewGameClicked Öffnet den Ablauf für eine neue Partie.
 * @param onQuitClicked Beendet die Anwendung.
 */
class GameoverScene(
    private val onNewGameClicked: () -> Unit = {},
    private val onQuitClicked: () -> Unit = {}
) : MenuScene(width = 1440, height = 900) {

    /** Nur die Ergebnisdarstellung wird beim nächsten Aufruf entfernt. */
    private val cardComponents = mutableListOf<ResultComponent>()

    /** Optional short feedback sounds, supplied by the application. */
    internal var soundFeedback: (SoundEffect) -> Unit = {}

    /** Stops the victory cue when leaving or replacing the result presentation. */
    internal var stopSoundFeedback: (SoundEffect) -> Unit = {}

    /** Whether the renderer currently displays this result scene. */
    private var resultSceneVisible = false

    /** Celebration is shown only after a ranking with at least one winner arrives. */
    private var hasWinnerResults = false

    /** One client-animated decoration, detached whenever the result scene is left. */
    internal var celebrationOverlay: Label? = null
        private set

    /** Übergibt den Wunsch nach einer neuen Partie an die Anwendung. */
    val newGameButton = Button(
        posX = 480, posY = 765, width = 190, height = 84,
        text = "Neues Spiel", font = resultFont(18),
        visual = rounded(GOLD, 8)
    )

    /** Übergibt das Beenden an die Anwendung. */
    val quitButton = Button(
        posX = 740, posY = 765, width = 190, height = 84,
        text = "Beenden", font = resultFont(18, "#FFFFFF"),
        visual = rounded("#315E50", 8)
    )

    init {
        loadOriginalResources()
        // MenuScene ist standardmäßig zu 25 Prozent durchsichtig; der Entwurf ist deckend.
        backgroundOpacity = 1.0
        background = ColorVisual(Color(BACKGROUND))
        drawBackground()
        addComponents(newGameButton, quitButton)
        newGameButton.zIndex = 3
        quitButton.zIndex = 3
        newGameButton.onMouseClicked = {
            leaveCelebration()
            soundFeedback(SoundEffect.CLICK)
            onNewGameClicked()
        }
        quitButton.onMouseClicked = {
            leaveCelebration()
            soundFeedback(SoundEffect.CLICK)
            onQuitClicked()
        }
        onSceneShown = {
            resultSceneVisible = true
            startCelebration()
        }
        onSceneHidden = { leaveCelebration() }
    }

    /**
     * Ersetzt die angezeigten Ergebnisse durch die übergebene Rangliste.
     *
     * Alle Einträge mit Rang 1 erhalten dieselbe Gewinnerdarstellung. Auch bei
     * vier gemeinsamen Gewinnern bleibt die gesamte Kartengruppe im Bild.
     *
     * @param rangliste Vom Service berechnete Paare aus Rang und Fakultät.
     * @throws IllegalArgumentException Bei mehr als vier Einträgen.
     */
    fun showWinners(rangliste: List<Pair<Int, Faculty>>) {
        require(rangliste.size <= 4) { "Die Ergebnisansicht unterstützt höchstens vier Spieler." }
        stopCelebration()
        hasWinnerResults = rangliste.any { it.first == 1 }
        cardComponents.forEach { removeComponents(it) }
        cardComponents.clear()
        if (rangliste.isEmpty()) return

        val entries = rangliste.sortedBy { it.first }
        val slotWidths = entries.map { if (it.first == 1) 460.0 else 184.0 }
        val naturalWidth = slotWidths.sum() + GAP * (entries.size - 1)
        val factor = minOf(1.0, 1180.0 / naturalWidth)
        var left = 726.0 - naturalWidth * factor / 2.0

        entries.forEachIndexed { index, (rank, faculty) ->
            val winner = rank == 1
            if (winner) drawWinnerFan(left, factor)
            val card = createCard(faculty, index, winner, factor)
            card.posX = left + if (winner) 62.0 * factor else 0.0
            card.posY = if (winner) 417.0 - card.height / 2.0 else 470.0 - card.height / 2.0
            // Hintergrund und alle Texte besitzen genau einen gemeinsamen Drehpunkt.
            if (winner) card.rotation = -8.0
            addResultComponent(card)
            left += (slotWidths[index] + GAP) * factor
        }
        startCelebration()
    }

    /** A self-contained SVG repeats in the renderer without accumulating BGW timelines or timers. */
    private fun startCelebration() {
        if (!resultSceneVisible || !hasWinnerResults || celebrationOverlay != null) return
        val overlay = Label(
            posX = 0, posY = 0, width = 1440, height = 900, text = "",
            visual = ImageVisual("images/winner-confetti.svg")
        ).apply {
            isDisabled = true
            zIndex = 1
        }
        celebrationOverlay = overlay
        addComponents(overlay)
        soundFeedback(SoundEffect.VICTORY)
    }

    /** Detaches the animated image so it has no remaining visible renderer clients. */
    private fun stopCelebration() {
        val overlay = celebrationOverlay ?: return
        celebrationOverlay = null
        stopSoundFeedback(SoundEffect.VICTORY)
        overlay.visual = ColorVisual.TRANSPARENT
        removeComponents(overlay)
    }

    /** Stops before navigation callbacks, including hosts that replace scenes immediately. */
    private fun leaveCelebration() {
        resultSceneVisible = false
        stopCelebration()
    }

    /** Zeichnet die vollständige Ellipse ohne eine zugeschnittene Bilddatei. */
    private fun drawBackground() {
        addComponents(
            originalSuit("clubs", 77, 46, 138, 138, 0.08),
            originalSuit("spades", 1190, 83, 148, 148, 0.08),
            originalSuit("clubs", 1318, 774, 145, 145, 0.08),
            ellipse(45, 220, 1350, 500, RIM),
            ellipse(51, 226, 1338, 488, "#118558"),
            resultLabel(620, 8, 200, 60, "\uD83D\uDC51", 40, GOLD).apply { zIndex = 2 },
            resultLabel(207, 65, 1000, 95, "Spiel beendet", 76, GOLD).apply { zIndex = 2 }
        )
    }

    /** Legt den dekorativen Fächer hinter die eigentliche Gewinnerkarte. */
    private fun drawWinnerFan(left: Double, factor: Double) {
        // Kanten und Abstände folgen der Vorlage; die äußere linke Karte ist kürzer.
        val angles = listOf(-18.0, -15.0, 5.0, 14.0)
        val offsets = listOf(-3.0, 29.0, 138.0, 171.0)
        val centers = listOf(469.0, 440.0, 413.0, 422.0)
        val heights = listOf(320.0, 350.0, 350.0, 350.0)
        // Die äußere rechte Karte liegt unter der inneren, damit deren Rand sichtbar bleibt.
        val drawOrder = listOf(0, 1, 3, 2)
        drawOrder.forEach { index ->
            val fanHeight = heights[index] * factor
            val fan = Pane<Label>(
                posX = left + offsets[index] * factor,
                posY = centers[index] - fanHeight / 2,
                width = 260.0 * factor, height = fanHeight,
                visual = ColorVisual.TRANSPARENT
            )
            fan.addAll(
                Label(width = fan.width, height = fan.height, text = "",
                    visual = rounded(RIM, 16.0 * factor)),
                Label(posX = 4.0 * factor, posY = 4.0 * factor,
                    width = fan.width - 8.0 * factor, height = fan.height - 8.0 * factor,
                    text = "", visual = rounded("#315E50", 12.0 * factor))
            )
            val rowStep = (heights[index] - 86.0) / 4.0
            for (row in 0..4) {
                for (column in 0..3) {
                    fan.addAll(originalSuit("clubs", (23 + column * 57) * factor,
                        (24 + row * rowStep) * factor, 34 * factor, 34 * factor, 0.09))
                }
            }
            fan.rotation = angles[index]
            addResultComponent(fan)
        }
    }

    /** Baut eine vollständige Karte aus lokalen Koordinaten auf. */
    private fun createCard(
        faculty: Faculty, index: Int, winner: Boolean, factor: Double
    ): Pane<Label> {
        val width = (if (winner) 280.0 else 184.0) * factor
        val height = (if (winner) 430.0 else 280.0) * factor
        val inset = (if (winner) 7.0 else 6.0) * factor
        val radius = (if (winner) 18.0 else 16.0) * factor
        val card = Pane<Label>(width = width, height = height, visual = ColorVisual.TRANSPARENT)
        card.addAll(
            Label(width = width, height = height, text = "", visual = rounded(GOLD, radius)),
            Label(posX = inset, posY = inset, width = width - 2 * inset, height = height - 2 * inset,
                text = "", visual = rounded(CREAM, radius - inset))
        )
        val faces = listOf("K" to "spades", "A" to "hearts", "J" to "diamonds", "Q" to "clubs")
        val (value, suit) = faces[index]
        val ink = if (suit == "hearts" || suit == "diamonds") "#FF383C" else INK
        addCorners(card, value, suit, ink, factor, winner)
        if (winner) addWinnerContent(card, faculty, factor) else addRegularContent(card, faculty, suit, factor)
        return card
    }

    /** Hält Kartenwert, Farbe und das umgedrehte untere Eckzeichen konsistent. */
    private fun addCorners(
        card: Pane<Label>, value: String, suit: String, ink: String, factor: Double, winner: Boolean
    ) {
        val rankX = (if (winner) 16.0 else 10.0) * factor
        val rankY = (if (winner) 20.0 else 7.0) * factor
        val rankWidth = (if (winner) 32.0 else 24.0) * factor
        val rankHeight = (if (winner) 36.0 else 28.0) * factor
        val rankSize = (if (winner) 32.0 else 24.0) * factor
        val suitX = (if (winner) 18.0 else 13.0) * factor
        val suitY = (if (winner) 62.0 else 40.0) * factor
        val suitWidth = (if (winner) 32.0 else 18.0) * factor
        val suitHeight = (if (winner) 32.0 else 16.0) * factor
        card.addAll(
            resultLabel(rankX, rankY, rankWidth, rankHeight, value, rankSize, ink),
            originalSuit(suit, suitX, suitY, suitWidth, suitHeight),
            resultLabel(card.width - rankX - rankWidth, card.height - rankY - rankHeight,
                rankWidth, rankHeight, value, rankSize, ink).apply { rotation = 180.0 },
            originalSuit(suit, card.width - suitX - suitWidth, card.height - suitY - suitHeight,
                suitWidth, suitHeight).apply { rotation = 180.0 }
        )
    }

    /** Trennt Zahl und Beschriftung, damit BGW keinen Zeilenumbruch verschluckt. */
    private fun addWinnerContent(card: Pane<Label>, faculty: Faculty, factor: Double) {
        card.addAll(
            Label(posX = card.width / 2 - 33 * factor, posY = 43 * factor,
                width = 66 * factor, height = 66 * factor, text = "", visual = rounded(GOLD, 33 * factor)),
            Label(posX = card.width / 2 - 29 * factor, posY = 47 * factor,
                width = 58 * factor, height = 58 * factor, text = "\uD83D\uDC51",
                font = resultFont(30 * factor, GOLD), visual = rounded("#765A25", 29 * factor)),
            resultLabel(15 * factor, 128 * factor, card.width - 30 * factor,
                38 * factor, "GEWINNER", 32 * factor),
            Label(posX = 34 * factor, posY = 177 * factor,
                width = card.width - 80 * factor, height = 2 * factor,
                text = "", visual = ColorVisual(Color(GOLD))),
            playerName(card, faculty.name, 185 * factor, 52 * factor, 32 * factor, factor),
            resultLabel(30 * factor, 262 * factor, card.width - 60 * factor,
                82 * factor, faculty.researchPoints.toString(), 64 * factor),
            resultLabel(30 * factor, 336 * factor, card.width - 60 * factor,
                34 * factor, "Punkte", 22 * factor)
        )
    }

    /** Zeigt dieselben echten Spielernamen und Punkte auf den kleineren Karten. */
    private fun addRegularContent(
        card: Pane<Label>, faculty: Faculty, suit: String, factor: Double
    ) {
        card.addAll(
            originalSuit(suit, card.width / 2 - 24 * factor, 22 * factor, 48 * factor, 40 * factor),
            playerName(card, faculty.name, 69 * factor, 52 * factor, 28 * factor, factor),
            Label(posX = 27 * factor, posY = 113 * factor,
                width = card.width - 51 * factor, height = 2 * factor,
                text = "", visual = ColorVisual(Color(GOLD))),
            resultLabel(20 * factor, 122 * factor, card.width - 40 * factor,
                60 * factor, faculty.researchPoints.toString(), 40 * factor),
            resultLabel(30 * factor, 176 * factor, card.width - 60 * factor,
                25 * factor, "Punkte", 16 * factor)
        )
    }

    /** Lässt längere Namen innerhalb der Karte in eine zweite Zeile umbrechen. */
    private fun playerName(
        card: Pane<Label>, name: String, top: Double, height: Double, size: Double, factor: Double
    ): Label =
        resultLabel(10 * factor, top, card.width - 20 * factor, height, name,
            if (name.length > 14) minOf(size * 0.78, height / 2.5) else size).apply { isWrapText = true }

    /** Merkt sich ausschließlich die Komponenten der aktuellen Rangliste. */
    private fun addResultComponent(component: ResultComponent) {
        component.zIndex = 2
        cardComponents.add(component)
        addComponents(component)
    }

    /** Erzeugt ein transparentes, zentriertes Textfeld ohne Bildressourcen. */
    @Suppress("LongParameterList")
    private fun resultLabel(
        x: Number, y: Number, width: Number, height: Number,
        text: String, size: Number, color: String = INK
    ): Label = Label(
        posX = x, posY = y, width = width, height = height,
        text = text, font = resultFont(size, color), visual = ColorVisual.TRANSPARENT
    )

    /** Verwendet dieselbe mitgelieferte Inter-Schrift wie die Oberfläche aus Aufgabe 33. */
    private fun resultFont(size: Number, color: String = INK): Font = Font(
        size = size, color = Color(color), family = "Inter", fontWeight = Font.FontWeight.BOLD
    )

    /** Passt ein unverändertes Originalsymbol aus Aufgabe 33 ohne Zuschnitt in seine Fläche ein. */
    private fun originalSuit(
        suit: String, x: Number, y: Number, width: Number, height: Number, opacity: Double = 1.0
    ): Label {
        val sourceWidth = if (suit == "hearts") 95.0 else 108.0
        val sourceHeight = if (suit == "hearts") 82.0 else 108.0
        val scale = minOf(width.toDouble() / sourceWidth, height.toDouble() / sourceHeight)
        val fittedWidth = sourceWidth * scale
        val fittedHeight = sourceHeight * scale
        return Label(
            posX = x.toDouble() + (width.toDouble() - fittedWidth) / 2,
            posY = y.toDouble() + (height.toDouble() - fittedHeight) / 2,
            width = fittedWidth, height = fittedHeight, text = "",
            visual = ImageVisual("images/suit-$suit.png").apply { transparency = opacity }
        )
    }

    /** Erzeugt eine native abgerundete Farbfläche für Karte oder Button. */
    private fun rounded(color: String, radius: Number): ColorVisual = ColorVisual(Color(color)).apply {
        style.borderRadius = BorderRadius(radius)
    }

    /** Mit 50 Prozent Rundung entsteht unabhängig vom Format eine vollständige Ellipse. */
    private fun ellipse(x: Number, y: Number, width: Number, height: Number, color: String): Label =
        Label(posX = x, posY = y, width = width, height = height, text = "",
            visual = ColorVisual(Color(color)).apply { style.borderRadius = BorderRadius.FULL })

    /** Gemeinsame Farben und Abstand zwischen den Ergebniskarten. */
    private companion object {
        const val BACKGROUND = "#172C2A"
        const val CREAM = "#F7F1E3"
        const val GOLD = "#FFC83D"
        const val RIM = "#9B7B4F"
        const val INK = "#000000"
        const val GAP = 13.0

        /** Die Font-Dateien werden bei mehreren Ergebnisansichten nur einmal registriert. */
        var fontsLoaded = false

        /** Meldet fehlende Originalressourcen vor dem Öffnen der Ergebnisansicht. */
        fun loadOriginalResources() {
            val loader = GameoverScene::class.java.classLoader
            val fonts = listOf(
                "Inter-Regular.woff2" to Font.FontWeight.NORMAL,
                "Inter-SemiBold.woff2" to Font.FontWeight.SEMI_BOLD,
                "Inter-Bold.woff2" to Font.FontWeight.BOLD
            )
            val paths = listOf("clubs", "spades", "hearts", "diamonds").map { "images/suit-$it.png" } +
                fonts.map { "Fonts/${it.first}" }
            paths.forEach { path ->
                requireNotNull(loader.getResource(path)) { "Fehlende Ergebnis-Ressource: $path" }
            }
            if (!fontsLoaded) {
                fonts.forEach { (file, weight) -> BoardGameApplication.loadFont("Fonts/$file", "Inter", weight) }
                fontsLoaded = true
            }
        }
    }
}
