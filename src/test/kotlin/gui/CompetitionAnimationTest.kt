package gui

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import service.Refreshable
import service.RootService
import tools.aqua.bgw.animation.Animation
import tools.aqua.bgw.animation.MovementAnimation
import tools.aqua.bgw.animation.ParallelAnimation
import tools.aqua.bgw.animation.SequentialAnimation
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ImageVisual

/** Exercises opponent-pile flights through real action and research-pile buttons. */
class CompetitionAnimationTest {

    /** Only the selected top card moves; the service commits AP, discard and log exactly once. */
    @Test
    fun anAcceptedActionCommitsOnceAndKeepsTheMountedTableAndSpritePool() {
        val fixture = Fixture()
        val before = snapshot(fixture)
        val roots = fixture.scene.components.toList()
        val pool = fixture.spritePool()
        val removed = fixture.targetPile().peek()
        val originalInventory = allCards(fixture.game)
        val targetButton = fixture.targetButton()

        fixture.play()

        val animation = requireNotNull(fixture.scene.preparedCompetitionAnimation)
        val expectedResearch = before.research.mapIndexed { index, piles ->
            if (index == fixture.targetIndex) piles + (fixture.targetSuit to piles.getValue(fixture.targetSuit).drop(1))
            else piles
        }
        assertEquals(before.copy(
            points = before.points.mapIndexed { index, points ->
                if (index == fixture.activeIndex) points - 2 else points
            },
            research = expectedResearch,
            discard = listOf(removed) + before.discard,
            log = before.log + "${fixture.active.name}: Konkurrenz ausbremsen"
        ), snapshot(fixture))
        assertEquals(1, fixture.refreshes)
        assertSameWidgets(roots, fixture.scene.components)
        assertSameWidgets(pool, fixture.spritePool())
        assertTrue(targetButton.isDisabled)
        assertTrue(fixture.button().isDisabled)
        assertTrue(nextButton(fixture.scene).isDisabled)
        val flight = movements(animation).single()
        assertEquals(imagePath(removed), imagePath(flight.componentView))
        assertTrue(flight.componentView is Label)
        assertTrue(flight.componentView in pool)
        assertTrue(flight.persist)
        assertTrue(flight.duration in 1..400)
        assertEquals(771.0, flight.toX)
        assertEquals(459.0, flight.toY)
        val committed = snapshot(fixture)

        click(targetButton)
        click(fixture.button())
        click(targetButton)

        assertEquals(committed, snapshot(fixture))
        assertSame(animation, fixture.scene.preparedCompetitionAnimation)
        assertEquals(1, fixture.refreshes)

        finish(animation)
        finish(animation)

        assertNull(fixture.scene.preparedCompetitionAnimation)
        assertEquals(committed, snapshot(fixture))
        assertSameWidgets(roots, fixture.scene.components)
        assertSameWidgets(pool, fixture.spritePool())
        assertEquals(originalInventory.size, allCards(fixture.game).size)
        assertEquals(originalInventory.toSet(), allCards(fixture.game).toSet())
        assertEquals(0.0, (fixture.scene.components.first() as Pane<*>).opacity)
        assertTrue(nextButton(fixture.scene).isVisible)
        assertFalse(nextButton(fixture.scene).isDisabled)
    }

    /** Departure immediately reveals the next top, or the empty source when its only card leaves. */
    @Test
    fun theSourcePileUpdatesItsTopAndCountAsTheCardDeparts() {
        for (sourceCount in listOf(1, 3)) {
            val fixture = Fixture(sourceCount = sourceCount)
            val oldCards = fixture.targetPile().peekAll()
            val position = fixture.targetPosition()
            val top = pileTop(fixture.scene, position)
            val count = pileCount(fixture.scene, position)

            fixture.play()

            val animation = requireNotNull(fixture.scene.preparedCompetitionAnimation)
            val next = oldCards.getOrNull(1)
            val expectedTop = next?.let { it.value.toString() + it.suit } ?: ""
            assertEquals(expectedTop, top.text)
            assertEquals("${sourceCount - 1} Karten", count.text)
            assertEquals(position.second + if (next == null) 28.0 else 48.0, count.posY)
            assertEquals(oldCards.drop(1), fixture.targetPile().peekAll())
            assertSame(oldCards.first(), fixture.game.discardStack.peek())
            val committed = snapshot(fixture)

            finish(animation)

            assertEquals(expectedTop, top.text)
            assertEquals("${sourceCount - 1} Karten", count.text)
            assertEquals(committed, snapshot(fixture))
            assertSame(top, pileTop(fixture.scene, position))
            assertSame(count, pileCount(fixture.scene, position))
        }
    }

