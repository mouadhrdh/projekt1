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

/** Checks literature flights through real GUI controls, controller routing and service mutations. */
class LiteratureAnimationTest {

    /** The model commits once before departure and completion only settles retained widgets. */
    @Test
    fun anAcceptedLiteratureActionKeepsTheTableAndCommitsTheModelOnlyOnce() {
        val fixture = Fixture()
        val roots = fixture.scene.components.toList()
        val pool = fixture.spritePool()
        val originalViews = literatureViews(fixture.scene)
        val originalCards = fixture.game.centralLiterature.toList()
        val selected = originalCards[2]
        val oldHand = fixture.active.handCards.toList()
        val oldDeck = fixture.game.drawStack.peekAll()
        val oldDiscard = fixture.game.discardStack.peekAll()
        val oldPile = fixture.active.researchActivity.getValue(selected.suit).peekAll()
        val originalInventory = allCards(fixture.game)

        fixture.play(2)

        val animation = requireNotNull(fixture.scene.preparedLiteratureAnimation)
        assertEquals(originalCards.filterIndexed { index, _ -> index != 2 }, fixture.game.centralLiterature)
        assertEquals(listOf(selected) + oldPile, fixture.active.researchActivity.getValue(selected.suit).peekAll())
        assertEquals(oldHand, fixture.active.handCards)
        assertEquals(oldDeck, fixture.game.drawStack.peekAll())
        assertEquals(oldDiscard, fixture.game.discardStack.peekAll())
        assertEquals(0, fixture.active.actionPoints)
        assertEquals(1, fixture.game.log.size)
        assertEquals(1, fixture.refreshes)
        assertSameWidgets(roots, fixture.scene.components)
        assertSameWidgets(pool, fixture.spritePool())
        assertTrue(originalViews.all { it.isDisabled })
        assertTrue(fixture.button().isDisabled)
        val flights = movements(animation)
        assertTrue(flights.isNotEmpty())
        assertTrue(flights.all { it.componentView is Label && it.componentView in pool && it.persist })
        assertTrue(flights.all { it.duration in 1..400 })
        val committed = snapshot(fixture)

        originalViews.forEach(::click)
        click(fixture.button())

        assertSame(animation, fixture.scene.preparedLiteratureAnimation)
        assertEquals(committed, snapshot(fixture))
        assertEquals(1, fixture.refreshes)

        finish(animation)
        finish(animation)

        assertNull(fixture.scene.preparedLiteratureAnimation)
        assertEquals(committed, snapshot(fixture))
        assertSameWidgets(roots, fixture.scene.components)
        assertSameWidgets(pool, fixture.spritePool())
        assertSameWidgets(originalViews.filterIndexed { index, _ -> index != 2 }, literatureViews(fixture.scene))
        assertEquals(originalInventory.size, allCards(fixture.game).size)
        assertEquals(originalInventory.toSet(), allCards(fixture.game).toSet())
        assertEquals(0.0, (fixture.scene.components.first() as Pane<*>).opacity)
        assertTrue(fixture.scene.components.filterIsInstance<Button>().single { it.text == "Weiter" }.isVisible)
    }

    /** Removing any literature position closes exactly its gap without drawing a replacement card. */
    @Test
    fun firstMiddleLastAndOnlyCardsLeaveAContiguousLiteratureRow() {
        for ((count, selectedIndex) in listOf(5 to 0, 5 to 2, 5 to 4, 1 to 0)) {
            val fixture = Fixture(literatureCount = count)
            val before = fixture.game.centralLiterature.toList()
            val originalViews = literatureViews(fixture.scene)
            val originalDeck = fixture.game.drawStack.peekAll()
            val originalDiscard = fixture.game.discardStack.peekAll()

            fixture.play(selectedIndex)

            val animation = requireNotNull(fixture.scene.preparedLiteratureAnimation)
            val flights = movements(animation)
            val selectedFlight = flights.single { imagePath(it.componentView) == imagePath(before[selectedIndex]) }
            assertEquals(378.0 + selectedIndex * 77, selectedFlight.fromX)
            assertEquals(285.0, selectedFlight.fromY)
            for (index in selectedIndex + 1 until count) {
                val shifted = flights.single { imagePath(it.componentView) == imagePath(before[index]) }
                assertEquals(378.0 + index * 77, shifted.fromX)
                assertEquals(293.0, shifted.fromY)
                assertEquals(378.0 + (index - 1) * 77, shifted.toX)
                assertEquals(293.0, shifted.toY)
            }
            assertFalse(flights.any { it.fromX == 658.0 && it.fromY == 459.0 })
            val committed = snapshot(fixture)

            finish(animation)

            val expected = before.filterIndexed { index, _ -> index != selectedIndex }
            val survivingViews = literatureViews(fixture.scene)
            assertEquals(expected.map(::face), survivingViews.map { it.card })
            assertEquals(expected.indices.map { 378.0 + it * 77 }, survivingViews.map { it.posX })
            assertSameWidgets(originalViews.filterIndexed { index, _ -> index != selectedIndex }, survivingViews)
            assertTrue(survivingViews.all { it.posY == 293.0 && it.opacity == 1.0 })
            assertEquals(originalDeck, fixture.game.drawStack.peekAll())
            assertEquals(originalDiscard, fixture.game.discardStack.peekAll())
            assertEquals(committed, snapshot(fixture))
        }
    }

