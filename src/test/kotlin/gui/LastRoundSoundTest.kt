package gui

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import service.RootService

/** Final-round audio follows accepted game state and stays independent of table presentation and mute state. */
class LastRoundSoundTest {
    /** Idea and research draws announce exhaustion after the refreshed table, rather than on a normal earlier draw. */
    @Test
    fun ideaAndResearchAnnounceOnlyWhenTheirLastDeckCardIsDrawn() {
        for (action in listOf(GameAction.GAIN_IDEA, GameAction.ADVANCE_RESEARCH)) {
            val fixture = Fixture(game(drawCount = 2))
            assertTrue(fixture.sounds.isEmpty())

            fixture.perform(action)

            assertEquals(1, fixture.game().drawStack.size)
            assertEquals(1, fixture.game().faculties.first().actionPoints)
            assertFalse(fixture.displayed.last().lastRound)
            assertTrue(fixture.sounds.isEmpty())

            fixture.perform(action)

            assertTrue(fixture.game().drawStack.isEmpty())
            assertEquals(0, fixture.game().faculties.first().actionPoints)
            assertEquals(2, fixture.game().log.size)
            assertTrue(fixture.displayed.last().lastRound)
            assertEquals(listOf(SoundEffect.LAST_ROUND), fixture.sounds)
            fixture.repeatPresentation()
            assertEquals(listOf(SoundEffect.LAST_ROUND), fixture.sounds)
        }
    }

    /** Strategy can consume its last one or two cards before the player has completed the choice. */
    @Test
    fun strategyAnnouncesDuringTheOfferAndDoesNotReplayOnCompletion() {
        for (drawCount in 1..2) {
            val fixture = Fixture(game(drawCount))
            fixture.perform(GameAction.ADJUST_STRATEGY)

            assertTrue(fixture.game().drawStack.isEmpty())
            assertTrue(fixture.root.playerActionService.isAdjustingStrategy)
            assertEquals(drawCount, fixture.root.playerActionService.strategyChoices.size)
            assertEquals(2, fixture.game().faculties.first().actionPoints)
            assertTrue(fixture.game().log.isEmpty())
            assertEquals(listOf(SoundEffect.LAST_ROUND), fixture.sounds)
            fixture.controller.refreshAfterAction()

            requireNotNull(fixture.scene.onTargetSelected)
                .invoke(GameAction.ADJUST_STRATEGY, GameTarget.Drawn(0))

            assertFalse(fixture.root.playerActionService.isAdjustingStrategy)
            assertEquals(1, fixture.game().faculties.first().actionPoints)
            assertEquals(1, fixture.game().log.size)
            fixture.repeatPresentation()
            assertEquals(listOf(SoundEffect.LAST_ROUND), fixture.sounds)
        }
    }

    /** Literature spends AP without drawing; rejected requests do not change the deck or announce a round. */
    @Test
    fun literatureUseAndRejectedDrawsCannotAnnounceExhaustion() {
        val literature = Fixture(game(drawCount = 1))
        val lastCard = literature.game().drawStack.peek()
        literature.perform(GameAction.USE_LITERATURE)
        assertSame(lastCard, literature.game().drawStack.peek())
        assertEquals(0, literature.game().faculties.first().actionPoints)
        assertFalse(literature.displayed.last().lastRound)
        literature.repeatPresentation()
        assertTrue(literature.sounds.isEmpty())

        val rejected = Fixture(game(drawCount = 1, actionPoints = 0))
        val before = rejected.game().drawStack.peekAll()
        rejected.perform(GameAction.GAIN_IDEA)
        rejected.perform(GameAction.ADVANCE_RESEARCH)
        rejected.perform(GameAction.ADJUST_STRATEGY)
        assertEquals(before, rejected.game().drawStack.peekAll())
        assertTrue(rejected.game().log.isEmpty())
        rejected.repeatPresentation()
        assertTrue(rejected.sounds.isEmpty())
    }

    /** Repeated refreshes and handover snapshots cannot replay the cue, while each new game gets its own latch. */
    @Test
    fun newGameIdentityRearmsTheChimeWithOrWithoutAnEarlierNormalRefresh() {
        val fixture = Fixture(game(drawCount = 1))
        fixture.perform(GameAction.GAIN_IDEA)
        fixture.repeatPresentation()
        assertEquals(listOf(SoundEffect.LAST_ROUND), fixture.sounds)

        fixture.root.currentGame = game(drawCount = 2)
        fixture.controller.refreshAfterAction()
        fixture.perform(GameAction.GAIN_IDEA)
        assertEquals(1, fixture.sounds.size)
        fixture.perform(GameAction.GAIN_IDEA)
        fixture.repeatPresentation()
        assertEquals(List(2) { SoundEffect.LAST_ROUND }, fixture.sounds)

        // Normal game start has its own refresh event; the controller may first observe this game on exhaustion.
        fixture.root.currentGame = game(drawCount = 1)
        fixture.perform(GameAction.GAIN_IDEA)
        fixture.repeatPresentation()
        assertEquals(List(3) { SoundEffect.LAST_ROUND }, fixture.sounds)
    }

