package gui

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ImageVisual

/** Checks session audio policy and bundled files without opening an audio device. */
class GameAudioTest {

    /** Muting stops current playback, skips new requests and never replays them when unmuted. */
    @Test
    fun muteStopAndCloseKeepRequestsBoundedToAnOpenAudibleSession() {
        val output = RecordingOutput()
        val audio = GameAudio(output)
        assertFalse(audio.isMuted)
        audio.play(SoundEffect.CLICK)
        audio.play(SoundEffect.VICTORY)
        assertEquals(listOf(SoundEffect.CLICK, SoundEffect.VICTORY), output.played)

        audio.toggleMuted()
        audio.play(SoundEffect.CARD_MOVE)
        audio.play(SoundEffect.CARD_DEAL)
        audio.play(SoundEffect.TYPING)
        audio.play(SoundEffect.LAST_ROUND)

        assertTrue(audio.isMuted)
        assertEquals(1, output.stopAllCalls)
        assertEquals(listOf(SoundEffect.CLICK, SoundEffect.VICTORY), output.played)

        audio.toggleMuted()

        assertFalse(audio.isMuted)
        assertEquals(2, output.played.size)
        audio.play(SoundEffect.CARD_MOVE)
        audio.stop(SoundEffect.VICTORY)
        assertEquals(listOf(SoundEffect.VICTORY), output.stopped)
        audio.stopAll()
        assertFalse(audio.isMuted)
        assertEquals(2, output.stopAllCalls)
        audio.close()
        audio.close()
        audio.play(SoundEffect.CLICK)
        audio.toggleMuted()
        audio.stop(SoundEffect.VICTORY)
        audio.stopAll()
        assertEquals(listOf(SoundEffect.CLICK, SoundEffect.VICTORY, SoundEffect.CARD_MOVE), output.played)
        assertEquals(1, output.closeCalls)
        assertEquals(2, output.stopAllCalls)
        assertEquals(1, output.stopped.size)
    }

    /** Optional output failures never escape into a gameplay or navigation callback. */
    @Test
    fun brokenAudioOutputCannotThrowThroughTheSessionController() {
        var playCalls = 0
        var closeCalls = 0
        val broken = object : SoundOutput {
            override fun play(effect: SoundEffect) {
                playCalls++
                error("No audio device")
            }
            override fun stop(effect: SoundEffect) { error("Cannot stop device") }
            override fun stopAll() { error("Cannot reset device") }
            override fun close() {
                closeCalls++
                error("Cannot close device")
            }
        }
        val audio = GameAudio(broken)

        assertDoesNotThrow {
            audio.play(SoundEffect.CLICK)
            audio.stop(SoundEffect.VICTORY)
            audio.stopAll()
            audio.toggleMuted()
        }
        assertTrue(audio.isMuted)
        assertDoesNotThrow {
            audio.toggleMuted()
            audio.play(SoundEffect.CARD_MOVE)
            audio.close()
            audio.close()
            audio.play(SoundEffect.VICTORY)
        }
        assertEquals(2, playCalls)
        assertEquals(1, closeCalls)
    }

    /** All scenes share one icon-only mute state, including controls created while already muted. */
    @Test
    fun muteButtonsSynchronizeAndDisabledControlsDoNotToggleOrPlay() {
        val output = RecordingOutput()
        val audio = GameAudio(output)
        val controls = AudioControls(audio)
        val first = controls.createButton()
        val second = controls.createButton()
        assertIcon(first, "images/audio-on.svg")
        assertIcon(second, "images/audio-on.svg")

        click(first)

        assertTrue(audio.isMuted)
        assertIcon(first, "images/audio-off.svg")
        assertIcon(second, "images/audio-off.svg")
        assertEquals(1, output.stopAllCalls)
        assertTrue(output.played.isEmpty())
        val third = controls.createButton()
        assertIcon(third, "images/audio-off.svg")

        click(second)

        assertFalse(audio.isMuted)
        listOf(first, second, third).forEach { assertIcon(it, "images/audio-on.svg") }
        assertEquals(listOf(SoundEffect.CLICK), output.played)
        third.isDisabled = true
        click(third)
        assertFalse(audio.isMuted)
        assertEquals(listOf(SoundEffect.CLICK), output.played)
        assertEquals(1, output.stopAllCalls)
        audio.close()
    }

    /** Every effect is a complete short PCM WAV that can be decoded without connecting to a speaker. */
    @Test
    fun bundledEffectsHaveValidPcmFramesAndReasonableDurations() {
        assertEquals(6, SoundEffect.entries.size)
        assertEquals(6, SoundEffect.entries.map { it.resource }.toSet().size)
        SoundEffect.entries.forEach { effect ->
            val resource = requireNotNull(javaClass.classLoader.getResource(effect.resource))
            AudioSystem.getAudioInputStream(resource).use { stream ->
                val format = stream.format
                assertTrue(format.encoding == AudioFormat.Encoding.PCM_SIGNED ||
                    format.encoding == AudioFormat.Encoding.PCM_UNSIGNED)
                assertTrue(format.channels in 1..2)
                assertTrue(format.sampleSizeInBits in listOf(8, 16))
                assertTrue(format.sampleRate in 8_000.0f..48_000.0f)
                assertTrue(format.frameRate > 0)
                assertTrue(stream.frameLength > 0)
                val duration = stream.frameLength / format.frameRate.toDouble()
                assertTrue(duration in 0.02..4.0, "Unexpected duration for $effect: $duration")
                assertEquals(stream.frameLength * format.frameSize, stream.readAllBytes().size.toLong())
            }
        }
    }

    private class RecordingOutput : SoundOutput {
        val played = mutableListOf<SoundEffect>()
        val stopped = mutableListOf<SoundEffect>()
        var stopAllCalls = 0
        var closeCalls = 0
        override fun play(effect: SoundEffect) { played += effect }
        override fun stop(effect: SoundEffect) { stopped += effect }
        override fun stopAll() { stopAllCalls++ }
        override fun close() { closeCalls++ }
    }

    private companion object {
        fun assertIcon(button: Button, path: String) {
            assertEquals("", button.text)
            assertEquals(path, (button.visual as ImageVisual).path)
            assertEquals(1368.0, button.posX)
            assertEquals(844.0, button.posY)
            assertEquals(48.0, button.width)
            assertEquals(44.0, button.height)
        }

        fun click(button: Button) {
            requireNotNull(button.onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0, 0))
        }
    }
}
