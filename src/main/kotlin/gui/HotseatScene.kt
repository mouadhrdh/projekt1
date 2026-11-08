package gui

import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.ImageVisual
import tools.aqua.bgw.core.Color
import java.awt.Image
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
) : MenuScene(width = 1920, height = 1080) {
    private val titleLabel = Label(
        width = 1920,
        height = 80,
        posX = 0,
        posY = 320,
        text = "Spielerwechsel",
        font = Font(size = 48, color = Color(255, 204, 0), fontWeight = Font.FontWeight.BOLD)
    )

    private val playerTurnLabel = Label(
        width = 1920,
        height = 60,
        posX = 0,
        posY = 420,
        text = "$nextPlayerName ist dran",
        font = Font(size = 32, color = Color(255, 255, 255), fontWeight = Font.FontWeight.BOLD)
    )

    private val instructionLabel = Label(
        width = 1920,
        height = 50,
        posX = 0,
        posY = 490,
        text = "Gib das Gerät an $nextPlayerName weiter.",
        font = Font(size =24, color = Color(220, 220, 220))
    )

    val readyButton = Button(
        width = 220,
        height = 60,
        posX = (1920-220)/2,
        posY = 580,
        text = "Bereit",
        font = Font(size = 20, color = Color(255, 255, 255), fontWeight = Font.FontWeight.BOLD)
    ).apply {
        visual = ColorVisual(Color(35, 78, 59))
    }

    init {
        background = ImageVisual("HotseatSceneFertig.png")

        addComponents(titleLabel, playerTurnLabel, instructionLabel, readyButton)

        readyButton.onMouseClicked = {
            onReadyClicked()
        }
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
    fun setNextPlayer(PlayerName: String){
        this.nextPlayerName = PlayerName
        playerTurnLabel.text = "$PlayerName ist dran"

        instructionLabel.text = "Gib das Gerät an $playerName weiter."
    }
}


