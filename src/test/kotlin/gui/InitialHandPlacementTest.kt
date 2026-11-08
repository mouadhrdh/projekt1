package gui

import entity.CardSuit
import entity.CardValue
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import tools.aqua.bgw.animation.Animation
import tools.aqua.bgw.animation.MovementAnimation
import tools.aqua.bgw.animation.ParallelAnimation
import tools.aqua.bgw.animation.SequentialAnimation
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.ImageVisual

/**
 * Checks initial bottom-hand placement against the actual rendered table.
 *
 * All legal player counts and nonempty hand sizes are exercised with native
 * BGW movement endpoints. No coordinate from the positioning helper is copied
 * into the tests, and no frontend animation or real-time wait is required.
 */
class InitialHandPlacementTest {

    /** Rotated arrivals stay on the green felt, beside their own marker and clear of its name. */
    @Test
    fun bottomHandArrivalsFitTheTableForEveryPlayerCountAndHandSize() {
        for (playerCount in 2..4) {
            for (handCount in 1..6) {
                assertBottomHandFits(playerCount, handCount)
            }
        }
    }

    /** Checks every bottom-hand arrival for one player count and hand size. */
    private fun assertBottomHandFits(playerCount: Int, handCount: Int) {
        val state = table(playerCount, handCount)
        val scene = FacultyGameScene()
        scene.prepareGameStart(state)
        val surface = greenTableSurface(scene)
        val marker = playerMarkers(scene).maxBy { it.posY }
        val name = scene.components.filterIsInstance<Label>().single {
            it.text == state.players.first().name
        }
        val movements = bottomHandMovements(scene, state)
        assertEquals(handCount, movements.size)

        movements.forEach { movement ->
            val corners = rotatedCorners(movement.componentView, movement.toX, movement.toY)
            assertCornersOnTable(corners, surface, playerCount, handCount)
            assertBesideMarkerAndClearOfName(movement, corners, marker, name)
            assertSettledBackMatches(scene, movement)
        }
    }

    /** Checks that every rotated card corner lies on the green table surface. */
    private fun assertCornersOnTable(
        corners: List<Point>,
        surface: Label,
        playerCount: Int,
        handCount: Int
    ) {
        corners.forEach { corner ->
            assertTrue(
                insideEllipse(corner, surface),
                "Bottom hand leaves the green table: players=$playerCount, " +
                        "hand=$handCount, corner=$corner"
            )
        }
    }

    /** Checks that a card stays beside its player marker and does not cover the name. */
    private fun assertBesideMarkerAndClearOfName(
        movement: MovementAnimation<*>,
        corners: List<Point>,
        marker: Label,
        name: Label
    ) {
        val card = movement.componentView
        val centerX = movement.toX + card.width / 2
        val centerY = movement.toY + card.height / 2
        assertTrue(
            hypot(
                centerX - (marker.posX + marker.width / 2),
                centerY - (marker.posY + marker.height / 2)
            ) <= marker.width * 2,
            "Bottom hand must stay beside its own player marker."
        )
        assertFalse(
            overlapsLabel(corners, name),
            "Bottom hand must not cover its player's name."
        )
    }

    /** Checks that the settled hand back has the same size and rotation as the moving card. */
    private fun assertSettledBackMatches(scene: FacultyGameScene, movement: MovementAnimation<*>) {
        val card = movement.componentView
        val settled = componentTree(scene.components).filterIsInstance<Label>()
            .single { label ->
                isHandBack(label) && label !== card &&
                        label.posX == movement.toX && label.posY == movement.toY
            }
        assertEquals(card.width, settled.width)
        assertEquals(card.height, settled.height)
        assertEquals(card.rotation, settled.rotation)
    }

