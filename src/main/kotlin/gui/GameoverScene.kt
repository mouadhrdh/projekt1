package gui

import entity.Faculty
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.components.uicomponents.UIComponent
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.ImageVisual

class GameoverScene (
    private val onNewGameClicked: () -> Unit = {},
    private val onQuitClicked: () -> Unit = {}
    ) : MenuScene(width = 1920, height = 1080) {
        private val cardComponents = mutableListOf<UIComponent>()

        private val crownLabel = Label(
            width = 100, height = 60, posX = 910, posY = 40,
            text = "\uD83D\uDC51",
            font = Font(size = 48)
        )

        private val titleLabel = Label(
            width =1000, height = 90, posX = 460, posY = 90,
            text = "Spiel beendet",
            font = Font(size = 72, color = Color(255, 204, 0), fontWeight = Font.FontWeight.BOLD)
        )

        private val pokerTable = Label(
            width = 1600, height = 680, posX = 130, posY = 160
        ).apply {
            visual = ImageVisual("EllipseMitGold.png")
        }
    val newGameButton = Button(
        width = 250, height = 60, posX = 680, posY = 880,
        text = "Neues Spiel",
        font = Font(size = 24, color = Color(20, 20, 20), fontWeight = Font.FontWeight.BOLD)
        ).apply {
            visual = ColorVisual(255, 204, 0)
    }

    val quitButton = Button(
        width = 250, height = 60, posX = 990, posY = 880,
        text = "Beenden",
        font = Font(size = 24, color = Color(255, 255, 255),fontWeight = Font.FontWeight.BOLD)
    ).apply {
        visual = ColorVisual(50, 90, 70)
    }

    init {
        background = ColorVisual(15, 25, 25)
        addComponents(pokerTable, crownLabel, titleLabel, newGameButton, quitButton)

        newGameButton.onMouseClicked = {onNewGameClicked()}
        quitButton.onMouseClicked = {onQuitClicked()}
    }

    fun showWinners(rangliste: List<Pair<Int, Faculty>>){
        cardComponents.forEach { removeComponents(it) }
        cardComponents.clear()

        if (rangliste.isEmpty()) return

        val sortedRangliste = rangliste.sortedBy { it. first}

        val cardSuits = listOf("K ♠", "A ❤", "J ♦", "Q ♣")
        val suitColors = listOf(
            Color(20, 20, 20),
            Color(220, 40, 40),
            Color(220, 40, 40),
            Color(20, 20, 20)
        )

        val winnerStep = 390.0
        val regularStep = 240.0

        val winnerCount = sortedRangliste.count { it.first == 1 }
        val regularCount = sortedRangliste.size - winnerCount

        val totalWidth = (winnerCount * winnerStep) + (regularCount * regularStep)
        var startX = (1920.0 - totalWidth) / 2.0

        for ((index, eintrag) in sortedRangliste.withIndex()) {
            val rang = eintrag.first
            val faculty = eintrag.second

            val isWinner = (rang == 1)

            val suitText = cardSuits.getOrElse(index) { "${index + 1} ♠" }
            val suitColor = suitColors.getOrElse(index) { Color(20, 20, 20)}

            if (isWinner) {
                val currentWinnerElements = mutableListOf<UIComponent>()

                val fanRotations = listOf(-28.0, -22.0, -16.0)
                val fanXOffsets = listOf(-60.0, -40.0, -20.0)

                for (i in 0..2) {
                    val fanCard = Label(
                        width = 300, height = 440, posX = startX + fanXOffsets[i], posY = 250
                    ).apply {
                        visual = ColorVisual(25, 65, 50)
                        rotation = fanRotations[i]
                    }
                    currentWinnerElements.add(fanCard)
                }


                val winnerCard = Label(
                    width = 310, height = 450, posX = startX, posY = 240
                ).apply {
                    visual = ImageVisual("WhiteCard.png")
                    rotation = -10.0
                }

                currentWinnerElements.add(winnerCard)

                val topleftSuit = Label(
                    width =60, height = 60, posX = startX + 10, posY = 250,
                    text = "K\n♠", font = Font(size = 22, color = suitColor, fontWeight = Font.FontWeight.BOLD)
                ).apply { rotation = -10.0 }

                val bottomRightSuit = Label(
                    width = 60, height = 60, posX = startX + 240, posY = 610,
                    text = "♠\nK", font = Font(size = 22, color = suitColor, fontWeight = Font.FontWeight.BOLD)
                ).apply { rotation = -10.0 }

                val badge = Label(
                    width = 60, height = 60, posX = startX + 125, posY = 265,
                    text = "\uD83D\uDC51", font = Font(size = 32)
                ).apply { rotation = -10.0 }

                val winnerText = Label(
                    width = 310, height = 40, posX = startX, posY = 325,
                    text = "Gewinner",
                    font = Font(size = 26, color = Color(20, 20,20), fontWeight = Font.FontWeight.BOLD)
                ).apply { rotation = -10.0 }

                val nameLabel = Label(
                    width = 310, height = 40, posX = startX, posY = 375,
                    text = faculty.name,
                    font = Font(size = 28, color = Color(40, 40, 40), fontWeight = Font.FontWeight.BOLD)
                ).apply { rotation = -10.0 }

                val pointsLabel = Label(
                    width = 310, height = 90, posX = startX, posY = 435,
                    text = "${faculty.researchPoints}\nPunkte",
                    font = Font(size = 44, color = Color(10, 10, 10), fontWeight = Font.FontWeight.BOLD)
                ).apply { rotation = -10.0 }


                currentWinnerElements.addAll(
                    listOf(topleftSuit, bottomRightSuit, winnerText, badge, nameLabel, pointsLabel)
                )
                currentWinnerElements.forEach { addComponents(it) }
                cardComponents.addAll(currentWinnerElements)

                startX += winnerStep

            } else {

                val cardBg = Label(
                    width = 210, height = 310, posX = startX, posY = 330
                ).apply { visual = ImageVisual("WhiteCard.png") }

                val topLeftSuit = Label(
                    width = 50, height = 50, posX = startX + 8, posY = 335,
                    text = suitText.replace(" ", "\n"),
                    font = Font(size = 18, color = suitColor, fontWeight = Font.FontWeight.BOLD)
                )

                val centerSymbol = Label(
                    width = 210, height = 60,posX = startX, posY = 345,
                    text = suitText.takeLast(1),
                    font = Font(size = 36, color = suitColor)
                )

                val rankText = if (rang == 1) "\uD83D\uDC51 Gewinner" else "$rang. Platz"
                val rankTextColor = if (rang == 1) Color(220, 160, 0) else Color(40, 40, 40)

                val nameLabel = Label(
                    width = 210, height = 30, posX = startX, posY = 395,
                    text = faculty.name,
                    font = Font(size = 20, color = Color(30, 30, 30), fontWeight = Font.FontWeight.BOLD)
                )

                val pointsLabel = Label(
                    width = 210, height = 70, posX = startX, posY = 455,
                    text = "${faculty.researchPoints}\nPunkte",
                    font = Font(size = 32, color = Color(10, 10, 10), fontWeight = Font.FontWeight.BOLD)
                )

                val elements = listOf(
                    cardBg, topLeftSuit, centerSymbol, nameLabel, pointsLabel
                )
                elements.forEach { addComponents(it) }
                cardComponents.addAll(elements)
                startX += regularStep
            }

        }
    }
    }
