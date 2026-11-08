package gui

import java.lang.reflect.Proxy
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.Clip
import javax.sound.sampled.Control
import javax.sound.sampled.DataLine
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Exercises cold-device audio requests with fake clips, a virtual clock and explicit worker barriers. */
class JavaSoundOutputTest {

    /** A first key pressed during device loading survives the ordinary 250 ms age limit. */
    @Test
    fun theFirstTypingRequestWaitsForSilentWarmupAndPlaysBeforeOtherEffectsLoad() {
        val harness = Harness()
        try {
            await(harness.typingLoaderEntered, "The first typing voice must load first")
            harness.output.play(SoundEffect.TYPING)
            harness.clock.set(500_000_000L)
            harness.releaseTypingLoader.countDown()

            await(harness.typing.started, "The first cold typing request was lost")
            await(harness.otherLoaderEntered, "The worker must continue preloading after the typing cue")

            assertEquals(1, harness.typing.startCount.get())
            assertEquals(1, harness.primer.loopCount.get())
            assertEquals(Clip.LOOP_CONTINUOUSLY, harness.primer.lastLoopArgument.get())
            assertTrue(harness.events.indexOf("loop:PRIMER") < harness.events.indexOf("start:TYPING-0"))
            assertTrue(harness.events.indexOf("start:TYPING-0") < harness.events.indexOf("load:CLICK:0"))
            assertFalse(harness.events.any { it.startsWith("start:") && it != "start:TYPING-0" })
        } finally {
            harness.closeAndAwait()
        }
    }

    /** The first user key also survives a slow later voice load after the typing line is already warm. */
    @Test
    fun theFirstTypingRequestDuringLaterPreloadingKeepsItsStartupGrace() {
        val harness = Harness()
        try {
            await(harness.typingLoaderEntered, "The first typing voice must begin loading")
            harness.releaseTypingLoader.countDown()
            await(harness.otherLoaderEntered, "The later CLICK voice must hold background preloading")
            assertEquals(1, harness.primer.loopCount.get())
            assertEquals(0, harness.typing.startCount.get())

            harness.output.play(SoundEffect.TYPING)
            harness.clock.set(500_000_000L)
            harness.releaseOtherLoader.countDown()

            await(harness.typing.started, "A first key during later preloading was aged out")
            await(harness.nextTypingLoaderEntered, "The worker must continue with the next preload voice")
            assertEquals(1, harness.typing.startCount.get())
            assertTrue(harness.events.indexOf("start:TYPING-0") < harness.events.indexOf("load:TYPING:1"))
        } finally {
            harness.closeAndAwait()
        }
    }

    /** Startup retains only the latest typing tick, and an abandoned tick expires after its bounded grace period. */
    @Test
    fun startupTypingBurstsCoalesceWithoutReplayingOldKeystrokes() {
        for (expired in listOf(false, true)) {
            val harness = Harness()
            try {
                await(harness.typingLoaderEntered, "The typing factory must be held during the burst")
                repeat(100) { index ->
                    harness.clock.set(index * 40_000_000L)
                    harness.output.play(SoundEffect.TYPING)
                }
                harness.clock.set(if (expired) 7_000_000_000L else 4_460_000_000L)
                harness.releaseTypingLoader.countDown()

                await(harness.otherLoaderEntered, "Startup requests must drain before other effects load")

                assertEquals(if (expired) 0 else 1, harness.typing.startCount.get())
                assertEquals(if (expired) 0 else 1, harness.events.count { it.startsWith("start:TYPING-") })
            } finally {
                harness.closeAndAwait()
            }
        }
    }

    /** Muting during loading cancels the waiting key; a later unmute plays only the new explicit request. */
    @Test
    fun mutingBeforeStartupCompletesDiscardsPendingTypingWithoutReplayingItOnUnmute() {
        val harness = Harness()
        val audio = GameAudio(harness.output)
        try {
            await(harness.typingLoaderEntered, "The cold typing loader must be blocked")
            audio.play(SoundEffect.TYPING)
            audio.toggleMuted()
            assertTrue(audio.isMuted)
            harness.clock.set(500_000_000L)
            harness.releaseTypingLoader.countDown()

            await(harness.otherLoaderEntered, "The queued stop must be processed before loading other voices")
            assertEquals(0, harness.typing.startCount.get())
            audio.toggleMuted()
            assertFalse(audio.isMuted)
            audio.play(SoundEffect.CLICK)
            harness.releaseOtherLoader.countDown()

            await(harness.click.started, "A new request after unmuting must still work")

            assertEquals(1, harness.click.startCount.get())
            assertEquals(0, harness.events.count { it.startsWith("start:TYPING-") })
        } finally {
            harness.closeAndAwait()
            audio.close()
        }
    }

