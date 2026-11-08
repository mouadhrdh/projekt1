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
import tools.aqua.bgw.animation.DelayAnimation
import tools.aqua.bgw.animation.MovementAnimation
import tools.aqua.bgw.animation.ParallelAnimation
import tools.aqua.bgw.animation.SequentialAnimation
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.Scene
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.CompoundVisual
import tools.aqua.bgw.visual.ImageVisual

/** Verifies publication groups, scoring and native flights through the real GUI controls. */
class PublicationAnimationTest {

    /** The full group, AP, score and log commit once before the retained widgets animate. */
    @Test
    fun anAcceptedPublicationCommitsOnceAndKeepsTheTableAndSpritePool() {
        val fixture = Fixture()
        val before = snapshot(fixture)
        val group = fixture.sourcePile().peekAll().reversed()
        val roots = fixture.scene.components.toList()
        val pool = fixture.spritePool()
        val inventory = allCards(fixture.game)
        val sourceButton = fixture.sourceButton()
        val publicationButton = fixture.publicationButton()
        val context = PublicationContext(group, roots, pool, publicationButton)

        fixture.play()

        val animation = requireNotNull(fixture.scene.preparedPublicationAnimation)
        val committed = assertPublicationCommitted(
            fixture,
            before,
            context,
            sourceButton,
            animation
        )

        assertRepeatedClicksDoNotCommitAgain(
            fixture,
            animation,
            committed,
            sourceButton,
            publicationButton
        )

        finishPublicationAnimation(
            fixture,
            animation,
            committed,
            context,
            inventory
        )
    }

    /** Cards and retained publication widgets shared by the commit and completion checks. */
    private data class PublicationContext(
        val group: List<ResearchCard>,
        val roots: List<ComponentView>,
        val pool: List<ComponentView>,
        val publicationButton: Button
    )

    /**
     * Verifies that an accepted publication commits all game changes exactly once.
     *
     * Checks the action points, score, research piles, publications and log entry.
     * Also verifies that the existing table widgets and sprite pool are retained
     * while the publication animation is prepared.
     */
    private fun assertPublicationCommitted(
        fixture: Fixture,
        before: Snapshot,
        context: PublicationContext,
        sourceButton: Button,
        animation: SequentialAnimation
    ): Snapshot {
        val expectedResearch = before.research.mapIndexed { index, piles ->
            if (index == fixture.activeIndex) {
                piles + (fixture.suit to emptyList())
            } else {
                piles
            }
        }

        val expectedGroups = before.publications.mapIndexed { index, groups ->
            if (index == fixture.activeIndex) {
                groups + listOf(context.group)
            } else {
                groups
            }
        }

        assertEquals(
            before.copy(
                points = before.points.mapIndexed { index, points ->
                    if (index == fixture.activeIndex) points - 2 else points
                },
                scores = before.scores.mapIndexed { index, score ->
                    if (index == fixture.activeIndex) score + 6 else score
                },
                research = expectedResearch,
                publications = expectedGroups,
                log = before.log + "${fixture.active.name}: Forschung publizieren"
            ),
            snapshot(fixture)
        )

        assertEquals(1, fixture.refreshes)
        assertSameWidgets(context.roots, fixture.scene.components)
        assertSameWidgets(context.pool, fixture.spritePool())
        assertTrue(sourceButton.isDisabled)
        assertTrue(context.publicationButton.isDisabled)
        assertTrue(fixture.button().isDisabled)
        assertTrue(nextButton(fixture.scene).isDisabled)

        val flights = movements(animation)
        assertEquals(context.group.map(::imagePath), flights.map { imagePath(it.componentView) })
        assertTrue(
            flights.all {
                it.componentView is Label &&
                        it.componentView in context.pool &&
                        it.persist
            }
        )

        return snapshot(fixture)
    }

