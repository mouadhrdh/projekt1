package gui

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.ResearchCard
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotSame
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.w3c.dom.Element
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ImageVisual

/** Checks the self-contained celebration asset and its bounded native scene lifecycle. */
class WinnerCelebrationTest {

    /** Hidden, empty and winner-free results must not attach a celebration overlay. */
    @Test
    fun hiddenAndEmptyResultScenesDoNotRunACelebration() {
        val scene = GameoverScene()
        assertNull(scene.celebrationOverlay)
        show(scene)
        assertNull(scene.celebrationOverlay)
        hide(scene)
        scene.showWinners(ranking("Ada" to 42, "Ben" to 21))
        assertNull(scene.celebrationOverlay)
        assertTrue(overlays(scene).isEmpty())

        show(scene)

        val cancelled = requireNotNull(scene.celebrationOverlay)
        assertOverlay(scene, cancelled)

        scene.showWinners(emptyList())

        assertNull(scene.celebrationOverlay)
        assertFalse(cancelled in scene.components)
        assertFalse(cancelled.visual is ImageVisual)
        assertFalse(labels(scene).any { it.text == "Ada" || it.text == "Ben" })
        show(scene)
        assertNull(scene.celebrationOverlay)
        scene.showWinners(listOf(2 to Faculty("No winner")))
        assertNull(scene.celebrationOverlay)
        assertFalse(scene.newGameButton.isDisabled)
        assertFalse(scene.quitButton.isDisabled)
        hide(scene)
    }

    /** Repeated visibility events and reopenings keep one overlay and preserve all player data. */
    @Test
    fun repeatedShowsAndReopeningsKeepOneBoundedOverlayWithoutMutatingPlayers() {
        val entries = ranking("Ada" to 42, "Ben" to 21)
        val before = entries.map { snapshot(it.second) }
        val scene = GameoverScene()
        scene.showWinners(entries)
        val resultRoots = scene.components.toList()
        show(scene)
        var overlay = requireNotNull(scene.celebrationOverlay)
        val visibleRoots = scene.components.toList()

        repeat(20) {
            show(scene)
            assertSame(overlay, scene.celebrationOverlay)
            assertSameWidgets(visibleRoots, scene.components)
            assertOverlay(scene, overlay)
            assertEquals(before, entries.map { snapshot(it.second) })
        }
        repeat(5) {
            val previous = overlay
            hide(scene)
            assertNull(scene.celebrationOverlay)
            assertSameWidgets(resultRoots, scene.components)
            assertFalse(previous.visual is ImageVisual)

            show(scene)

            overlay = requireNotNull(scene.celebrationOverlay)
            assertNotSame(previous, overlay)
            assertOverlay(scene, overlay)
            assertEquals(resultRoots.size + 1, scene.components.size)
            assertEquals(before, entries.map { snapshot(it.second) })
        }
        hide(scene)
    }

    /** Shared winners and mixed ties keep every result card visible underneath the disabled leaf overlay. */
    @Test
    fun tiesAndMixedResultsKeepEveryWinnerAndPlayerVisibleWhileCelebrating() {
        val rankings = (2..4).map { count ->
            ranking(*(1..count).map { "Player $it" to 42 }.toTypedArray())
        } + listOf(ranking("Ada" to 42, "Ben" to 42, "Carol" to 30, "Dave" to 18))
        for (entries in rankings) {
            val scene = GameoverScene()
            val before = entries.map { snapshot(it.second) }
            scene.showWinners(entries)
            val hiddenRootCount = scene.components.size
            show(scene)
            assertOverlay(scene, requireNotNull(scene.celebrationOverlay))
            assertEquals(entries.count { it.first == 1 }, labels(scene).count { it.text == "GEWINNER" })
            assertEquals(entries.size, labels(scene).count { it.text == "Punkte" })
            entries.forEach { (_, faculty) ->
                assertEquals(1, labels(scene).count { it.text == faculty.name })
            }
            assertEquals(hiddenRootCount + 1, scene.components.size)
            assertEquals(before, entries.map { snapshot(it.second) })
            hide(scene)
        }
    }

