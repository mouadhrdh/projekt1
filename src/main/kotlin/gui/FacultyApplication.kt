package gui

import service.RootService
import tools.aqua.bgw.core.BoardGameApplication
import tools.aqua.bgw.core.Color
import tools.aqua.bgw.util.Font
import tools.aqua.bgw.visual.ColorVisual
import tools.aqua.bgw.visual.CompoundVisual
import tools.aqua.bgw.visual.ImageVisual

/**
 * Initializes the application services and displays its scenes.
 *
 * The interface uses a virtual coordinate system of 1440 by 900
 * pixels. The decorative background fills the application window.
 */
class FacultyApplication : BoardGameApplication(
    "Exzellente Informatik-Forschung",
    width = 1440,
    height = 900
) {

    /** Shared access to the application services. */
    val rootService = RootService()

    /** Start menu for configuring the players. */
    private val startMenuScene = NewGameScene()

    init {
        loadInterFonts()

        background = CompoundVisual(
            ColorVisual(Color("#172C2A")),
            ImageVisual("images/start-decorations.png")
        )

        showMenuScene(startMenuScene)
    }

    /**
     * Registers the bundled Inter fonts used by the interface.
     *
     * @throws IllegalArgumentException if a font resource is missing.
     */
    private fun loadInterFonts() {
        val fonts = listOf(
            "Inter-Regular.woff2" to Font.FontWeight.NORMAL,
            "Inter-SemiBold.woff2" to Font.FontWeight.SEMI_BOLD,
            "Inter-Bold.woff2" to Font.FontWeight.BOLD
        )

        fonts.forEach { (fileName, weight) ->
            val path = "Fonts/$fileName"

            requireNotNull(javaClass.classLoader.getResource(path)) {
                "Missing font resource: $path"
            }

            BoardGameApplication.loadFont(path, "Inter", weight)
        }
    }
}
