package gui


import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test
import tools.aqua.bgw.components.uicomponents.Label
import tools.aqua.bgw.event.MouseButtonType
import tools.aqua.bgw.event.MouseEvent

/**
 * Enthält Unit-Tests für die HotseatScene.
 *
 * Überprüft die korrekte Initialisierung der Szene, die Aktualisierung
 * der Spieleranzeige beim Spielerwechsel sowie die Ausführung
 * der übergebenen Aktion beim Anklicken des Bereit-Buttons.
 */
class HotseatSceneTest {

    /**
     * Testet die korrekte Standard-Initialisierung der Szene (Titel, Labels und Bereit-Button).
     */
    @Test
    fun testDefaultInitialization() {
        //szene in val
        val scene = HotseatScene()
        //alle Labels holen
        val labels = scene.components.filterIsInstance<Label>()

        assertTrue(labels.any { it.text == "Spielerwechsel" }, "Titel-Label fehlt.")
        assertTrue(labels.any { it.text == "Spieler 2 ist dran" }, "Spieler-Turn-Label fehlt.")
        assertTrue(labels.any { it.text == "Gib das Gerät an Spieler 2 weiter." }, "Anweisung-Label fehlt.")

        //prüft, ob der Button korrekt gerendert ist
        assertEquals("Bereit", scene.readyButton.text)
    }

    /**
     * Testet, ob das Aktualisieren des nächsten Spielers über [HotseatScene.setNextPlayer]
     * die angezeigten Labels korrekt anpasst.
     */
    @Test
    fun testSetNextPlayer() {
        val scene = HotseatScene()

        scene.setNextPlayer("Charlie")

        val labels = scene.components.filterIsInstance<Label>()

        assertTrue(labels.any { it.text == "Charlie ist dran" }, "Turn-Label wurde nicht aktualisiert.")

        assertTrue(labels.any { it.text == "Gib das Gerät an Charlie weiter."},
            "Anweisung-Label wurde nicht aktualisiert."
        )

    }

    /**
     * Testet, ob ein Mausklick auf den Bereit-Button das übergebene Lambda-Event ausführt.
     */
    @Test
    fun testReadyButtonClicked() {
        var buttonClicked = false

        val scene = HotseatScene(nextPlayerName = "Alice") {
            buttonClicked = true
        }
        scene.readyButton.onMouseClicked?.invoke(MouseEvent(MouseButtonType.LEFT_BUTTON, 0.0, 0.0))

        assertTrue(buttonClicked, "Das onReadyClicked Lambda wurde beim Button-Klick nicht ausgeführt.")
    }

}
