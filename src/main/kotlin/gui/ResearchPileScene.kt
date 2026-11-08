package gui

import entity.CardSuit
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.core.Alignment
import tools.aqua.bgw.core.MenuScene
import tools.aqua.bgw.util.Font

/** Zeigt einen öffentlichen Forschungsstapel in Reihenfolge von unten nach oben. */
internal class ResearchPileScene(
    playerName: String,
    suit: CardSuit,
    cards: List<CardFaceState>,
    onClose: () -> Unit
) : MenuScene(
    width = PUBLICATION_SCENE_WIDTH,
    height = PUBLICATION_SCENE_HEIGHT,
    background = publicationScrim()
) {
    /** Optional click feedback connected by the host before displaying this menu. */
    internal var soundFeedback: (SoundEffect) -> Unit = {}

    init {
        val height = PublicationLayout.DETAIL_PANEL_HEIGHT
        val top = publicationPanelTop(height)
        val margin = PublicationLayout.PANEL_MARGIN
        val left = PUBLICATION_PANEL_LEFT + margin
        val contentWidth = PUBLICATION_PANEL_WIDTH - 2 * margin
        val field = when (suit) {
            CardSuit.SPADES -> "Künstliche Intelligenz"
            CardSuit.HEARTS -> "IT-Sicherheit"
            CardSuit.DIAMONDS -> "Software Engineering"
            CardSuit.CLUBS -> "Theoretische Informatik"
        }

        backgroundOpacity = 1.0
        addComponents(publicationPanel(height))
        addComponents(
            publicationText(left, top + 24, contentWidth, 36,
                "Forschungsstapel · $playerName",
                publicationFont(24, weight = Font.FontWeight.BOLD), Alignment.CENTER_LEFT),
            publicationText(left, top + 64, contentWidth, 24,
                "$suit $field · ${cardCountText(cards.size)}", publicationFont(14), Alignment.CENTER_LEFT),
            publicationText(left, top + 238, contentWidth, 27,
                "Unterste Karte links · Oberste Karte rechts", publicationFont(14))
        )
        val firstX = PublicationLayout.cardRowStartX(cards.size)
        val step = PublicationLayout.cardStep(cards.size)
        cards.forEachIndexed { index, card ->
            addComponents(publicationCardImage(firstX + index * step, PublicationLayout.cardY(), card))
        }
        addComponents(Button(
            posX = left + contentWidth - 170, posY = top + height - 70,
            width = 170, height = 48, text = "Schließen",
            font = publicationFont(18, "#12352B", Font.FontWeight.SEMI_BOLD),
            visual = publicationFill("#FFC83D", 8, true)
        ).apply { onMouseClicked = { soundFeedback(SoundEffect.CLICK); onClose() } })
    }
}
