package gui

import entity.Faculty
import tools.aqua.bgw.components.ComponentView
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.components.uicomponents.UIComponent
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import javax.swing.text.StyleConstants.FontSize

class GameoverScene (
    private val onNewGameClicked: () -> Unit = {},
    private val onQuitClicked: () -> Unit = {}
    ) : MenuScene(width = 1920, height = 1080) {
        private val cardComponents = mutableListOf<UIComponent>()

        private val titleLabel = Label(
            width =1000, height = 100, posX = 460, posY = 80,
            text = "Spiel beendet",
            font = Font(size = 72, color = Color(255, 204, 0), fontWeight = Font.FontWeight.BOLD)
        )

    val newGameButton = Button(
        width = 250, height = 60, posX = 680, posY = 900,
        text = "Neues Spiel",
        font = Font(size = 24, fontWeight = Font.FontWeight.BOLD)
        ).apply {
            visual = ColorVisual(255, 204, 0)
    }

    val quitButton = Button(
        width = 250, height = 60, posX = 990, posY = 900,
        text = "Beenden",
        font = Font(size = 24, color = Color(255, 255, 255),fontWeight = Font.FontWeight.BOLD)
    ).apply {
        visual = ColorVisual(50, 90, 70)
    }

    init {
        background = ColorVisual(22, 38, 35)
        addComponents(titleLabel, newGameButton, quitButton)

        newGameButton.onMouseClicked = {onNewGameClicked()}
        quitButton.onMouseClicked = {onQuitClicked()}
    }

    fun showWinners(rangliste: List<Pair<Int, Faculty>>){
        cardComponents.forEach { removeComponents(it) }
        cardComponents.clear()

        var startX = 400.0

        for ((index, eintrag) in rangliste.withIndex()) {
            val rang = eintrag.first
            val faculty = eintrag.second
            val isWinner = (rang == 1 && index == 0)

            val width = if (isWinner) 300.0 else 220.0
            val height = if (isWinner) 420 else 320.0
            val posY = if (isWinner) 280.0 else 350.0
            val rot = if (isWinner) -10.0 else 0.0

            val cardBg = Label(
                width = width, height = height, posX = startX, posY = posY
            ).apply {
                visual = ColorVisual(245, 240, 230)
                rotation = rot
            }

            val nameLabel = Label(
                width = width, height = 50, posX = startX, posY = posY + 60,
                text = "Spieler ${index + 1}",
                font = Font(size = if (isWinner) 32 else 24, fontWeight = Font.FontWeight.BOLD)
            ).apply { rotation = rot }

            val pointsLabel = Label(
                width = width, height = 100, posX = startX, posY = posY + 160,
                text = "${faculty.researchPoints}\nPunkte",
                font = Font(size = if (isWinner) 48 else 36, fontWeight = Font.FontWeight.BOLD)
            ).apply { rotation = rot }

            val items = listOf(cardBg, nameLabel, pointsLabel)
            items.forEach { addComponents(it) }
            cardComponents.addAll(items)
            startX += if (isWinner) 350.0 else 250.0
        }
    }
    }
