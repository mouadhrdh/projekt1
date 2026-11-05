package gui

import entity.CardSuit
import entity.CardValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import tools.aqua.bgw.animation.DelayAnimation
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent

/**
 * Checks the read-only empty-publication notice with actual BGW components.
 *
 * Native timeout completions are invoked explicitly, so these tests cover
 * lifecycle and routing without sleeping or opening a frontend window.
 */
class EmptyPublicationNoticeTest {

    /** Every empty public pile works without requiring a service callback. */
    @Test
    fun everyEmptyPileOpensLocalNoticeWithoutAHandler() {
        val scene = FacultyGameScene()
        scene.render(table())

        val publications = publicationButtons(scene)
        assertEquals(4, publications.size)
        assertFalse(notice(scene).isVisible)
        assertNull(scene.publicationNoticeDelay)

        publications.forEach { button ->
            assertFalse(button.isDisabled)
            click(button)

            assertTrue(notice(scene).isVisible)
            val delay = requireNotNull(scene.publicationNoticeDelay)
            assertEquals(3000, delay.duration)

            finish(delay)
            assertFalse(notice(scene).isVisible)
            assertNull(scene.publicationNoticeDelay)
        }
    }

    /** Opening and timing out the notice preserves the selected action and actual widgets. */
    @Test
    fun noticePreservesSelectedActionHintAndDisplayData() {
        val scene = FacultyGameScene()
        val state = table()
        val requests = mutableListOf<Pair<GameAction, GameTarget>>()
        scene.onGainIdea = {}
        scene.onTargetSelected = { action, target -> requests += action to target }
        scene.render(state)
        val selectedButton = actionButton(scene, GameAction.ADJUST_STRATEGY)
        click(selectedButton)
        val selectedVisual = selectedButton.visual
        val unrelatedButton = actionButton(scene, GameAction.GAIN_IDEA)
        val unrelatedVisual = unrelatedButton.visual
        val hint = scene.components.filterIsInstance<Label>().single {
            it.text == GameAction.ADJUST_STRATEGY.hint
        }
        val handCard = componentTree(scene.components).filterIsInstance<GameCardView>().single {
            it.card == state.handCards.single()
        }
        val originalComponents = scene.components.toList()
        val originalFaces = componentTree(scene.components).filterIsInstance<GameCardView>()
            .map { it.card }
        val originalPlayers = state.players
        var publicationRequests = 0
        scene.onPublicationsRequested = { _, _ -> publicationRequests++ }

        click(publicationButtons(scene).first())
        assertTrue(notice(scene).isVisible)
        finish(requireNotNull(scene.publicationNoticeDelay))

        assertFalse(notice(scene).isVisible)
        assertEquals(0, publicationRequests)
        assertTrue(requests.isEmpty())
        assertEquals(GameAction.ADJUST_STRATEGY.hint, hint.text)
        assertSame(selectedButton, actionButton(scene, GameAction.ADJUST_STRATEGY))
        assertSame(selectedVisual, selectedButton.visual)
        assertSame(unrelatedVisual, unrelatedButton.visual)
        assertEquals(originalComponents, scene.components)
        assertEquals(originalFaces, componentTree(scene.components)
            .filterIsInstance<GameCardView>().map { it.card })
        assertSame(originalPlayers, state.players)
        assertEquals(2, state.actionPoints)
        assertEquals(0, state.currentPlayerIndex)
        assertTrue(state.players.all { it.publications.isEmpty() })

        requireNotNull(handCard.onCardClicked).invoke(handCard.card)

        assertEquals(
            listOf<Pair<GameAction, GameTarget>>(GameAction.ADJUST_STRATEGY to GameTarget.Hand(0)),
            requests
        )
    }

    /** A repeated click starts a full new timeout and invalidates the old completion. */
    @Test
    fun repeatedClickCannotBeDismissedByAnEarlierTimeout() {
        val scene = FacultyGameScene()
        scene.render(table())
        val publications = publicationButtons(scene)

        click(publications.first())
        val earlier = requireNotNull(scene.publicationNoticeDelay)
        click(publications.last())
        val latest = requireNotNull(scene.publicationNoticeDelay)

        assertNotSame(earlier, latest)
        assertEquals(3000, latest.duration)
        finish(earlier)
        assertTrue(notice(scene).isVisible)
        assertSame(latest, scene.publicationNoticeDelay)

        finish(latest)

        assertFalse(notice(scene).isVisible)
        assertNull(scene.publicationNoticeDelay)
    }