    /** The first turn removes the temporary bottom fan and reveals the supplied active hand. */
    @Test
    fun firstTurnReplacesBottomBacksWithTheVisibleActiveHand() {
        for (playerCount in 2..4) {
            for (handCount in 1..6) {
                val state = table(playerCount, handCount)
                val scene = FacultyGameScene()
                scene.prepareGameStart(state)
                val timeline = requireNotNull(scene.preparedStartAnimation)
                val movements = bottomHandMovements(scene, state)
                val settledBottom = componentTree(scene.components).filterIsInstance<Label>()
                    .filter { label ->
                        isHandBack(label) && movements.any { movement ->
                            label !== movement.componentView &&
                                label.posX == movement.toX && label.posY == movement.toY
                        }
                    }
                assertEquals(handCount, settledBottom.size)
                assertTrue(settledBottom.none { it.isVisible })
                assertTrue(componentTree(scene.components).filterIsInstance<GameCardView>().none {
                    it.card in state.handCards && it.isVisible && it.opacity > 0
                })

                movements.forEach { movement ->
                    requireNotNull(movement.onFinished).invoke(AnimationFinishedEvent())
                }

                assertTrue(settledBottom.all { it.isVisible })
                requireNotNull(timeline.onFinished).invoke(AnimationFinishedEvent())

                val visibleTree = componentTree(scene.components)
                assertTrue(settledBottom.none { old -> visibleTree.any { it === old } })
                val activeFaces = visibleTree.filterIsInstance<GameCardView>().filter {
                    it.card in state.handCards && it.isVisible && it.opacity > 0
                }.map { it.card }
                assertEquals(state.handCards, activeFaces)
                val remainingBacks = visibleTree.filterIsInstance<Label>().filter(::isHandBack)
                assertEquals((playerCount - 1) * handCount, remainingBacks.size)
                val markers = playerMarkers(scene)
                val bottomMarker = markers.maxBy { it.posY }
                remainingBacks.forEach { back ->
                    val closestMarker = markers.minBy { marker ->
                        hypot(
                            back.posX + back.width / 2 - (marker.posX + marker.width / 2),
                            back.posY + back.height / 2 - (marker.posY + marker.height / 2)
                        )
                    }
                    assertFalse(
                        closestMarker === bottomMarker,
                        "Only opponents keep a miniature back fan after the first turn begins."
                    )
                }
            }
        }
    }

    /** The fan narrows at the card bottoms toward the player and opens toward the table. */
    @Test
    fun bottomCardEndsPointTowardThePlayerAndFormTheNarrowSideOfTheFan() {
        for (playerCount in 2..4) {
            for (handCount in 1..6) {
                val state = table(playerCount, handCount)
                val scene = FacultyGameScene()
                scene.prepareGameStart(state)
                val marker = playerMarkers(scene).maxBy { it.posY }
                val markerCenter = Point(
                    marker.posX + marker.width / 2,
                    marker.posY + marker.height / 2
                )
                val movements = bottomHandMovements(scene, state)
                val lowerEnds = movements.map { edgeCenter(it, lower = true) }
                val upperEnds = movements.map { edgeCenter(it, lower = false) }

                lowerEnds.zip(upperEnds).forEach { (lower, upper) ->
                    assertTrue(
                        hypot(lower.x - markerCenter.x, lower.y - markerCenter.y) <
                            hypot(upper.x - markerCenter.x, upper.y - markerCenter.y),
                        "Each card's lower end must point toward the bottom player marker."
                    )
                }
                if (handCount >= 2) {
                    assertTrue(
                        maximumPairDistance(lowerEnds) < maximumPairDistance(upperEnds),
                        "The fan must gather at the card bottoms and open toward the table."
                    )
                }
            }
        }
    }

    /** Finds the center of a card's local lower or upper edge after its actual rotation. */
    private fun edgeCenter(movement: MovementAnimation<*>, lower: Boolean): Point {
        val card = movement.componentView
        val centerX = movement.toX + card.width / 2
        val centerY = movement.toY + card.height / 2
        val angle = Math.toRadians(card.rotation)
        val verticalOffset = card.height / 2 * if (lower) 1 else -1
        return Point(
            centerX - verticalOffset * sin(angle),
            centerY + verticalOffset * cos(angle)
        )
    }

    /** Measures the widest separation in an edge cluster, independent of its orientation. */
    private fun maximumPairDistance(points: List<Point>): Double =
        points.flatMapIndexed { index, first ->
            points.drop(index + 1).map { second ->
                hypot(first.x - second.x, first.y - second.y)
            }
        }.maxOrNull() ?: 0.0

