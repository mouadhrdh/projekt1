package gui

import entity.CardSuit
import entity.CardValue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Testet das Panel für die gezogenen Karten bei "Strategie anpassen" (A04). */
class DrawnChoicePanelTest {

    private val first = CardFaceState(CardSuit.HEARTS, CardValue.ACE)
    private val second = CardFaceState(CardSuit.DIAMONDS, CardValue.KING)

    /** Baut einen Anzeigezustand mit den angegebenen gezogenen Karten. */
    private fun table(drawn: List<CardFaceState>): GameTableState =
        GameTableState(
            players = listOf("Ada", "Ben").map { PlayerTableState(it, 1) },
            currentPlayerIndex = 0,
            handCards = listOf(CardFaceState(CardSuit.SPADES, CardValue.TWO)),
            literature = listOf(CardFaceState(CardSuit.CLUBS, CardValue.THREE)),
            drawCount = 41,
            discardCount = 0,
            discardTop = null,
            actionPoints = 2,
            availableActions = GameAction.entries.toSet(),
            drawnChoices = drawn
        )

    /** Liefert die Karten, die die Szene gerade anzeigt. */
    private fun shownCards(scene: FacultyGameScene): List<CardFaceState> =
        scene.components.filterIsInstance<GameCardView>().map { it.card }

    /** Mit gezogenen Karten zeigt die Szene beide Karten an. */
    @Test
    fun panelShowsBothDrawnCards() {
        val scene = FacultyGameScene()
        scene.render(table(listOf(first, second)))

        assertTrue(first in shownCards(scene))
        assertTrue(second in shownCards(scene))
    }

    /** Ohne gezogene Karten erscheint kein Panel. */
    @Test
    fun noPanelWithoutDrawnCards() {
        val scene = FacultyGameScene()
        scene.render(table(emptyList()))

        assertFalse(first in shownCards(scene))
        assertFalse(second in shownCards(scene))
    }

    /** Ein Klick auf die zweite gezogene Karte meldet das passende Ziel. */
    @Test
    fun clickOnDrawnCardSendsTarget() {
        val scene = FacultyGameScene()
        val requests = mutableListOf<Pair<GameAction, GameTarget>>()
        scene.onTargetSelected = { action, target -> requests += action to target }
        scene.render(table(listOf(first, second)))

        val view = scene.components.filterIsInstance<GameCardView>()
            .single { it.card == second }
        requireNotNull(view.onCardClicked).invoke(view.card)

        assertEquals(
            listOf<Pair<GameAction, GameTarget>>(
                GameAction.ADJUST_STRATEGY to GameTarget.Drawn(1)
            ),
            requests
        )
    }
}

