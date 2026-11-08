package gui

import java.lang.ref.WeakReference
import tools.aqua.bgw.components.uicomponents.Button
import tools.aqua.bgw.style.Cursor
import tools.aqua.bgw.visual.ImageVisual

/** Keeps the visible mute buttons in sync without retaining discarded game frames. */
internal class AudioControls(private val audio: GameAudio) {
    private val buttons = mutableListOf<WeakReference<Button>>()

    /** Creates one speaker control with distinct audible and muted states. */
    fun createButton(): Button {
        val button = Button(
            posX = 1368, posY = 844, width = 48, height = 44, text = ""
        ).apply {
            zIndex = 4
            onMouseClicked = {
                if (!isDisabled) {
                    audio.toggleMuted()
                    refreshButtons()
                    if (!audio.isMuted) audio.play(SoundEffect.CLICK)
                }
            }
        }
        buttons.removeAll { it.get() == null }
        buttons += WeakReference(button)
        updateButton(button)
        return button
    }

    private fun refreshButtons() {
        val iterator = buttons.iterator()
        while (iterator.hasNext()) {
            val button = iterator.next().get()
            if (button == null) iterator.remove() else updateButton(button)
        }
    }

    private fun updateButton(button: Button) {
        val image = if (audio.isMuted) "images/audio-off.svg" else "images/audio-on.svg"
        if ((button.visual as? ImageVisual)?.path == image) return
        button.visual = ImageVisual(image).apply {
            style.cursor = Cursor.POINTER
        }
    }
}