    /** Closing during either startup factory releases every returned voice without starting or looping it. */
    @Test
    fun closingDuringStartupFactoriesCancelsPlaybackAndReleasesReturnedResources() {
        for (blockPrimer in listOf(false, true)) {
            val events = CopyOnWriteArrayList<String>()
            val typing = RecordingClip("TYPING", events)
            val primer = RecordingClip("PRIMER", events)
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            val primerLoads = AtomicInteger()
            val otherLoads = AtomicInteger()
            val output = JavaSoundOutput(
                loadClip = { effect ->
                    if (effect == SoundEffect.TYPING) {
                        if (!blockPrimer) {
                            entered.countDown()
                            waitForFactoryRelease(release)
                        }
                        typing.clip
                    } else {
                        otherLoads.incrementAndGet()
                        null
                    }
                },
                loadSilence = {
                    primerLoads.incrementAndGet()
                    entered.countDown()
                    waitForFactoryRelease(release)
                    primer.clip
                },
                nanoTime = { 0L }
            )
            try {
                await(entered, "The selected startup factory must block")
                output.play(SoundEffect.TYPING)
                output.close()
                output.close()
                output.play(SoundEffect.CLICK)
                release.countDown()

                await(typing.closed, "The returned typing clip must close after cancellation")
                if (blockPrimer) await(primer.closed, "A returned primer must close after cancellation")

                assertEquals(0, typing.startCount.get())
                assertEquals(0, primer.loopCount.get())
                assertEquals(1, typing.closeCount.get())
                assertEquals(if (blockPrimer) 1 else 0, primerLoads.get())
                assertEquals(if (blockPrimer) 1 else 0, primer.closeCount.get())
                assertEquals(0, otherLoads.get())
            } finally {
                release.countDown()
                output.close()
            }
        }
    }

    /** A device-opening failure is optional feedback failure and releases any voice already opened. */
    @Test
    fun initialClipAndPrimerFactoryFailuresRemainQuietAndCleanUp() {
        for (failPrimer in listOf(false, true)) {
            val events = CopyOnWriteArrayList<String>()
            val typing = RecordingClip("TYPING", events)
            val failureReached = CountDownLatch(1)
            val loadCalls = AtomicInteger()
            val output = JavaSoundOutput(
                loadClip = {
                    loadCalls.incrementAndGet()
                    if (!failPrimer) {
                        failureReached.countDown()
                        error("Audio device unavailable")
                    }
                    typing.clip
                },
                loadSilence = {
                    failureReached.countDown()
                    error("Cannot open silent primer")
                },
                nanoTime = { 0L }
            )
            try {
                output.play(SoundEffect.TYPING)
                await(failureReached, "The injected device failure must be reached")
                if (failPrimer) await(typing.closed, "Failure must close the previously opened voice")

                assertDoesNotThrow {
                    output.play(SoundEffect.CLICK)
                    output.stop(SoundEffect.TYPING)
                    output.stopAll()
                    output.close()
                    output.close()
                }
                assertEquals(1, loadCalls.get())
                assertEquals(0, typing.startCount.get())
                assertEquals(if (failPrimer) 1 else 0, typing.closeCount.get())
            } finally {
                output.close()
            }
        }
    }

