package gui

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import service.RootService
import tools.aqua.bgw.animation.Animation
import tools.aqua.bgw.animation.MovementAnimation
import tools.aqua.bgw.animation.ParallelAnimation
import tools.aqua.bgw.animation.SequentialAnimation
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.components.uicomponents.TextField
import tools.aqua.bgw.event.AnimationFinishedEvent
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent

/** Tests sound event routing with recording callbacks and no sound device. */
class GameSoundRoutingTest {

    /** Every accepted action gets one travel cue, while rejected, duplicate and external updates do not. */
    @Test
    fun acceptedActionsEmitOneMoveCueAndCompletionOrRejectionNeverReplaysIt() {
        for (action in GameAction.entries) {
            val fixture = Fixture()
            val button = actionButton(fixture.scene, action)
            click(button)
            fixture.clickTarget(action)
            val animation = fixture.animation(action)
            val expected = if (action == GameAction.GAIN_IDEA) {
                listOf(SoundEffect.CLICK, SoundEffect.CARD_MOVE)
            } else {
                listOf(SoundEffect.CLICK, SoundEffect.CLICK, SoundEffect.CARD_MOVE)
            }
            assertEquals(expected, fixture.sounds, action.name)

            click(button)
            fixture.clickTarget(action)
            finish(animation)
            finish(animation)

            assertEquals(expected, fixture.sounds, action.name)
            fixture.controller.refreshAfterAction()
            assertEquals(expected, fixture.sounds, action.name)
            if (action == GameAction.ADJUST_STRATEGY) {
                val choice = fixture.scene.components.filterIsInstance<GameCardView>().first { it.posY == 335.0 }
                click(choice)
                val arrival = requireNotNull(fixture.scene.preparedStrategyAnimation)
                assertEquals(expected + listOf(SoundEffect.CLICK, SoundEffect.CARD_MOVE), fixture.sounds)
                finish(arrival)
                finish(arrival)
                assertEquals(2, fixture.sounds.count { it == SoundEffect.CARD_MOVE })
            }
        }

        val rejected = Fixture()
        click(actionButton(rejected.scene, GameAction.ADVANCE_RESEARCH))
        rejected.active.actionPoints = 0
        rejected.clickTarget(GameAction.ADVANCE_RESEARCH)
        assertNull(rejected.scene.preparedResearchAnimation)
        assertFalse(SoundEffect.CARD_MOVE in rejected.sounds)

        val external = Fixture()
        external.root.playerActionService.useLiterature(external.game.centralLiterature.first())
        assertTrue(external.sounds.isEmpty())
        val unchanged = Fixture()
        unchanged.scene.onTargetSelected = { _, _ -> unchanged.controller.refreshAfterAction() }
        click(actionButton(unchanged.scene, GameAction.USE_LITERATURE))
        unchanged.clickTarget(GameAction.USE_LITERATURE)
        assertEquals(listOf(SoundEffect.CLICK, SoundEffect.CLICK), unchanged.sounds)
    }

    /** A deal cue belongs to one valid card arrival and cannot be replayed by old callbacks. */
    @Test
    fun eachInitialCardArrivalSoundsOnceAndCancelledDealCallbacksStaySilent() {
        val fixture = Fixture()
        val state = requireNotNull(fixture.controller.tableState())
        val start = fixture.scene.prepareGameStart(state)
        val timeline = requireNotNull(fixture.scene.preparedStartAnimation)
        val arrivals = movements(timeline)
        assertEquals(GameStartPresentation(state).steps.size, arrivals.size)
        assertTrue(fixture.sounds.isEmpty())
        start()
        start()
        assertTrue(fixture.sounds.isEmpty())
        arrivals.forEachIndexed { index, arrival ->
            finish(arrival)
            assertEquals(List(index + 1) { SoundEffect.CARD_DEAL }, fixture.sounds)
            finish(arrival)
            assertEquals(index + 1, fixture.sounds.size)
        }
        finish(timeline)
        finish(timeline)
        assertEquals(List(arrivals.size) { SoundEffect.CARD_DEAL }, fixture.sounds)

        val cancelled = Fixture()
        val oldStart = cancelled.scene.prepareGameStart(requireNotNull(cancelled.controller.tableState()))
        val oldTimeline = requireNotNull(cancelled.scene.preparedStartAnimation)
        cancelled.scene.renderHandover(requireNotNull(cancelled.controller.tableState(false)))
        oldStart()
        movements(oldTimeline).forEach(::finish)
        finish(oldTimeline)
        assertTrue(cancelled.sounds.isEmpty())
    }