    /** Every stable seat and every suit receives the face at that player's actual research pile. */
    @Test
    fun theDestinationUsesTheActivePlayersFixedSeatAndTheSelectedSuit() {
        val cases = listOf(
            Destination(2, 0, CardSuit.SPADES, 410.0, 588.0),
            Destination(2, 1, CardSuit.HEARTS, 489.0, 131.0),
            Destination(3, 0, CardSuit.DIAMONDS, 564.0, 588.0),
            Destination(3, 1, CardSuit.CLUBS, 163.0, 441.0),
            Destination(3, 2, CardSuit.SPADES, 950.0, 522.0),
            Destination(4, 0, CardSuit.CLUBS, 641.0, 588.0),
            Destination(4, 1, CardSuit.HEARTS, 163.0, 287.0),
            Destination(4, 2, CardSuit.DIAMONDS, 566.0, 131.0),
            Destination(4, 3, CardSuit.CLUBS, 950.0, 291.0)
        )
        for (case in cases) {
            val fixture = Fixture(playerCount = case.players, activeIndex = case.active, literatureCount = 1,
                firstSuit = case.suit)
            val selected = fixture.game.centralLiterature.single()
            val originalPiles = fixture.game.faculties.map { faculty ->
                CardSuit.entries.associateWith { faculty.researchActivity.getValue(it).peekAll() }
            }

            fixture.play(0)

            val animation = requireNotNull(fixture.scene.preparedLiteratureAnimation)
            val flight = movements(animation).single { imagePath(it.componentView) == imagePath(selected) }
            assertEquals(case.x, flight.toX)
            assertEquals(case.y, flight.toY)
            fixture.game.faculties.forEachIndexed { index, faculty ->
                CardSuit.entries.forEach { suit ->
                    val expected = if (index == case.active && suit == case.suit) {
                        listOf(selected) + originalPiles[index].getValue(suit)
                    } else originalPiles[index].getValue(suit)
                    assertEquals(expected, faculty.researchActivity.getValue(suit).peekAll())
                }
            }
            finish(animation)
        }
    }

    /** A surviving widget carries its new row index into the controller on a later action. */
    @Test
    fun retainedLiteratureViewsRebindTheirTargetsAfterTheGapCloses() {
        val fixture = Fixture(literatureCount = 4)
        val originals = literatureViews(fixture.scene)
        val expectedNext = fixture.game.centralLiterature[2]
        fixture.play(1)
        finish(requireNotNull(fixture.scene.preparedLiteratureAnimation))
        val retained = literatureViews(fixture.scene)
        assertSame(originals[2], retained[1])
        assertEquals(455.0, retained[1].posX)
        val reboundTarget = requireNotNull(retained[1].onCardClicked)
        // A normal later turn grants AP and redraws the table. Keep the settled
        // slot's callback to check the index it received before that redraw.
        fixture.active.actionPoints = 2
        fixture.controller.refreshAfterAction()
        click(fixture.button())

        reboundTarget(retained[1].card)

        val animation = requireNotNull(fixture.scene.preparedLiteratureAnimation)
        assertSame(expectedNext, fixture.active.researchActivity.getValue(expectedNext.suit).peek())
        assertFalse(fixture.game.centralLiterature.any { it === expectedNext })
        assertEquals(2, fixture.game.log.size)
        assertEquals(2, fixture.refreshes)
        finish(animation)
    }

    /** Old completion events cannot overwrite a regular refresh or reveal private hands after handover. */
    @Test
    fun cancelledFlightsCannotReplaceANewerRenderOrMutateTheModel() {
        for (handover in listOf(false, true)) {
            val fixture = Fixture()
            fixture.play(0)
            val cancelled = requireNotNull(fixture.scene.preparedLiteratureAnimation)
            if (handover) {
                fixture.scene.renderHandover(requireNotNull(fixture.controller.tableState(false)))
            } else {
                fixture.game.facultyAtTurn = 1
                fixture.controller.refreshAfterAction()
            }
            val roots = fixture.scene.components.toList()
            val committed = snapshot(fixture)
            assertNull(fixture.scene.preparedLiteratureAnimation)

            finish(cancelled)

            assertNull(fixture.scene.preparedLiteratureAnimation)
            assertSameWidgets(roots, fixture.scene.components)
            assertEquals(committed, snapshot(fixture))
            if (handover) assertTrue(handViews(fixture.scene).isEmpty())
            assertEquals(1, fixture.refreshes)
        }
    }

