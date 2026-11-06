package gui

import entity.Faculty
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ColorVisual

/** Prüft die tatsächlichen BGW-Komponenten der korrigierten Ergebnisansicht. */
class GameoverSceneRegressionTest {
    /** Zahl und Beschriftung bleiben getrennte Textfelder auf derselben gedrehten Karte. */
    @Test
    fun scoreAndCaptionStayOnOneRotatedCard() {
        val scene = GameoverScene()
        scene.showWinners(ranking("Alice" to 32, "Bob" to 26, "Carol" to 21, "Dave" to 18))
        val cards = resultCards(scene)
        assertEquals(4, cards.size)
        val winner = cards.single { card -> card.components.any { it is Label && it.text == "GEWINNER" } }
        assertEquals(352.0, winner.rotation)
        val score = winner.components.filterIsInstance<Label>().single { it.text == "32" }
        val caption = winner.components.filterIsInstance<Label>().single { it.text == "Punkte" }
        assertEquals(0.0, score.rotation)
        assertEquals(0.0, caption.rotation)
        assertTrue(caption.posY > score.posY)
        assertFalse(labels(scene).any { '\n' in it.text })
    }

    /** Ein erneuter Aufruf ersetzt die alte Rangliste und verändert keine Fakultät. */
    @Test
    fun repeatedRefreshRemovesOldResultsWithoutChangingPlayers() {
        val scene = GameoverScene()
        val previous = ranking("Old winner" to 42, "Old runner" to 30)
        scene.showWinners(previous)
        val componentCount = scene.components.size
        val next = ranking("New winner" to 32, "New runner" to 19)
        scene.showWinners(next)
        assertEquals(componentCount, scene.components.size)
        assertTrue(labels(scene).any { it.text == "New winner" })
        assertFalse(labels(scene).any { it.text == "Old winner" || it.text == "Old runner" })
        assertEquals(listOf(42, 30), previous.map { it.second.researchPoints })
        assertEquals(listOf(32, 19), next.map { it.second.researchPoints })
        scene.showWinners(emptyList())
        assertEquals(0, resultCards(scene).size)
        assertFalse(labels(scene).any { it.text == "New winner" })
        assertTrue(scene.components.contains(scene.newGameButton))
        assertTrue(scene.components.contains(scene.quitButton))
    }

    /** Jeder Gleichstand bleibt sichtbar; auch vier Gewinner passen vor die Buttons. */
    @Test
    fun tiesAndPlayerCountsRemainInsideTheResultArea() {
        for (count in 2..4) {
            val scene = GameoverScene()
            scene.showWinners(ranking(*(1..count).map { "Player $it" to 42 }.toTypedArray()))
            assertEquals(count, resultCards(scene).size)
            assertEquals(count, labels(scene).count { it.text == "GEWINNER" })
            for (pane in scene.components.filterIsInstance<Pane<*>>()) {
                val angle = Math.toRadians(pane.rotation)
                val halfWidth = (abs(cos(angle)) * pane.width + abs(sin(angle)) * pane.height) / 2
                val halfHeight = (abs(sin(angle)) * pane.width + abs(cos(angle)) * pane.height) / 2
                val centerX = pane.posX + pane.width / 2
                val centerY = pane.posY + pane.height / 2
                assertTrue(centerX - halfWidth >= 0, "Linker Rand bei $count Spielern")
                assertTrue(centerX + halfWidth <= 1440, "Rechter Rand bei $count Spielern")
                assertTrue(centerY - halfHeight >= 172, "Titelbereich bei $count Spielern")
                assertTrue(centerY + halfHeight < scene.newGameButton.posY, "Buttons bei $count Spielern")
            }
        }
    }

    /** Zwei Sieger verdrängen die übrigen Spieler nicht aus einer Viererpartie. */
    @Test
    fun mixedTieKeepsAllFourPlayersVisible() {
        val scene = GameoverScene()
        val entries = ranking("Informatik" to 42, "Physik" to 42,
            "Mathematik" to 30, "Elektrotechnik" to 18)
        scene.showWinners(entries)
        assertEquals(4, resultCards(scene).size)
        assertEquals(2, labels(scene).count { it.text == "GEWINNER" })
        entries.forEach { (_, faculty) ->
            assertEquals(1, labels(scene).count { it.text == faculty.name })
        }
        assertEquals(4, labels(scene).count { it.text == "Punkte" })
    }

