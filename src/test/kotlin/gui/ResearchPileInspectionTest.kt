package gui

import entity.CardSuit
import entity.CardValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ImageVisual

/** Prüft das Öffnen eines öffentlichen Stapels über die tatsächlichen Spieltisch-Schaltflächen. */
class ResearchPileInspectionTest {
    @Test
    fun inspectsEveryCardWithoutSubmittingTheSelectedAction() {
        val suit = CardSuit.SPADES
        val cards = CardValue.entries.map { CardFaceState(suit, it) }
        val scene = FacultyGameScene()
        val inspected = mutableListOf<List<CardFaceState>>()
        val submitted = mutableListOf<Pair<GameAction, GameTarget>>()
        scene.onResearchRequested = { player, field, pile ->
            assertEquals("Ada", player)
            assertEquals(suit, field)
            inspected += pile
        }
        scene.onTargetSelected = { action, target -> submitted += action to target }
        scene.render(GameTableState(
            players = listOf(PlayerTableState("Ada", 0, mapOf(suit to cards)), PlayerTableState("Ben", 0)),
            currentPlayerIndex = 0,
            handCards = emptyList(), literature = emptyList(), drawCount = 39,
            discardCount = 0, discardTop = null, actionPoints = 2,
            availableActions = setOf(GameAction.PUBLISH_RESEARCH)
        ))
        val topCard = scene.components.filterIsInstance<Label>().single { it.text == "A♠" }
        val pileButton = buttonUnder(scene, topCard)
        click(pileButton)

        val caption = scene.components.filterIsInstance<Label>()
            .single { it.text == GameAction.PUBLISH_RESEARCH.caption }
        click(buttonUnder(scene, caption))
        click(pileButton, MouseButtonType.RIGHT_BUTTON)

        assertEquals(listOf(cards, cards), inspected)
        assertEquals(emptyList(), submitted)
        click(pileButton)
        val expected = listOf<Pair<GameAction, GameTarget>>(
            GameAction.PUBLISH_RESEARCH to GameTarget.Research(0, suit)
        )
        assertEquals(expected, submitted)
    }

    @Test
    fun detailShowsAllThirteenFacesInPileOrder() {
        val cards = CardValue.entries.map { CardFaceState(CardSuit.SPADES, it) }
        val scene = ResearchPileScene("Ada", CardSuit.SPADES, cards) {}
        val labels = scene.components.filterIsInstance<Label>()
        val images = labels.mapNotNull { (it.visual as? ImageVisual)?.path }

        assertEquals(cards.map { "images/card-faces/spades-${it.value.name.lowercase()}.svg" }, images)
        assertEquals(1, labels.count { it.text == "Unterste Karte links · Oberste Karte rechts" })
    }

    private fun buttonUnder(scene: FacultyGameScene, label: Label): Button {
        val x = label.posX + label.width / 2
        val y = label.posY + label.height / 2
        return scene.components.filterIsInstance<Button>().single {
            x in it.posX..(it.posX + it.width) && y in it.posY..(it.posY + it.height)
        }
    }

    private fun click(button: Button, mouseButton: MouseButtonType = MouseButtonType.LEFT_BUTTON) {
        assertFalse(button.isDisabled)
        requireNotNull(button.onMouseClicked).invoke(MouseEvent(mouseButton, button.posX, button.posY))
    }
}
