package gui

/**
 * Stores the player configuration entered in the start menu.
 *
 * This class manages form input only. It does not create a game
 * or shuffle the players.
 */
class PlayerSetupState {

    /** Names of all four available player slots. */
    private val names = MutableList(4) { "" }

    /** Number of participating players, between two and four. */
    var playerCount: Int = 4
        private set

    /** Whether the game service should randomize the player order. */
    var shuffleOrder: Boolean = false
        private set

    /** Snapshot of all four names, including currently hidden slots. */
    val playerNames: List<String>
        get() = names.toList()

    /**
     * Receives the active, trimmed names and the random-order flag.
     *
     * Names are passed in their displayed order. A null callback
     * keeps the start action unavailable.
     */
    var onStartGame: ((List<String>, Boolean) -> Unit)? = null

    /** Whether all active names are filled and a start callback exists. */
    val canStart: Boolean
        get() = onStartGame != null &&
                names.take(playerCount).all { it.isNotBlank() }

    /**
     * Changes the number of participating players.
     *
     * Names in hidden slots are preserved.
     *
     * @param count Number of players.
     * @throws IllegalArgumentException if count is outside 2..4.
     */
    fun selectPlayerCount(count: Int) {
        require(count in 2..4) {
            "The number of players must be between 2 and 4."
        }
        playerCount = count
    }

    /**
     * Updates the name of a player slot.
     *
     * @param index Zero-based slot index.
     * @param name Name as entered in the text field.
     * @throws IllegalArgumentException if index is outside 0..3.
     */
    fun updateName(index: Int, name: String) {
        require(index in names.indices) {
            "Invalid player slot: $index."
        }
        names[index] = name
    }

    /**
     * Moves an active player to another active position.
     *
     * Invalid positions, identical positions and requests made
     * during random-order mode leave the configuration unchanged.
     *
     * @param from Current zero-based position.
     * @param to Target zero-based position.
     */
    fun movePlayer(from: Int, to: Int) {
        if (
            shuffleOrder ||
            from !in 0 until playerCount ||
            to !in 0 until playerCount ||
            from == to
        ) {
            return
        }

        val name = names.removeAt(from)
        names.add(to, name)
    }

    /**
     * Selects manual or random player order.
     *
     * @param selected Whether random order is requested.
     */
    fun selectShuffleOrder(selected: Boolean) {
        shuffleOrder = selected
    }

    /**
     * Sends a valid configuration to the registered start callback.
     *
     * The callback is invoked synchronously. Exceptions raised
     * by the callback are propagated to its caller.
     *
     * @return true if the callback was invoked; otherwise false.
     */
    fun requestStart(): Boolean {
        val callback = onStartGame ?: return false
        val selectedNames = names.take(playerCount).map { it.trim() }

        if (selectedNames.any { it.isEmpty() }) {
            return false
        }

        callback(selectedNames, shuffleOrder)
        return true
    }
}