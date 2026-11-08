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
import service.RootService
import tools.aqua.bgw.animation.Animation
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ImageVisual

/** Checks that private handover masks the mounted table without rebuilding its public widgets. */
class HandoverRenderTest {

    /** An actual turn change reuses public roots while hiding private cards and blocking all table input. */
    @Test
    fun handoverReusesThePublicTableAndNormalRenderingRestoresTheNextPlayersControls() {
        val fixture = Fixture(actionPoints = 0)
        val roots = fixture.scene.components.toList()
        val oldHand = handViews(fixture.scene)
        fixture.root.gameService.endTurn()
        assertEquals(1, fixture.game.facultyAtTurn)
        val before = snapshot(fixture.game)

        fixture.scene.renderHandover(requireNotNull(fixture.controller.tableState(false)))

        assertSameWidgets(roots, fixture.scene.components)
        assertMasked(fixture.scene)
        fixture.scene.components.filterIsInstance<Button>().forEach(::click)
        oldHand.forEach(::click)
        assertEquals(0, fixture.inspections)
        assertEquals(0, fixture.endTurnRequests)
        assertTrue(fixture.sounds.isEmpty())
        assertEquals(before, snapshot(fixture.game))

        fixture.scene.render(requireNotNull(fixture.controller.tableState()))

        assertEquals(fixture.game.faculties[1].handCards.map(::face), handViews(fixture.scene).map { it.card })
        assertTrue(drawPileCover(fixture.scene).isVisible)
        assertFalse(actionButton(fixture.scene, GameAction.GAIN_IDEA).isDisabled)
        assertTrue(fixture.scene.components.filterIsInstance<GameCardView>().any { !it.isDisabled })
        assertTrue(fixture.sounds.isEmpty())
        assertEquals(before, snapshot(fixture.game))
    }

    /** Stale draw and strategy callbacks cannot undo a mask or restore private choices or play extra audio. */
    @Test
    fun cancellingPresentationsKeepsHandsAndStrategyChoicesHiddenUntilNormalRendering() {
        for (strategy in listOf(false, true)) {
            val fixture = Fixture()
            val action = if (strategy) GameAction.ADJUST_STRATEGY else GameAction.GAIN_IDEA
            click(actionButton(fixture.scene, action))
            if (strategy) click(handViews(fixture.scene).first())
            val cancelled = requireNotNull(if (strategy) fixture.scene.preparedStrategyAnimation
                else fixture.scene.preparedDrawAnimation)
            val privateViews = handViews(fixture.scene) + choiceViews(fixture.scene)
            val publicHeader = fixture.scene.components.filterIsInstance<Label>()
                .single { it.text == "Exzellente Informatik-Forschung" }
            val publicAction = actionButton(fixture.scene, GameAction.USE_LITERATURE)
            val before = snapshot(fixture.game)
            fixture.sounds.clear()

            fixture.scene.renderHandover(requireNotNull(fixture.controller.tableState(false)))

            val maskedRoots = fixture.scene.components.toList()
            assertTrue(publicHeader in maskedRoots)
            assertTrue(publicAction in maskedRoots)
            assertMasked(fixture.scene)
            assertTrue(privateViews.all { it !in fixture.scene.components || !it.isVisible || it.opacity == 0.0 })
            assertNull(fixture.scene.preparedDrawAnimation)
            assertNull(fixture.scene.preparedStrategyAnimation)

            finish(cancelled)
            finish(cancelled)
            privateViews.forEach(::click)
            fixture.scene.components.filterIsInstance<Button>().forEach(::click)

            assertSameWidgets(maskedRoots, fixture.scene.components)
            assertMasked(fixture.scene)
            assertEquals(before, snapshot(fixture.game))
            assertTrue(fixture.sounds.isEmpty())
            assertEquals(0, fixture.inspections)

            fixture.scene.render(requireNotNull(fixture.controller.tableState()))
            finish(cancelled)

            assertEquals(fixture.game.faculties[0].handCards.map(::face), handViews(fixture.scene).map { it.card })
            assertEquals(if (strategy) 2 else 0, choiceViews(fixture.scene).size)
            assertEquals(before, snapshot(fixture.game))
            assertTrue(fixture.sounds.isEmpty())
        }
    }

    /** Uninitialized tables and changed player counts use the complete fallback with the same privacy lock. */
    @Test
    fun fallbackRenderingStillHidesPrivateCardsAndDisablesEveryGameControl() {
        for (changedPlayerCount in listOf(false, true)) {
            val fixture = Fixture()
            val scene: FacultyGameScene
            val controller: GameSceneController
            val game: FacultyGame
            if (changedPlayerCount) {
                game = FacultyGame(List(3) { index -> Faculty("New player $index").apply {
                    actionPoints = 2
                    handCards += ResearchCard(CardValue.ACE, CardSuit.HEARTS)
                } }).apply { drawStack.push(ResearchCard(CardValue.TWO, CardSuit.CLUBS)) }
                fixture.root.currentGame = game
                scene = fixture.scene
                controller = fixture.controller
            } else {
                game = fixture.game
                scene = FacultyGameScene()
                controller = GameSceneController(fixture.root, scene)
                scene.soundFeedback = { fixture.sounds += it }
                scene.onResearchRequested = { _, _, _ -> fixture.inspections++ }
                scene.onPublicationsRequested = { _, _ -> fixture.inspections++ }
            }
            val before = snapshot(game)

            scene.renderHandover(requireNotNull(controller.tableState(false)))

            assertMasked(scene)
            scene.components.filterIsInstance<Button>().forEach(::click)
            scene.components.filterIsInstance<GameCardView>().forEach(::click)
            assertEquals(before, snapshot(game))
            assertTrue(fixture.sounds.isEmpty())
            assertEquals(0, fixture.inspections)
            if (changedPlayerCount) game.faculties.forEach { faculty ->
                assertTrue(scene.components.filterIsInstance<Label>().any { it.text == faculty.name })
            }
        }
    }