    /**
     * Verifies that repeated clicks during a prepared publication animation
     * do not trigger another publication or modify the committed game state.
     *
     * Also checks that no publication view is opened before the animation finishes.
     */
    private fun assertRepeatedClicksDoNotCommitAgain(
        fixture: Fixture,
        animation: SequentialAnimation,
        committed: Snapshot,
        sourceButton: Button,
        publicationButton: Button
    ) {
        click(sourceButton)
        click(fixture.button())
        click(publicationButton)

        assertSame(animation, fixture.scene.preparedPublicationAnimation)
        assertEquals(committed, snapshot(fixture))
        assertTrue(fixture.openedPublications.isEmpty())
    }

    /**
     * Completes the publication animation and verifies that the committed game
     * state remains unchanged.
     *
     * Checks that the table widgets and sprite pool are retained, all cards remain
     * in the game and the publication view can be opened after the animation.
     */
    private fun finishPublicationAnimation(
        fixture: Fixture,
        animation: SequentialAnimation,
        committed: Snapshot,
        context: PublicationContext,
        inventory: List<ResearchCard>
    ) {
        finish(animation)
        finish(animation)

        assertNull(fixture.scene.preparedPublicationAnimation)
        assertEquals(committed, snapshot(fixture))
        assertEquals(1, fixture.refreshes)
        assertSameWidgets(context.roots, fixture.scene.components)
        assertSameWidgets(context.pool, fixture.spritePool())
        assertEquals(inventory.size, allCards(fixture.game).size)
        assertEquals(inventory.toSet(), allCards(fixture.game).toSet())
        assertEquals(0.0, (fixture.scene.components.first() as Pane<*>).opacity)
        assertFalse(nextButton(fixture.scene).isDisabled)

        click(context.publicationButton)

        assertEquals(
            listOf(fixture.activeIndex to listOf(context.group.map(::face))),
            fixture.openedPublications
        )

        fixture.scene.onPublicationsRequested = null
        fixture.scene.showActionError("Test der Publikationsansicht")
        assertTrue(context.publicationButton.isDisabled)
        assertEquals(committed, snapshot(fixture))
    }
    /** The source stays readable until the native client is ready, and readiness cannot replay a settled flight. */
    @Test
    fun publicationReadinessKeepsTheSourceVisibleAndStartsTheHiddenFanOnlyOnce() {
        val fixture = Fixture()
        val source = fixture.sourcePosition()
        val sourceTop = pileTop(fixture.scene, source)
        val sourceCount = pileCount(fixture.scene, source)
        val oldTop = sourceTop.text
        val oldCount = sourceCount.text
        val roots = fixture.scene.components.toList()
        val pool = fixture.spritePool()
        val layer = fixture.scene.components.first() as Pane<*>
        val warmup = roots.filterIsInstance<Label>().single { label ->
            (label.visual as? CompoundVisual)?.children?.filterIsInstance<ImageVisual>()
                ?.count { it.path.startsWith("images/card-faces/") } == 52
        }
        val sounds = mutableListOf<SoundEffect>()
        fixture.scene.soundFeedback = { sounds += it }

        fixture.play()

        val timeline = requireNotNull(fixture.scene.preparedPublicationAnimation)
        val ready = publicationReadiness(fixture.scene)
        val committed = snapshot(fixture)
        assertTrue(warmup.visual is ColorVisual)
        assertEquals(0.0, (warmup.visual as ColorVisual).transparency)
        assertEquals(32, ready.duration)
        assertEquals(0.0, layer.opacity)
        assertFalse(timeline.isRunning)
        assertEquals(oldTop, sourceTop.text)
        assertEquals(oldCount, sourceCount.text)
        assertTrue(fixture.sourceButton().isDisabled)
        assertTrue(nextButton(fixture.scene).isDisabled)

        finish(ready)
        assertEquals(1.0, layer.opacity)
        assertTrue(timeline.isRunning)
        assertEquals("", sourceTop.text)
        assertEquals("0 Karten", sourceCount.text)
        assertSame(timeline, fixture.scene.preparedPublicationAnimation)
        finish(ready)
        assertSame(timeline, fixture.scene.preparedPublicationAnimation)
        assertEquals(1.0, layer.opacity)
        assertEquals(committed, snapshot(fixture))
        assertSameWidgets(roots, fixture.scene.components)
        assertSameWidgets(pool, fixture.spritePool())

        finish(timeline)
        finish(ready)
        finish(ready)
        assertNull(fixture.scene.preparedPublicationAnimation)
        assertEquals(0.0, layer.opacity)
        assertEquals(committed, snapshot(fixture))
        assertSameWidgets(roots, fixture.scene.components)
        assertSameWidgets(pool, fixture.spritePool())
        assertEquals(1, fixture.refreshes)
        assertEquals(1, sounds.count { it == SoundEffect.CARD_MOVE })
    }

