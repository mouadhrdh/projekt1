# API-Dokumentation: Forschung vorantreiben

## Ablauf und Zuständigkeiten

Die GUI wählt eine Aktion und eine Handkartenposition. Der Controller löst diese
Position gegen die aktuelle Hand im `RootService.currentGame` auf. Der Service
ändert den echten Spielzustand. Erst danach löst genau ein Service-Refresh die
neue, abgelöste Darstellung aus. Die GUI verschiebt keine Spielkarten im Modell
und zieht keine AP selbst ab.

| Schnittstelle | Eingabe und Ergebnis | Verantwortung |
| --- | --- | --- |
| `FacultyApplication.rootService` | Gemeinsame Services und `currentGame`. | Ein Spielzustand für alle Ansichten. |
| `FacultyApplication.gameScene` | Gemeinsame `FacultyGameScene`. | Zeichnet den Tisch und meldet Klicks. |
| `FacultyApplication.gameSceneController` | Einmal pro Anwendung erzeugter Controller. | Verbindet Forschungsauswahl und Service-Refresh. Keinen zweiten Controller für dieselbe Szene erzeugen. |
| `FacultyGameScene.onTargetSelected` | `(GameAction, GameTarget) -> Unit`. Für Forschung: `ADVANCE_RESEARCH`, `Hand(index)`. | Der Index ist nullbasiert und gehört zur dargestellten aktiven Hand. |
| `GameSceneController(rootService, scene, displayState)` | Der dritte Parameter ist optional; Standard ist `scene.render`. | Die Anwendung übergibt `showGameTable`, damit weitere gemeinsame Ansichten denselben Snapshot verwenden können. |
| `GameSceneController.refreshAfterAction()` | Liest das aktuelle Spiel und zeigt dessen Snapshot. | Für den ersten Tischaufbau oder nach Service-Aktionen; führt selbst keine Spielaktion aus. |
| `availableActions(game, isAdjustingStrategy = false)` | Menge der verbundenen Aktionen; aktuell Forschung oder leere Menge. | Mindestens 1 AP, mindestens eine Handkarte, keine offene Strategie-Auswahl, gültiger aktiver Spieler. |
| `PlayerActionService.isAdjustingStrategy` | Schreibgeschützter Boolean. | Zeigt eine noch nicht abgeschlossene Kartenwahl von Strategie anpassen an. |
| `PlayerActionService.advanceResearch(researchCard)` | Die tatsächliche Karteninstanz aus der aktiven Hand; Rückgabe `Unit`. | Prüft Regeln und ändert Karten/AP vor dem Refresh. |
| `FacultyGameScene.render(state)` | Abgelöster `GameTableState`. | Präsentiert einen bestätigten Forschungsschritt als Kartenbewegung; andere Aktualisierungen zeichnen den aktuellen Tisch und verwerfen veraltete Bewegungen. |
| `FacultyGameScene.warmUpDrawAnimation()` | Keine Eingabe, verändert keine Spieldaten. | Initialisiert unsichtbare Kartenbewegungen einmalig nach `onSceneShown`. Die Anwendung ruft dies für einen statischen Tisch bereits auf. |
| `FacultyGameScene.showActionError(message)` | Verständliche Fehlermeldung. | Zeigt eine abgelehnte Auswahl an und erlaubt eine neue Auswahl. |
| `FacultyGameScene.onGainIdea` | Separater unmittelbarer Callback, optional. | Bestehender API-Vertrag für Neue Ideen gewinnen bleibt erhalten. Der Forschungscontroller verbindet ihn nicht mit einer erfundenen Ersatzaktion. |

## Service-Vertrag

`advanceResearch` prüft vor jeder Änderung:

- Ein Spiel und ein gültiger aktiver Spieler sind vorhanden.
- Eine begonnene Strategie-Auswahl ist abgeschlossen.
- Der aktive Spieler hat mindestens einen AP.
- Die zentrale Literatur enthält höchstens sechs Karten.
- Genau die übergebene Karteninstanz liegt auf seiner Hand.

Bei Erfolg wird diese Karte von der Hand entfernt und oben auf den zur Farbe
passenden Forschungsstapel gelegt. Ein AP wird abgezogen. Ist der Nachziehstapel
nicht leer, wird seine oberste Karte an die Literatur angehängt. Bei vorher sechs
Literaturkarten wandert die älteste Karte zuerst auf den Ablagestapel. Ist der
Nachziehstapel leer, findet die Forschungsaktion trotzdem statt; Literatur und
Ablage bleiben dann unverändert.

