package service

import entity.FacultyGame


/**
 * The root service class is responsible for managing services and the entity layer reference.
 * This class acts as a central hub for every other service within the application.
 *
 */
class RootService {

    val gameService: GameService = GameService(this)

    val playerActionService: PlayerActionService = PlayerActionService(this)

    var currentGame: FacultyGame? = null
        set(value) {
            if (field !== value) playerActionService.resetStrategySelection()
            field = value
        }

    /**
     * Registriert ein Refreshable bei allen relevanten Services.
     *
     * Dadurch wird sichergestellt, dass das übergebene Objekt sowohl
     * vom GameService als auch vom PlayerActionService über
     * Spieländerungen informiert und entsprechend aktualisiert werden kann.
     *
     * @param newRefreshable Das Refreshable, das registriert werden soll.
     */
    fun addRefreshable(newRefreshable: Refreshable) {
        gameService.addRefreshable(newRefreshable)
        playerActionService.addRefreshable(newRefreshable)
    }

    /**
     * Fügt mehrere Refreshables zur Liste der registrierten
     * Aktualisierungsobjekte hinzu.
     *
     * Dadurch können die übergebenen Objekte bei Spieländerungen
     * automatisch über die entsprechenden Refresh-Methoden aktualisiert werden.
     *
     * @param newRefreshables Die Refreshables, die hinzugefügt werden sollen.
     */
    fun addRefreshables(vararg newRefreshables: Refreshable) {
        newRefreshables.forEach { addRefreshable(it) }
    }
}