    /** BGW renders integer origins and integer movement deltas, which must meet the persisted integer endpoint. */
    @Test
    fun fractionalFanSizesHaveIdenticalNativeFlightAndPersistedEndpointsAtEverySeatAndSuit() {
        for (count in listOf(8, 10, 11, 12)) {
            for (active in 0..3) {
                for (suit in CardSuit.entries) {
                    verifyFractionalFanFlight(count, active, suit)
                }
            }
        }
    }

    /**
     * Verifies the publication animation and retained components for one fan size, seat and suit.
     */
    private fun verifyFractionalFanFlight(count: Int, active: Int, suit: CardSuit) {
        val fixture = Fixture(
            playerCount = 4,
            activeIndex = active,
            suit = suit,
            sourceCount = count,
        )
        val roots = fixture.scene.components.toList()
        val pool = fixture.spritePool()
        val group = fixture.sourcePile().peekAll().reversed()

        fixture.play()

        val timeline = requireNotNull(fixture.scene.preparedPublicationAnimation)
        val flights = movements(timeline)

        assertEquals(group.map(::imagePath), flights.map { imagePath(it.componentView) })
        assertEquals(count, flights.map { it.componentView }.toSet().size)

        flights.forEach { flight ->
            assertFractionalFlightEndpoint(flight, count, active, suit)
            assertCenterInsidePile(flight.fromX, flight.fromY, fixture.sourcePosition())
            assertCenterInsidePile(flight.toX, flight.toY, fixture.publicationPosition())
            assertEquals(360, flight.duration)
            assertTrue(flight.persist && flight.componentView in pool)
        }

        val committed = snapshot(fixture)
        finish(timeline)

        assertEquals(committed, snapshot(fixture))
        assertSameWidgets(roots, fixture.scene.components)
        assertSameWidgets(pool, fixture.spritePool())
    }

    /**
     * Checks that BGW's integer movement delta reaches the persisted integer endpoint.
     */
    private fun assertFractionalFlightEndpoint(
        flight: MovementAnimation<*>,
        count: Int,
        active: Int,
        suit: CardSuit,
    ) {
        val context = "$count cards, player $active, $suit"

        assertEquals(
            flight.toX.toInt(),
            flight.fromX.toInt() + (flight.toX - flight.fromX).toInt(),
            "$context x",
        )
        assertEquals(
            flight.toY.toInt(),
            flight.fromY.toInt() + (flight.toY - flight.fromY).toInt(),
            "$context y",
        )
    }

