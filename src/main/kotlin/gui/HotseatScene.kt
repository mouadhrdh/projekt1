package gui

import tools.aqua.bgw.animation.Animation
import tools.aqua.bgw.animation.FadeAnimation
import tools.aqua.bgw.animation.MovementAnimation
import tools.aqua.bgw.animation.ParallelAnimation
import tools.aqua.bgw.animation.ScaleAnimation
import tools.aqua.bgw.components.uicomponents.LabeledUIComponent
import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.ImageVisual
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.style.BorderRadius
import tools.aqua.bgw.style.Cursor
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.components.uicomponents.Button



//Overlay für das Hotseat Modus

/**
 * Repräsentiert das Overlay für den Hotseat-Modus, das beim Spielerwechsel angezeigt wird.
 *
 * @constructor Erstellt eine neue HotseatScene mit dem Namen des nächsten
 * Spielers und einer Aktion für den Bereit-Button.
 * @param nextPlayerName Der Name des Spielers, der als Nächstes an der Reihe ist.
 * @param onReadyClicked Die Aktion, die beim Klick auf den Bereit-Button ausgeführt wird.
 */

class HotseatScene(
    private var nextPlayerName: String = "Spieler 2",
    private val onReadyClicked: () -> Unit = {}
) : MenuScene(
    width = 1440,
    height = 900,
    background = ImageVisual("images/handover-background.png"),
    blurRadius = 0.0
) {
    /** Optional feedback for the device-handover confirmation. */
    internal var soundFeedback: (SoundEffect) -> Unit = {}

    private val restingBackground = background
    private var entranceVersion = 0
    private var entranceStarted = false
    private var hiddenContent = emptyList<Pair<LabeledUIComponent, Boolean>>()
    private var entranceSprites = emptyList<Label>()

    /** One finite presentation; stale completion events cannot confirm another handover. */
    internal var preparedEntranceAnimation: ParallelAnimation? = null
        private set

    private val titleLabel = Label(
        width = 1440,
        height = 80,
        posX = 0,
        posY = 230,
        text = "Spielerwechsel",
        font = Font(size = 48, color = Color(255, 204, 0), fontWeight = Font.FontWeight.BOLD)
    )

    private val playerTurnLabel = Label(
        width = 1440,
        height = 60,
        posX = 0,
        posY = 330,
        text = "$nextPlayerName ist dran",
        font = Font(size = 32, color = Color(255, 255, 255), fontWeight = Font.FontWeight.BOLD)
    )

    private val instructionLabel = Label(
        width = 1440,
        height = 50,
        posX = 0,
        posY = 400,
        text = "Gib das Gerät an $nextPlayerName weiter.",
        font = Font(size =24, color = Color(220, 220, 220))
    )

    val readyButton = Button(
        width = 220,
        height = 60,
        posX = (1440-220)/2,
        posY = 490,
        text = "Bereit",
        font = Font(size = 20, color = Color(255, 255, 255), fontWeight = Font.FontWeight.BOLD)
    ).apply {
        visual = ColorVisual(Color(35, 78, 59)).apply {
            style.borderRadius = BorderRadius(8)
            style.cursor = Cursor.POINTER
        }
    }

    init {
        backgroundOpacity = 1.0

        addComponents(titleLabel, playerTurnLabel, instructionLabel, readyButton)

        readyButton.onMouseClicked = {
            if (!readyButton.isDisabled) {
                soundFeedback(SoundEffect.CLICK)
                onReadyClicked()
            }
        }
        onSceneShown = {
            val animation = preparedEntranceAnimation
            if (animation != null && !entranceStarted) {
                entranceStarted = true
                if (!playAnimation(animation)) finishEntrance(entranceVersion)
            }
        }
        onSceneHidden = {
            cancelEntrance()
            readyButton.isDisabled = true
        }
    }

    /**
     * Prepares a centered zoom of the complete page, including its wallpaper.
     * The application hides private hand faces before calling this method.
     * Only temporary leaf labels move: BGW inherits animated CSS variables
     * through containers, so animating a parent would transform its children twice.
     */
    internal fun prepareEntrance() {
        cancelEntrance()
        val version = entranceVersion
        readyButton.isDisabled = true
        hiddenContent = components.filterIsInstance<LabeledUIComponent>().map { it to it.isVisible }
        val backdrop = Label(
            width = width, height = height, text = "", visual = restingBackground.copy()
        ).apply { isDisabled = true }
        entranceSprites = listOf(backdrop) + hiddenContent.filter { it.second }.map { (original, _) ->
            Label(
                posX = original.posX, posY = original.posY,
                width = original.width, height = original.height,
                text = original.text, font = original.font, alignment = original.alignment,
                visual = original.visual.copy()
            ).apply {
                isDisabled = true
                opacity = original.opacity
                rotation = original.rotation
                zIndex = original.zIndex + 1
            }
        }
        val movements = entranceSprites.flatMap(::entranceMovements)
        hiddenContent.forEach { (component, _) -> component.isVisible = false }
        background = ColorVisual.TRANSPARENT
        addComponents(entranceSprites)
        preparedEntranceAnimation = ParallelAnimation(movements).apply {
            onFinished = { finishEntrance(version) }
        }
    }

    /** All leaves follow the same screen-center transform without changing the real controls. */
    private fun entranceMovements(sprite: Label): List<Animation> {
        val finalX = sprite.posX
        val finalY = sprite.posY
        val finalOpacity = sprite.opacity
        val initialScale = 0.08
        sprite.posX = width / 2 + initialScale * (finalX + sprite.width / 2 - width / 2) - sprite.width / 2
        sprite.posY = height / 2 + initialScale * (finalY + sprite.height / 2 - height / 2) - sprite.height / 2
        sprite.scaleX = initialScale
        sprite.scaleY = initialScale
        // Keep the prepared thumbnail invisible until the renderer starts its native timeline.
        sprite.opacity = 0.0
        return listOf(
            MovementAnimation(sprite, fromX = sprite.posX, fromY = sprite.posY,
                toX = finalX, toY = finalY, duration = 300),
            ScaleAnimation(sprite, fromScaleX = initialScale, fromScaleY = initialScale,
                toScaleX = 1.0, toScaleY = 1.0, duration = 300),
            FadeAnimation(sprite, fromOpacity = sprite.opacity, toOpacity = finalOpacity, duration = 210)
        )
    }

    private fun finishEntrance(version: Int) {
        if (version != entranceVersion || !entranceStarted || preparedEntranceAnimation == null) return
        restoreContent()
        readyButton.isDisabled = false
    }

    private fun cancelEntrance() {
        entranceVersion++
        restoreContent()
    }

    /** Removing only this presentation never interrupts the table's unrelated animations. */
    private fun restoreContent() {
        background = restingBackground
        hiddenContent.forEach { (component, visible) -> component.isVisible = visible }
        hiddenContent = emptyList()
        entranceSprites.forEach { it.visual = ColorVisual.TRANSPARENT }
        removeComponents(entranceSprites)
        entranceSprites = emptyList()
        entranceStarted = false
        preparedEntranceAnimation = null
    }

    /**
     * Setzt den nächsten Spieler und aktualisiert die entsprechenden
     * Anzeigen in der Spielansicht.
     *
     * Zeigt an, welcher Spieler an der Reihe ist, und fordert dazu auf,
     * das Gerät an diesen Spieler weiterzugeben.
     *
     * @param PlayerName Name des nächsten Spielers.
     */
    fun setNextPlayer(playerName: String){
        this.nextPlayerName = playerName
        playerTurnLabel.text = "$playerName ist dran"

        instructionLabel.text = "Gib das Gerät an $playerName weiter."
    }
}