    /** Opponents keep fixed seats even when the active player is not at the bottom of the table. */
    @Test
    fun eachPlayerCountAndSuitUsesTheTargetsFixedSourcePile() {
        val cases = listOf(
            Source(2, 0, 1, CardSuit.HEARTS, 489.0, 143.0),
            Source(2, 1, 0, CardSuit.SPADES, 410.0, 600.0),
            Source(3, 0, 1, CardSuit.CLUBS, 163.0, 453.0),
            Source(3, 0, 2, CardSuit.DIAMONDS, 950.0, 380.0),
            Source(3, 2, 0, CardSuit.HEARTS, 487.0, 600.0),
            Source(4, 0, 1, CardSuit.SPADES, 163.0, 222.0),
            Source(4, 0, 2, CardSuit.CLUBS, 643.0, 143.0),
            Source(4, 0, 3, CardSuit.HEARTS, 950.0, 457.0),
            Source(4, 3, 0, CardSuit.DIAMONDS, 564.0, 600.0)
        )
        for (case in cases) {
            val fixture = Fixture(playerCount = case.players, activeIndex = case.active,
                targetIndex = case.target, targetSuit = case.suit)
            val removed = fixture.targetPile().peek()
            val activeHand = fixture.active.handCards.toList()

            click(fixture.button())
            click(researchButton(fixture.scene, case.x to case.y))

            val animation = requireNotNull(fixture.scene.preparedCompetitionAnimation)
            val flight = movements(animation).single()
            assertEquals(case.x, flight.fromX)
            assertEquals(case.y - 12.0, flight.fromY)
            assertEquals(771.0, flight.toX)
            assertEquals(459.0, flight.toY)
            assertEquals(imagePath(removed), imagePath(flight.componentView))
            assertSame(removed, fixture.game.discardStack.peek())
            assertEquals(activeHand, fixture.active.handCards)
            assertEquals(0, fixture.active.actionPoints)
            finish(animation)
        }
    }

    /** The previous discard face remains visible until the flying top card arrives. */
    @Test
    fun emptyAndExistingDiscardPilesSettleTheNewTopOnlyOnArrival() {
        for (existingDiscard in listOf(false, true)) {
            val fixture = Fixture(existingDiscard = existingDiscard)
            val oldDiscard = fixture.game.discardStack.peekOrNull()
            val removed = fixture.targetPile().peek()
            val face = discardFace(fixture.scene)
            val count = labelAt(fixture.scene, 751.0, 563.0)
            val empty = labelAt(fixture.scene, 751.0, 480.0)
            val oldArtwork = imagePath(face)

            fixture.play()

            val animation = requireNotNull(fixture.scene.preparedCompetitionAnimation)
            assertEquals(oldArtwork, imagePath(face))
            assertEquals(if (oldDiscard == null) 0.0 else 1.0, face.opacity)
            assertEquals(if (oldDiscard == null) 1.0 else 0.0, empty.opacity)
            assertEquals(if (existingDiscard) "1 Karten" else "0 Karten", count.text)
            assertSame(removed, fixture.game.discardStack.peek())

            finish(animation)

            assertSame(face, discardFace(fixture.scene))
            assertEquals(imagePath(removed), imagePath(face))
            assertEquals(1.0, face.opacity)
            assertEquals(0.0, empty.opacity)
            assertEquals(1.0, count.opacity)
            assertEquals(if (existingDiscard) "2 Karten" else "1 Karten", count.text)
        }
    }

    /** Own piles, empty piles, insufficient AP and unrequested updates cannot create a flight. */
    @Test
    fun rejectedOrUnrequestedActionsDoNotAnimateOrLoseCards() {
        val own = Fixture()
        val ownBefore = snapshot(own)
        click(own.button())
        click(researchButton(own.scene, pilePosition(2, own.activeIndex, own.targetSuit)))
        assertNull(own.scene.preparedCompetitionAnimation)
        assertEquals(ownBefore, snapshot(own))
        assertEquals(0, own.refreshes)

        val empty = Fixture(sourceCount = 0)
        val emptyBefore = snapshot(empty)
        empty.play()
        assertNull(empty.scene.preparedCompetitionAnimation)
        assertEquals(emptyBefore, snapshot(empty))
        assertEquals(0, empty.refreshes)
        assertTrue(empty.scene.components.filterIsInstance<Label>().any { it.text == "Der Forschungsstapel ist leer." })

        val poor = Fixture()
        click(poor.button())
        poor.active.actionPoints = 1
        val poorBefore = snapshot(poor)
        click(poor.targetButton())
        assertNull(poor.scene.preparedCompetitionAnimation)
        assertEquals(poorBefore, snapshot(poor))
        assertEquals(0, poor.refreshes)
        assertTrue(poor.scene.components.filterIsInstance<Label>().any { it.text == "Nicht genügend Aktionspunkte." })

        val external = Fixture()
        val unchanged = snapshot(external)
        external.scene.onTargetSelected = { _, _ -> external.controller.refreshAfterAction() }
        external.play()
        assertNull(external.scene.preparedCompetitionAnimation)
        assertEquals(unchanged, snapshot(external))
        external.root.playerActionService.stopCompetition(external.targetIndex, external.targetSuit)
        assertNull(external.scene.preparedCompetitionAnimation)
        assertEquals(0, external.active.actionPoints)
        assertEquals(1, external.game.log.size)
        assertEquals(1, external.refreshes)
    }