    /** Both the smallest group and all thirteen distinct ranks fly without dropping or duplicating cards. */
    @Test
    fun twoAndThirteenCardGroupsUseOneLeafFlightForEveryResearchCard() {
        for (count in listOf(2, 13)) {
            val fixture = Fixture(sourceCount = count)
            val group = fixture.sourcePile().peekAll().reversed()
            val pool = fixture.spritePool()
            val source = fixture.sourcePosition()
            val destination = fixture.publicationPosition()
            val oldScore = fixture.active.researchPoints

            fixture.play()

            val animation = requireNotNull(fixture.scene.preparedPublicationAnimation)
            val flights = movements(animation)
            assertEquals(count, flights.size)
            assertEquals(group.map(::imagePath), flights.map { imagePath(it.componentView) })
            assertEquals(count, flights.map { it.componentView }.toSet().size)
            assertTrue(flights.all { it.componentView is Label && it.componentView in pool })
            assertTrue(flights.all { it.duration in 1..500 && it.persist })
            assertSameWidgets(pool, fixture.spritePool())
            flights.forEach { flight ->
                assertCenterInsidePile(flight.fromX, flight.fromY, source)
                assertCenterInsidePile(flight.toX, flight.toY, destination)
            }
            assertTrue(fixture.sourcePile().isEmpty())
            finish(publicationReadiness(fixture.scene))
            assertEquals("", pileTop(fixture.scene, source).text)
            assertEquals("0 Karten", pileCount(fixture.scene, source).text)
            assertEquals(group, fixture.active.publications.last())
            assertEquals(oldScore + if (count == 2) 4 else 10, fixture.active.researchPoints)
            val committed = snapshot(fixture)

            finish(animation)

            assertEquals(committed, snapshot(fixture))
            assertEquals(1, fixture.refreshes)
        }
    }

    /** Every player count keeps the active player's research and publication piles in their fixed seat. */
    @Test
    fun sourceAndDestinationFollowTheActivePlayersFixedSeatAndSuit() {
        val cases = listOf(
            Location(2, 0, CardSuit.SPADES, 410.0 to 600.0, 718.0 to 600.0),
            Location(2, 1, CardSuit.HEARTS, 489.0 to 143.0, 720.0 to 143.0),
            Location(3, 0, CardSuit.DIAMONDS, 564.0 to 600.0, 718.0 to 600.0),
            Location(3, 1, CardSuit.CLUBS, 163.0 to 453.0, 163.0 to 530.0),
            Location(3, 2, CardSuit.SPADES, 950.0 to 534.0, 950.0 to 226.0),
            Location(4, 0, CardSuit.HEARTS, 487.0 to 600.0, 718.0 to 600.0),
            Location(4, 1, CardSuit.DIAMONDS, 163.0 to 376.0, 163.0 to 530.0),
            Location(4, 2, CardSuit.CLUBS, 643.0 to 143.0, 720.0 to 143.0),
            Location(4, 3, CardSuit.HEARTS, 950.0 to 457.0, 950.0 to 226.0)
        )
        for (case in cases) {
            val fixture = Fixture(playerCount = case.players, activeIndex = case.active, suit = case.suit)
            val group = fixture.sourcePile().peekAll().reversed()
            val otherGroups = fixture.game.faculties.map { it.publications.toList() }

            click(fixture.button())
            click(pileButton(fixture.scene, case.source))

            val animation = requireNotNull(fixture.scene.preparedPublicationAnimation)
            movements(animation).forEach { flight ->
                assertCenterInsidePile(flight.fromX, flight.fromY, case.source)
                assertCenterInsidePile(flight.toX, flight.toY, case.destination)
            }
            fixture.game.faculties.forEachIndexed { index, faculty ->
                assertEquals(if (index == case.active) otherGroups[index] + listOf(group) else otherGroups[index],
                    faculty.publications)
            }
            finish(animation)
        }
    }

