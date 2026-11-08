package gui

import entity.FacultyGame
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import service.RootService
import tools.aqua.bgw.animation.Animation
import tools.aqua.bgw.animation.DelayAnimation
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.Scene
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ImageVisual

/** Exercises the one-second warning with manual scheduling and no sleeps or audio devices. */
class LastRoundNoticeTest {
    /** The centered warning passes pointer input through and hides on its independent one-second deadline. */
    @Test
    fun aCenteredPassThroughNoticeExpiresAfterExactlyOneScheduledSecond() {
        val scheduler = ManualScheduler()
        val notice = LastRoundNotice(scheduler::schedule)
        assertFalse(notice.view.isVisible)
        assertTrue(scheduler.tasks.isEmpty())
        assertTrue(notice.view.isDisabled)
        assertTrue(notice.view.components.all { it.isDisabled })
        assertEquals(720.0, notice.view.posX + notice.view.width / 2)
        assertEquals(450.0, notice.view.posY + notice.view.height / 2)
        assertTrue(notice.view.components.any { it.visual is ImageVisual })
        assertTrue(notice.view.components.any { it.text == "Schlussrunde" })

        notice.show()

        assertTrue(notice.view.isVisible)
        assertEquals(1, scheduler.tasks.size)
        assertEquals(1000L, scheduler.tasks.single().delayMillis)
        assertFalse(scheduler.tasks.single().cancelled)
        scheduler.tasks.single().fire()
        assertFalse(notice.view.isVisible)
        scheduler.tasks.single().fire()
        assertFalse(notice.view.isVisible)
        assertEquals(1, scheduler.tasks.size)

        notice.show()
        val old = scheduler.tasks.last()
        notice.dismiss()
        assertTrue(old.cancelled)
        assertFalse(notice.view.isVisible)
        old.fire()
        assertFalse(notice.view.isVisible)

        notice.show()
        val current = scheduler.tasks.last()
        assertEquals(1000L, current.delayMillis)
        old.fire()
        assertTrue(notice.view.isVisible)
        current.fire()
        assertFalse(notice.view.isVisible)
        notice.dismiss()
        notice.dismiss()
        assertEquals(3, scheduler.tasks.size)
    }

    /** A full table refresh retains both the warning root and its original independent deadline. */
    @Test
    fun ordinaryLastRoundRefreshesAndGlobalAnimationStopsDoNotRestartTheWarning() {
        val fixture = Fixture(muted = true)
        val view = fixture.notice.view
        val timeout = fixture.scheduler.tasks.single()
        assertTrue(view.isVisible)
        assertTrue(view in fixture.scene.components)
        assertTrue(fixture.sounds.isEmpty())

        repeat(3) { fixture.controller.refreshAfterAction() }
        fixture.scene.stopAllAnimations()

        assertSame(view, fixture.scene.lastRoundNotice.view)
        assertTrue(view in fixture.scene.components)
        assertTrue(view.isVisible)
        assertSame(timeout, fixture.scheduler.tasks.single())
        assertFalse(timeout.cancelled)
        timeout.fire()
        assertFalse(view.isVisible)
        fixture.audio.toggleMuted()
        fixture.controller.refreshAfterAction()
        assertFalse(view.isVisible)
        assertEquals(1, fixture.scheduler.tasks.size)
        assertTrue(fixture.sounds.isEmpty())
    }

    /** Showing, expiring or dismissing the warning does not add BGW animations or unlock a moving card. */
    @Test
    fun noticePresentationCannotStopOrUnlockAnAcceptedResearchFlight() {
        val fixture = Fixture()
        fixture.scene.dismissLastRoundNotice()
        fixture.sounds.clear()
        click(actionButton(fixture.scene))
        val hand = fixture.scene.components.filterIsInstance<Pane<*>>().single { it.posY == 794.0 }
        val selected = hand.components.filterIsInstance<GameCardView>().first()
        requireNotNull(selected.components.last().onMouseClicked)
            .invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
        val timeline = requireNotNull(fixture.scene.preparedResearchAnimation)
        val ready = nativeAnimations(fixture.scene).filterIsInstance<DelayAnimation>().last { it.duration == 16 }
        requireNotNull(ready.onFinished).invoke(AnimationFinishedEvent())
        val native = nativeAnimations(fixture.scene)
        val committed = gameContents(fixture.game)
        assertTrue(timeline.isRunning)
        assertTrue(actionButton(fixture.scene).isDisabled)

        fixture.scene.showLastRoundNotice()
        assertTrue(fixture.notice.view.isVisible)
        assertEquals(1000L, fixture.scheduler.tasks.last().delayMillis)
        assertSame(timeline, fixture.scene.preparedResearchAnimation)
        assertEquals(native, nativeAnimations(fixture.scene))
        fixture.scheduler.tasks.last().fire()
        fixture.scene.dismissLastRoundNotice()

        assertFalse(fixture.notice.view.isVisible)
        assertSame(timeline, fixture.scene.preparedResearchAnimation)
        assertTrue(timeline.isRunning)
        assertTrue(actionButton(fixture.scene).isDisabled)
        assertEquals(native, nativeAnimations(fixture.scene))
        assertEquals(committed, gameContents(fixture.game))
        assertEquals(1, fixture.sounds.count { it == SoundEffect.LAST_ROUND })
    }

