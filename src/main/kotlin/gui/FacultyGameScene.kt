package gui

import entity.CardSuit
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.Alignment
import tools.aqua.bgw.core.BoardGameScene
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.style.BorderRadius
import tools.aqua.bgw.style.Cursor
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.ImageVisual

/**
 * Displays S02, including public player piles and the active player's hand.
 *
 * [render] receives detached display data. This scene never moves game cards,
 * deducts AP, shuffles players or advances a turn.
 */
class FacultyGameScene : BoardGameScene(
    width = 1440,
    height = 900,
    background = ColorVisual(Color("#172C2A"))
) {
    /** Latest display data supplied by the host. */
    private var tableState: GameTableState? = null

    /** Selections that belong to the interface only. */
    private val selection = GameSelectionState()

    /** Last clicked action, including immediate actions without a target mode. */
    private var highlightedAction: GameAction? = null

    /** Prevents another submission until the host provides fresh display data. */
    private var waitingForRefresh = false

    /** Card views paired with the target they represent. */
    private val targetCards = mutableListOf<Pair<GameTarget, GameCardView>>()

    /** Research buttons paired with their targets. */
    private val researchButtons = mutableListOf<Pair<GameTarget.Research, Button>>()

    /** Widgets used to update the action-button colors. */
    private val actionWidgets = mutableMapOf<GameAction, ActionWidgets>()

    /** Buttons opening read-only publication views. */
    private val publicationButtons = mutableListOf<Button>()

    /** Optional turn-completion button belonging to the latest render. */
    private var nextButton: Button? = null

    /** Contextual instructions shown after choosing an action. */
    private val instructionLabel = Label(
        posX = 870, posY = 775, width = 285, height = 58,
        font = tableFont(14, "#C8DFD0"),
        isWrapText = true
    )

    /**
     * Executes the immediate "Neue Ideen gewinnen" request.
     *
     * The host must call [render] after handling the request.
     * When null, clicking the button only demonstrates its visual feedback.
     */
    var onGainIdea: (() -> Unit)? = null

    /**
     * Receives an action and the hand, literature or research target selected.
     *
     * Target indices refer to the latest [GameTableState]. The host performs
     * rule checks and updates the game, then calls [render].
     */
    var onTargetSelected: ((GameAction, GameTarget) -> Unit)? = null

    /**
     * Handles "Weiter" when [GameTableState.canEndTurn] permits it.
     *
     * The host controls the actual turn change and hot-seat handover.
     */
    var onEndTurn: (() -> Unit)? = null
        set(value) {
            field = value
            refreshSelectionStyles()
        }

    /**
     * Opens the selected player's read-only publication view.
     *
     * The arguments contain a stable player index and a copied card list.
     * Viewing publications must not consume AP or advance the turn.
     */
    var onPublicationsRequested: ((Int, List<CardFaceState>) -> Unit)? = null
        set(value) {
            field = value
            refreshSelectionStyles()
        }

    /**
     * Displays a fresh snapshot and clears the previous input selection.
     *
     * Player seats depend on participant count, never on whose turn it is.
     *
     * @param state Valid display data supplied by the host.
     */
    fun render(state: GameTableState) {
        tableState = state
        selection.reset()
        highlightedAction = null
        waitingForRefresh = false
        targetCards.clear()
        researchButtons.clear()
        actionWidgets.clear()
        publicationButtons.clear()
        nextButton = null
        instructionLabel.text = ""
        clearComponents()

        drawTable()
        drawHeader(state)
        drawPlayers(state)
        drawLiterature(state)
        drawDrawAndDiscardPiles(state)
        drawHand(state)
        drawActions()
        drawDrawnChoices(state)
        addComponents(instructionLabel)

        if (state.canEndTurn) {
            val next = Button(
                posX = 937, posY = 833, width = 185, height = 45,
                text = "Weiter",
                font = tableFont(18, "#12352B", Font.FontWeight.SEMI_BOLD),
                visual = fill("#FFC83D", 8, true)
            )
            next.isDisabled = onEndTurn == null
            next.onMouseClicked = { submit(onEndTurn) }
            clickFeedback(next)
            nextButton = next
            addComponents(next)
        }
        refreshSelectionStyles()
    }

    /** Centers the original oval layers, compensates their small tilts, and adds the panel. */
    private fun drawTable() {
        addComponents(
            image(53.34, 66.0, 1076.0, 691.59, "table-rim.png").apply {
                rotation = 0.37
            },
            image(64.84, 78.14, 1053.0, 667.31, "table-surface.png").apply {
                rotation = -0.37
            },
            Label(
                posX = 1200, posY = 104, width = 232, height = 764,
                text = "", visual = fill("#223B38", 20)
            )
        )
    }

    /** Shows the game title, active player, AP and optional final-round status. */
    private fun drawHeader(state: GameTableState) {
        addComponents(
            Label(
                posX = 8, posY = 16, width = 650, height = 36,
                text = "Exzellente Informatik-Forschung",
                font = tableFont(28, weight = Font.FontWeight.BOLD),
                alignment = Alignment.CENTER_LEFT
            ),
            text(
                790, 23, 355, 32,
                "Am Zug: " + state.players[state.currentPlayerIndex].name,
                tableFont(20, "#FFC83D", Font.FontWeight.BOLD)
            ),
            text(
                1200, 23, 232, 35,
                "Aktionspunkte: " + state.actionPoints + " / 2",
                tableFont(20, weight = Font.FontWeight.BOLD)
            ),
            text(
                1200, 63, 232, 26,
                if (state.lastRound) "Schlussrunde" else "",
                tableFont(16, "#FFC83D", Font.FontWeight.SEMI_BOLD)
            )
        )
    }

    /** Displays player identities, public piles and opponents' card backs. */
    private fun drawPlayers(state: GameTableState) {
        val seats = stableSeats(state.players.size)
        state.players.forEachIndexed { playerIndex, player ->
            val seat = seats[playerIndex]
            val active = playerIndex == state.currentPlayerIndex
            val circle = when (seat) {
                0 -> 538 to 708
                1 -> 21 to 343
                2 -> 538 to 47
                else -> 1084 to 343
            }
            addComponents(
                image(
                    circle.first.toDouble(), circle.second.toDouble(), 64.0, 64.0,
                    if (active) "player-active.png" else "player-inactive.png"
                )
            )

            val namePosition = when (seat) {
                0 -> 608 to 724
                1 -> 0 to 303
                2 -> 608 to 55
                else -> 1032 to 304
            }
            addComponents(
                text(
                    namePosition.first, namePosition.second, 145, 40,
                    player.name,
                    tableFont(24, if (active) "#FFC83D" else "#F8FFF9", Font.FontWeight.BOLD)
                )
            )

            SUITS.forEachIndexed { suitIndex, suit ->
                val position = pilePosition(seat, suitIndex, false)
                val cards = player.research[suit].orEmpty()
                val target = GameTarget.Research(playerIndex, suit)
                val button = pile(
                    position.first, position.second,
                    suitCaption(suit), cards
                ) { chooseTarget(target) }
                researchButtons += target to button
            }
            val publicationPosition = pilePosition(seat, 0, true)
            val publication = pile(
                publicationPosition.first, publicationPosition.second,
                "Publ.", player.publications, publication = true
            ) {
                onPublicationsRequested?.invoke(
                    playerIndex, player.publications.toList()
                )
            }
            publicationButtons += publication

            if (!active) {
                drawHiddenHand(seat, player.handCount)
            }
        }
    }

    /** Draws the shared literature from oldest on the left to newest on the right. */
    private fun drawLiterature(state: GameTableState) {
        addComponents(
            text(378, 258, 127, 28, "Literatur",
                tableFont(16, weight = Font.FontWeight.BOLD)).apply {
                alignment = Alignment.CENTER_LEFT
            },
            text(
                378, 397, 280, 25, "Älteste links · Neueste rechts",
                tableFont(12, "#F8FFF9", Font.FontWeight.BOLD)
            ).apply { alignment = Alignment.CENTER_LEFT }
        )
        state.literature.forEachIndexed { index, card ->
            addTargetCard(378.0 + index * 77, 293.0, card, GameTarget.Literature(index))
        }
    }

    /** Displays deck counts, card backs and the visible discard card. */
    private fun drawDrawAndDiscardPiles(state: GameTableState) {
        addComponents(
            text(627, 425, 120, 27, "Nachziehstapel", tableFont(12)),
            text(746, 425, 118, 27, "Ablagestapel", tableFont(12))
        )
        addBorderedBox(635, 447, 104, 116, "#22463B", "#7AC7B0", 12)
        addBorderedBox(751, 447, 104, 116, "#22463B", "#7AC7B0", 12)

        if (state.drawCount > 0) {
            if (state.drawCount > 1) {
                addBorderedBox(651, 459, 64, 96, "#155E75", "#F7F1E3", 8)
            }
            if (state.drawCount > 2) {
                addBorderedBox(654, 459, 64, 96, "#1D83A6", "#F7F1E3", 8)
            }
            addComponents(image(657.0, 455.0, 69.0, 100.0, "card-back.png"))
        }
        addComponents(
            text(635, 563, 112, 20, state.drawCount.toString() + " Karten",
                tableFont(12, "#C8DFD0"))
        )

        val discard = state.discardTop
        if (discard == null) {
            addComponents(text(751, 480, 104, 55, "0 Karten", tableFont(12)))
        } else {
            addComponents(GameCardView(771, 459, discard))
            addComponents(
                text(751, 563, 112, 20, state.discardCount.toString() + " Karten",
                    tableFont(12, "#C8DFD0"))
            )
        }
    }

    /** Shows only the active player's hand in the shared lower area. */
    private fun drawHand(state: GameTableState) {
        addBorderedBox(365, 786, 480, 106, "#22463B", "#7AC7B0", 12)
        addComponents(
            Label(
                posX = 371, posY = 759, width = 475, height = 30,
                text = "Handkarten von " +
                    state.players[state.currentPlayerIndex].name +
                    " (" + state.handCards.size + "/6)",
                font = tableFont(14),
                alignment = Alignment.CENTER_LEFT
            )
        )
        val occupiedWidth = state.handCards.size * 64 +
            (state.handCards.size - 1).coerceAtLeast(0) * 10
        val firstX = 596.0 - occupiedWidth / 2.0
        state.handCards.forEachIndexed { index, card ->
            addTargetCard(firstX + index * 74, 791.0, card, GameTarget.Hand(index))
        }
    }
    /** Shows the two drawn cards of "Strategie anpassen" (storyboard A04). */
    private fun drawDrawnChoices(state: GameTableState) {
        val choices = state.drawnChoices
        if (choices.isEmpty()) return

        addBorderedBox(341, 235, 500, 220, "#12352B", "#7AC7B0", 12)
        addComponents(
            text(
                341, 250, 500, 34, "Eine Karte zum Behalten anklicken",
                tableFont(18, weight = Font.FontWeight.BOLD)
            ).apply { alignment = Alignment.CENTER }
        )
        val occupiedWidth = choices.size * 64 + (choices.size - 1) * 30
        val firstX = 591.0 - occupiedWidth / 2.0
        choices.forEachIndexed { index, card ->
            addTargetCard(firstX + index * 94, 335.0, card, GameTarget.Drawn(index))
        }
    }

    /** Creates the six action buttons and their cost captions. */
    private fun drawActions() {
        addComponents(
            text(1220, 119, 192, 34, "Spielaktionen",
                tableFont(18, weight = Font.FontWeight.BOLD))
        )
        val positions = listOf(
            1220 to 158, 1220 to 276, 1220 to 395,
            1220 to 517, 1220 to 634, 1220 to 751
        )
        GameAction.entries.forEachIndexed { index, action ->
            val (x, y) = positions[index]
            val border = Label(
                posX = x, posY = y, width = 192, height = 84,
                text = "", visual = fill("#7AC7B0", 12)
            ).apply { isDisabled = true }
            val button = Button(
                posX = x + 1, posY = y + 1, width = 190, height = 82,
                text = "", visual = fill("#315E50", 11, true)
            )
            val caption = text(
                x + 8, y + 14, 176, 44, action.caption,
                tableFont(14, weight = Font.FontWeight.BOLD)
            )
            val cost = text(
                x + 8, y + 61, 176, 17, action.cost.toString() + " AP",
                tableFont(12, "#C8DFD0")
            )
            button.onMouseClicked = { chooseAction(action) }
            clickFeedback(button)
            actionWidgets[action] = ActionWidgets(border, button, caption, cost)
            addComponents(border, button, caption, cost)
        }
    }

    /** Selects an enabled mode, or forwards the immediate idea action. */
    private fun chooseAction(action: GameAction) {
        val state = tableState ?: return
        if (waitingForRefresh || !selection.selectAction(action, state.availableActions)) {
            return
        }
        highlightedAction = action
        instructionLabel.text = action.hint
        refreshSelectionStyles()
        if (action == GameAction.GAIN_IDEA) {
            submit(onGainIdea)
        }
    }

    /** Highlights a valid UI target and forwards it to the host if connected. */
    private fun chooseTarget(target: GameTarget) {
        val state = tableState ?: return
        if (waitingForRefresh || !selection.selectTarget(target, state)) return
        val action = selection.selectedAction ?: return
        refreshSelectionStyles()
        val callback = onTargetSelected ?: return
        submit { callback(action, target) }
    }

    /** Blocks repeated submissions until the next render; exceptions remain visible. */
    private fun submit(callback: (() -> Unit)?) {
        if (callback == null || waitingForRefresh) return
        waitingForRefresh = true
        refreshSelectionStyles()
        try {
            callback()
        } catch (error: Exception) {
            waitingForRefresh = false
            refreshSelectionStyles()
            throw error
        }
    }

    /** Updates highlights and interactive states without changing game data. */
    private fun refreshSelectionStyles() {
        val state = tableState ?: return
        actionWidgets.forEach { (action, widgets) ->
            val enabled = !waitingForRefresh && action in state.availableActions
            val selected = action in state.availableActions && highlightedAction == action
            val ink = when {
                selected -> "#12352B"
                !enabled -> "#93AEA2"
                else -> "#F8FFF9"
            }
            widgets.border.visual = fill(
                if (enabled || selected) "#7AC7B0" else "#556F63", 12
            )
            widgets.button.visual = fill(
                when {
                    selected -> "#FFC83D"
                    !enabled -> "#284238"
                    else -> "#315E50"
                }, 11, true
            )
            widgets.button.isDisabled = !enabled
            widgets.button.opacity = 1.0
            widgets.caption.font = tableFont(14, ink, Font.FontWeight.BOLD)
            widgets.cost.font = tableFont(
                12, if (!enabled || selected) ink else "#C8DFD0"
            )
        }
        targetCards.forEach { (target, view) ->
            view.isSelected = selection.selectedTarget == target
            view.isDisabled = waitingForRefresh
        }
        researchButtons.forEach { (target, button) ->
            button.isDisabled = waitingForRefresh
            button.visual = fill(
                if (selection.selectedTarget == target) "#FFC83D" else "#315E50",
                6, true
            )
            button.opacity = 1.0
        }
        publicationButtons.forEach {
            it.isDisabled = onPublicationsRequested == null || waitingForRefresh
        }
        nextButton?.let { button ->
            val disabled = onEndTurn == null || waitingForRefresh
            button.isDisabled = disabled
            button.visual = fill(if (disabled) "#284238" else "#FFC83D", 8, true)
            button.font = tableFont(
                18, if (disabled) "#93AEA2" else "#12352B", Font.FontWeight.SEMI_BOLD
            )
        }
    }

    /** Adds a face card whose click identifies a hand or literature position. */
    private fun addTargetCard(
        x: Double, y: Double, card: CardFaceState, target: GameTarget
    ) {
        val view = GameCardView(x, y, card)
        view.onCardClicked = { chooseTarget(target) }
        targetCards += target to view
        addComponents(view)
    }

    /** Draws a compact public pile, keeping its current top card readable. */
    private fun pile(
        x: Int, y: Int, caption: String, cards: List<CardFaceState>,
        publication: Boolean = false,
        onClick: () -> Unit
    ): Button {
        val border = Label(
            posX = x, posY = y, width = 64, height = 72,
            text = "", visual = fill(if (publication) "#FFC83D" else "#7AC7B0", 8)
        ).apply { isDisabled = true }
        val button = Button(
            posX = x + 2, posY = y + 2, width = 60, height = 68,
            text = "", visual = fill(if (publication) "#705821" else "#315E50", 6, true)
        )
        val top = cards.lastOrNull()
        addComponents(
            border,
            button,
            text(x + 6, y + 4, 54, 18, caption,
                tableFont(10, weight = Font.FontWeight.BOLD)).apply {
                alignment = Alignment.CENTER_LEFT
            },
            text(
                x + 2, y + 24, 60, 21,
                if (top == null) "" else top.value.toString() + top.suit,
                tableFont(16, weight = Font.FontWeight.BOLD)
            ),
            text(
                x + 1, y + (if (top == null) 28 else 48), 62, 20,
                cards.size.toString() + " Karten",
                tableFont(10, weight = Font.FontWeight.BOLD)
            )
        )
        button.onMouseClicked = { onClick() }
        clickFeedback(button)
        return button
    }

    /** Returns the Figma pile position for a fixed seat. */
    private fun pilePosition(seat: Int, suitIndex: Int, publication: Boolean): Pair<Int, Int> =
        when (seat) {
            0 -> (410 + (if (publication) 4 else suitIndex) * 77) to 600
            1 -> 163 to (222 + (if (publication) 4 else suitIndex) * 77)
            2 -> (412 + (if (publication) 4 else suitIndex) * 77) to 143
            else -> 950 to (if (publication) 226 else 534 - suitIndex * 77)
        }

    /**
     * Displays private hands as backs, following the seat-specific Figma fans.
     *
     * The exported group is 69 by 100; scaling the entire group uniformly keeps
     * its visible 64-by-96 card body at 30 by 45 without stretching it.
     */
    private fun drawHiddenHand(seat: Int, count: Int) {
        val imageWidth = 69.0 * 30.0 / 64.0
        val imageHeight = 100.0 * 30.0 / 64.0
        repeat(count) { index ->
            val step = index + (5.0 - count) / 2.0
            val center = when (seat) {
                0 -> (811.0 - 3.25 * step) to (733.0 - 4.0 * step)
                1 -> (106.0 - 3.5 * step) to (412.0 + 4.0 * step)
                2 -> (516.0 - 3.25 * step) to (107.0 - 4.0 * step)
                else -> (1079.0 - 3.25 * step) to (433.0 - 4.0 * step)
            }
            val back = image(
                center.first - imageWidth / 2.0,
                center.second - imageHeight / 2.0,
                imageWidth, imageHeight, "card-back.png"
            )
            back.rotation = if (seat == 1) -75.0 + 15.0 * step else fanAngle(step)
            addComponents(back)
        }
    }

    /** Interpolates the five reference angles for hands containing zero to six cards. */
    private fun fanAngle(step: Double): Double = when {
        step < 1.0 -> 10.0 + 20.0 * step
        step <= 3.0 -> 30.0 + 15.0 * (step - 1.0)
        else -> 60.0 + 20.0 * (step - 3.0)
    }

    /** Uses native opacity feedback for an enabled button. */
    private fun clickFeedback(button: Button) {
        button.onMouseEntered = { if (!button.isDisabled) button.opacity = 0.85 }
        button.onMousePressed = { if (!button.isDisabled) button.opacity = 0.65 }
        button.onMouseReleased = { if (!button.isDisabled) button.opacity = 1.0 }
        button.onMouseExited = { button.opacity = 1.0 }
    }

    /** Adds a bordered rounded rectangle using two supported BGW visuals. */
    private fun addBorderedBox(
        x: Int, y: Int, width: Int, height: Int,
        color: String, border: String, radius: Int
    ) {
        addComponents(
            Label(
                posX = x, posY = y, width = width, height = height,
                text = "", visual = fill(border, radius)
            ).apply { isDisabled = true },
            Label(
                posX = x + 1, posY = y + 1,
                width = width - 2, height = height - 2,
                text = "", visual = fill(color, radius - 1)
            ).apply { isDisabled = true }
        )
    }

    /** Creates a non-interactive label for static or dynamic text. */
    private fun text(
        x: Int, y: Int, width: Int, height: Int, value: String, font: Font
    ): Label = Label(
        posX = x, posY = y, width = width, height = height,
        text = value, font = font, isWrapText = true
    ).apply { isDisabled = true }

    /** Creates an image label backed by a local classpath resource. */
    private fun image(
        x: Double, y: Double, width: Double, height: Double, fileName: String
    ): Label = Label(
        posX = x, posY = y, width = width, height = height,
        text = "", visual = ImageVisual("images/" + fileName)
    ).apply { isDisabled = true }

    /** Creates a rounded fill, optionally with a pointer cursor. */
    private fun fill(
        color: String, radius: Int, clickable: Boolean = false
    ): ColorVisual = ColorVisual(Color(color)).apply {
        style.borderRadius = BorderRadius(radius)
        if (clickable) style.cursor = Cursor.POINTER
    }

    /** Creates a font using the bundled Inter family. */
    private fun tableFont(
        size: Int, color: String = "#F8FFF9",
        weight: Font.FontWeight = Font.FontWeight.NORMAL
    ): Font = Font(size = size, color = Color(color), family = "Inter", fontWeight = weight)

    /** Display names corresponding to the four research areas. */
    private fun suitCaption(suit: CardSuit): String = when (suit) {
        CardSuit.SPADES -> "♠ KI"
        CardSuit.HEARTS -> "♥ IT-Sich."
        CardSuit.DIAMONDS -> "♦ SE"
        CardSuit.CLUBS -> "♣ Theorie"
    }

    /** The background and text layers belonging to an action button. */
    private data class ActionWidgets(
        val border: Label,
        val button: Button,
        val caption: Label,
        val cost: Label
    )

    private companion object {
        /** Research-area order in the storyboard. */
        val SUITS = listOf(
            CardSuit.SPADES, CardSuit.HEARTS, CardSuit.DIAMONDS, CardSuit.CLUBS
        )
    }
}