    /** Existing groups retain their displayed top during travel, and the first-suit bonus is awarded globally once. */
    @Test
    fun publicationVisualsSettleOnArrivalAndScoringRespectsPreviousPublications() {
        for (existingPublication in listOf(false, true)) {
            for (sameSuitPreviouslyPublished in listOf(false, true)) {
                val fixture = Fixture(existingPublication = existingPublication,
                    sameSuitPreviouslyPublished = sameSuitPreviouslyPublished)
                val position = fixture.publicationPosition()
                val oldGroups = fixture.active.publications.map { it.toList() }
                val oldTop = pileTop(fixture.scene, position)
                val oldCount = pileCount(fixture.scene, position)
                val oldTopText = oldTop.text
                val oldCountText = oldCount.text
                val group = fixture.sourcePile().peekAll().reversed()
                val oldScore = fixture.active.researchPoints

                fixture.play()

                val animation = requireNotNull(fixture.scene.preparedPublicationAnimation)
                assertEquals(oldTopText, oldTop.text)
                assertEquals(oldCountText, oldCount.text)
                assertEquals(oldScore + if (sameSuitPreviouslyPublished) 5 else 6, fixture.active.researchPoints)
                assertEquals(oldGroups + listOf(group), fixture.active.publications)
                val committed = snapshot(fixture)

                finish(animation)

                val top = group.last()
                assertSame(oldTop, pileTop(fixture.scene, position))
                assertSame(oldCount, pileCount(fixture.scene, position))
                assertEquals(top.value.toString() + top.suit, oldTop.text)
                assertEquals("${oldGroups.sumOf { it.size } + group.size} Karten", oldCount.text)
                assertEquals(position.second + 48.0, oldCount.posY)
                assertEquals(committed, snapshot(fixture))
            }
        }
    }

    /** Invalid targets, incomplete piles, insufficient AP and external refreshes never invent a publication flight. */
    @Test
    fun rejectedPendingOrUnrequestedPublicationsDoNotAnimate() {
        for (count in listOf(0, 1)) {
            val fixture = Fixture(sourceCount = count)
            val before = snapshot(fixture)
            fixture.play()
            assertNull(fixture.scene.preparedPublicationAnimation)
            assertEquals(before, snapshot(fixture))
            assertEquals(0, fixture.refreshes)
            assertTrue(fixture.scene.components.filterIsInstance<Label>().any {
                it.text == "Der Forschungsstapel muss mindestens 2 Karten enthalten."
            })
        }
        val poor = Fixture()
        click(poor.button())
        poor.active.actionPoints = 1
        val poorBefore = snapshot(poor)
        click(poor.sourceButton())
        assertNull(poor.scene.preparedPublicationAnimation)
        assertEquals(poorBefore, snapshot(poor))
        assertEquals(0, poor.refreshes)

        val opponent = Fixture()
        val opponentBefore = snapshot(opponent)
        click(opponent.button())
        click(pileButton(opponent.scene, pilePosition(2, 1, opponent.suit, false)))
        assertNull(opponent.scene.preparedPublicationAnimation)
        assertEquals(opponentBefore, snapshot(opponent))
        assertEquals(0, opponent.refreshes)

        val pending = Fixture()
        pending.root.playerActionService.startAdjustStrategy(pending.active.handCards.first())
        val pendingBefore = snapshot(pending)
        val choices = pending.root.playerActionService.strategyChoices
        pending.play()
        assertNull(pending.scene.preparedPublicationAnimation)
        assertEquals(pendingBefore, snapshot(pending))
        assertEquals(choices, pending.root.playerActionService.strategyChoices)

        val external = Fixture()
        val unchanged = snapshot(external)
        external.scene.onTargetSelected = { _, _ -> external.controller.refreshAfterAction() }
        external.play()
        assertNull(external.scene.preparedPublicationAnimation)
        assertEquals(unchanged, snapshot(external))
        external.root.playerActionService.publishResearch(external.suit)
        assertNull(external.scene.preparedPublicationAnimation)
        assertEquals(0, external.active.actionPoints)
        assertEquals(1, external.game.log.size)
        assertEquals(1, external.refreshes)
    }