    private class Fixture(actionPoints: Int = 2) {
        val root = RootService()
        val game = FacultyGame(listOf(Faculty("Ada"), Faculty("Ben"))).apply {
            faculties.forEach { faculty ->
                faculty.actionPoints = 2
                faculty.handCards += ResearchCard(CardValue.KING, CardSuit.CLUBS)
                faculty.researchActivity.getValue(CardSuit.SPADES).push(ResearchCard(CardValue.TWO, CardSuit.SPADES))
            }
            faculties[0].actionPoints = actionPoints
            faculties[0].handCards += ResearchCard(CardValue.QUEEN, CardSuit.DIAMONDS)
            centralLiterature += ResearchCard(CardValue.ACE, CardSuit.HEARTS)
            repeat(4) { drawStack.push(ResearchCard(CardValue.entries[it], CardSuit.DIAMONDS)) }
        }
        val scene = FacultyGameScene()
        val controller = GameSceneController(root, scene)
        val sounds = mutableListOf<SoundEffect>()
        var inspections = 0
        var endTurnRequests = 0

        init {
            root.currentGame = game
            scene.soundFeedback = { sounds += it }
            scene.onResearchRequested = { _, _, _ -> inspections++ }
            scene.onPublicationsRequested = { _, _ -> inspections++ }
            scene.onEndTurn = {
                endTurnRequests++
                root.gameService.endTurn()
            }
            controller.refreshAfterAction()
            scene.warmUpDrawAnimation()
            scene.preparedDrawWarmup?.let(::finish)
            assertTrue(sounds.isEmpty())
        }
    }

    private data class Snapshot(
        val turn: Int,
        val hands: List<List<ResearchCard>>,
        val actionPoints: List<Int>,
        val researchPoints: List<Int>,
        val research: List<Map<CardSuit, List<ResearchCard>>>,
        val publications: List<List<List<ResearchCard>>>,
        val literature: List<ResearchCard>,
        val deck: List<ResearchCard>,
        val discard: List<ResearchCard>,
        val log: List<String>
    )

    private companion object {
        fun click(button: Button) {
            requireNotNull(button.onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
        }

        fun click(card: GameCardView) {
            requireNotNull(card.components.last().onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
        }

        fun finish(animation: Animation) {
            requireNotNull(animation.onFinished).invoke(AnimationFinishedEvent())
        }

        fun assertMasked(scene: FacultyGameScene) {
            assertTrue(handViews(scene).isEmpty())
            assertTrue(choiceViews(scene).isEmpty())
            assertFalse(drawPileCover(scene).isVisible)
            assertTrue(scene.components.filterIsInstance<Button>().all { it.isDisabled })
            assertTrue(scene.components.filterIsInstance<GameCardView>().all { it.isDisabled })
            assertFalse(scene.components.filterIsInstance<Button>().single { it.text == "Weiter" }.isVisible)
            val animatedLayer = scene.components.first() as Pane<*>
            assertTrue(!animatedLayer.isVisible || animatedLayer.opacity == 0.0 ||
                animatedLayer.components.none { it.isVisible && it.opacity > 0.0 })
        }

        fun handViews(scene: FacultyGameScene): List<GameCardView> = scene.components.filterIsInstance<Pane<*>>()
            .single { it.posY == 794.0 }.components.filterIsInstance<GameCardView>()

        fun choiceViews(scene: FacultyGameScene): List<GameCardView> = scene.components.filterIsInstance<GameCardView>()
            .filter { it.posY in 327.0..335.0 && it.isVisible && it.opacity > 0.0 }

        fun drawPileCover(scene: FacultyGameScene): Label = scene.components.filterIsInstance<Label>()
            .single { (it.visual as? ImageVisual)?.path == "images/card-back.png" }

        fun actionButton(scene: FacultyGameScene, action: GameAction): Button {
            val label = scene.components.filterIsInstance<Label>().single { it.text == action.caption }
            val x = label.posX + label.width / 2
            val y = label.posY + label.height / 2
            return scene.components.filterIsInstance<Button>().single { button ->
                x in button.posX..button.posX + button.width && y in button.posY..button.posY + button.height
            }
        }

        fun assertSameWidgets(expected: List<ComponentView>, actual: List<ComponentView>) {
            assertEquals(expected.size, actual.size)
            expected.indices.forEach { assertSame(expected[it], actual[it]) }
        }

        fun face(card: ResearchCard) = CardFaceState(card.suit, card.value)

        fun snapshot(game: FacultyGame) = Snapshot(
            turn = game.facultyAtTurn,
            hands = game.faculties.map { it.handCards.toList() },
            actionPoints = game.faculties.map { it.actionPoints },
            researchPoints = game.faculties.map { it.researchPoints },
            research = game.faculties.map { faculty -> faculty.researchActivity.mapValues { it.value.peekAll() } },
            publications = game.faculties.map { faculty -> faculty.publications.map { it.toList() } },
            literature = game.centralLiterature.toList(),
            deck = game.drawStack.peekAll(),
            discard = game.discardStack.peekAll(),
            log = game.log.toList()
        )
    }
}