    /** Finds bottom-player movements through the presentation's public destination plan. */
    private fun bottomHandMovements(
        scene: FacultyGameScene,
        state: GameTableState
    ): List<MovementAnimation<*>> {
        val movements = animationTree(requireNotNull(scene.preparedStartAnimation))
            .filterIsInstance<MovementAnimation<*>>()
        val arrivals = GameStartPresentation(state).steps
        assertEquals(arrivals.size, movements.size)
        return movements.zip(arrivals).filter { (_, arrival) -> arrival.playerIndex == 0 }
            .map { (movement, _) -> movement }
    }

    /** Finds the largest green-filled label rather than copying the table's dimensions. */
    private fun greenTableSurface(scene: FacultyGameScene): Label =
        scene.components.filterIsInstance<Label>().filter { label ->
            val color = (label.visual as? ColorVisual)?.color
            color != null && color.green > color.red && color.green > color.blue
        }.maxBy { it.width * it.height }

    /** Finds rendered player markers through their bundled identity images. */
    private fun playerMarkers(scene: FacultyGameScene): List<Label> =
        scene.components.filterIsInstance<Label>().filter { label ->
            val path = (label.visual as? ImageVisual)?.path
            path == "images/player-inactive.png" || path == "images/player-active.png"
        }

    /** Identifies miniature hidden-hand artwork without assuming card geometry. */
    private fun isHandBack(label: Label): Boolean =
        (label.visual as? ImageVisual)?.path == "images/hand-back.svg"

    /** Rotates the four card corners around the component's own center at its destination. */
    private fun rotatedCorners(card: ComponentView, left: Double, top: Double): List<Point> {
        val halfWidth = card.width / 2
        val halfHeight = card.height / 2
        val angle = Math.toRadians(card.rotation)
        return listOf(
            Point(-halfWidth, -halfHeight), Point(halfWidth, -halfHeight),
            Point(halfWidth, halfHeight), Point(-halfWidth, halfHeight)
        ).map { offset ->
            Point(
                left + halfWidth + offset.x * cos(angle) - offset.y * sin(angle),
                top + halfHeight + offset.x * sin(angle) + offset.y * cos(angle)
            )
        }
    }

    /** Tests containment using the actual surface's ellipse equation. */
    private fun insideEllipse(point: Point, surface: Label): Boolean {
        val radiusX = surface.width / 2
        val radiusY = surface.height / 2
        val normalizedX = (point.x - surface.posX - radiusX) / radiusX
        val normalizedY = (point.y - surface.posY - radiusY) / radiusY
        return normalizedX * normalizedX + normalizedY * normalizedY <= 1.0 + 1e-9
    }

    /** Conservatively detects overlap between the rotated card bounds and a name label. */
    private fun overlapsLabel(corners: List<Point>, label: Label): Boolean =
        corners.maxOf { it.x } > label.posX &&
            corners.minOf { it.x } < label.posX + label.width &&
            corners.maxOf { it.y } > label.posY &&
            corners.minOf { it.y } < label.posY + label.height

    /** Includes nested sequential and parallel native animations. */
    private fun animationTree(animation: Animation): List<Animation> =
        listOf(animation) + when (animation) {
            is SequentialAnimation -> animation.animations.flatMap(::animationTree)
            is ParallelAnimation -> animation.animations.flatMap(::animationTree)
            else -> emptyList()
        }

    /** Includes pane descendants when checking mounted cards and first-turn visibility. */
    private fun componentTree(components: List<ComponentView>): List<ComponentView> =
        components.flatMap { component ->
            listOf(component) + if (component is Pane<*>) {
                componentTree(component.components)
            } else {
                emptyList()
            }
        }

    /** Builds valid display snapshots with distinct active faces and central literature. */
    private fun table(playerCount: Int, handCount: Int): GameTableState = GameTableState(
        players = (1..playerCount).map { PlayerTableState("Spieler $it", handCount) },
        currentPlayerIndex = 0,
        handCards = CardValue.entries.take(handCount).map { CardFaceState(CardSuit.HEARTS, it) },
        literature = listOf(CardFaceState(CardSuit.CLUBS, CardValue.KING)),
        drawCount = 52 - playerCount * handCount - 1,
        discardCount = 0,
        discardTop = null,
        actionPoints = 2
    )

    /**
     * A point in the scene's coordinate system.
     *
     * @property x Horizontal coordinate.
     * @property y Vertical coordinate.
     */
    private data class Point(val x: Double, val y: Double)
}
