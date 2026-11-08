package gui

import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.CheckBox
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.components.uicomponents.TextField
import tools.aqua.bgw.core.Alignment
import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.style.BorderRadius
import tools.aqua.bgw.style.Cursor
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.CompoundVisual
import tools.aqua.bgw.visual.ImageVisual

/**
 * Displays the player configuration screen.
 *
 * Players can choose two to four participants, enter their names,
 * change the manual order or request a random order. Duplicate names
 * are explained below the start button while the input is being edited.
 *
 * The decorative background covers the previous table when starting another game.
 * This scene forwards valid input through [onStartGame].
 */
class NewGameScene : MenuScene(
    width = 1440,
    height = 900,
    background = CompoundVisual(
        ColorVisual(Color("#172C2A")),
        ImageVisual("images/start-decorations-clean.svg")
    ),
    blurRadius = 0.0
) {

    /** UI sounds are injected by the application without coupling the form to an audio device. */
    internal var soundFeedback: (SoundEffect) -> Unit = {}

    /** Form data, independent of BGW components. */
    private val state = PlayerSetupState()

    /** Vertical positions of the four player rows. */
    private val rowPositions = listOf(292, 363, 433, 503)

    /** Prevents programmatic text updates from changing the form data. */
    private var updatingFields = false

    /**
     * Callback used to connect the menu to the game service.
     *
     * Receives the active, trimmed names in displayed order and
     * whether random order is requested. Setting it to null
     * disables the start button.
     */
    var onStartGame: ((List<String>, Boolean) -> Unit)?
        get() = state.onStartGame
        set(value) {
            state.onStartGame = value
            refreshControls()
        }

    /** Background panel containing the configuration controls. */
    private val setupPanel = Label(
        posX = 320, posY = 154,
        width = 800, height = 640,
        text = "",
        visual = roundedVisual("#22463B", 16)
    )

    /** Main screen heading. */
    private val titleLabel = Label(
        posX = 8, posY = 19,
        width = 500, height = 44,
        text = "Spiel vorbereiten",
        font = uiFont(32, weight = Font.FontWeight.BOLD),
        alignment = Alignment.CENTER_LEFT
    )

    /** Name of the game. */
    private val subtitleLabel = Label(
        posX = 8, posY = 86,
        width = 500, height = 30,
        text = "Exzellente Informatik-Forschung",
        font = uiFont(18, weight = Font.FontWeight.BOLD),
        alignment = Alignment.CENTER_LEFT
    )

    /** Caption for the player-count selection. */
    private val countLabel = Label(
        posX = 346, posY = 170,
        width = 170, height = 32,
        text = "Spieleranzahl",
        font = uiFont(20, weight = Font.FontWeight.BOLD),
        alignment = Alignment.CENTER_LEFT
    )

    /** Buttons for selecting two, three or four players. */
    private val countButtons = (2..4).map { count ->
        Button(
            posX = 346 + (count - 2) * 119,
            posY = 206,
            width = 92,
            height = 41,
            text = count.toString(),
            font = uiFont(18, weight = Font.FontWeight.BOLD),
            visual = buttonVisual("#315E50", 0)
        )
    }

    /** Row numbers shown next to the active player fields. */
    private val numberLabels = List(4) { index ->
        Label(
            posX = 414, posY = rowPositions[index],
            width = 24, height = 48,
            text = (index + 1).toString(),
            font = uiFont(20)
        )
    }

    /** Editable name fields. Hidden fields retain their contents. */
    private val nameFields = List(4) { index ->
        TextField(
            posX = 439, posY = rowPositions[index],
            width = 500, height = 48,
            text = "",
            prompt = "",
            font = uiFont(20, "#12352B"),
            visual = roundedVisual("#F1FBF5")
        )
    }

    /**
     * Placeholder labels matching the Figma color.
     *
     * Disabled labels allow clicks to reach the text fields below.
     */
    private val namePrompts = List(4) { index ->
        Label(
            posX = 449, posY = rowPositions[index],
            width = 480, height = 48,
            text = "Name eingeben",
            font = uiFont(20, "#597065"),
            alignment = Alignment.CENTER_LEFT
        ).apply {
            isDisabled = true
        }
    }

    /** Shared backgrounds behind each pair of order buttons. */
    private val orderBackgrounds = List(4) { index ->
        Label(
            posX = 950, posY = rowPositions[index],
            width = 44, height = 50,
            text = "",
            visual = roundedVisual("#315E50")
        )
    }

    /** Buttons that move a player up by one position. */
    private val upButtons = List(4) { createOrderButton(it, -1) }

    /** Buttons that move a player down by one position. */
    private val downButtons = List(4) { createOrderButton(it, 1) }

    /** Selects whether the game service should randomize the order. */
    private val shuffleCheckBox = CheckBox(
        posX = 443, posY = 584,
        width = 560, height = 24,
        text = "Zufällige Spielreihenfolge",
        font = uiFont(20, weight = Font.FontWeight.SEMI_BOLD),
        alignment = Alignment.CENTER_LEFT,
        isChecked = false
    )

    /** Explanation of the manual player order. */
    private val orderHint = Label(
        posX = 475, posY = 614,
        width = 600, height = 27,
        text = "Ohne Zufall gilt die Reihenfolge von oben nach unten.",
        font = uiFont(16, "#C8DFD0"),
        alignment = Alignment.CENTER_LEFT
    )

    /** Starts a game once valid input and a callback are available. */
    private val startButton = Button(
        posX = 405, posY = 666,
        width = 600, height = 56,
        text = "Spiel starten",
        font = uiFont(
            24,
            "#12352B",
            Font.FontWeight.SEMI_BOLD
        ),
        visual = buttonVisual("#FFC83D")
    )

    /** Explains repeated active names without treating blank slots as duplicates. */
    private val duplicateNameHint = Label(
        posX = 405, posY = 738,
        width = 600, height = 28,
        text = "Die Spielernamen müssen unterschiedlich sein.",
        font = uiFont(16, "#FFC0B8")
    ).apply {
        isVisible = false
    }

    init {
        backgroundOpacity = 1.0

        addComponents(
            setupPanel,
            titleLabel,
            subtitleLabel,
            countLabel,
            shuffleCheckBox,
            orderHint,
            startButton,
            duplicateNameHint
        )
        addComponents(countButtons)
        addComponents(numberLabels)
        addComponents(nameFields)
        addComponents(namePrompts)
        addComponents(orderBackgrounds)
        addComponents(upButtons)
        addComponents(downButtons)

        countButtons.forEachIndexed { index, button ->
            button.onMouseClicked = {
                state.selectPlayerCount(index + 2)
                refreshControls()
            }
            addClickFeedback(button)
        }

        nameFields.forEachIndexed { index, field ->
            field.onTextChanged = { name ->
                if (!updatingFields) {
                    if (name != state.playerNames[index] && isActiveField(index, field)) {
                        soundFeedback(SoundEffect.TYPING)
                    }
                    state.updateName(index, name)
                    refreshControls()
                }
            }
        }

        upButtons.forEachIndexed { index, button ->
            button.onMouseClicked = {
                movePlayer(index, -1)
            }
            addClickFeedback(button)
        }

        downButtons.forEachIndexed { index, button ->
            button.onMouseClicked = {
                movePlayer(index, 1)
            }
            addClickFeedback(button)
        }

        shuffleCheckBox.onCheckedChanged = { selected ->
            soundFeedback(SoundEffect.CLICK)
            state.selectShuffleOrder(selected)
            refreshControls()
        }

        startButton.onMouseClicked = {
            state.requestStart()
        }
        addClickFeedback(startButton)

        refreshControls()
    }

    /**
     * Creates one half of a player-order control.
     *
     * @param index Player row index.
     * @param direction Negative for up, positive for down.
     * @return A button with the appropriate arrow.
     */
    private fun createOrderButton(
        index: Int,
        direction: Int
    ): Button = Button(
        posX = if (direction < 0) 950 else 972,
        posY = rowPositions[index],
        width = 22,
        height = 50,
        text = if (direction < 0) "↑" else "↓",
        font = uiFont(18),
        visual = ColorVisual.TRANSPARENT.apply {
            style.cursor = Cursor.POINTER
        }
    )

    /**
     * Moves a player and synchronizes the displayed names.
     *
     * @param index Current player row.
     * @param direction Position change, either -1 or 1.
     */
    private fun movePlayer(index: Int, direction: Int) {
        state.movePlayer(index, index + direction)
        val names = state.playerNames

        updatingFields = true
        try {
            nameFields.forEachIndexed { row, field ->
                if (field.text != names[row]) {
                    field.text = names[row]
                }
            }
        } finally {
            updatingFields = false
        }

        refreshControls()
    }
    /**
     * Whether the row is currently shown and editable.
     *
     * @param index Player row index.
     * @param field The name field of that row.
     */
    private fun isActiveField(index: Int, field: TextField): Boolean =
        index < state.playerCount && field.isVisible && !field.isDisabled

    /**
     * Updates selection colors, row visibility, name feedback and button availability.
     *
     * Text-field contents are not rewritten while the user is typing.
     */
    private fun refreshControls() {
        countButtons.forEachIndexed { index, button ->
            val selected = state.playerCount == index + 2

            button.visual = buttonVisual(
                if (selected) "#2DD4BF" else "#315E50",
                0
            )
            button.font = uiFont(
                18,
                if (selected) "#12352B" else "#F8FFF9",
                Font.FontWeight.BOLD
            )
            button.opacity = 1.0
        }

        val names = state.playerNames

        nameFields.indices.forEach { index ->
            val visible = index < state.playerCount

            numberLabels[index].isVisible = visible
            nameFields[index].isVisible = visible
            namePrompts[index].isVisible =
                visible && names[index].isEmpty()
            orderBackgrounds[index].isVisible = visible

            upButtons[index].isVisible = visible
            downButtons[index].isVisible = visible

            upButtons[index].isDisabled =
                !visible || state.shuffleOrder || index == 0

            downButtons[index].isDisabled =
                !visible ||
                        state.shuffleOrder ||
                        index == state.playerCount - 1

            upButtons[index].opacity =
                if (upButtons[index].isDisabled) 0.3 else 1.0

            downButtons[index].opacity =
                if (downButtons[index].isDisabled) 0.3 else 1.0
        }

        duplicateNameHint.isVisible = state.hasDuplicateActiveNames
        startButton.isDisabled = !state.canStart
        startButton.opacity =
            if (startButton.isDisabled) 0.45 else 1.0
    }

    /**
     * Adds hover and press feedback without moving the button.
     *
     * @param button Button receiving the feedback handlers.
     */
    private fun addClickFeedback(button: Button) {
        val clicked = button.onMouseClicked
        button.onMouseClicked = { event ->
            if (!button.isDisabled && clicked != null) {
                soundFeedback(SoundEffect.CLICK)
                clicked(event)
            }
        }
        button.onMouseEntered = {
            if (!button.isDisabled) {
                button.opacity = 0.85
            }
        }
        button.onMousePressed = {
            if (!button.isDisabled) {
                button.opacity = 0.65
            }
        }
        button.onMouseReleased = {
            refreshControls()
        }
        button.onMouseExited = {
            refreshControls()
        }
    }

    /**
     * Creates a solid background with rounded corners.
     *
     * @param color Hexadecimal fill color.
     * @param radius Corner radius in virtual pixels.
     * @return The configured background visual.
     */
    private fun roundedVisual(
        color: String,
        radius: Int = 8
    ): ColorVisual = ColorVisual(Color(color)).apply {
        style.borderRadius = BorderRadius(radius)
    }

    /**
     * Creates a button background with a pointer cursor.
     *
     * @param color Hexadecimal fill color.
     * @param radius Corner radius in virtual pixels.
     * @return The configured button visual.
     */
    private fun buttonVisual(
        color: String,
        radius: Int = 8
    ): ColorVisual = roundedVisual(color, radius).apply {
        style.cursor = Cursor.POINTER
    }

    /**
     * Creates a font using the bundled Inter family.
     *
     * @param size Font size in virtual pixels.
     * @param color Hexadecimal text color.
     * @param weight Font weight.
     * @return The configured font.
     */
    private fun uiFont(
        size: Int,
        color: String = "#F8FFF9",
        weight: Font.FontWeight = Font.FontWeight.NORMAL
    ): Font = Font(
        size = size,
        color = Color(color),
        family = "Inter",
        fontWeight = weight
    )
}