    /** Navigation invalidates the old timer while preserving the retained notice for later games. */
    @Test
    fun handoverNormalGameStartupAndExplicitHideDismissWithoutStaleResurrection() {
        for (destination in listOf("handover", "normal", "start", "hide")) {
            val fixture = Fixture()
            val timeout = fixture.scheduler.tasks.single()
            when (destination) {
                "handover" -> fixture.scene.renderHandover(requireNotNull(fixture.controller.tableState(false)))
                "normal" -> {
                    fixture.root.currentGame = researchPreviewGame()
                    fixture.controller.refreshAfterAction()
                }
                "start" -> fixture.scene.prepareGameStart(GameTableStateMapper.from(researchPreviewGame()))
                else -> fixture.scene.dismissLastRoundNotice()
            }
            assertFalse(fixture.notice.view.isVisible, destination)
            assertTrue(timeout.cancelled, destination)
            assertSame(fixture.notice, fixture.scene.lastRoundNotice)
            timeout.fire()
            timeout.fire()
            assertFalse(fixture.notice.view.isVisible, destination)
            assertEquals(1, fixture.scheduler.tasks.size)
            assertEquals(listOf(SoundEffect.LAST_ROUND), fixture.sounds)
        }
    }

    private class ManualScheduler {
        class Task(val delayMillis: Long, private val action: () -> Unit) {
            var cancelled = false
            // Deliberately permit cancelled callbacks to model work already queued on the GUI thread.
            fun fire() = action()
        }
        val tasks = mutableListOf<Task>()
        fun schedule(delayMillis: Long, action: () -> Unit): () -> Unit {
            val task = Task(delayMillis, action)
            tasks += task
            return { task.cancelled = true }
        }
    }

    private class Fixture(muted: Boolean = false) {
        val scheduler = ManualScheduler()
        val notice = LastRoundNotice(scheduler::schedule)
        val scene = FacultyGameScene().also { scene ->
            // Inject the documented helper boundary before the scene attaches its persistent root.
            FacultyGameScene::class.java.getDeclaredField("lastRoundNotice").apply { isAccessible = true }
                .set(scene, notice)
        }
        val root = RootService()
        val game = researchPreviewGame(3)
        val sounds = mutableListOf<SoundEffect>()
        val audio = GameAudio(object : SoundOutput {
            override fun play(effect: SoundEffect) { sounds += effect }
            override fun stop(effect: SoundEffect) = Unit
            override fun stopAll() = Unit
            override fun close() = Unit
        })
        val controller = GameSceneController(root, scene)

        init {
            root.currentGame = game
            if (muted) audio.toggleMuted()
            scene.soundFeedback = audio::play
            controller.refreshAfterAction()
        }
    }

    private companion object {
        fun click(button: Button) = requireNotNull(button.onMouseClicked)
            .invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
        fun nativeAnimations(scene: FacultyGameScene): List<Animation> {
            val field = Scene::class.java.getDeclaredField("animations").apply { isAccessible = true }
            return (field.get(scene) as Iterable<*>).filterIsInstance<Animation>()
        }
        fun actionButton(scene: FacultyGameScene): Button {
            val caption = scene.components.filterIsInstance<Label>().single {
                it.text == GameAction.ADVANCE_RESEARCH.caption
            }
            val x = caption.posX + caption.width / 2
            val y = caption.posY + caption.height / 2
            return scene.components.filterIsInstance<Button>().single {
                x in it.posX..it.posX + it.width && y in it.posY..it.posY + it.height
            }
        }
        fun gameContents(game: FacultyGame): List<Any> = listOf(
            game.facultyAtTurn, game.endgameTurnsLeft, game.log.toList(), game.centralLiterature.toList(),
            game.drawStack.peekAll(), game.discardStack.peekAll(), game.faculties.map { faculty ->
                listOf(faculty.actionPoints, faculty.handCards.toList(),
                    faculty.researchActivity.mapValues { it.value.peekAll() })
            }
        )
    }
}