    /** Holds the first typing factory and the first later factory around the startup queue drain. */
    private class Harness {
        val events = CopyOnWriteArrayList<String>()
        val clock = AtomicLong()
        val typingLoaderEntered = CountDownLatch(1)
        val releaseTypingLoader = CountDownLatch(1)
        val otherLoaderEntered = CountDownLatch(1)
        val releaseOtherLoader = CountDownLatch(1)
        val nextTypingLoaderEntered = CountDownLatch(1)
        val typing = RecordingClip("TYPING-0", events)
        val click = RecordingClip("CLICK-0", events)
        val primer = RecordingClip("PRIMER", events)
        private val primerLoaded = AtomicBoolean()
        private val otherFactoryHeld = AtomicBoolean()
        private val counts = mutableMapOf<SoundEffect, Int>()
        private val returnedClips = CopyOnWriteArrayList<RecordingClip>()
        val output = JavaSoundOutput(
            loadClip = { effect ->
                val index = counts[effect] ?: 0
                counts[effect] = index + 1
                events += "load:$effect:$index"
                if (effect == SoundEffect.TYPING && index == 1) nextTypingLoaderEntered.countDown()
                if (effect == SoundEffect.TYPING && index == 0) {
                    typingLoaderEntered.countDown()
                    waitForFactoryRelease(releaseTypingLoader)
                } else if (effect != SoundEffect.TYPING && otherFactoryHeld.compareAndSet(false, true)) {
                    otherLoaderEntered.countDown()
                    waitForFactoryRelease(releaseOtherLoader)
                }
                val voice = when {
                    effect == SoundEffect.TYPING && index == 0 -> typing
                    effect == SoundEffect.CLICK && index == 0 -> click
                    else -> RecordingClip("$effect-$index", events)
                }
                returnedClips += voice
                voice.clip
            },
            loadSilence = {
                events += "load:PRIMER"
                primerLoaded.set(true)
                returnedClips += primer
                primer.clip
            },
            nanoTime = clock::get
        )

        fun closeAndAwait() {
            releaseTypingLoader.countDown()
            releaseOtherLoader.countDown()
            output.close()
            await(typing.closed, "The first voice must be released")
            if (primerLoaded.get()) await(primer.closed, "The silent keepalive must be released")
            assertTrue(returnedClips.all { it.closeCount.get() == 1 })
        }
    }

    /** Only the small Clip surface used by the worker is simulated; no mixer or file is opened. */
    private class RecordingClip(private val name: String, private val events: MutableList<String>) {
        val started = CountDownLatch(1)
        val closed = CountDownLatch(1)
        val startCount = AtomicInteger()
        val closeCount = AtomicInteger()
        val loopCount = AtomicInteger()
        val lastLoopArgument = AtomicInteger()
        private val running = AtomicBoolean()
        private val format = AudioFormat(44_100.0f, 16, 1, true, false)
        val clip: Clip = Proxy.newProxyInstance(Clip::class.java.classLoader, arrayOf(Clip::class.java)) {
                proxy, method, arguments ->
            when (method.name) {
                "start" -> {
                    events += "start:$name"
                    startCount.incrementAndGet()
                    running.set(true)
                    started.countDown()
                    null
                }
                "loop" -> {
                    events += "loop:$name"
                    loopCount.incrementAndGet()
                    lastLoopArgument.set(arguments[0] as Int)
                    running.set(true)
                    null
                }
                "stop" -> {
                    events += "stop:$name"
                    running.set(false)
                    null
                }
                "close" -> {
                    events += "close:$name"
                    running.set(false)
                    closeCount.incrementAndGet()
                    closed.countDown()
                    null
                }
                "isRunning", "isActive" -> running.get()
                "isOpen" -> closeCount.get() == 0
                "getFormat" -> format
                "getLineInfo" -> DataLine.Info(Clip::class.java, format)
                "getControls" -> emptyArray<Control>()
                "isControlSupported" -> false
                "toString" -> "RecordingClip($name)"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === arguments[0]
                else -> when (method.returnType) {
                    java.lang.Boolean.TYPE -> false
                    java.lang.Integer.TYPE -> 0
                    java.lang.Long.TYPE -> 0L
                    java.lang.Float.TYPE -> 0.0f
                    java.lang.Double.TYPE -> 0.0
                    else -> null
                }
            }
        } as Clip
    }

    private companion object {
        fun await(latch: CountDownLatch, reason: String) {
            assertTrue(latch.await(5, TimeUnit.SECONDS), reason)
        }

        fun waitForFactoryRelease(latch: CountDownLatch) {
            check(latch.await(5, TimeUnit.SECONDS)) { "Test did not release the audio factory" }
        }
    }
}
