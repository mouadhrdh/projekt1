package gui

import entity.CardSuit
import entity.CardValue
import entity.Faculty
import entity.FacultyGame
import entity.ResearchCard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import service.RootService
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent
import tools.aqua.bgw.visual.ImageVisual

/** Checks service-backed publication and the private part of the Hotseat handover. */
class LiveTableIntegrationTest {

    /**
     * Überprüft, ob die Aktion „Forschung veröffentlichen“ den ausgewählten
     * eigenen Forschungsstapel korrekt veröffentlicht.
     *
     * Dabei wird geprüft, dass:
     * - die Aktion erst bei einem ausreichend gefüllten Forschungsstapel verfügbar ist.
     * - ein fremder Forschungsstapel nicht ausgewählt werden kann.
     * - die Veröffentlichung die Forschungspunkte und Aktionspunkte korrekt aktualisiert.
     * - die veröffentlichten Karten korrekt in der Spielansicht angezeigt werden.
     * - die Spielansicht nach erfolgreicher Veröffentlichung genau einmal aktualisiert wird.
     */
    @Test
    fun publicationUsesTheSelectedOwnPileAndRefreshesOnce() {
        val root = RootService()
        val game = FacultyGame(listOf(Faculty("Ada"), Faculty("Ben")))
        root.currentGame = game
        val active = game.faculties[0]
        val pile = active.researchActivity.getValue(CardSuit.SPADES)
        val bottom = ResearchCard(CardValue.TWO, CardSuit.SPADES)
        val top = ResearchCard(CardValue.THREE, CardSuit.SPADES)
        active.actionPoints = 2
        pile.push(bottom)
        assertFalse(GameAction.PUBLISH_RESEARCH in availableActions(game))
        pile.push(top)

        val scene = FacultyGameScene()
        val rendered = mutableListOf<GameTableState>()
        val controller = GameSceneController(root, scene) { state ->
            rendered += state
            scene.render(state)
        }
        controller.refreshAfterAction()
        val publish = buttonBehind(scene, GameAction.PUBLISH_RESEARCH.caption) { true }
        assertFalse(publish.isDisabled)
        rendered.clear()

        click(publish)
        click(buttonBehind(scene, "♠ KI") { it.posY < 300 })
        assertEquals(2, active.actionPoints)
        assertTrue(rendered.isEmpty())
        click(buttonBehind(scene, "♠ KI") { it.posY > 500 })

        assertTrue(pile.isEmpty())
        assertEquals(listOf(listOf(bottom, top)), active.publications)
        assertEquals(0, active.actionPoints)
        assertEquals(4, active.researchPoints)
        val after = rendered.single()
        val publishedFaces = listOf(
            CardFaceState(CardSuit.SPADES, CardValue.TWO),
            CardFaceState(CardSuit.SPADES, CardValue.THREE)
        )
        assertEquals(listOf(publishedFaces), after.players[0].publications)
        assertTrue(after.canEndTurn)
        assertFalse(GameAction.PUBLISH_RESEARCH in after.availableActions)
    }

    /**
     * Überprüft, ob beim Spielerwechsel ein Übergabezustand erstellt wird,
     * der die privaten Karten und Aktionsmöglichkeiten des nächsten Spielers verbirgt.
     *
     * Außerdem wird geprüft, ob nach der Übergabe die Handkarten und
     * Aktionsmöglichkeiten des neuen aktiven Spielers korrekt angezeigt werden.
     */
    @Test
    fun handoverSnapshotKeepsTheNextPlayersHandAndControlsPrivate() {
        val root = RootService()
        val game = FacultyGame(listOf(Faculty("Ada"), Faculty("Ben")))
        root.currentGame = game
        game.drawStack.push(ResearchCard(CardValue.ACE, CardSuit.HEARTS))
        game.faculties[0].handCards += ResearchCard(CardValue.TWO, CardSuit.SPADES)
        game.faculties[1].handCards += ResearchCard(CardValue.THREE, CardSuit.CLUBS)
        val scene = FacultyGameScene()
        val controller = GameSceneController(root, scene)

        root.gameService.endTurn()
        val hidden = requireNotNull(controller.tableState(showActiveHand = false))
        assertEquals(1, hidden.currentPlayerIndex)
        assertEquals(listOf(1, 1), hidden.players.map { it.handCount })
        assertTrue(hidden.handCards.isEmpty())
        assertTrue(hidden.drawnChoices.isEmpty())
        assertTrue(hidden.availableActions.isEmpty())
        assertFalse(hidden.canEndTurn)
        scene.renderHandover(hidden)
        assertFalse(drawPileCover(scene).isVisible)

        val revealed = requireNotNull(controller.tableState())
        scene.render(revealed)
        assertTrue(drawPileCover(scene).isVisible)
        assertEquals(listOf(CardFaceState(CardSuit.CLUBS, CardValue.THREE)), revealed.handCards)
        assertEquals(2, revealed.actionPoints)
        assertEquals(1, game.facultyAtTurn)
    }

    private fun drawPileCover(scene: FacultyGameScene): Label =
        scene.components.filterIsInstance<Label>().single {
            (it.visual as? ImageVisual)?.path == "images/card-back.png"
        }

    private fun buttonBehind(scene: FacultyGameScene, text: String, location: (Label) -> Boolean): Button {
        val label = scene.components.filterIsInstance<Label>().single { it.text == text && location(it) }
        val x = label.posX + label.width / 2
        val y = label.posY + label.height / 2
        return scene.components.filterIsInstance<Button>().single {
            x in it.posX..(it.posX + it.width) && y in it.posY..(it.posY + it.height)
        }
    }

    private fun click(button: Button) {
        requireNotNull(button.onMouseClicked).invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, button.posX, button.posY))
    }
}
