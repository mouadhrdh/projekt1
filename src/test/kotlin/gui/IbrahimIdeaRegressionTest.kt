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
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import service.Refreshable
import service.RootService
import tools.aqua.bgw.animation.MovementAnimation
import tools.aqua.bgw.animation.ParallelAnimation
import tools.aqua.bgw.animation.SequentialAnimation
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.gamecomponentviews.CardView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ImageVisual

/** Checks publication mapping, real idea actions and the native draw presentation. */
class IbrahimIdeaRegressionTest {

    /** Publication groups stay in the model while the table receives all card faces. */
    @Test
    fun groupedPublicationsMapInOrderWithoutChangingEntities() {
        val fixture = fixture()
        val first = card(CardValue.TWO, CardSuit.SPADES)
        val second = card(CardValue.THREE, CardSuit.SPADES)
        val third = card(CardValue.FOUR, CardSuit.HEARTS)
        val firstGroup = mutableListOf(first, second)
        val secondGroup = mutableListOf(third)
        fixture.active.publications.add(firstGroup)
        fixture.active.publications.add(secondGroup)
        val before = snapshot(fixture.game)

        val table = GameTableStateMapper.from(fixture.game)

        assertEquals(
            listOf(listOf(face(first), face(second)), listOf(face(third))),
            table.players[0].publications
        )
        assertEquals(2, table.players[0].publications.size)
        assertEquals(listOf(face(third)), table.players[0].publications.last())
        assertEquals(listOf(listOf(first, second), listOf(third)), fixture.active.publications)
        assertSame(firstGroup, fixture.active.publications[0])
        assertSame(secondGroup, fixture.active.publications[1])
        assertEquals(before, snapshot(fixture.game))
    }

    /** Later entity changes must not change a snapshot already handed to the scene. */
    @Test
    fun publicationFacesAreDetachedFromMutableGroups() {
        val fixture = fixture()
        val first = card(CardValue.TWO, CardSuit.SPADES)
        val second = card(CardValue.THREE, CardSuit.SPADES)
        val group = mutableListOf(first, second)
        fixture.active.publications.add(group)

        val table = GameTableStateMapper.from(fixture.game)
        group.clear()
        fixture.active.publications.clear()

        assertEquals(
            listOf(listOf(face(first), face(second))),
            table.players[0].publications
        )
    }

    /** Empty publications retain their empty-pile display contract. */
    @Test
    fun noPublicationsMapToAnEmptyCardList() {
        val fixture = fixture()
        val table = GameTableStateMapper.from(fixture.game)
        assertTrue(table.players.all { it.publications.isEmpty() })
    }

