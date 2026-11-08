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

    /**
     * Überprüft, ob alle Karten eines Forschungsstapels einzeln betrachtet
     * werden können, ohne dabei die ausgewählte Spielaktion auszuführen.
     *
     * Dabei wird geprüft, dass:
     * - ein Klick auf den Forschungsstapel dessen Karten zur Betrachtung öffnet.
     * - ein Rechtsklick ebenfalls nur die Kartenansicht öffnet.
     * - erst durch einen erneuten Linksklick die ausgewählte Aktion übermittelt wird.
     */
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

    /**
     * Überprüft, ob in der Detailansicht eines Forschungsstapels alle
     * 13 Karten in der richtigen Reihenfolge angezeigt werden.
     *
     * Dabei wird kontrolliert, ob die Kartenbilder der Kartenwerte
     * korrekt zugeordnet sind und die Beschriftung zur Kartenreihenfolge
     * genau einmal vorhanden ist.
     */
    @Test
    fun detailShowsAllThirteenFacesInPileOrder() {
        val cards = CardValue.entries.map { CardFaceState(CardSuit.SPADES, it) }
        val scene = ResearchPileScene("Ada", CardSuit.SPADES, cards) {}
        val labels = scene.components.filterIsInstance<Label>()
        val images = labels.mapNotNull { (it.visual as? ImageVisual)?.path }

        assertEquals(cards.map { "images/card-faces/spades-${it.value.name.lowercase()}.svg" }, images)
        assertEquals(1, labels.count { it.text == "Unterste Karte links · Oberste Karte rechts" })
    }

    /**
     * Ermittelt den Button, der sich an der Position des übergebenen Labels befindet.
     *
     * @param scene Die Spielszene, in der nach dem Button gesucht wird.
     * @param label Das Label, dessen Position zur Suche verwendet wird.
     * @return Der Button, der das Label überdeckt.
     */
    private fun buttonUnder(scene: FacultyGameScene, label: Label): Button {
        val x = label.posX + label.width / 2
        val y = label.posY + label.height / 2
        return scene.components.filterIsInstance<Button>().single {
            x in it.posX..(it.posX + it.width) && y in it.posY..(it.posY + it.height)
        }
    }

    /**
     * Simuliert einen Mausklick auf den übergebenen Button.
     *
     * Prüft zunächst, ob der Button aktiviert ist, und löst anschließend
     * das zugehörige Mausklick-Ereignis aus.
     *
     * @param button Der Button, auf den geklickt werden soll.
     * @param mouseButton Die verwendete Maustaste (standardmäßig die linke Maustaste).
     */
    private fun click(button: Button, mouseButton: MouseButtonType = MouseButtonType.LEFT_BUTTON) {
        assertFalse(button.isDisabled)
        requireNotNull(button.onMouseClicked).invoke(MouseEvent(mouseButton, button.posX, button.posY))
    }
}