    /** Rejections, unchanged requests and external service updates never fabricate a player flight. */
    @Test
    fun rejectedOrUnrequestedUpdatesRemainImmediateAndPreserveTheServiceContract() {
        val rejected = Fixture()
        click(rejected.button())
        rejected.active.actionPoints = 1
        val before = snapshot(rejected)

        click(literatureViews(rejected.scene).first())

        assertNull(rejected.scene.preparedLiteratureAnimation)
        assertEquals(before, snapshot(rejected))
        assertEquals(0, rejected.refreshes)
        assertTrue(rejected.scene.components.filterIsInstance<Label>().any {
            it.text == "Nicht genug Aktionspunkte."
        })

        val external = Fixture()
        val unchanged = snapshot(external)
        external.scene.onTargetSelected = { _, _ -> external.controller.refreshAfterAction() }
        external.play(0)
        assertNull(external.scene.preparedLiteratureAnimation)
        assertEquals(unchanged, snapshot(external))

        external.root.playerActionService.useLiterature(external.game.centralLiterature.first())

        assertNull(external.scene.preparedLiteratureAnimation)
        assertEquals(0, external.active.actionPoints)
        assertEquals(1, external.game.log.size)
        assertEquals(5, literatureViews(external.scene).size)
        assertEquals(1, external.refreshes)
    }

    private class Fixture(
        playerCount: Int = 2,
        activeIndex: Int = 0,
        literatureCount: Int = 6,
        firstSuit: CardSuit = CardSuit.SPADES
    ) {
        val root = RootService()
        val game = FacultyGame(List(playerCount) { index -> Faculty("Player ${index + 1}").apply {
            actionPoints = 2
            handCards += ResearchCard(CardValue.KING, CardSuit.CLUBS)
            CardSuit.entries.forEach { researchActivity.getValue(it).push(ResearchCard(CardValue.ACE, it)) }
        } }).apply {
            facultyAtTurn = activeIndex
            repeat(literatureCount) { index ->
                val suit = if (index == 0) firstSuit else CardSuit.entries[index % CardSuit.entries.size]
                centralLiterature += ResearchCard(CardValue.entries[index + 1], suit)
            }
            repeat(3) { drawStack.push(ResearchCard(CardValue.QUEEN, CardSuit.HEARTS)) }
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
        fun spritePool(): List<ComponentView> = (scene.components.first() as Pane<*>).components.toList()
        fun play(index: Int) {
            click(button())
            click(literatureViews(scene)[index])
        }
    }

    private data class Destination(val players: Int, val active: Int, val suit: CardSuit, val x: Double, val y: Double)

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

        fun click(card: GameCardView) {
            requireNotNull(card.components.last().onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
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

        fun literatureViews(scene: FacultyGameScene): List<GameCardView> = scene.components
            .filterIsInstance<GameCardView>()
            .filter { it.posY in 285.0..293.0 && it.opacity > 0.0 }
            .sortedBy { it.posX }

        fun handViews(scene: FacultyGameScene): List<GameCardView> = scene.components.filterIsInstance<Pane<*>>()
            .single { it.posY == 794.0 }.components.filterIsInstance<GameCardView>()

        fun actionButton(scene: FacultyGameScene): Button {
            val label = scene.components
                .filterIsInstance<Label>()
                .single { it.text == GameAction.USE_LITERATURE.caption }
            val x = label.posX + label.width / 2
            val y = label.posY + label.height / 2
            return scene.components.filterIsInstance<Button>().single { button ->
                x in button.posX..button.posX + button.width && y in button.posY..button.posY + button.height
            }
        }

        fun imagePath(view: ComponentView): String? = (view.visual as? ImageVisual)?.path
        fun imagePath(card: ResearchCard): String =
            "images/card-faces/${card.suit.name.lowercase()}-${card.value.name.lowercase()}.svg"

        fun face(card: ResearchCard) = CardFaceState(card.suit, card.value)

        fun assertSameWidgets(expected: List<ComponentView>, actual: List<ComponentView>) {
            assertEquals(expected.size, actual.size)
            expected.indices.forEach { assertSame(expected[it], actual[it]) }
        }

        fun allCards(game: FacultyGame): List<ResearchCard> = game.faculties.flatMap { faculty ->
            faculty.handCards +
            faculty.researchActivity.values.flatMap { it.peekAll() } +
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