Ungültiger Spielzustand, fehlende AP oder eine offene Strategie-Auswahl führen zu
`IllegalStateException`; eine fremde Karte führt zu `IllegalArgumentException`.
Eine Ablehnung lässt Karten und AP unverändert und sendet keinen Refresh.
Nach Erfolg wird jeder registrierte `Refreshable` einmal benachrichtigt.
Fehler einer Anzeige nach einer bereits ausgeführten Aktion werden nicht als
Regelablehnung verschluckt.

## Einbindung in die Anwendung

`FacultyApplication` registriert ihren Controller bereits selbst. Der reguläre
Spielstart kann nach der vollständigen Initialisierung des Spiels
`showGameStart(GameTableStateMapper.from(game, availableActions(game)))`
verwenden. Für einen sofortigen Aufbau ohne Verteilung steht
`gameSceneController.refreshAfterAction()` zur Verfügung.

Weitere Zielaktionen ergänzen die gemeinsame Controller-Verzweigung. Weitere
Verfügbarkeiten ergänzen **dieselbe** Funktion in `AvailableActions.kt`.
Nicht zusätzlich eine zweite gleichnamige Funktion in `AvailableAction.kt`
anlegen. Die anderen Aktionsmodule und der vollständige Spielstart werden in
ihren eigenen Änderungen integriert.

Beim Zusammenführen mit der Publikationsansicht werden deren gruppierte
Publikationsdaten beibehalten. Dieser Ausgangsbranch besitzt noch die flache
Publikationsdarstellung. Die gesamte Tischdatei oder der Mapper darf daher nicht
ungeprüft über einen neueren gemeinsamen Stand kopiert werden. Die Forschung
ändert selbst keine Publikationen.

## Kartenbewegung nach Forschung

Der Service führt die Aktion zuerst vollständig aus. `render` vergleicht danach
den bisherigen und den neuen Snapshot mit `ResearchTransition.from`. Nur wenn
die Auswahl und sämtliche Karten-, AP- und Stapeländerungen zusammenpassen,
startet die Darstellung eine Forschungsbewegung. Ein fremder Refresh oder ein
Spielerwechsel erzeugt keine erfundene Aktion.

Die ausgewählte Handkarte fliegt offen zum eigenen Forschungsstapel ihrer
Farbe. Gleichzeitig rücken die übrigen Handkarten zusammen und die neue Karte
bewegt sich vom Nachziehstapel offen an das rechte Ende der Literatur. Bei
voller Literatur wandert die älteste Karte zur Ablage und die anderen fünf
rücken nach links. Bei leerem Nachziehstapel entfällt dieser Teil.

Die native parallele Bewegung dauert 280 ms. Es werden ausschließlich vorbereitete
Bild-Labels bewegt; die Tischansicht wird dabei nicht neu aufgebaut.
Bekannte Hand- und Literaturbilder sind bereits an ihren Ausgangspositionen
vorbereitet und werden anhand ihrer Kartenfarbe und ihres Werts wiederverwendet. Hand- und
Literaturansichten sowie ihre Klickziele bleiben erhalten. Nach der Ankunft
werden nur Positionen, betroffene Stapel und Zähler angepasst. Währenddessen
bleiben weitere Spielaktionen gesperrt. Versionsprüfungen verhindern, dass ein
alter Abschluss einen neueren Spielzustand überschreibt.

Die Vorbereitung und die Bewegung verändern weder Karten noch AP im Modell.
Die vorhandene Animation von „Neue Ideen gewinnen“ benutzt denselben vorbereiteten
Bildvorrat und bleibt mit der Forschung kompatibel. Die Tests prüfen Wege,
Komponentenidentitäten und Zustandsübergaben; die wahrgenommene Flüssigkeit
muss zusätzlich im nativen Windows-Fenster geprüft werden.

## Lokale Vorschau und Prüfungen

```powershell
.\gradlew.bat -I ibrahim-forschung-preview.gradle previewForschung
.\gradlew.bat -I ibrahim-forschung-preview.gradle previewForschung -PforschungCase=2
.\gradlew.bat verify check dokkaHtml
```

Die Vorschau verwendet dieselbe Anwendung, denselben Controller und denselben
Service wie die Forschung im regulären Tisch. Nur ihr Anfangsspiel ist ein
Testdatensatz aus genau 52 verschiedenen Karten. Fälle 0 bis 4 sind im KDoc von
`researchPreviewGame` beschrieben. Der normale Einstieg `MainKt` wird nicht durch
diese Testdaten ersetzt. Die übrigen Spielaktionen sind in der Vorschau nicht
verbunden.

Die KDoc-Kommentare an den Klassen und Methoden bilden die Grundlage für
`dokkaHtml`, das auch die vorhandene CI-Konfiguration aufruft. Dieser Befehl
muss lokal mit dem eingerichteten Gradle ausgeführt werden; eine reine
Compiler-/JUnit-Prüfung erzeugt keine Dokka-Seiten.
