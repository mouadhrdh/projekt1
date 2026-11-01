package entity

/** Eine Karte des Spiels
 * @property value Kartenwert
 *
 * @property suit Teilgebiet (Kartenfarbe)
 */
data class ResearchCard(val value : CardValue, val suit: CardSuit){}