    /** A cancelled completion cannot replace a newer table or expose a hand during handover. */
    @Test
    fun staleCompletionsCannotOverwriteHandoverOrANewerTurn() {
        for (handover in listOf(false, true)) {
            val fixture = Fixture()
            fixture.play()
            val cancelled = requireNotNull(fixture.scene.preparedCompetitionAnimation)
            if (handover) {
                fixture.scene.renderHandover(requireNotNull(fixture.controller.tableState(false)))
            } else {
                fixture.game.facultyAtTurn = 1
                fixture.controller.refreshAfterAction()
            }
            val roots = fixture.scene.components.toList()
            val before = snapshot(fixture)
            assertNull(fixture.scene.preparedCompetitionAnimation)

            finish(cancelled)
            finish(cancelled)

            assertNull(fixture.scene.preparedCompetitionAnimation)
            assertSameWidgets(roots, fixture.scene.components)
            assertEquals(before, snapshot(fixture))
            assertEquals(1, fixture.refreshes)
            if (handover) {
                val hand = fixture.scene.components.filterIsInstance<Pane<*>>().single { it.posY == 794.0 }
                assertTrue(hand.components.isEmpty())
            }
        }
    }

    private class Fixture(
        playerCount: Int = 2,
        val activeIndex: Int = 0,
        val targetIndex: Int = 1,
        val targetSuit: CardSuit = CardSuit.HEARTS,
        sourceCount: Int = 2,
        existingDiscard: Boolean = false
    ) {
        val root = RootService()
        val game = FacultyGame(List(playerCount) { index -> Faculty("Player ${index + 1}").apply {
            actionPoints = 2
            handCards += ResearchCard(CardValue.KING, CardSuit.CLUBS)
            CardSuit.entries.forEach { researchActivity.getValue(it).push(ResearchCard(CardValue.ACE, it)) }
        } }).apply {
            facultyAtTurn = activeIndex
            val source = faculties[targetIndex].researchActivity.getValue(targetSuit)
            source.clear()
            repeat(sourceCount) { source.push(ResearchCard(CardValue.entries[it + 2], targetSuit)) }
            centralLiterature += ResearchCard(CardValue.TEN, CardSuit.DIAMONDS)
            repeat(3) { drawStack.push(ResearchCard(CardValue.QUEEN, CardSuit.HEARTS)) }
            if (existingDiscard) discardStack.push(ResearchCard(CardValue.TWO, CardSuit.SPADES))
        }
        val active = game.faculties[activeIndex]
        val scene = FacultyGameScene().apply { onEndTurn = root.gameService::endTurn }
        val controller = GameSceneController(root, scene)
        var refreshes = 0

        init {
            root.currentGame = game
            controller.refreshAfterAction()
            scene.warmUpDrawAnimation()
            scene.preparedDrawWarmup?.let(::finish)
            root.addRefreshable(object : Refreshable {
                override fun refreshAfterAction() { refreshes++ }
            })
        }

        fun button(): Button = actionButton(scene)
        fun targetPosition(): Pair<Double, Double> = pilePosition(game.faculties.size, targetIndex, targetSuit)
        fun targetButton(): Button = researchButton(scene, targetPosition())
        fun targetPile() = game.faculties[targetIndex].researchActivity.getValue(targetSuit)
        fun spritePool(): List<ComponentView> = (scene.components.first() as Pane<*>).components.toList()
        fun play() {
            click(button())
            click(targetButton())
        }
    }

    private data class Source(
        val players: Int, val active: Int, val target: Int, val suit: CardSuit, val x: Double, val y: Double
    )

