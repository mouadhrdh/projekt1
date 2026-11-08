package service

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
    val hasHandCards = active.handCards.isNotEmpty()
    val canDraw = !game.drawStack.isEmpty()

    return buildSet {
        if (points >= 1) {
            if (hasHandCards && game.centralLiterature.size <= 6) add(PlayableAction.ADVANCE_RESEARCH)
            if (canDraw && active.handCards.size < 6) add(PlayableAction.GAIN_IDEA)
            if (canDraw && hasHandCards) add(PlayableAction.ADJUST_STRATEGY)
        }
        if (points >= 2) {
            if (game.centralLiterature.isNotEmpty()) add(PlayableAction.USE_LITERATURE)
            if (active.researchActivity.values.any { it.size >= 2 }) add(PlayableAction.PUBLISH_RESEARCH)
            val opponentHasResearch = game.faculties.indices.any { index ->
                index != game.facultyAtTurn && game.faculties[index].researchActivity.values.any { !it.isEmpty() }
            }
            if (opponentHasResearch) add(PlayableAction.STOP_COMPETITION)
        }
    }
}
