package gui

import tools.aqua.bgw.core.MenuScene

/**
 * Opens the read-only publication views above the existing game table.
 *
 * The host supplies a fresh snapshot whenever it displays a table. Navigation
 * never changes game entities, action points or the table's current selection.
 * The same controller is used by the application and the publication preview.
 *
 * @param scene Table whose publication-pile clicks are connected.
 * @param showMenu Displays an overlay without replacing the game scene.
 * @param closeMenu Hides the overlay and reveals the existing table.
 */
internal class PublicationSceneController(
    scene: FacultyGameScene,
    private val showMenu: (MenuScene) -> Unit,
    private val closeMenu: () -> Unit
) {
    private var tableState: GameTableState? = null
    private var currentMenu: MenuScene? = null

    init {
        scene.onPublicationsRequested = { playerIndex, _ ->
            val player = tableState?.players?.getOrNull(playerIndex)
            if (player != null && player.publications.any { it.isNotEmpty() }) {
                showOverview(player.name, player.publications.map { it.toList() })
            }
        }
    }

    /** Supplies the snapshot that the host is about to display on the table. */
    fun update(state: GameTableState) {
        tableState = state
        currentMenu = null
    }

    private fun showOverview(
        playerName: String,
        publications: List<List<CardFaceState>>,
        pageIndex: Int = 0
    ) {
        val overview = PublicationOverviewScene(playerName, publications, initialPage = pageIndex)
        overview.onClose = { close(overview) }
        overview.onPublicationSelected = { index ->
            if (currentMenu === overview && index in publications.indices) {
                showDetail(playerName, publications, index)
            }
        }
        currentMenu = overview
        showMenu(overview)
    }

    private fun showDetail(
        playerName: String,
        publications: List<List<CardFaceState>>,
        index: Int
    ) {
        val detail = PublicationDetailScene(playerName, index + 1, publications[index])
        detail.onBackToOverview = {
            if (currentMenu === detail) {
                showOverview(playerName, publications, index / PublicationLayout.PUBLICATIONS_PER_PAGE)
            }
        }
        detail.onClose = { close(detail) }
        currentMenu = detail
        showMenu(detail)
    }

    private fun close(menu: MenuScene) {
        if (currentMenu !== menu) return
        currentMenu = null
        closeMenu()
    }
}