    /** Muting consumes the once-per-game notification without queuing it for a later unmute. */
    @Test
    fun aMutedLastDrawIsSkippedAndUnmutingDoesNotReplayIt() {
        val fixture = Fixture(game(drawCount = 1))
        val output = RecordingOutput()
        val audio = GameAudio(output)
        fixture.scene.soundFeedback = audio::play
        audio.toggleMuted()

        fixture.perform(GameAction.GAIN_IDEA)
        fixture.repeatPresentation()
        assertTrue(output.played.isEmpty())
        audio.toggleMuted()
        fixture.repeatPresentation()
        assertTrue(output.played.isEmpty())

        fixture.root.currentGame = game(drawCount = 1)
        fixture.perform(GameAction.GAIN_IDEA)
        fixture.repeatPresentation()
        assertEquals(listOf(SoundEffect.LAST_ROUND), output.played)
        audio.close()
    }

    /** A display callback can supersede or finish a game before optional feedback is dispatched. */
    @Test
    fun aSupersededOrFinishedDisplayCannotAnnounceTheOldGame() {
        for (replaceGame in listOf(false, true)) {
            val fixture = Fixture(game(drawCount = 1))
            val original = fixture.game()
            fixture.afterDisplay = { state ->
                if (state.lastRound) {
                    if (replaceGame) fixture.root.currentGame = game(drawCount = 1)
                    else original.endgameTurnsLeft = 0
                }
            }

            fixture.perform(GameAction.GAIN_IDEA)

            assertTrue(original.drawStack.isEmpty())
            assertTrue(fixture.sounds.isEmpty())
            fixture.afterDisplay = {}
            if (replaceGame) {
                fixture.perform(GameAction.GAIN_IDEA)
                assertEquals(listOf(SoundEffect.LAST_ROUND), fixture.sounds)
            } else {
                fixture.controller.refreshAfterAction()
                assertTrue(fixture.sounds.isEmpty())
            }
        }
    }

    /** Loaded or preview games may already be in their last round when their table is first observed. */
    @Test
    fun anInitiallyDepletedGameAnnouncesOnceOnItsFirstRefresh() {
        val fixture = Fixture(game(drawCount = 0))
        assertEquals(listOf(SoundEffect.LAST_ROUND), fixture.sounds)
        fixture.repeatPresentation()
        assertEquals(listOf(SoundEffect.LAST_ROUND), fixture.sounds)
    }

    private class Fixture(initialGame: FacultyGame) {
        val root = RootService()
        val scene = FacultyGameScene()
        val sounds = mutableListOf<SoundEffect>()
        val displayed = mutableListOf<GameTableState>()
        var afterDisplay: (GameTableState) -> Unit = {}
        val controller = GameSceneController(root, scene) { state ->
            scene.render(state)
            displayed += state
            afterDisplay(state)
        }

        init {
            root.currentGame = initialGame
            scene.soundFeedback = { effect ->
                if (effect == SoundEffect.LAST_ROUND) assertTrue(displayed.last().lastRound)
                sounds += effect
            }
            controller.refreshAfterAction()
        }

        fun game(): FacultyGame = requireNotNull(root.currentGame)
        fun perform(action: GameAction) {
            if (action == GameAction.GAIN_IDEA) requireNotNull(scene.onGainIdea).invoke()
            else requireNotNull(scene.onTargetSelected).invoke(action,
                if (action == GameAction.USE_LITERATURE) GameTarget.Literature(0) else GameTarget.Hand(0))
        }
        fun repeatPresentation() {
            repeat(3) { controller.refreshAfterAction() }
            scene.renderHandover(requireNotNull(controller.tableState(showActiveHand = false)))
            scene.render(requireNotNull(controller.tableState()))
            controller.refreshAfterAction()
        }
    }

    private class RecordingOutput : SoundOutput {
        val played = mutableListOf<SoundEffect>()
        override fun play(effect: SoundEffect) { played += effect }
        override fun stop(effect: SoundEffect) = Unit
        override fun stopAll() = Unit
        override fun close() = Unit
    }

    private companion object {
        fun game(drawCount: Int, actionPoints: Int = 2): FacultyGame {
            val active = Faculty("Ada").apply {
                this.actionPoints = actionPoints
                handCards += ResearchCard(CardValue.TWO, CardSuit.SPADES)
                handCards += ResearchCard(CardValue.THREE, CardSuit.HEARTS)
            }
            return FacultyGame(listOf(active, Faculty("Ben"))).apply {
                centralLiterature += ResearchCard(CardValue.QUEEN, CardSuit.CLUBS)
                repeat(drawCount) { drawStack.push(ResearchCard(CardValue.entries[it + 4], CardSuit.DIAMONDS)) }
            }
        }
    }
}
