package gui

import java.util.EnumMap
import java.util.concurrent.LinkedBlockingDeque
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip
import javax.sound.sampled.FloatControl

/**
 * Reuses a bounded set of Java Sound clips on one daemon worker.
 *
 * Loading, rewinding, playing and closing happen off the UI thread.
 * Startup typing keeps one recent request while the device warms silently.
 * Other stale requests are discarded instead of accumulating behind device
 * initialization. Busy voices finish naturally, and typing bursts are limited
 * to one tick per 35 ms.
 */
internal class JavaSoundOutput(
    private val loadClip: (SoundEffect) -> Clip? = ::openSoundClip,
    private val loadSilence: () -> Clip? = ::openSilentClip,
    private val nanoTime: () -> Long = System::nanoTime
) : SoundOutput {
    private sealed interface Command
    private data class Play(
        val effect: SoundEffect,
        val epoch: Long,
        val effectEpoch: Long,
        val requestedAt: Long,
        val startupTyping: Boolean
    ) : Command
    private data class Stop(val effect: SoundEffect) : Command
    private object StopAll : Command
    private object Close : Command

    private val gate = Any()
    private val commands = LinkedBlockingDeque<Command>(32)
    private val pools = EnumMap<SoundEffect, MutableList<Clip>>(SoundEffect::class.java)
    private val pendingLoads = mutableListOf(
        SoundEffect.TYPING, SoundEffect.CLICK, SoundEffect.TYPING, SoundEffect.CLICK,
        SoundEffect.CARD_MOVE, SoundEffect.CARD_MOVE, SoundEffect.CARD_MOVE,
        SoundEffect.CARD_DEAL, SoundEffect.CARD_DEAL, SoundEffect.CARD_DEAL,
        SoundEffect.VICTORY, SoundEffect.LAST_ROUND
    )
    private val effectEpochs = LongArray(SoundEffect.entries.size)
    private var epoch = 0L
    private var lastTypingRequestedAt: Long? = null
    private var lastTypingStartedAt: Long? = null
    private var silence: Clip? = null

    @Volatile private var preloadComplete = false
    @Volatile private var closed = false

    init {
        Thread(::runWorker, "SoPra game audio").apply {
            isDaemon = true
            start()
        }
    }

    /** Queues bounded feedback, retaining only the latest typing request during startup. */
    override fun play(effect: SoundEffect) {
        synchronized(gate) {
            if (closed) return
            val requestedAt = nanoTime()
            val previousTyping = lastTypingRequestedAt
            if (effect == SoundEffect.TYPING && previousTyping != null &&
                requestedAt - previousTyping < MINIMUM_TYPING_INTERVAL_NANOS
            ) return
            val startupTyping = effect == SoundEffect.TYPING && !preloadComplete
            if (startupTyping) commands.removeIf { it is Play && it.effect == SoundEffect.TYPING }
            val accepted = commands.offerLast(
                Play(effect, epoch, effectEpochs[effect.ordinal], requestedAt, startupTyping)
            )
            if (accepted && effect == SoundEffect.TYPING) lastTypingRequestedAt = requestedAt
        }
    }

    /** Prioritizes stopping this effect and discards its waiting play requests. */
    override fun stop(effect: SoundEffect) {
        synchronized(gate) {
            if (closed) return
            effectEpochs[effect.ordinal]++
            commands.removeIf { command ->
                (command is Play && command.effect == effect) || (command is Stop && command.effect == effect)
            }
            enqueueControl(Stop(effect))
        }
    }

    /** Invalidates earlier work before the worker stops all active voices. */
    override fun stopAll() {
        synchronized(gate) {
            if (closed) return
            epoch++
            commands.clear()
            commands.offerFirst(StopAll)
        }
    }

    /** Wakes the worker for asynchronous cleanup without waiting on the UI thread. */
    override fun close() {
        synchronized(gate) {
            if (closed) return
            closed = true
            preloadComplete = false
            epoch++
            commands.clear()
            commands.offerFirst(Close)
        }
    }

    private fun enqueueControl(command: Command) {
        while (!commands.offerFirst(command)) {
            val oldPlay = commands.lastOrNull { it is Play } ?: return
            commands.remove(oldPlay)
        }
    }

    private fun runWorker() {
        try {
            prepareDevice()
            while (!closed) {
                val waiting = commands.pollFirst()
                if (waiting == null && pendingLoads.isNotEmpty()) {
                    loadVoice(pendingLoads.first())
                    continue
                }
                when (val command = waiting ?: commands.takeFirst()) {
                    is Play -> playClip(command)
                    is Stop -> stopClips(pools[command.effect].orEmpty())
                    StopAll -> stopClips(pools.values.flatten())
                    Close -> return
                }
            }
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
        } catch (_: Exception) {
            // Optional audio stays silent if a device fails unexpectedly.
        } finally {
            synchronized(gate) {
                closed = true
                preloadComplete = false
                commands.clear()
            }
            pools.values.flatten().forEach { clip ->
                quiet { clip.stop() }
                quiet { clip.close() }
            }
            silence?.let { clip ->
                quiet { clip.stop() }
                quiet { clip.close() }
            }
            silence = null
            pools.clear()
        }
    }

    private fun prepareDevice() {
        loadVoice(SoundEffect.TYPING)
        if (closed) return
        silence = loadSilence()
        if (closed) return
        silence?.let { clip ->
            quiet { clip.loop(Clip.LOOP_CONTINUOUSLY) }
            Thread.sleep(DEVICE_WARMUP_MILLIS)
        }
    }

    private fun loadVoice(effect: SoundEffect) {
        val index = pendingLoads.indexOf(effect)
        if (index < 0 || closed) return
        pendingLoads.removeAt(index)
        val clip = loadClip(effect)
        if (clip != null) pools.getOrPut(effect) { mutableListOf() }.add(clip)
        if (pendingLoads.isEmpty()) synchronized(gate) { preloadComplete = !closed }
    }

    private fun playClip(command: Play) {
        if (!isCurrent(command)) return
        if (pools[command.effect].isNullOrEmpty()) loadVoice(command.effect)
        if (!isCurrent(command)) return
        val startedAt = nanoTime()
        val previousTyping = lastTypingStartedAt
        if (command.effect == SoundEffect.TYPING && previousTyping != null &&
            startedAt - previousTyping < MINIMUM_TYPING_INTERVAL_NANOS
        ) return
        val voices = pools[command.effect].orEmpty()

        if (voices.none { !it.isRunning }) {
            return
        }

        val clip = voices.first { !it.isRunning }
        quiet {
            clip.framePosition = 0
            clip.start()
            if (command.effect == SoundEffect.TYPING) lastTypingStartedAt = nanoTime()
        }
    }

    private fun isCurrent(command: Play): Boolean = synchronized(gate) {
        val maximumAge = when {
            command.startupTyping -> STARTUP_TYPING_GRACE_NANOS
            command.effect == SoundEffect.VICTORY || command.effect == SoundEffect.LAST_ROUND -> 1_500_000_000L
            else -> 250_000_000L
        }
        !closed && command.epoch == epoch && command.effectEpoch == effectEpochs[command.effect.ordinal] &&
            nanoTime() - command.requestedAt <= maximumAge
    }

    private fun stopClips(clips: List<Clip>) {
        clips.forEach { clip ->
            quiet {
                clip.stop()
                clip.framePosition = 0
            }
        }
    }

    private inline fun quiet(action: () -> Unit) {
        try {
            action()
        } catch (_: Exception) {
            // Missing or disconnected audio devices must not affect the game.
        }
    }

    private companion object {
        const val MINIMUM_TYPING_INTERVAL_NANOS = 35_000_000L
        const val STARTUP_TYPING_GRACE_NANOS = 2_000_000_000L
        const val DEVICE_WARMUP_MILLIS = 60L
    }
}

private fun openSoundClip(effect: SoundEffect): Clip? = createClip { clip ->
    val resource =
        JavaSoundOutput::class.java.classLoader.getResource(effect.resource)

    if (resource == null) {
        throw IllegalArgumentException("Missing sound resource")
    }
    AudioSystem.getAudioInputStream(resource).use { stream -> clip.open(stream) }
    if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
        val gain = clip.getControl(FloatControl.Type.MASTER_GAIN) as FloatControl
        gain.value = (-3.0f).coerceIn(gain.minimum, gain.maximum)
    }
}

/** Exact-zero PCM keeps short effects audible even after the user pauses at the form. */
private fun openSilentClip(): Clip? = createClip { clip ->
    val format = AudioFormat(44_100.0f, 16, 1, true, false)
    val samples = ByteArray(4_410 * 2)
    clip.open(format, samples, 0, samples.size)
}

private inline fun createClip(open: (Clip) -> Unit): Clip? {
    var clip: Clip? = null
    return try {
        val opened = AudioSystem.getClip()
        clip = opened
        open(opened)
        opened
    } catch (_: Exception) {
        try {
            clip?.close()
        } catch (_: Exception) {
            // Audio initialization remains optional even when cleanup fails.
        }
        null
    }
}