    /** New rankings replace the previous asset while invalid rankings leave the current result untouched. */
    @Test
    fun replacingVisibleResultsCleansTheOldOverlayAndInvalidResultsPreserveTheCurrentOne() {
        val scene = GameoverScene()
        scene.showWinners(ranking("Old winner" to 42, "Old runner" to 21))
        show(scene)
        val replaced = requireNotNull(scene.celebrationOverlay)
        val rootCount = scene.components.size

        scene.showWinners(ranking("New winner" to 50, "New runner" to 35))

        val current = requireNotNull(scene.celebrationOverlay)
        assertNotSame(replaced, current)
        assertFalse(replaced in scene.components)
        assertFalse(replaced.visual is ImageVisual)
        assertEquals(rootCount, scene.components.size)
        assertOverlay(scene, current)
        assertTrue(labels(scene).any { it.text == "New winner" })
        assertFalse(labels(scene).any { it.text == "Old winner" || it.text == "Old runner" })
        val roots = scene.components.toList()

        assertThrows(IllegalArgumentException::class.java) {
            scene.showWinners(ranking(*(1..5).map { "Invalid $it" to it }.toTypedArray()))
        }

        assertSame(current, scene.celebrationOverlay)
        assertSameWidgets(roots, scene.components)
        hide(scene)
        assertNull(scene.celebrationOverlay)
        assertFalse(current in scene.components)
        assertFalse(current.visual is ImageVisual)
        show(scene)
        val reopened = requireNotNull(scene.celebrationOverlay)
        assertNotSame(current, reopened)
        assertOverlay(scene, reopened)
        hide(scene)
    }

    /** Both real buttons detach and clear the asset before handing control to the host application. */
    @Test
    fun newGameAndQuitStopBeforeTheirCallbacksAndKeepControlsUsable() {
        for (newGame in listOf(false, true)) {
            lateinit var scene: GameoverScene
            lateinit var oldOverlay: Label
            var newGameCalls = 0
            var quitCalls = 0
            val checkStopped = {
                assertNull(scene.celebrationOverlay)
                assertTrue(overlays(scene).isEmpty())
                assertFalse(oldOverlay in scene.components)
                assertFalse(oldOverlay.visual is ImageVisual)
            }
            scene = GameoverScene(
                { checkStopped(); newGameCalls++ },
                { checkStopped(); quitCalls++ }
            )
            scene.showWinners(ranking("Ada" to 42, "Ben" to 21))
            show(scene)
            oldOverlay = requireNotNull(scene.celebrationOverlay)
            val button = if (newGame) scene.newGameButton else scene.quitButton
            assertFalse(button.isDisabled)

            click(button)

            checkStopped()
            assertEquals(if (newGame) 1 else 0, newGameCalls)
            assertEquals(if (newGame) 0 else 1, quitCalls)
            assertFalse(scene.newGameButton.isDisabled)
            assertFalse(scene.quitButton.isDisabled)
            scene.showWinners(ranking("Still hidden" to 100, "Other" to 90))
            assertNull(scene.celebrationOverlay)
            assertTrue(overlays(scene).isEmpty())
        }
    }