    /** The current player receives the top card and one refresh sees the completed update. */
    @Test
    fun gainingAnIdeaUpdatesTheActivePlayerAndRefreshesTheTableOnce() {
        val fixture = fixture(actionPoints = 1, handCount = 5, activeIndex = 1)
        val drawnCard = requireNotNull(fixture.game.drawStack.peekOrNull())
        val oldDeckSize = fixture.game.drawStack.size
        val otherHand = fixture.game.faculties[0].handCards.toList()
        val rendered = mutableListOf<GameTableState>()
        fixture.root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() {
                rendered += GameTableStateMapper.from(fixture.game, availableActions(fixture.game))
            }
        })
        assertTrue(GameAction.GAIN_IDEA in availableActions(fixture.game))

        fixture.root.playerActionService.gainNewIdea()

        assertEquals(6, fixture.active.handCards.size)
        assertSame(drawnCard, fixture.active.handCards.last())
        assertEquals(oldDeckSize - 1, fixture.game.drawStack.size)
        assertEquals(0, fixture.active.actionPoints)
        assertEquals(otherHand, fixture.game.faculties[0].handCards)
        assertEquals(1, fixture.game.facultyAtTurn)
        assertEquals(1, rendered.size)
        val table = rendered.single()
        assertEquals(1, table.currentPlayerIndex)
        assertEquals(6, table.handCards.size)
        assertEquals(face(drawnCard), table.handCards.last())
        assertEquals(oldDeckSize - 1, table.drawCount)
        assertEquals(0, table.actionPoints)
        assertFalse(GameAction.GAIN_IDEA in table.availableActions)
    }

    /** The service commits once; the completed animation reveals that accepted state. */
    @Test
    fun clickingTheActualIdeaButtonUpdatesTheHandAndActionPoints() {
        val fixture = fixture(actionPoints = 1, handCount = 5, drawCount = 2)
        val scene = FacultyGameScene()
        val controller = GameSceneController(fixture.root, scene)
        controller.refreshAfterAction()
        var refreshCount = 0
        fixture.root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() { refreshCount++ }
        })
        val drawnCard = requireNotNull(fixture.game.drawStack.peekOrNull())
        val button = gainIdeaButton(scene)
        assertFalse(button.isDisabled)

        click(button)

        assertEquals(6, fixture.active.handCards.size)
        assertSame(drawnCard, fixture.active.handCards.last())
        assertEquals(0, fixture.active.actionPoints)
        assertEquals(1, fixture.game.drawStack.size)
        assertEquals(1, refreshCount)
        val committed = snapshot(fixture.game)
        val animation = requireNotNull(scene.preparedDrawAnimation)
        assertTrue(gainIdeaButton(scene).isDisabled)
        assertTrue(scene.components.filterIsInstance<Label>().any {
            it.text == "Handkarten von Ada (5/6)"
        })

        finish(animation)

        assertEquals(committed, snapshot(fixture.game))
        assertEquals(1, refreshCount)
        assertNull(scene.preparedDrawAnimation)
        val labels = scene.components.filterIsInstance<Label>()
        assertTrue(labels.any { it.text == "Aktionspunkte: 0 / 2" })
        assertTrue(labels.any { it.text == "Handkarten von Ada (6/6)" })
        assertTrue(labels.any { it.posX == 635.0 && it.posY == 563.0 && it.text == "1 Karten" })
        assertTrue(gainIdeaButton(scene).isDisabled)
    }

    /** The stable turn button becomes usable after the final AP draw settles. */
    @Test
    fun drawingWithTheLastActionPointMakesWeiterAvailableAfterTheAnimation() {
        val fixture = fixture(actionPoints = 1, handCount = 2, drawCount = 3)
        val scene = FacultyGameScene()
        var turns = 0
        scene.onEndTurn = { turns++ }
        GameSceneController(fixture.root, scene).refreshAfterAction()
        val next = scene.components.filterIsInstance<Button>().single { it.text == "Weiter" }
        assertFalse(next.isVisible)
        assertTrue(next.isDisabled)
        click(next)
        assertEquals(0, turns)

        click(gainIdeaButton(scene))
        val animation = requireNotNull(scene.preparedDrawAnimation)
        assertFalse(next.isVisible)
        assertTrue(next.isDisabled)
        finish(animation)

        assertTrue(next.isVisible)
        assertFalse(next.isDisabled)
        click(next)
        assertEquals(1, turns)
    }

    /** Rapid clicks cannot spend a second AP until the first card has arrived. */
    @Test
    fun repeatedClicksDuringFlightDoNotDrawAnotherCard() {
        val fixture = fixture(actionPoints = 2, handCount = 4, drawCount = 4)
        val scene = FacultyGameScene()
        GameSceneController(fixture.root, scene).refreshAfterAction()
        var refreshCount = 0
        fixture.root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() { refreshCount++ }
        })
        val firstButton = gainIdeaButton(scene)

        click(firstButton)
        val firstAnimation = requireNotNull(scene.preparedDrawAnimation)
        val firstCommit = snapshot(fixture.game)
        repeat(3) {
            click(firstButton)
            click(gainIdeaButton(scene))
        }

        assertEquals(firstCommit, snapshot(fixture.game))
        assertEquals(5, fixture.active.handCards.size)
        assertEquals(1, fixture.active.actionPoints)
        assertEquals(1, refreshCount)
        finish(firstAnimation)
        assertFalse(gainIdeaButton(scene).isDisabled)

        click(gainIdeaButton(scene))
        val secondAnimation = requireNotNull(scene.preparedDrawAnimation)
        val secondCommit = snapshot(fixture.game)
        finish(firstAnimation)

        assertSame(secondAnimation, scene.preparedDrawAnimation)
        assertEquals(secondCommit, snapshot(fixture.game))
        finish(secondAnimation)
        finish(secondAnimation)
        assertEquals(secondCommit, snapshot(fixture.game))
        assertEquals(6, fixture.active.handCards.size)
        assertEquals(0, fixture.active.actionPoints)
        assertEquals(2, fixture.game.drawStack.size)
        assertEquals(2, refreshCount)
        assertTrue(gainIdeaButton(scene).isDisabled)
        assertNull(scene.preparedDrawAnimation)
    }

    /** Every connected input remains disabled while an accepted draw is presented. */
    @Test
    fun drawingLocksTargetsPublicationsAndTurnCompletion() {
        val fixture = fixture(actionPoints = 2, handCount = 2, drawCount = 3)
        val scene = FacultyGameScene()
        GameSceneController(fixture.root, scene)
        var targets = 0
        var publications = 0
        var turns = 0
        scene.onTargetSelected = { _, _ -> targets++ }
        scene.onPublicationsRequested = { _, _ -> publications++ }
        scene.onEndTurn = { turns++ }
        scene.render(withAllControls(GameTableStateMapper.from(fixture.game)))
        assertTrue(scene.components.filterIsInstance<Button>().any { !it.isDisabled })

        click(gainIdeaButton(scene))
        val animation = requireNotNull(scene.preparedDrawAnimation)
        val committed = snapshot(fixture.game)

        assertTrue(scene.components.filterIsInstance<Button>().all { it.isDisabled })
        assertTrue(handCards(scene).all { it.isDisabled })
        handCards(scene).forEach { view ->
            view.onCardClicked?.invoke(view.card)
        }
        click(scene.components.filterIsInstance<Button>().single { it.text == "Weiter" })
        assertEquals(0, targets)
        assertEquals(0, publications)
        assertEquals(0, turns)
        assertEquals(committed, snapshot(fixture.game))

        finish(animation)
        assertFalse(gainIdeaButton(scene).isDisabled)
        assertEquals(committed, snapshot(fixture.game))
    }

    /** A later player's snapshot must never be overwritten by an old draw callback. */
    @Test
    fun aNewTurnCancelsTheDrawWithoutRevealingThePreviousHandAgain() {
        val fixture = fixture(actionPoints = 2, handCount = 2, drawCount = 3)
        fixture.game.faculties[1].handCards += card(CardValue.QUEEN, CardSuit.HEARTS)
        val scene = FacultyGameScene()
        val controller = GameSceneController(fixture.root, scene)
        controller.refreshAfterAction()
        click(gainIdeaButton(scene))
        val oldAnimation = requireNotNull(scene.preparedDrawAnimation)

        fixture.game.facultyAtTurn = 1
        controller.refreshAfterAction()
        val changedTurn = snapshot(fixture.game)
        assertNull(scene.preparedDrawAnimation)

        finish(oldAnimation)

        assertEquals(changedTurn, snapshot(fixture.game))
        assertTrue(scene.components.filterIsInstance<Label>().any {
            it.text == "Handkarten von Ben (1/6)"
        })
        assertFalse(scene.components.filterIsInstance<Label>().any {
            it.text.startsWith("Handkarten von Ada")
        })
        assertEquals(
            listOf(CardFaceState(CardSuit.HEARTS, CardValue.QUEEN)),
            handCards(scene).map { it.card }
        )
    }

    /** Stale enabled UI cannot create an animation when the actual service rejects it. */
    @Test
    fun aRejectedServiceCallDoesNotAnimateOrConsumeCards() {
        val fixture = fixture(actionPoints = 2, handCount = 2, drawCount = 2)
        val scene = FacultyGameScene()
        val controller = GameSceneController(fixture.root, scene)
        controller.refreshAfterAction()
        fixture.active.actionPoints = 0
        val before = snapshot(fixture.game)

        click(gainIdeaButton(scene))
        assertTrue(scene.components.filterIsInstance<Label>().any {
            it.text == "Not enough action points."
        })

        assertNull(scene.preparedDrawAnimation)
        assertEquals(before, snapshot(fixture.game))
        fixture.active.actionPoints = 2
        controller.refreshAfterAction()
        assertFalse(gainIdeaButton(scene).isDisabled)
    }

    /** External redraws and no-op refreshes do not fabricate a button-requested draw. */
    @Test
    fun unrelatedAndUnchangedRefreshesRemainImmediate() {
        val fixture = fixture(actionPoints = 2, handCount = 2, drawCount = 3)
        val scene = FacultyGameScene()
        val controller = GameSceneController(fixture.root, scene)
        controller.refreshAfterAction()
        val before = snapshot(fixture.game)
        scene.onGainIdea = { controller.refreshAfterAction() }

        click(gainIdeaButton(scene))

        assertNull(scene.preparedDrawAnimation)
        assertEquals(before, snapshot(fixture.game))
        assertFalse(gainIdeaButton(scene).isDisabled)

        fixture.root.playerActionService.gainNewIdea()

        assertNull(scene.preparedDrawAnimation)
        assertTrue(scene.components.filterIsInstance<Label>().any {
            it.text == "Handkarten von Ada (3/6)"
        })
    }

    /** Only leaf sprites move; the same real hand cards remain mounted for arrival and selection. */
    @Test
    fun theDrawTravelsFaceUpQuicklyWithoutReplacingTheTable() {
        val fixture = fixture(actionPoints = 2, handCount = 4, drawCount = 4)
        val scene = FacultyGameScene()
        GameSceneController(fixture.root, scene).refreshAfterAction()
        val originalRoots = scene.components.toList()
        val originalNodes = componentTree(scene.components)
        val originalCards = handCards(scene).toList()
        val handPane = handPane(scene)
        val originalHandPosition = handPane.posX to handPane.posY

        click(gainIdeaButton(scene))

        val animation = requireNotNull(scene.preparedDrawAnimation)
        val layer = scene.components.first() as Pane<*>
        val drawnMovement = assertDrawMovements(animation, layer)
        val arrived = handCards(scene).last()
        assertEquals(face(fixture.active.handCards.last()), arrived.card)
        assertTrue(handCards(scene).all { it.opacity == 0.0 })
        assertEquals(originalHandPosition, handPane.posX to handPane.posY)
        assertSameRoots(originalRoots, scene)
        assertTrue(originalNodes.all { it in componentTree(scene.components) })
        assertTrue(originalCards.all { it in handCards(scene) })
        assertTrue(componentTree(scene.components).none { it is CardView })
        assertCoverHidesDrawnCard(scene, layer, drawnMovement, arrived)
        val committed = snapshot(fixture.game)

        finish(animation)

        assertEquals(committed, snapshot(fixture.game))
        assertSameRoots(originalRoots, scene)
        assertTrue(originalNodes.all { it in componentTree(scene.components) })
        assertSame(arrived, handCards(scene).last())
        assertTrue(handCards(scene).all { it.opacity == 1.0 })
        assertEquals(0.0, layer.opacity)
        assertEquals(originalHandPosition, handPane.posX to handPane.posY)
        assertEquals(
            listOf(416.0, 490.0, 564.0, 638.0, 712.0),
            handCards(scene).map { handPane.posX + it.posX }
        )
        assertEquals(face(fixture.active.handCards.last()), handCards(scene).last().card)
    }

    /** Checks the native travel animation and returns the movement of the newly drawn card. */
    private fun assertDrawMovements(
        animation: SequentialAnimation,
        layer: Pane<*>
    ): MovementAnimation<*> {
        assertEquals(1, animation.animations.size)
        val travel = animation.animations.single() as ParallelAnimation
        val movements = travel.animations.map { it as MovementAnimation<*> }
        assertEquals(5, movements.size)
        val drawnMovement = movements.single { it.fromX == 658.0 && it.fromY == 459.0 }
        movements.forEach { movement ->
            assertTrue(movement.componentView is Label)
            assertSame(layer, movement.componentView.parent)
            assertTrue(movement.componentView in layer.components)
            // Persisting the leaf prevents a return to the deck during cleanup.
            assertTrue(movement.persist)
        }
        val artwork = (drawnMovement.componentView as Label).visual as ImageVisual
        assertEquals("images/card-faces/clubs-three.svg", artwork.path)
        assertTrue(movements.all { it.duration in 1..300 })
        assertEquals(travel.duration, animation.duration)
        assertEquals(712.0, drawnMovement.toX)
        assertEquals(797.0, drawnMovement.toY)
        val previousCards = movements.filter { it !== drawnMovement }
        assertEquals(listOf(416.0, 490.0, 564.0, 638.0), previousCards.map { it.toX })
        previousCards.forEach { movement ->
            assertEquals(movement.fromX - 37.0, movement.toX)
            assertEquals(797.0, movement.fromY)
            assertEquals(797.0, movement.toY)
        }
        return drawnMovement
    }

    /** Checks that the deck cover sits above the flying layer and hides the drawn card's origin. */
    private fun assertCoverHidesDrawnCard(
        scene: FacultyGameScene,
        layer: Pane<*>,
        drawnMovement: MovementAnimation<*>,
        arrived: GameCardView
    ) {
        val cover = scene.components.filterIsInstance<Label>().single {
            (it.visual as? ImageVisual)?.path == "images/card-back.png"
        }
        assertTrue(cover.zIndex > layer.zIndex)
        assertTrue(cover.posX <= drawnMovement.fromX)
        assertTrue(cover.posY <= drawnMovement.fromY)
        assertTrue(cover.posX + cover.width >= drawnMovement.fromX + arrived.width)
        assertTrue(cover.posY + cover.height >= drawnMovement.fromY + arrived.height)
    }

    /** Successive draws retain every mounted table and hand component across both arrivals. */
    @Test
    fun twoDrawsRetainEveryExistingComponentAndTheArrivingCards() {
        val fixture = fixture(actionPoints = 2, handCount = 4, drawCount = 3)
        val scene = FacultyGameScene()
        GameSceneController(fixture.root, scene).refreshAfterAction()
        val originalRoots = scene.components.toList()
        var existingNodes = componentTree(scene.components)
        var existingHand = handCards(scene).toList()

        repeat(2) {
            click(gainIdeaButton(scene))
            val animation = requireNotNull(scene.preparedDrawAnimation)
            val arrival = handCards(scene).last()
            assertTrue(existingNodes.all { node -> node in componentTree(scene.components) })
            assertTrue(existingHand.all { cardView -> cardView in handCards(scene) })
            assertSameRoots(originalRoots, scene)
            val mountedDuringFlight = componentTree(scene.components)

            finish(animation)

            assertSameRoots(originalRoots, scene)
            assertEquals(mountedDuringFlight, componentTree(scene.components))
            assertSame(arrival, handCards(scene).last())
            assertEquals(fixture.active.handCards.map(::face), handCards(scene).map { cardView -> cardView.card })
            existingNodes = componentTree(scene.components)
            existingHand = handCards(scene).toList()
        }
        assertEquals(6, handCards(scene).size)
        assertEquals(1, fixture.game.drawStack.size)
        assertTrue(gainIdeaButton(scene).isDisabled)
    }

    /** A newly arrived card lifts and settles at the hand, never at its old deck position. */
    @Test
    fun selectingAnArrivedCardUsesItsHandRestingPosition() {
        val fixture = fixture(actionPoints = 2, handCount = 4, drawCount = 3)
        val scene = FacultyGameScene()
        var requested: Pair<GameAction, GameTarget>? = null
        scene.onGainIdea = { fixture.root.playerActionService.gainNewIdea() }
        scene.onTargetSelected = { action, target -> requested = action to target }
        fixture.root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() {
                scene.render(withAllControls(GameTableStateMapper.from(fixture.game)))
            }
        })
        scene.render(withAllControls(GameTableStateMapper.from(fixture.game)))

        click(gainIdeaButton(scene))
        finish(requireNotNull(scene.preparedDrawAnimation))
        val arrived = handCards(scene).last()
        val committed = snapshot(fixture.game)
        val hand = handPane(scene)
        assertEquals(797.0, hand.posY + arrived.posY)

        click(actionButton(scene, GameAction.ADVANCE_RESEARCH))
        requireNotNull(arrived.onCardClicked).invoke(arrived.card)

        assertEquals(GameAction.ADVANCE_RESEARCH to GameTarget.Hand(4), requested)
        assertTrue(arrived.isSelected)
        assertEquals(789.0, hand.posY + arrived.posY)
        scene.showActionError("Keine Änderung am Spielzustand.")
        assertFalse(arrived.isSelected)
        assertEquals(797.0, hand.posY + arrived.posY)
        assertSame(arrived, handCards(scene).last())
        assertEquals(committed, snapshot(fixture.game))
    }

    /** Invisible initialization must not act as a draw or allow a click through its lock. */
    @Test
    fun warmingUpNeverChangesTheGameAndCompletesOnlyOnce() {
        val fixture = fixture(actionPoints = 2, handCount = 4, drawCount = 3)
        val scene = FacultyGameScene()
        GameSceneController(fixture.root, scene).refreshAfterAction()
        val before = snapshot(fixture.game)
        var refreshes = 0
        fixture.root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() { refreshes++ }
        })

        scene.warmUpDrawAnimation()

        val warmup = requireNotNull(scene.preparedDrawWarmup)
        val movements = (warmup.animations.first() as ParallelAnimation).animations
            .map { it as MovementAnimation<*> }
        assertEquals(13, movements.size)
        movements.forEach { movement ->
            assertTrue(movement.componentView is Label)
            assertEquals(0.0, movement.componentView.opacity)
            assertEquals(movement.fromX, movement.toX)
            assertEquals(movement.fromY, movement.toY)
            assertEquals(1, movement.duration)
        }
        assertTrue(gainIdeaButton(scene).isDisabled)
        click(gainIdeaButton(scene))
        scene.warmUpDrawAnimation()
        assertSame(warmup, scene.preparedDrawWarmup)
        assertEquals(before, snapshot(fixture.game))
        assertEquals(0, refreshes)

        finish(warmup)

        assertNull(scene.preparedDrawWarmup)
        assertFalse(gainIdeaButton(scene).isDisabled)
        assertEquals(before, snapshot(fixture.game))
        val preparedNodes = componentTree(scene.components)
        finish(warmup)
        scene.warmUpDrawAnimation()
        assertNull(scene.preparedDrawWarmup)
        assertEquals(preparedNodes, componentTree(scene.components))
        assertFalse(gainIdeaButton(scene).isDisabled)
        assertEquals(before, snapshot(fixture.game))
        assertEquals(0, refreshes)
    }

    /** The first real draw reuses prepared native targets and replaces the reserved face correctly. */
    @Test
    fun theFirstDrawReusesItsInvisibleWarmupTargets() {
        val fixture = fixture(actionPoints = 2, handCount = 4, drawCount = 3)
        val scene = FacultyGameScene()
        GameSceneController(fixture.root, scene).refreshAfterAction()
        scene.warmUpDrawAnimation()
        val warmup = requireNotNull(scene.preparedDrawWarmup)
        val preparedTargets = (warmup.animations.first() as ParallelAnimation).animations
            .map { (it as MovementAnimation<*>).componentView }
        finish(warmup)
        val preparedNodes = componentTree(scene.components)

        click(gainIdeaButton(scene))

        val draw = requireNotNull(scene.preparedDrawAnimation)
        val movements = (draw.animations.single() as ParallelAnimation).animations
            .map { it as MovementAnimation<*> }
        assertTrue(movements.all { it.componentView in preparedTargets })
        assertTrue(preparedNodes.all { it in componentTree(scene.components) })
        val drawn = movements.single { it.fromY == 459.0 && it.fromX == 658.0 }
        val artwork = (drawn.componentView as Label).visual as ImageVisual
        assertEquals("images/card-faces/clubs-three.svg", artwork.path)
        assertEquals(5, fixture.active.handCards.size)
        assertEquals(1, fixture.active.actionPoints)
        assertEquals(2, fixture.game.drawStack.size)
        val committed = snapshot(fixture.game)

        finish(draw)

        assertEquals(committed, snapshot(fixture.game))
        assertEquals(fixture.active.handCards.map(::face), handCards(scene).map { it.card })
        assertEquals(0.0, scene.components.first().opacity)
    }

    /** A delayed invisible initialization cannot overwrite or relock a newer player's table. */
    @Test
    fun aNewSnapshotCancelsStaleWarmupCompletion() {
        val fixture = fixture(actionPoints = 2, handCount = 4, drawCount = 3)
        fixture.game.faculties[1].handCards += card(CardValue.QUEEN, CardSuit.HEARTS)
        val scene = FacultyGameScene()
        val controller = GameSceneController(fixture.root, scene)
        controller.refreshAfterAction()
        scene.warmUpDrawAnimation()
        val warmup = requireNotNull(scene.preparedDrawWarmup)

        fixture.game.facultyAtTurn = 1
        controller.refreshAfterAction()
        val freshNodes = componentTree(scene.components)
        val before = snapshot(fixture.game)
        assertNull(scene.preparedDrawWarmup)
        assertFalse(gainIdeaButton(scene).isDisabled)

        finish(warmup)

        assertEquals(freshNodes, componentTree(scene.components))
        assertEquals(before, snapshot(fixture.game))
        assertNull(scene.preparedDrawWarmup)
        assertFalse(gainIdeaButton(scene).isDisabled)
        assertTrue(scene.components.filterIsInstance<Label>().any { it.text == "Handkarten von Ben (1/6)" })
        assertEquals(listOf(CardFaceState(CardSuit.HEARTS, CardValue.QUEEN)), handCards(scene).map { it.card })
    }

    /** Deck-border removal and the final card cannot leave a mover or stale hand behind. */
    @Test
    fun shrinkingDecksFinishCleanlyAndTheLastCardDisablesDrawingWithAnApLeft() {
        for (drawCount in 1..3) {
            val fixture = fixture(actionPoints = 2, handCount = 1, drawCount = drawCount)
            val scene = FacultyGameScene()
            GameSceneController(fixture.root, scene).refreshAfterAction()

            click(gainIdeaButton(scene))
            val animation = requireNotNull(scene.preparedDrawAnimation)
            val committed = snapshot(fixture.game)
            assertEquals(drawCount - 1, fixture.game.drawStack.size)
            assertEquals(1, fixture.active.actionPoints)
            assertTrue(gainIdeaButton(scene).isDisabled)

            finish(animation)

            assertEquals(committed, snapshot(fixture.game))
            assertNull(scene.preparedDrawAnimation)
            assertEquals(0.0, scene.components.first().opacity)
            val hand = handCards(scene)
            assertEquals(fixture.active.handCards.map(::face), hand.map { it.card })
            assertTrue(hand.all { it.opacity == 1.0 })
            assertEquals(drawCount == 1, gainIdeaButton(scene).isDisabled)
            assertTrue(scene.components.filterIsInstance<Label>().any {
                it.posX == 635.0 && it.posY == 563.0 && it.text == "${drawCount - 1} Karten"
            })
        }
    }

    /** The service rejects a full hand before consuming AP or cards. */
    @Test
    fun fullHandIsRejectedWithoutChangingTheGame() {
        assertRejectedWithoutChanges(fixture(handCount = 6))
    }

    /** An unavailable AP must not consume the top card. */
    @Test
    fun noActionPointsAreRejectedWithoutChangingTheGame() {
        assertRejectedWithoutChanges(fixture(actionPoints = 0))
    }

    /** An empty deck must not consume an AP. */
    @Test
    fun emptyDrawPileIsRejectedWithoutChangingTheGame() {
        assertRejectedWithoutChanges(fixture(drawCount = 0))
    }

    /** No running game must fail without notifying a scene of an update. */
    @Test
    fun noRunningGameIsRejectedWithoutRefreshing() {
        val root = RootService()
        var refreshCount = 0
        root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() { refreshCount++ }
        })
        assertThrows(IllegalStateException::class.java) { root.playerActionService.gainNewIdea() }
        assertEquals(0, refreshCount)
    }

    /** Button availability follows each independently blocking condition. */
    @Test
    fun availableActionsFollowTheGainIdeaPreconditions() {
        val scenarios = listOf(
            fixture(actionPoints = 1, handCount = 5, drawCount = 1) to true,
            fixture(actionPoints = 0, handCount = 5, drawCount = 1) to false,
            fixture(actionPoints = 1, handCount = 6, drawCount = 1) to false,
            fixture(actionPoints = 1, handCount = 5, drawCount = 0) to false
        )
        scenarios.forEach { (fixture, permitted) ->
            assertEquals(permitted, GameAction.GAIN_IDEA in availableActions(fixture.game))
        }
    }

    /** The final card can be drawn, after which the action becomes unavailable. */
    @Test
    fun theLastDrawCardIsAllowedAndThenDisablesFurtherDrawing() {
        val fixture = fixture(actionPoints = 2, handCount = 1, drawCount = 1)

        fixture.root.playerActionService.gainNewIdea()

        assertEquals(2, fixture.active.handCards.size)
        assertEquals(1, fixture.active.actionPoints)
        assertEquals(0, fixture.game.drawStack.size)
        assertFalse(GameAction.GAIN_IDEA in availableActions(fixture.game))
        assertRejectedWithoutChanges(fixture)
    }

    private fun assertRejectedWithoutChanges(fixture: Fixture) {
        val before = snapshot(fixture.game)
        var refreshCount = 0
        fixture.root.addRefreshable(object : Refreshable {
            override fun refreshAfterAction() { refreshCount++ }
        })

        assertThrows(IllegalStateException::class.java) {
            fixture.root.playerActionService.gainNewIdea()
        }

        assertEquals(before, snapshot(fixture.game))
        assertEquals(0, refreshCount)
        assertFalse(GameAction.GAIN_IDEA in availableActions(fixture.game))
    }

    private fun fixture(
        actionPoints: Int = 2,
        handCount: Int = 2,
        drawCount: Int = 2,
        activeIndex: Int = 0
    ): Fixture {
        val faculties = listOf(Faculty("Ada"), Faculty("Ben"))
        faculties.forEach { it.actionPoints = 2 }
        val active = faculties[activeIndex]
        active.actionPoints = actionPoints
        repeat(handCount) { active.handCards += card(CardValue.TWO, CardSuit.SPADES) }
        val game = FacultyGame(faculties)
        game.facultyAtTurn = activeIndex
        repeat(drawCount) { game.drawStack.push(card(CardValue.THREE, CardSuit.CLUBS)) }
        val root = RootService().apply { currentGame = game }
        return Fixture(root, game, active)
    }

    private fun card(value: CardValue, suit: CardSuit) = ResearchCard(value, suit)

    private fun click(button: Button) {
        requireNotNull(button.onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
    }

    private fun finish(animation: SequentialAnimation) {
        requireNotNull(animation.onFinished).invoke(AnimationFinishedEvent())
    }

    /** The fixed hand pane groups the retained card views, separate from literature. */
    private fun handPane(scene: FacultyGameScene): Pane<*> =
        scene.components.filterIsInstance<Pane<*>>().single { it.posY == 794.0 }

    private fun handCards(scene: FacultyGameScene): List<GameCardView> =
        handPane(scene).components.filterIsInstance<GameCardView>()

    private fun componentTree(components: List<ComponentView>): List<ComponentView> =
        components.flatMap { component ->
            listOf(component) + if (component is Pane<*>) componentTree(component.components) else emptyList()
        }

    private fun assertSameRoots(expected: List<ComponentView>, scene: FacultyGameScene) {
        assertEquals(expected.size, scene.components.size)
        expected.forEachIndexed { index, component -> assertSame(component, scene.components[index]) }
    }

    private fun withAllControls(state: GameTableState) = GameTableState(
        players = state.players,
        currentPlayerIndex = state.currentPlayerIndex,
        handCards = state.handCards,
        literature = state.literature,
        drawCount = state.drawCount,
        discardCount = state.discardCount,
        discardTop = state.discardTop,
        actionPoints = state.actionPoints,
        lastRound = state.lastRound,
        availableActions = GameAction.entries.toSet(),
        canEndTurn = true
    )

    private fun gainIdeaButton(scene: FacultyGameScene): Button = actionButton(scene, GameAction.GAIN_IDEA)

    private fun actionButton(scene: FacultyGameScene, action: GameAction): Button {
        val caption = scene.components.filterIsInstance<Label>()
            .single { it.text == action.caption }
        val centerX = caption.posX + caption.width / 2
        val centerY = caption.posY + caption.height / 2
        return scene.components.filterIsInstance<Button>().single { button ->
            centerX > button.posX && centerX < button.posX + button.width &&
                centerY > button.posY && centerY < button.posY + button.height
        }
    }

    private fun face(card: ResearchCard) = CardFaceState(card.suit, card.value)

    private fun snapshot(game: FacultyGame) = Snapshot(
        hands = game.faculties.map { it.handCards.toList() },
        actionPoints = game.faculties.map { it.actionPoints },
        publications = game.faculties.map { faculty -> faculty.publications.map { it.toList() } },
        drawCards = game.drawStack.peekAll().toList(),
        discardCards = game.discardStack.peekAll().toList(),
        facultyAtTurn = game.facultyAtTurn,
        endgameTurnsLeft = game.endgameTurnsLeft,
        log = game.log.toList()
    )

    private data class Fixture(val root: RootService, val game: FacultyGame, val active: Faculty)

    private data class Snapshot(
        val hands: List<List<ResearchCard>>,
        val actionPoints: List<Int>,
        val publications: List<List<List<ResearchCard>>>,
        val drawCards: List<ResearchCard>,
        val discardCards: List<ResearchCard>,
        val facultyAtTurn: Int,
        val endgameTurnsLeft: Int,
        val log: List<String>
    )
}
