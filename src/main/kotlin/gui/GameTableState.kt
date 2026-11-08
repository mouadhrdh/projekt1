package gui

import entity.CardSuit
import entity.CardValue

/**
 * Identifies the visible face of a card without holding a mutable game entity.
 *
 * @property suit Suit displayed on the card.
 * @property value Value displayed on the card.
 */
data class CardFaceState(
    val suit: CardSuit,
    val value: CardValue
)

/**
 * Describes the six action buttons without deciding whether an action is legal.
 *
 * @property caption German button caption.
 * @property cost AP cost displayed by the button.
 * @property hint Instruction displayed while choosing an action target.
 */
enum class GameAction(
    val caption: String,
    val cost: Int,
    val hint: String
) {
    /** Places a selected hand card on its research pile. */
    ADVANCE_RESEARCH(
        "Forschung vorantreiben",
        1,
        "Wähle eine Handkarte."
    ),

    /** Requests a card from the draw pile without selecting a target. */
    GAIN_IDEA(
        "Neue Ideen gewinnen",
        1,
        "Eine Karte vom Nachziehstapel ziehen."
    ),

    /** Begins the strategy action by selecting a hand card. */
    ADJUST_STRATEGY(
        "Strategie anpassen",
        1,
        "Wähle eine Handkarte zum Abwerfen."
    ),

    /** Uses a selected card from the central literature. */
    USE_LITERATURE(
        "Literatur nutzen",
        2,
        "Wähle eine Karte aus der zentralen Literatur."
    ),

    /** Publishes a selected research pile belonging to the active player. */
    PUBLISH_RESEARCH(
        "Forschung publizieren",
        2,
        "Wähle einen eigenen Forschungsstapel."
    ),

    /** Targets another player's selected research pile. */
    STOP_COMPETITION(
        "Konkurrenz ausbremsen",
        2,
        "Wähle einen fremden Forschungsstapel."
    )
}

/**
 * Stores detached public information about one player.
 *
 * This is display data, not the authoritative game state.
 *
 * @property name Displayed player name.
 * @property handCount Number of hand cards, from zero to six.
 * @param research Research cards ordered from bottom to top for each suit.
 * @param publications Published cards in their supplied order.
 * @throws IllegalArgumentException if the hand count is outside zero to six.
 */
class PlayerTableState(
    val name: String,
    val handCount: Int,
    research: Map<CardSuit, List<CardFaceState>> = emptyMap(),
    publications: List<List<CardFaceState>> = emptyList()
) {
    /** Copied research piles; the last element is the visible top card. */
    val research: Map<CardSuit, List<CardFaceState>> =
        CardSuit.entries.associateWith { suit ->
            research[suit].orEmpty().toList()
        }

    /** Copy of the supplied published cards. */
    val publications: List<List<CardFaceState>> =
        publications.map { it.toList() }

    init {
        require(handCount in 0..6) {
            "The displayed hand count must be between zero and six."
        }
    }
}

/**
 * Stores a detached snapshot for rendering the game table.
 *
 * Players keep their original order. Their active hand is displayed in the
 * shared bottom area without rotating the public player positions.
 * Available actions and turn completion are supplied by the host; this class
 * does not calculate game rules.
 *
 * @param players Public information for two to four players.
 * @property currentPlayerIndex Zero-based index of the active player.
 * @param handCards Active player's visible hand, containing at most six cards.
 * @param literature Shared literature in displayed order, at most six cards.
 * @property drawCount Nonnegative number of cards in the draw pile.
 * @property discardCount Nonnegative number of cards in the discard pile.
 * @property discardTop Visible discard card, or null for an empty pile.
 * @property actionPoints Displayed AP, between zero and two.
 * @property lastRound Final-round status supplied by the host.
 * @param availableActions Actions explicitly enabled by the host.
 * @property canEndTurn Whether the host permits ending the current turn.
 * @throws IllegalArgumentException if player count, active index, card counts
 * or displayed AP are outside the documented ranges.
 */
@Suppress("LongParameterList")
class GameTableState(
    players: List<PlayerTableState>,
    val currentPlayerIndex: Int,
    handCards: List<CardFaceState>,
    literature: List<CardFaceState>,
    val drawCount: Int,
    val discardCount: Int,
    val discardTop: CardFaceState?,
    val actionPoints: Int,
    val lastRound: Boolean = false,
    availableActions: Set<GameAction> = emptySet(),
    val canEndTurn: Boolean = false,
    drawnChoices: List<CardFaceState> = emptyList()
) {
    /** Copy of the public player information in stable player order. */
    val players: List<PlayerTableState> = players.toList()

    /** Copy of the active player's hand. */
    val handCards: List<CardFaceState> = handCards.toList()

    /** Copy of the central literature. */
    val literature: List<CardFaceState> = literature.toList()

    /** Copied action availability supplied by the host. */
    val availableActions: Set<GameAction> = availableActions.toSet()
    /** Copy of the cards offered by "Strategie anpassen"; empty outside that choice. */
    val drawnChoices: List<CardFaceState> = drawnChoices.toList()

    init {
        require(this.players.size in 2..4) {
            "The game table displays between two and four players."
        }
        require(this.drawnChoices.size <= 2) {
            "At most two drawn cards can be offered."
        }
        require(currentPlayerIndex in this.players.indices) {
            "The active-player index must refer to a displayed player."
        }
        require(this.handCards.size <= 6) {
            "The displayed hand cannot contain more than six cards."
        }
        require(this.literature.size <= 6) {
            "The central literature cannot contain more than six cards."
        }
        require(drawCount >= 0 && discardCount >= 0) {
            "Pile counts must not be negative."
        }
        require(actionPoints in 0..2) {
            "Displayed AP must be between zero and two."
        }
    }
}

/**
 * Maps stable player order to table positions without rotating the active player.
 *
 * Positions are zero for bottom, one for left, two for top and three for right.
 *
 * @param playerCount Number of players, between two and four.
 * @return Seat positions in the original player order.
 * @throws IllegalArgumentException if the count is outside two to four.
 */
fun stableSeats(playerCount: Int): List<Int> = when (playerCount) {
    2 -> listOf(0, 2)
    3 -> listOf(0, 1, 3)
    4 -> listOf(0, 1, 2, 3)
    else -> throw IllegalArgumentException(
        "Seat positions are defined for two to four players."
    )
}