    /** A victory cue plays once per visible ranking and stops before navigation's click and host callback. */
    @Test
    fun winnerVisibilityAndNavigationStartAndStopVictoryExactlyOnce() {
        for (newGame in listOf(false, true)) {
            val events = mutableListOf<String>()
            val scene = GameoverScene(
                { events += "host:new" },
                { events += "host:quit" }
            )
            scene.soundFeedback = { events += "play:$it" }
            scene.stopSoundFeedback = { events += "stop:$it" }
            scene.showWinners(listOf(1 to Faculty("Ada"), 2 to Faculty("Ben")))
            assertTrue(events.isEmpty())
            requireNotNull(scene.onSceneShown).invoke()
            requireNotNull(scene.onSceneShown).invoke()
            assertEquals(listOf("play:VICTORY"), events)
            scene.showWinners(listOf(1 to Faculty("Carol"), 2 to Faculty("Dave")))
            assertEquals(listOf("play:VICTORY", "stop:VICTORY", "play:VICTORY"), events)
            events.clear()

            click(if (newGame) scene.newGameButton else scene.quitButton)

            assertEquals(listOf("stop:VICTORY", "play:CLICK", if (newGame) "host:new" else "host:quit"), events)
            assertNull(scene.celebrationOverlay)
            events.clear()
            requireNotNull(scene.onSceneHidden).invoke()
            assertTrue(events.isEmpty())
            scene.showWinners(listOf(1 to Faculty("Hidden")))
            assertTrue(events.isEmpty())
            requireNotNull(scene.onSceneShown).invoke()
            assertEquals(listOf("play:VICTORY"), events)
            scene.showWinners(emptyList())
            assertEquals(listOf("play:VICTORY", "stop:VICTORY"), events)
            requireNotNull(scene.onSceneShown).invoke()
            assertEquals(2, events.size)
        }
    }

    /** Menu buttons click before host actions, and editing each active name emits one typing cue. */
    @Test
    fun hotseatAndSetupButtonsEmitOneClickBeforeForwardingTheirAction() {
        val events = mutableListOf<String>()
        val hotseat = HotseatScene("Ada") { events += "ready" }
        hotseat.soundFeedback = { events += it.name }

        click(hotseat.readyButton)

        assertEquals(listOf("CLICK", "ready"), events)
        events.clear()
        val setup = NewGameScene()
        setup.soundFeedback = { events += it.name }
        setup.onStartGame = { names, _ -> events += "start:${names.joinToString()}" }
        val start = setup.components.filterIsInstance<Button>().single { it.text == "Spiel starten" }
        assertTrue(start.isDisabled)
        click(start)
        assertTrue(events.isEmpty())
        click(setup.components.filterIsInstance<Button>().single { it.text == "2" })
        assertEquals(listOf("CLICK"), events)
        events.clear()
        val fields = setup.components.filterIsInstance<TextField>()
        fields[0].text = "Ada"
        fields[1].text = "Ben"
        assertEquals(listOf("TYPING", "TYPING"), events)
        events.clear()
        assertFalse(start.isDisabled)

        click(start)

        assertEquals(listOf("CLICK", "start:Ada, Ben"), events)
    }

    /** Real edits sound once; reorder/refresh, hidden or disabled fields and muted edits stay silent. */
    @Test
    fun nameTypingDistinguishesUserEditsFromProgrammaticChangesAndRespectsMute() {
        val played = mutableListOf<SoundEffect>()
        val output = object : SoundOutput {
            override fun play(effect: SoundEffect) { played += effect }
            override fun stop(effect: SoundEffect) = Unit
            override fun stopAll() = Unit
            override fun close() = Unit
        }
        val audio = GameAudio(output)
        val setup = NewGameScene().apply { soundFeedback = audio::play }
        val fields = setup.components.filterIsInstance<TextField>()
        assertTrue(played.isEmpty())

        fields[0].text = "A"
        fields[0].text = "A"
        fields[0].text = "Ada"
        fields[1].text = "Ben"

        assertEquals(List(3) { SoundEffect.TYPING }, played)
        played.clear()
        click(setup.components.filterIsInstance<Button>().single { it.text == "2" })
        assertEquals(listOf(SoundEffect.CLICK), played)
        played.clear()
        val reorder = setup.components.filterIsInstance<Button>().filter { it.text == "↓" }.minBy { it.posY }
        assertFalse(reorder.isDisabled)

        click(reorder)

        assertEquals(listOf("Ben", "Ada"), fields.take(2).map { it.text })
        assertEquals(listOf(SoundEffect.CLICK), played)
        played.clear()
        fields[3].text = "Hidden name"
        fields[0].isDisabled = true
        fields[0].text = "Disabled edit"
        fields[0].isDisabled = false
        assertTrue(played.isEmpty())
        val mute = AudioControls(audio).createButton()
        click(mute)
        assertTrue(audio.isMuted)

        fields[0].text = "Benji"

        assertEquals("Benji", fields[0].text)
        assertTrue(played.isEmpty())
        audio.toggleMuted()
        assertTrue(played.isEmpty())
        fields[0].text = "Benjamin"
        assertEquals(listOf(SoundEffect.TYPING), played)
        audio.close()
    }