    /** Interrupted callbacks cannot reveal private cards or replace the newer table with the published turn. */
    @Test
    fun staleCompletionsCannotOverwriteHandoverOrANewerRefresh() {
        for (handover in listOf(false, true)) {
            val fixture = Fixture()
            fixture.play()
            val cancelled = requireNotNull(fixture.scene.preparedPublicationAnimation)
            val ready = publicationReadiness(fixture.scene)
            if (handover) {
                fixture.scene.renderHandover(requireNotNull(fixture.controller.tableState(false)))
            } else {
                fixture.game.facultyAtTurn = 1
                fixture.controller.refreshAfterAction()
            }
            val roots = fixture.scene.components.toList()
            val layer = fixture.scene.components.first() as Pane<*>
            val beforeOpacity = layer.opacity
            val before = snapshot(fixture)
            assertNull(fixture.scene.preparedPublicationAnimation)

            finish(ready)
            finish(ready)
            finish(cancelled)
            finish(cancelled)

            assertNull(fixture.scene.preparedPublicationAnimation)
            assertSameWidgets(roots, fixture.scene.components)
            assertEquals(before, snapshot(fixture))
            assertEquals(1, fixture.refreshes)
            assertSame(layer, fixture.scene.components.first())
            assertEquals(beforeOpacity, layer.opacity)
            if (handover) {
                val hand = fixture.scene.components.filterIsInstance<Pane<*>>().single { it.posY == 794.0 }
                assertTrue(hand.components.isEmpty())
            }
        }
    }

    private class Fixture(
        playerCount: Int = 2,
        val activeIndex: Int = 0,
        val suit: CardSuit = CardSuit.SPADES,
        sourceCount: Int = 3,
        existingPublication: Boolean = false,
        sameSuitPreviouslyPublished: Boolean = false
    ) {
        val root = RootService()
        val game = FacultyGame(List(playerCount) { index -> Faculty("Player ${index + 1}").apply {
            actionPoints = 2
            researchPoints = index + 3
            handCards += ResearchCard(CardValue.KING, CardSuit.CLUBS)
            CardSuit.entries.forEach { researchActivity.getValue(it).push(ResearchCard(CardValue.ACE, it)) }
        } }).apply {
            facultyAtTurn = activeIndex
            val active = faculties[activeIndex]
            val source = active.researchActivity.getValue(suit)
            source.clear()
            repeat(sourceCount) { source.push(ResearchCard(CardValue.entries[it], suit)) }
            val otherSuit = CardSuit.entries.first { it != suit }
            active.researchActivity.getValue(otherSuit).push(ResearchCard(CardValue.JACK, otherSuit))
            if (existingPublication) active.publications += listOf(
                ResearchCard(CardValue.NINE, otherSuit), ResearchCard(CardValue.TEN, otherSuit)
            )
            if (sameSuitPreviouslyPublished) faculties[(activeIndex + 1) % playerCount].publications += listOf(
                ResearchCard(CardValue.QUEEN, suit), ResearchCard(CardValue.KING, suit)
            )
            centralLiterature += ResearchCard(CardValue.TEN, CardSuit.DIAMONDS)
            repeat(3) { drawStack.push(ResearchCard(CardValue.QUEEN, CardSuit.HEARTS)) }
        }
        val active = game.faculties[activeIndex]
        val openedPublications = mutableListOf<Pair<Int, List<List<CardFaceState>>>>()
        val scene = FacultyGameScene().apply {
            onEndTurn = root.gameService::endTurn
            onPublicationsRequested = { index, groups -> openedPublications += index to groups }
        }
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
        fun sourcePosition(): Pair<Double, Double> = pilePosition(game.faculties.size, activeIndex, suit, false)
        fun publicationPosition(): Pair<Double, Double> = pilePosition(game.faculties.size, activeIndex, suit, true)
        fun sourceButton(): Button = pileButton(scene, sourcePosition())
        fun publicationButton(): Button = pileButton(scene, publicationPosition())
        fun sourcePile() = active.researchActivity.getValue(suit)
        fun spritePool(): List<ComponentView> = (scene.components.first() as Pane<*>).components.toList()
        fun play() {
            click(button())
            click(sourceButton())
        }
    }