    private data class Snapshot(
        val hands: List<List<ResearchCard>>,
        val points: List<Int>,
        val research: List<Map<CardSuit, List<ResearchCard>>>,
        val publications: List<List<List<ResearchCard>>>,
        val literature: List<ResearchCard>,
        val deck: List<ResearchCard>,
        val discard: List<ResearchCard>,
        val turn: Int,
        val endgame: Int,
        val log: List<String>
    )

    private companion object {
        fun click(button: Button) {
            requireNotNull(button.onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
        }

        fun finish(animation: SequentialAnimation) {
            requireNotNull(animation.onFinished).invoke(AnimationFinishedEvent())
        }

        fun movements(animation: Animation): List<MovementAnimation<*>> = when (animation) {
            is MovementAnimation<*> -> listOf(animation)
            is SequentialAnimation -> animation.animations.flatMap(::movements)
            is ParallelAnimation -> animation.animations.flatMap(::movements)
            else -> emptyList()
        }

        fun actionButton(scene: FacultyGameScene): Button {
            val label = scene.components.filterIsInstance<Label>().single {
                it.text == GameAction.STOP_COMPETITION.caption
            }
            val x = label.posX + label.width / 2
            val y = label.posY + label.height / 2
            return scene.components.filterIsInstance<Button>().single { button ->
                x in button.posX..button.posX + button.width && y in button.posY..button.posY + button.height
            }
        }

        fun researchButton(scene: FacultyGameScene, position: Pair<Double, Double>): Button = scene.components
            .filterIsInstance<Button>().single {
                it.posX == position.first + 2 && it.posY == position.second + 2 && it.width == 60.0 && it.height == 68.0
            }

        fun pilePosition(players: Int, player: Int, suit: CardSuit): Pair<Double, Double> {
            val seat = when (players) { 2 -> listOf(0, 2); 3 -> listOf(0, 1, 3); else -> listOf(0, 1, 2, 3) }[player]
            val index = listOf(CardSuit.SPADES, CardSuit.HEARTS, CardSuit.DIAMONDS, CardSuit.CLUBS).indexOf(suit)
            return when (seat) {
                0 -> (410.0 + index * 77) to 600.0
                1 -> 163.0 to (222.0 + index * 77)
                2 -> (412.0 + index * 77) to 143.0
                else -> 950.0 to (534.0 - index * 77)
            }
        }

        fun pileTop(scene: FacultyGameScene, position: Pair<Double, Double>): Label =
            labelAt(scene, position.first + 2, position.second + 24)

        fun pileCount(scene: FacultyGameScene, position: Pair<Double, Double>): Label = scene.components
            .filterIsInstance<Label>().single { it.posX == position.first + 1 && it.width == 62.0 &&
                it.posY in position.second + 28..position.second + 48 }

        fun labelAt(scene: FacultyGameScene, x: Double, y: Double): Label = scene.components
            .filterIsInstance<Label>().single { it.posX == x && it.posY == y }

        fun discardFace(scene: FacultyGameScene): Label = labelAt(scene, 771.0, 459.0)
        fun nextButton(scene: FacultyGameScene): Button = scene.components.filterIsInstance<Button>()
            .single { it.text == "Weiter" }
        fun imagePath(view: ComponentView): String? = (view.visual as? ImageVisual)?.path
        fun imagePath(card: ResearchCard): String =
            "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"

        fun assertSameWidgets(expected: List<ComponentView>, actual: List<ComponentView>) {
            assertEquals(expected.size, actual.size)
            expected.indices.forEach { assertSame(expected[it], actual[it]) }
        }

        fun allCards(game: FacultyGame): List<ResearchCard> = game.faculties.flatMap { faculty ->
            faculty.handCards + faculty.researchActivity.values.flatMap { it.peekAll() } +
                faculty.publications.flatten()
        } + game.centralLiterature + game.drawStack.peekAll() + game.discardStack.peekAll()

        fun snapshot(fixture: Fixture) = Snapshot(
            hands = fixture.game.faculties.map { it.handCards.toList() },
            points = fixture.game.faculties.map { it.actionPoints },
            research = fixture.game.faculties.map { faculty ->
                CardSuit.entries.associateWith { faculty.researchActivity.getValue(it).peekAll() }
            },
            publications = fixture.game.faculties.map { faculty -> faculty.publications.map { it.toList() } },
            literature = fixture.game.centralLiterature.toList(),
            deck = fixture.game.drawStack.peekAll(),
            discard = fixture.game.discardStack.peekAll(),
            turn = fixture.game.facultyAtTurn,
            endgame = fixture.game.endgameTurnsLeft,
            log = fixture.game.log.toList()
        )
    }
}