    /** Refresh removes the old notice; its timeout cannot hide a subsequent notice. */
    @Test
    fun refreshedSnapshotInvalidatesAnOldNoticeCompletion() {
        val scene = FacultyGameScene()
        scene.render(table())
        click(publicationButtons(scene).first())
        val stale = requireNotNull(scene.publicationNoticeDelay)

        scene.render(table(activeIndex = 1))

        assertFalse(notice(scene).isVisible)
        assertNull(scene.publicationNoticeDelay)
        assertTrue(scene.components.filterIsInstance<Label>().any { it.text == "Am Zug: Ben" })
        finish(stale)
        assertFalse(notice(scene).isVisible)

        click(publicationButtons(scene).last())
        val latest = requireNotNull(scene.publicationNoticeDelay)
        finish(stale)

        assertTrue(notice(scene).isVisible)
        assertSame(latest, scene.publicationNoticeDelay)
        finish(latest)
    }

    /** Host cleanup is idempotent and prevents delayed completions from affecting re-entry. */
    @Test
    fun explicitSceneLeaveCleanupInvalidatesPendingNotice() {
        val scene = FacultyGameScene()
        scene.render(table())
        click(publicationButtons(scene).first())
        val stale = requireNotNull(scene.publicationNoticeDelay)
        val originalComponents = scene.components.toList()

        scene.dismissPublicationNotice()
        scene.dismissPublicationNotice()

        assertFalse(notice(scene).isVisible)
        assertNull(scene.publicationNoticeDelay)
        assertEquals(originalComponents, scene.components)
        click(publicationButtons(scene).first())
        val current = requireNotNull(scene.publicationNoticeDelay)
        finish(stale)

        assertTrue(notice(scene).isVisible)
        assertSame(current, scene.publicationNoticeDelay)
        finish(current)
    }

    /** Starting a new presentation clears the notice and rejects retained old click handlers. */
    @Test
    fun preparingAnotherGameClearsNoticeAndBlocksStalePublicationClicks() {
        val scene = FacultyGameScene()
        val state = table()
        scene.render(state)
        val previousButton = publicationButtons(scene).first()
        click(previousButton)
        val stale = requireNotNull(scene.publicationNoticeDelay)

        scene.prepareGameStart(state)
        finish(stale)
        click(previousButton)

        assertFalse(notice(scene).isVisible)
        assertNull(scene.publicationNoticeDelay)
        assertTrue(scene.components.filterIsInstance<Button>().isEmpty())
    }

    /** A pending game action blocks publication clicks even when handlers are invoked directly. */
    @Test
    fun pendingGameActionBlocksEmptyPublicationNotice() {
        val scene = FacultyGameScene()
        var requests = 0
        scene.onGainIdea = { requests++ }
        scene.render(table())
        val publication = publicationButtons(scene).first()

        click(actionButton(scene, GameAction.GAIN_IDEA))

        assertEquals(1, requests)
        assertTrue(publication.isDisabled)
        click(publication)
        assertFalse(notice(scene).isVisible)
        assertNull(scene.publicationNoticeDelay)
    }

    /** Nonempty publications retain their callback requirement and copied-card contract. */
    @Test
    fun nonemptyPileUsesItsHandlerWithoutShowingEmptyNotice() {
        val first = CardFaceState(CardSuit.SPADES, CardValue.ACE)
        val second = CardFaceState(CardSuit.HEARTS, CardValue.KING)
        val originalCards = mutableListOf(first, second)
        val state = table(publications = mapOf(1 to listOf(originalCards)))
        val scene = FacultyGameScene()
        scene.render(state)
        val publication = publicationButtons(scene)[1]
        assertTrue(publication.isDisabled)
        val received = mutableListOf<Pair<Int, List<List<CardFaceState>>>>()
        scene.onPublicationsRequested = { index, cards -> received += index to cards }
        originalCards.clear()

        assertFalse(publication.isDisabled)
        click(publication)

        assertEquals(1, received.size)
        assertEquals(1, received.single().first)
        assertEquals(listOf(listOf(first, second)), received.single().second)
        assertNotSame(state.players[1].publications.single(), received.single().second.single())
        assertNotSame(state.players[1].publications, received.single().second)
        assertFalse(notice(scene).isVisible)
        assertNull(scene.publicationNoticeDelay)
        assertEquals(2, state.actionPoints)
        assertEquals(0, state.currentPlayerIndex)
        assertFalse(publication.isDisabled)
    }