    private class Fixture {
        val root = RootService()
        val game = FacultyGame(listOf(Faculty("Ada"), Faculty("Ben"))).apply {
            faculties.forEach { faculty ->
                faculty.actionPoints = 2
                faculty.handCards += ResearchCard(CardValue.KING, CardSuit.DIAMONDS)
                CardSuit.entries.forEach { faculty.researchActivity.getValue(it).push(ResearchCard(CardValue.TWO, it)) }
            }
            faculties[0].handCards += ResearchCard(CardValue.QUEEN, CardSuit.CLUBS)
            faculties[0].researchActivity.getValue(CardSuit.SPADES).push(ResearchCard(CardValue.THREE, CardSuit.SPADES))
            faculties[0].researchActivity.getValue(CardSuit.SPADES).push(ResearchCard(CardValue.FOUR, CardSuit.SPADES))
            repeat(4) { drawStack.push(ResearchCard(CardValue.entries[it], CardSuit.HEARTS)) }
            centralLiterature += ResearchCard(CardValue.ACE, CardSuit.CLUBS)
            centralLiterature += ResearchCard(CardValue.SEVEN, CardSuit.HEARTS)
        }
        val active = game.faculties[0]
        val scene = FacultyGameScene()
        val controller = GameSceneController(root, scene)
        val sounds = mutableListOf<SoundEffect>()

        init {
            root.currentGame = game
            scene.soundFeedback = { sounds += it }
            controller.refreshAfterAction()
            scene.warmUpDrawAnimation()
            scene.preparedDrawWarmup?.let(::finish)
            assertTrue(sounds.isEmpty())
        }

        fun clickTarget(action: GameAction) {
            when (action) {
                GameAction.GAIN_IDEA -> Unit
                GameAction.ADVANCE_RESEARCH, GameAction.ADJUST_STRATEGY -> {
                    val hand = scene.components.filterIsInstance<Pane<*>>().single { it.posY == 794.0 }
                    hand.components.filterIsInstance<GameCardView>().firstOrNull()?.let(::click)
                }
                GameAction.USE_LITERATURE -> scene.components.filterIsInstance<GameCardView>()
                    .firstOrNull { it.posY in 285.0..293.0 }?.let(::click)
                GameAction.PUBLISH_RESEARCH -> click(pileButton(scene, 410.0, 600.0))
                GameAction.STOP_COMPETITION -> click(pileButton(scene, 489.0, 143.0))
            }
        }

        fun animation(action: GameAction): SequentialAnimation = requireNotNull(when (action) {
            GameAction.GAIN_IDEA -> scene.preparedDrawAnimation
            GameAction.ADVANCE_RESEARCH -> scene.preparedResearchAnimation
            GameAction.ADJUST_STRATEGY -> scene.preparedStrategyAnimation
            GameAction.USE_LITERATURE -> scene.preparedLiteratureAnimation
            GameAction.PUBLISH_RESEARCH -> scene.preparedPublicationAnimation
            GameAction.STOP_COMPETITION -> scene.preparedCompetitionAnimation
        })
    }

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

        fun movements(animation: Animation): List<MovementAnimation<*>> = when (animation) {
            is MovementAnimation<*> -> listOf(animation)
            is SequentialAnimation -> animation.animations.flatMap(::movements)
            is ParallelAnimation -> animation.animations.flatMap(::movements)
            else -> emptyList()
        }

        fun actionButton(scene: FacultyGameScene, action: GameAction): Button {
            val label = scene.components.filterIsInstance<Label>().single { it.text == action.caption }
            val x = label.posX + label.width / 2
            val y = label.posY + label.height / 2
            return scene.components.filterIsInstance<Button>().single { button ->
                x in button.posX..button.posX + button.width && y in button.posY..button.posY + button.height
            }
        }

        fun pileButton(scene: FacultyGameScene, x: Double, y: Double): Button = scene.components
            .filterIsInstance<Button>().single { it.posX == x + 2 && it.posY == y + 2 && it.width == 60.0 }
    }
}
