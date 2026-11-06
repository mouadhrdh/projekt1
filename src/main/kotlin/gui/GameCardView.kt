package gui

import entity.CardSuit
import javax.imageio.ImageIO
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.Alignment
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.style.BorderRadius
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.ImageVisual

/**
 * Displays a card using native rank text and the original exported suit images.
 *
 * Selection lifts the view by eight pixels and shows a four-pixel gold border.
 * It changes only the display, never the game or the card data.
 *
 * @param posX Horizontal card position in its parent.
 * @param posY Resting vertical card position in its parent.
 * @param initialCard Initial card display data.
 */
class GameCardView(
    posX: Number,
    posY: Number,
    initialCard: CardFaceState
) : Pane<Label>(
    posX = posX,
    posY = posY,
    width = 64,
    height = 96,
    visual = ColorVisual.TRANSPARENT
) {
    /** Original vertical position used for exact, drift-free deselection. */
    private val restingPosY = posY.toDouble()

    /** Current display data; replacing it refreshes the rank and suit images. */
    var card: CardFaceState = initialCard
        set(value) {
            field = value
            renderFace()
        }

    /** Full card background, also used for the selected gold border. */
    private val outer = Label(
        width = 64, height = 96, text = "",
        visual = cardRoundedVisual("#F7F1E3", 8)
    ).apply { isDisabled = true }

    /** Cream surface inset by four pixels while selected. */
    private val surface = Label(
        posX = 2, posY = 2, width = 60, height = 92, text = "",
        visual = cardRoundedVisual("#F7F1E3", 6)
    ).apply { isDisabled = true }

    /** Dynamic rank text, independent of the suit-image rendering. */
    private val cornerRank = Label(
        posX = 5, posY = 5, width = 20, height = 20,
        alignment = Alignment.TOP_LEFT,
        visual = ColorVisual.TRANSPARENT
    ).apply { isDisabled = true }

    /** Small original suit image beside the rank. */
    private val cornerSuit = Label(
        width = 1, height = 1, text = "",
        visual = ColorVisual.TRANSPARENT
    ).apply { isDisabled = true }

    /** Large original suit image centered in the card body. */
    private val centerSuit = Label(
        width = 1, height = 1, text = "",
        visual = ColorVisual.TRANSPARENT
    ).apply { isDisabled = true }

    /** Transparent top layer receiving clicks when a callback is assigned. */
    private val hitbox = Label(
        width = 64, height = 96, text = "",
        visual = ColorVisual.TRANSPARENT
    ).apply { isDisabled = true }

    /** Whether the view has a four-pixel gold border and an eight-pixel lift. */
    var isSelected: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            renderSelection()
        }

    /** Click callback, evaluated with the current card data. */
    var onCardClicked: ((CardFaceState) -> Unit)? = null
        set(value) {
            field = value
            hitbox.isDisabled = value == null
        }

    init {
        addAll(outer, surface, centerSuit, cornerRank, cornerSuit, hitbox)
        hitbox.onMouseClicked = {
            if (!isDisabled) onCardClicked?.invoke(card)
        }
        renderFace()
        renderSelection()
    }

    /**
     * Rotates the complete card after rejecting nonfinite angles.
     *
     * @param degrees Clockwise rotation angle.
     * @throws IllegalArgumentException if the angle is not finite.
     */
    fun setCardAngle(degrees: Double) {
        require(degrees.isFinite()) { "Card angle must be finite." }
        rotation = degrees
    }

    /** Updates the native rank and fits both suit images without stretching. */
    private fun renderFace() {
        val ink = when (card.suit) {
            CardSuit.HEARTS, CardSuit.DIAMONDS -> "#FF383C"
            else -> "#172C2A"
        }
        val rank = card.value.toString()
        val rankWidth = if (rank.length > 1) 20.0 else 12.0
        cornerRank.text = rank
        cornerRank.width = rankWidth
        cornerRank.font = Font(
            size = 16,
            color = Color(ink),
            family = "Inter",
            fontWeight = Font.FontWeight.BOLD
        )

        val asset = cardSuitAsset(card.suit)
        fitCardSuitImage(centerSuit, asset, 14.0, 34.0, 36.0, 44.0)
        fitCardSuitImage(cornerSuit, asset, 5.0 + rankWidth + 2.0, 7.0, 14.0, 16.0)
    }

    /** Updates the selection border and derives position from the resting baseline. */
    private fun renderSelection() {
        val inset = if (isSelected) 4.0 else 2.0
        this.posY = restingPosY - if (isSelected) 8.0 else 0.0
        outer.visual = cardRoundedVisual(
            if (isSelected) "#FFD23F" else "#F7F1E3", 8
        )
        surface.posX = inset
        surface.posY = inset
        surface.width = 64.0 - inset * 2
        surface.height = 96.0 - inset * 2
        surface.visual = cardRoundedVisual("#F7F1E3", 8 - inset.toInt())
    }
}

/**
 * Stores an original PNG resource and its unchanged pixel dimensions.
 *
 * @property path Classpath resource path without a leading slash.
 * @property width Original image width in pixels.
 * @property height Original image height in pixels.
 */
private data class CardSuitAsset(
    val path: String,
    val width: Double,
    val height: Double
)

/** Cached PNG dimensions, read once per suit without modifying the images. */
private val cardSuitAssets = mutableMapOf<CardSuit, CardSuitAsset>()

/** Loads and caches the original exported PNG dimensions for a suit. */
private fun cardSuitAsset(suit: CardSuit): CardSuitAsset =
    cardSuitAssets.getOrPut(suit) {
        val path = when (suit) {
            CardSuit.SPADES -> "images/suit-spades.png"
            CardSuit.HEARTS -> "images/suit-hearts.png"
            CardSuit.DIAMONDS -> "images/suit-diamonds.png"
            CardSuit.CLUBS -> "images/suit-clubs.png"
        }
        val stream = requireNotNull(
            GameCardView::class.java.classLoader.getResourceAsStream(path)
        ) { "Missing card-suit resource: $path" }
        val image = stream.use {
            requireNotNull(ImageIO.read(it)) { "Invalid card-suit PNG: $path" }
        }
        require(image.width > 0 && image.height > 0) {
            "Card-suit PNG dimensions must be positive: $path"
        }
        CardSuitAsset(path, image.width.toDouble(), image.height.toDouble())
    }

/** Fits an image inside a bounding box while preserving its PNG aspect ratio. */
private fun fitCardSuitImage(
    label: Label,
    asset: CardSuitAsset,
    left: Double,
    top: Double,
    maxWidth: Double,
    maxHeight: Double
) {
    val scale = minOf(maxWidth / asset.width, maxHeight / asset.height)
    label.width = asset.width * scale
    label.height = asset.height * scale
    label.posX = left + (maxWidth - label.width) / 2.0
    label.posY = top + (maxHeight - label.height) / 2.0
    label.visual = ImageVisual(asset.path)
}

/** Creates a solid rounded card background using supported BGW styling. */
private fun cardRoundedVisual(hex: String, radius: Int): ColorVisual =
    ColorVisual(Color(hex)).apply {
        style.borderRadius = BorderRadius(radius)
    }

