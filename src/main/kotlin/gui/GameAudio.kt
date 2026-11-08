package gui

/** Short, locally bundled effects used only for interface feedback. */
internal enum class SoundEffect(val resource: String) {
    CLICK("audio/click.wav"),
    TYPING("audio/typing.wav"),
    CARD_MOVE("audio/card-move.wav"),
    CARD_DEAL("audio/card-deal.wav"),
    VICTORY("audio/victory.wav"),
    LAST_ROUND("audio/last-round.wav")
}

/** Device-independent output boundary; tests can record requests without opening a speaker. */
internal interface SoundOutput : AutoCloseable {
    /** Starts a short effect without blocking the caller. */
    fun play(effect: SoundEffect)

    /** Stops this effect and invalidates its queued requests. */
    fun stop(effect: SoundEffect)

    /** Stops all active effects and invalidates queued requests. */
    fun stopAll()

    /** Releases output resources; repeated calls are harmless. */
    override fun close()
}

/** Owns one session-wide mute setting and keeps audio failures outside game callbacks. */
internal class GameAudio(private val output: SoundOutput = JavaSoundOutput()) : AutoCloseable {
    /** Whether newly requested effects are currently muted. */
    @Volatile
    var isMuted: Boolean = false
        private set

    private var closed = false

    /** Plays an effect only while the session is open and audible. */
    @Synchronized
    fun play(effect: SoundEffect) {
        if (!closed && !isMuted) safely { output.play(effect) }
    }

    /** Stops one channel without cutting off unrelated interface sounds. */
    @Synchronized
    fun stop(effect: SoundEffect) {
        if (!closed) safely { output.stop(effect) }
    }

    /** Muting stops existing playback; unmuting never replays old effects. */
    @Synchronized
    fun toggleMuted() {
        if (closed) return
        isMuted = !isMuted
        if (isMuted) safely { output.stopAll() }
    }

    /** Stops playback without changing the user's mute preference. */
    @Synchronized
    fun stopAll() {
        if (!closed) safely { output.stopAll() }
    }

    /** Closes the session once; playback requests after closing are ignored. */
    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        safely { output.close() }
    }

    private inline fun safely(action: () -> Unit) {
        try {
            action()
        } catch (_: Exception) {
            // Optional feedback must never prevent a game or navigation action.
        }
    }
}