    private data class Location(
        val players: Int, val active: Int, val suit: CardSuit,
        val source: Pair<Double, Double>, val destination: Pair<Double, Double>
    )

    private data class Snapshot(
        val hands: List<List<ResearchCard>>,
        val points: List<Int>,
        val scores: List<Int>,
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

        fun finish(animation: DelayAnimation) {
            requireNotNull(animation.onFinished).invoke(AnimationFinishedEvent())
        }

        fun publicationReadiness(scene: FacultyGameScene): DelayAnimation {
            val field = Scene::class.java.getDeclaredField("animations").apply { isAccessible = true }
            val animations = field.get(scene) as Iterable<*>
            return animations.filterIsInstance<DelayAnimation>().last { it.duration == 32 && it.isRunning }
        }

        fun movements(animation: Animation): List<MovementAnimation<*>> = when (animation) {
            is MovementAnimation<*> -> listOf(animation)
            is SequentialAnimation -> animation.animations.flatMap(::movements)
            is ParallelAnimation -> animation.animations.flatMap(::movements)
            else -> emptyList()
        }

        fun actionButton(scene: FacultyGameScene): Button {
            val label = scene.components.filterIsInstance<Label>().single {
                it.text == GameAction.PUBLISH_RESEARCH.caption
            }
            val x = label.posX + label.width / 2
            val y = label.posY + label.height / 2
            return scene.components.filterIsInstance<Button>().single { button ->
                x in button.posX..button.posX + button.width && y in button.posY..button.posY + button.height
            }
        }

        fun pileButton(scene: FacultyGameScene, position: Pair<Double, Double>): Button = scene.components
            .filterIsInstance<Button>().single {
                it.posX == position.first + 2 && it.posY == position.second + 2 && it.width == 60.0 && it.height == 68.0
            }

        fun pilePosition(players: Int, player: Int, suit: CardSuit, publication: Boolean): Pair<Double, Double> {
            val seat = when (players) { 2 -> listOf(0, 2); 3 -> listOf(0, 1, 3); else -> listOf(0, 1, 2, 3) }[player]
            val suitIndex = listOf(CardSuit.SPADES, CardSuit.HEARTS, CardSuit.DIAMONDS, CardSuit.CLUBS).indexOf(suit)
            val index = if (publication) 4 else suitIndex
            return when (seat) {
                0 -> (410.0 + index * 77) to 600.0
                1 -> 163.0 to (222.0 + index * 77)
                2 -> (412.0 + index * 77) to 143.0
                else -> 950.0 to if (publication) 226.0 else (534.0 - index * 77)
            }
        }

        fun assertCenterInsidePile(x: Double, y: Double, pile: Pair<Double, Double>) {
            assertTrue(x + 32.0 in pile.first..pile.first + 64.0)
            assertTrue(y + 48.0 in pile.second..pile.second + 72.0)
        }

        fun pileTop(scene: FacultyGameScene, position: Pair<Double, Double>): Label = scene.components
            .filterIsInstance<Label>().single { it.posX == position.first + 2 && it.posY == position.second + 24 }

        fun pileCount(scene: FacultyGameScene, position: Pair<Double, Double>): Label = scene.components
            .filterIsInstance<Label>().single { it.posX == position.first + 1 && it.width == 62.0 &&
                it.posY in position.second + 28..position.second + 48 }

        fun nextButton(scene: FacultyGameScene): Button = scene.components.filterIsInstance<Button>()
            .single { it.text == "Weiter" }
        fun imagePath(view: ComponentView): String? = (view.visual as? ImageVisual)?.path
        fun imagePath(card: ResearchCard): String =
            "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"
        fun face(card: ResearchCard) = CardFaceState(card.suit, card.value)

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
            scores = fixture.game.faculties.map { it.researchPoints },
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