    /** Der innere rechte Kartenrand muss an der Überlappung sichtbar bleiben. */
    @Test
    fun innerRightFanRimIsNotCoveredByTheOuterCard() {
        val scene = GameoverScene()
        scene.showWinners(ranking("Alice" to 32, "Bob" to 26, "Carol" to 21, "Dave" to 18))
        val panes = scene.components.filterIsInstance<Pane<*>>()
        val inner = panes.filter { it.rotation > 0.0 && it.rotation < 90.0 }
            .minBy { it.rotation }
        val angle = Math.toRadians(inner.rotation)
        val rimX = inner.posX + inner.width / 2 + cos(angle) * (inner.width / 2 - 2)
        val rimY = inner.posY + inner.height / 2 + sin(angle) * (inner.width / 2 - 2)
        val coveringCards = panes.filter { pane ->
            val radians = Math.toRadians(pane.rotation)
            val dx = rimX - pane.posX - pane.width / 2
            val dy = rimY - pane.posY - pane.height / 2
            val localX = cos(radians) * dx + sin(radians) * dy
            val localY = -sin(radians) * dx + cos(radians) * dy
            abs(localX) < pane.width / 2 && abs(localY) < pane.height / 2
        }
        assertTrue(coveringCards.size >= 2, "Prüfpunkt muss in der Kartenüberlappung liegen")
        assertSame(inner, coveringCards.last(), "Die äußere Karte darf den inneren Rand nicht verdecken")
    }

    /** Die Tischflächen sind native Ellipsen und hängen nicht von zugeschnittenen Bildern ab. */
    @Test
    fun tableUsesCompleteNativeEllipses() {
        val scene = GameoverScene()
        val table = scene.components.filterIsInstance<Label>().filter { it.width > 1300 }
        assertEquals(2, table.size)
        table.forEach { label ->
            val visual = label.visual
            assertTrue(visual is ColorVisual)
            assertEquals("50%", (visual as ColorVisual).style.borderRadius.toValue())
        }
    }

    /** Die Standardtransparenz einer MenuScene darf den gewählten Hintergrund nicht abdunkeln. */
    @Test
    fun resultBackgroundKeepsItsActualColor() {
        assertEquals(1.0, GameoverScene().backgroundOpacity)
    }

    /** Die Szene leitet beide Buttons einmal an ihre tatsächlichen Aufrufer weiter. */
    @Test
    fun buttonsCallTheConfiguredCallbacks() {
        var newGameCalls = 0
        var quitCalls = 0
        val scene = GameoverScene({ newGameCalls++ }, { quitCalls++ })
        val event = MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0)
        scene.newGameButton.onMouseClicked?.invoke(event)
        scene.quitButton.onMouseClicked?.invoke(event)
        assertEquals(1, newGameCalls)
        assertEquals(1, quitCalls)
    }

    /** Ungültige zusätzliche Spieler dürfen die bereits gezeigte Rangliste nicht löschen. */
    @Test
    fun invalidPlayerCountKeepsThePreviousResult() {
        val scene = GameoverScene()
        scene.showWinners(ranking("Alice" to 10, "Bob" to 5))
        assertThrows(IllegalArgumentException::class.java) {
            scene.showWinners(ranking(*(1..5).map { "Player $it" to it }.toTypedArray()))
        }
        assertTrue(labels(scene).any { it.text == "Alice" })
        assertEquals(2, resultCards(scene).size)
    }

    private fun resultCards(scene: GameoverScene): List<Pane<*>> =
        scene.components.filterIsInstance<Pane<*>>().filter { pane ->
            pane.components.any { it is Label && it.text == "Punkte" }
        }

    private fun labels(scene: GameoverScene): List<Label> = scene.components.flatMap { component ->
        when (component) {
            is Label -> listOf(component)
            is Pane<*> -> component.components.filterIsInstance<Label>()
            else -> emptyList()
        }
    }

    private fun ranking(vararg players: Pair<String, Int>): List<Pair<Int, Faculty>> {
        var rank = 0
        var previous: Int? = null
        return players.map { (name, points) ->
            if (points != previous) rank++
            previous = points
            rank to Faculty(name).apply { researchPoints = points }
        }
    }
}