    /** Empty groups still form an empty pile and never open an empty overview. */
    @Test
    fun emptyGroupsUseLocalNoticeWithoutInvokingTheHost() {
        val scene = FacultyGameScene()
        scene.render(table(publications = mapOf(2 to listOf(emptyList(), emptyList()))))
        var requests = 0
        scene.onPublicationsRequested = { _, _ -> requests++ }

        click(publicationButtons(scene)[2])

        assertEquals(0, requests)
        assertTrue(notice(scene).isVisible)
        finish(requireNotNull(scene.publicationNoticeDelay))
        assertFalse(notice(scene).isVisible)
    }

    /** Finds publication buttons by their labels in stable player order. */
    private fun publicationButtons(scene: FacultyGameScene): List<Button> =
        scene.components.filterIsInstance<Label>().filter { it.text == "Publ." }
            .map { buttonUnderLabel(scene, it) }

    /** Finds an action through its actual caption rather than its screen coordinates. */
    private fun actionButton(scene: FacultyGameScene, action: GameAction): Button =
        buttonUnderLabel(scene, scene.components.filterIsInstance<Label>().single {
            it.text == action.caption
        })

    /** Locates the interactive button containing a noninteractive caption. */
    private fun buttonUnderLabel(scene: FacultyGameScene, caption: Label): Button {
        val centerX = caption.posX + caption.width / 2
        val centerY = caption.posY + caption.height / 2
        return scene.components.filterIsInstance<Button>().single {
            centerX >= it.posX && centerX <= it.posX + it.width &&
                    centerY >= it.posY && centerY <= it.posY + it.height
        }
    }

    /** Finds the notice container by its displayed message, without fixed geometry. */
    private fun notice(scene: FacultyGameScene): Pane<*> =
        componentTree(scene.components).filterIsInstance<Pane<*>>().single { pane ->
            pane.components.filterIsInstance<Label>().any { it.text == "Leerer Stapel" }
        }

    /** Includes pane descendants when inspecting native components. */
    private fun componentTree(components: List<ComponentView>): List<ComponentView> =
        components.flatMap { component ->
            listOf(component) + if (component is Pane<*>) {
                componentTree(component.components)
            } else {
                emptyList()
            }
        }

    /** Invokes a native click handler, including defensive checks for disabled buttons. */
    private fun click(button: Button) {
        requireNotNull(button.onMouseClicked).invoke(
            MouseEvent(MouseButtonType.LEFT_BUTTON, button.posX, button.posY)
        )
    }

    /** Simulates a frontend timeout notification without waiting in real time. */
    private fun finish(delay: DelayAnimation) {
        requireNotNull(delay.onFinished).invoke(AnimationFinishedEvent())
    }

    /** Builds detached display data without creating a game or service layer. */
    private fun table(
        activeIndex: Int = 0,
        publications: Map<Int, List<List<CardFaceState>>> = emptyMap()
    ): GameTableState = GameTableState(
        players = listOf("Ada", "Ben", "Clara", "Dora").mapIndexed { index, name ->
            PlayerTableState(name, 1, publications = publications[index].orEmpty())
        },
        currentPlayerIndex = activeIndex,
        handCards = listOf(CardFaceState(CardSuit.SPADES, CardValue.TWO)),
        literature = listOf(CardFaceState(CardSuit.CLUBS, CardValue.THREE)),
        drawCount = 41,
        discardCount = 0,
        discardTop = null,
        actionPoints = 2,
        availableActions = GameAction.entries.toSet()
    )
}