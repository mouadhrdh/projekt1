package service

import entity.Faculty

/**
 * This interface provides a mechanism for the service layer classes to communicate
 * (usually to the GUI classes) that certain changes have been made to the entity
 * layer, so that the user interface can be updated accordingly.
 *
 * Default (empty) implementations are provided for all methods, so that implementing
 * GUI classes only need to react to events relevant to them.
 *
 * @see AbstractRefreshingService
 */
interface Refreshable {

    /** Informiert die Oberfläche über eine vollständig vorbereitete neue Partie. */
    fun refreshAfterGameStart() = Unit

    /**
     * Wird nach einer Spielaktion eines Spielers aufgerufen (z. B. Strategie anpassen),
     * damit die GUI den neuen Spielstand anzeigen kann.
     */
    fun refreshAfterAction() = Unit

    /** Informiert die Oberfläche über die fertige Rangliste am Spielende. */
    fun refreshAfterGameEnd(rangliste: List<Pair<Int, Faculty>>) = Unit

    /**
     * Wird aufgerufen, wenn sich der aktuelle Spieler ändert.
     * Ermöglicht die Aktualisierung der angezeigten Informationen in der GUI.
     */
    fun refreshAfterTurnChange() = Unit

}
