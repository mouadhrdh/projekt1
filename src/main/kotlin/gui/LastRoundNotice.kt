package gui

import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import tools.aqua.bgw.components.layoutviews.Pane
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.core.BoardGameApplication
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.style.BorderRadius
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.ImageVisual

/** A centered, non-interactive final-round banner whose timeout is independent of card animations. */
internal class LastRoundNotice(
    private val schedule: (Long, () -> Unit) -> (() -> Unit) = ::scheduleNoticeDismissal
) {
    /** One retained root keeps the notice visible across ordinary table refreshes. */
    val view = Pane<Label>(
        posX = 510, posY = 346, width = 420, height = 208,
        visual = noticeFill("#D65056", 18)
    ).apply {
        isVisible = false
        isDisabled = true
        zIndex = 400
        add(Label(posX = 2, posY = 2, width = 416, height = 204,
            visual = noticeFill("#203B35", 16)).apply { isDisabled = true })
        add(Label(posX = 176, posY = 16, width = 68, height = 68,
            visual = ImageVisual("images/last-round-warning.svg")).apply { isDisabled = true })
        add(noticeText(92, 40, "Schlussrunde", 28, "#F8FFF9", Font.FontWeight.BOLD))
        add(noticeText(134, 32, "Letzte Runde!", 21, "#FFD166", Font.FontWeight.SEMI_BOLD))
        add(noticeText(171, 26, "Der Nachziehstapel ist leer.", 16, "#D5E7DE"))
    }

    private var version = 0
    private var cancelTimeout: (() -> Unit)? = null

    /** Shows the warning for one second without delaying input or any running native animation. */
    @Synchronized
    fun show() {
        dismiss()
        val shownVersion = version
        view.isVisible = true
        cancelTimeout = schedule(1000) {
            synchronized(this) {
                if (version == shownVersion) {
                    cancelTimeout = null
                    view.isVisible = false
                }
            }
        }
    }

    /** Cancels pending dismissal and makes already queued callbacks harmless after navigation. */
    @Synchronized
    fun dismiss() {
        version++
        cancelTimeout?.invoke()
        cancelTimeout = null
        if (view.isVisible) view.isVisible = false
    }
}

private fun noticeFill(hex: String, radius: Int) = ColorVisual(Color(hex)).apply {
    style.borderRadius = BorderRadius(radius)
}

private fun noticeText(
    y: Int, height: Int, text: String, size: Int, color: String,
    weight: Font.FontWeight = Font.FontWeight.NORMAL
) = Label(posX = 16, posY = y, width = 388, height = height, text = text,
    font = Font(size = size, color = Color(color), family = "Inter", fontWeight = weight)
).apply { isDisabled = true }

/** One daemon services finite notices; cancelled work never accumulates or blocks application exit. */
private val noticeScheduler by lazy {
    ScheduledThreadPoolExecutor(1) { task ->
        Thread(task, "SoPra notice dismissal").apply { isDaemon = true }
    }.apply { removeOnCancelPolicy = true }
}

private fun scheduleNoticeDismissal(delayMillis: Long, action: () -> Unit): () -> Unit {
    val future = noticeScheduler.schedule({
        BoardGameApplication.runOnGUIThread(Runnable(action))
    }, delayMillis, TimeUnit.MILLISECONDS)
    return { future.cancel(false); Unit }
}