    /** Every particle loops indefinitely from a top or side origin to below the scene, with staggered phases. */
    @Test
    fun theSvgContainsContinuousFallingParticlesFromAboveAndBothSides() {
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            isNamespaceAware = true
        }
        val resource = requireNotNull(javaClass.classLoader.getResource(ASSET))
        val document = resource.openStream().use { factory.newDocumentBuilder().parse(it) }
        assertEquals(listOf(0.0, 0.0, 1440.0, 900.0), numbers(document.documentElement.getAttribute("viewBox")))
        val nodes = document.getElementsByTagNameNS("http://www.w3.org/2000/svg", "animateMotion")
        val motions = (0 until nodes.length).map { nodes.item(it) as Element }
        assertEquals(72, motions.size)
        val starts = motions.map { motion ->
            assertEquals("indefinite", motion.getAttribute("repeatCount"))
            assertTrue(numbers(motion.getAttribute("dur")).single() > 0.0)
            val coordinates = numbers(motion.getAttribute("path"))
            assertTrue(coordinates.size >= 4)
            assertTrue(coordinates.last() > 900.0)
            coordinates[0] to coordinates[1]
        }
        assertTrue(starts.count { it.second < 0.0 } >= 48)
        assertTrue(starts.any { it.first < 0.0 })
        assertTrue(starts.any { it.first > 1440.0 })
        assertTrue(motions.any { numbers(it.getAttribute("begin")).firstOrNull()?.let { phase -> phase < 0 } == true })
        val rotationNodes = document.getElementsByTagNameNS("http://www.w3.org/2000/svg", "animateTransform")
        val rotations = (0 until rotationNodes.length).map { rotationNodes.item(it) as Element }
            .filter { it.getAttribute("type") == "rotate" }
        assertTrue(rotations.isNotEmpty())
        assertTrue(rotations.all { it.getAttribute("repeatCount") == "indefinite" })
    }

    private data class FacultySnapshot(
        val name: String,
        val points: Int,
        val actionPoints: Int,
        val hand: List<ResearchCard>,
        val research: Map<CardSuit, List<ResearchCard>>,
        val publications: List<List<ResearchCard>>
    )

    private companion object {
        const val ASSET = "images/winner-confetti.svg"
        fun show(scene: GameoverScene) = requireNotNull(scene.onSceneShown).invoke()
        fun hide(scene: GameoverScene) = requireNotNull(scene.onSceneHidden).invoke()

        fun click(button: Button) {
            requireNotNull(button.onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
        }

        fun overlays(scene: GameoverScene): List<Label> = scene.components.filterIsInstance<Label>()
            .filter { (it.visual as? ImageVisual)?.path == ASSET }

        fun assertOverlay(scene: GameoverScene, overlay: Label) {
            assertEquals(listOf(overlay), overlays(scene))
            assertEquals(0.0, overlay.posX)
            assertEquals(0.0, overlay.posY)
            assertEquals(1440.0, overlay.width)
            assertEquals(900.0, overlay.height)
            assertTrue(overlay.isDisabled)
            assertEquals(ASSET, (overlay.visual as ImageVisual).path)
            assertTrue(overlay in scene.components)
            assertFalse(scene.newGameButton.isDisabled)
            assertFalse(scene.quitButton.isDisabled)
        }

        fun numbers(value: String): List<Double> =
            Regex("[-+]?(?:[0-9]*\\.[0-9]+|[0-9]+\\.?[0-9]*)(?:[eE][-+]?[0-9]+)?")
                .findAll(value).map { it.value.toDouble() }.toList()

        fun labels(scene: GameoverScene): List<Label> = scene.components.flatMap { component ->
            when (component) {
                is Label -> listOf(component)
                is Pane<*> -> component.components.filterIsInstance<Label>()
                else -> emptyList()
            }
        }

        fun assertSameWidgets(expected: List<ComponentView>, actual: List<ComponentView>) {
            assertEquals(expected.size, actual.size)
            expected.indices.forEach { assertSame(expected[it], actual[it]) }
        }

        fun ranking(vararg players: Pair<String, Int>): List<Pair<Int, Faculty>> {
            var rank = 0
            var previous: Int? = null
            return players.map { (name, points) ->
                if (points != previous) rank++
                previous = points
                rank to Faculty(name).apply {
                    researchPoints = points
                    actionPoints = 2
                    handCards += ResearchCard(CardValue.KING, CardSuit.CLUBS)
                    researchActivity.getValue(CardSuit.HEARTS).push(ResearchCard(CardValue.ACE, CardSuit.HEARTS))
                    publications += listOf(ResearchCard(CardValue.TWO, CardSuit.SPADES))
                }
            }
        }

        fun snapshot(faculty: Faculty) = FacultySnapshot(
            name = faculty.name,
            points = faculty.researchPoints,
            actionPoints = faculty.actionPoints,
            hand = faculty.handCards.toList(),
            research = faculty.researchActivity.mapValues { it.value.peekAll() },
            publications = faculty.publications.map { it.toList() }
        )
    }
}
