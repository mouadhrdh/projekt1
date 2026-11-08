package service

import entity.Faculty
import entity.FacultyGame

/** Spielaktionen, die außerhalb einer offenen Strategieauswahl angeboten werden. */
internal enum class PlayableAction {
    ADVANCE_RESEARCH,
    GAIN_IDEA,
    ADJUST_STRATEGY,
    USE_LITERATURE,
    PUBLISH_RESEARCH,
    STOP_COMPETITION
}

/** Prüft für Zugende und Spieltisch, welche Aktionen mindestens ein gültiges Ziel haben. */
internal fun playableActions(game: FacultyGame, isAdjustingStrategy: Boolean = false): Set<PlayableAction> {
    if (game.endgameTurnsLeft == 0 || isAdjustingStrategy) return emptySet()
    val active = game.faculties.getOrNull(game.facultyAtTurn) ?: return emptySet()
    val points = active.actionPoints

    return buildSet {
        if (points >= 1) addAll(oneActionPointActions(game, active))
        if (points >= 2) addAll(twoActionPointActions(game, active))
    }
}

/** Aktionen, die mit mindestens einem Aktionspunkt möglich sind. */
private fun oneActionPointActions(game: FacultyGame, active: Faculty): Set<PlayableAction> = buildSet {
    val hasHandCards = active.handCards.isNotEmpty()
    val canDraw = !game.drawStack.isEmpty()
    if (hasHandCards && game.centralLiterature.size <= 6) add(PlayableAction.ADVANCE_RESEARCH)
    if (canDraw && active.handCards.size < 6) add(PlayableAction.GAIN_IDEA)
    if (canDraw && hasHandCards) add(PlayableAction.ADJUST_STRATEGY)
}

/** Aktionen, die mit mindestens zwei Aktionspunkten möglich sind. */
private fun twoActionPointActions(game: FacultyGame, active: Faculty): Set<PlayableAction> = buildSet {
    if (game.centralLiterature.isNotEmpty()) add(PlayableAction.USE_LITERATURE)
    if (active.researchActivity.values.any { it.size >= 2 }) add(PlayableAction.PUBLISH_RESEARCH)
    if (opponentHasResearch(game)) add(PlayableAction.STOP_COMPETITION)
}

/** Prüft, ob mindestens ein Gegner einen nicht leeren Forschungsstapel hat. */
private fun opponentHasResearch(game: FacultyGame): Boolean =
    game.faculties.indices.any { index ->
        index != game.facultyAtTurn &&
                game.faculties[index].researchActivity.values.any { !it.isEmpty() }
    }