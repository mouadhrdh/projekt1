# Startmenü und Spieltisch

Die produktive Anwendung verbindet Startmenü, Spieltisch und Ergebnisanzeige mit demselben `RootService`. Die GUI erhält kopierte Anzeigedaten und leitet Eingaben über Callbacks weiter.

## Änderungen

- Das Startmenü erklärt doppelte aktive Namen mit „Die Spielernamen müssen unterschiedlich sein.“. Rand-Leerzeichen werden bei der Prüfung entfernt. Verdeckte Namensfelder und leere Eingaben lösen diese Meldung nicht aus.
- Nicht verbundene Spielaktionen bleiben deaktiviert. Eine verbundene Aktion wird erst nach einem neuen `render` oder einer angezeigten Ablehnung erneut angenommen.
- `showActionError(message)` zeigt eine verständliche Ablehnung an und gibt die Auswahl wieder frei. Bei geänderten Spieldaten ist stattdessen ein neuer Snapshot erforderlich.
- Die Startpräsentation verteilt Kartenrückseiten einzeln an die Spieler und zeigt anschließend die Literaturkarten in ihrer gelieferten Reihenfolge. Erst am Ende erscheinen die aktive Hand und die freigegebenen Aktionen.
- Die Anfangsansicht und sämtliche Animationsziele werden vor dem Öffnen vorbereitet. Eine native Sequenz bewegt alle Karten ohne Neuaufbau der ganzen Tabelle zwischen den Karten. Die Zielpositionen verwenden die endgültige Handgröße, sodass bereits verteilte Karten nicht springen. Ein kurzer zielunabhängiger Frontend-Schritt schützt auch den erneuten Start in einer bereits sichtbaren Ansicht. Dadurch werden keine Handkarten einer vorherigen Partie kurz sichtbar.
- Alle bewegten Karten liegen in einem eigenen ersten `Pane`. Dessen animierte Kinder werden beim Abschluss entfernt, ohne dass das BGW-Frontend ihre Transformationswerte auf statische Schaltflächenrahmen übernehmen kann. Der Rahmen von „Strategie anpassen“ bleibt dadurch an seiner vorgesehenen Position.
- Pro Karte gibt es nur eine native Bewegung, mit 370 bis 550 Millisekunden Dauer und einer anschließenden Pause von 350 Millisekunden. Die Pause lässt die gemessenen BGW-Aktualisierungen nach der Ankunft auslaufen, bevor die nächste Karte losfliegt. Die verdeckten Handkarten fliegen bereits in ihrer endgültigen Größe und Drehung. Noch nicht verteilte Karten liegen unter der höher angeordneten Nachziehkarte. Bewegte Rückseiten werden bei Ankunft ausgeblendet; vorbereitete statische Karten übernehmen die Anzeige. Die Bewegung wird nicht in BGW-Komponenten zurückgeschrieben, damit die weiterlaufende Timeline keine angekommenen Karten erneut verschiebt. Literaturkarten fliegen vom Nachziehstapel direkt mit ihrer sichtbaren Vorderseite zur Literatur. Bewegte und endgültige Vorderseiten verwenden dieselben Abmessungen und Positionen; es gibt dabei keine bewegte blaue Rückseite.
- Während der Vorbereitung zeigt die Oberfläche Tisch, Spieler und Karten. Die Forschungs- und Publikationsfelder erscheinen mit dem ersten Zug. Alle sechs Aktionsnamen und AP-Kosten bleiben während der Vorbereitung sichtbar; eine nicht interaktive Bildtafel zeigt sie im deaktivierten Stil. Die tatsächlichen Schaltflächen werden mit dem ersten Zug eingeblendet. Dadurch muss BGW während der Bewegung wesentlich weniger Komponenten aktualisieren. Am Nachziehstapel steht bis zum Abschluss „wird verteilt“; danach erscheint die tatsächliche Restmenge.
- Verdeckte Handkarten verwenden einen 30 × 45 großen Kartenkörper mit acht Pixeln Eckenradius und einem ein Pixel breiten cremefarbenen Rand. `images/hand-back.svg` bettet das unveränderte originale Kartenmuster ein. Die normale Bilddarstellung vermeidet zusätzliche Canvas-Komponenten und deren wiederholte Effekte. Die hinterste Karte des linken Fächers neigt sich in die Richtung der Designreferenz. Gemeinsame Helfer zeichnen Kartenform und Winkel bei der Ankunft und in der ruhenden Ansicht.
- Der untere Spielermarker und sein Name stehen wieder am ursprünglichen Tischrand. Der Handkartentitel beginnt bündig mit dem linken Boxrand und hat zwei Pixel Abstand zum Marker sowie zur Kartenbox. Die Kartenbox endet weiterhin innerhalb des Fensters; die Karten bleiben 64 × 96 groß.
- Die beiden Tischflächen sind native Ellipsen mit 50 Prozent Eckenradius. Ihre Farben und äußeren Abmessungen entsprechen den bisherigen Grafiken. Damit entfallen die geraden seitlichen Abschnitte, die durch das bildfüllende Zuschneiden der PNG-Grafiken entstanden waren.
- Ein vollständiger neuer Bildschirm wird zunächst außerhalb der sichtbaren Komponentenliste aufgebaut und anschließend gesammelt eingesetzt. Das vermeidet vollständige Szenenabbildungen nach jedem einzeln hinzugefügten Widget, insbesondere beim Übergang zum ersten Zug.
- Die seitlichen Spielernamen stehen oberhalb ihrer Kreise auf deren horizontaler Mitte. Die Namen neben oberem und unterem Kreis haben zwölf Pixel Abstand und dieselbe vertikale Mitte wie ihr Kreis. Kreispositionen und Kartengeometrie bleiben erhalten.
- Die Schaltflächen verwenden das unmittelbare Hover-Aufhellen des BGW-Frontends. Zusätzliche native Hover-/Druck-Opazitätsänderungen entfallen. Auswahländerungen aktualisieren nur tatsächlich geänderte Schaltflächen, Forschungsfelder und Karten; unveränderte Zustände behalten ihre Visuals. Ein Regressionstest prüft, dass eine Aktionswahl andere Steuerelemente nicht neu zeichnet.
- Die Literaturbewegung nutzt vorbereitete SVG-Vorderseiten unter `images/card-faces/`. Sie enthalten die ursprünglichen Farbsymbole und Konturen aus der mitgelieferten Inter-Schrift. `images/preparation-actions.svg` zeigt die deaktivierte Aktionstafel mit denselben Positionen und Schriftkonturen. Die Bilder benötigen zur Laufzeit weder Canvas-Zuschnitte noch zusätzliche Font-Ladevorgänge. Transparenter nativer Alternativtext hält die Aktionsnamen auch als Text verfügbar.
- Öffentliche Schnittstellen und neue Helfer sind direkt im Quellcode mit KDoc beschrieben.

## Schnittstellen für die gemeinsame Integration

| Schnittstelle | Aufgabe des Anwendungscodes |
| --- | --- |
| `app.startMenuScene.onStartGame` | Namen und gewählte Reihenfolge an `GameService.startPlayableGame` übergeben. |
| `GameTableStateMapper.from(game, ...)` | Das initialisierte Spiel in kopierte Anzeigedaten umwandeln. Verfügbare Aktionen und Zugende werden vom Host geliefert. |
| `app.showGameStart(state, dealingOrder, onFinished)` | Den tatsächlichen Startzustand animiert anzeigen. Die Spielerindizes müssen der Verteilreihenfolge des Services entsprechen. Der Abschluss-Callback meldet nur das Ende der Darstellung. |
| `app.showGameTable(state)` | Einen neuen Spielzustand nach einem Service-Refresh anzeigen. Unterbricht eine ältere Startpräsentation. |
| `app.gameScene.onGainIdea` | Die Anfrage nach einer neuen Karte an den passenden Service übergeben. |
| `app.gameScene.onTargetSelected` | Gewählte Aktion und angezeigtes Ziel an den vereinbarten Ablauf weiterleiten. |
| `app.gameScene.onEndTurn` | Den gemeinsamen Zugende- und Übergabeablauf ausführen. |
| `app.gameScene.onPublicationsRequested` | Die Leseansicht eines nicht leeren Publikationsstapels öffnen, ohne AP-Verbrauch. Leere Stapel behandelt die GUI selbst. |
| `app.gameScene.dismissPublicationNotice()` | Beim Verlassen der Tischansicht den Hinweis auf einen leeren Stapel ausblenden und alte Zeitabläufe ungültig machen. In Anwendung und Vorschau bereits angeschlossen. |
| `app.gameScene.showActionError(message)` | Eine vom Service abgelehnte Anfrage ohne Spielzustandsänderung erklären. |

Nach dem Spielstart meldet `refreshAfterGameStart` die vorbereitete Partie. `refreshAfterAction` zeigt den neuen Tischzustand. `refreshAfterTurnChange` öffnet die Hotseat-Übergabe und deckt die aktive Hand erst nach „Bereit“ auf. `refreshAfterGameEnd` zeigt die Schlusswertung. „Weiter“ ist nach Verbrauch der Aktionspunkte oder bei fehlender legaler Aktion verfügbar. Während „Strategie anpassen“ muss die Kartenauswahl zuerst abgeschlossen werden.

Ein Klick auf einen öffentlichen Forschungsstapel öffnet die Karten in Stapelreihenfolge, solange keine Aktion ausgewählt ist. Ein Rechtsklick zeigt den Stapel auch bei aktiver Aktionsauswahl. Die Ansicht verbraucht keine AP. Erfolgreiche Spielaktionen erscheinen in der Konsole, die Punkte in der Ergebnisansicht.

Die GUI teilt selbst keine Entity-Karten aus und verändert keine Aktionspunkte. Die Verteilpräsentation leitet alle Mengen aus dem übergebenen Snapshot ab. Der aktive Spieler und die endgültige Aktionsverfügbarkeit werden unverändert übernommen. Gegnerische Handkarten werden ausschließlich als Rückseiten dargestellt.

## Lokal prüfen

Alle GUI-Tests ausführen:

```powershell
.\gradlew.bat test --tests "gui.*"
```

Das Startmenü prüfen, einschließlich der Meldung bei doppelten Namen:

```powershell
.\gradlew.bat run
```

Die Produktionsansicht mit isolierten Testdaten und der echten Darstellungsanimation prüfen:

```powershell
.\gradlew.bat previewGameTable
```

`GameTablePreview.kt` ist ein separater Prüf-Einstieg und wird von `MainKt` nicht verwendet. Seine Callbacks erklären lediglich die ausgewählte Anfrage; sie simulieren keine Spielregeln und verändern keine Entities.

## Leerer Publikationsstapel (#47)

Ein Klick auf einen leeren goldenen Publikationsstapel zeigt den Hinweis „Leerer Stapel“ als kleine cremefarbene Tafel über dem unveränderten Spieltisch. Der Hinweis verschwindet nach drei Sekunden automatisch. Ein weiterer Klick auf einen leeren Stapel beginnt die Anzeigedauer von Neuem. Das entspricht S05 im aktuellen GUI-Storyboard.

Die Anzeige ist rein lokal und benötigt keinen Service-Callback. Aktionspunkte, Spielzustand, gewählte Aktion und Zielauswahl bleiben erhalten. Während einer Startverteilung oder einer noch nicht beantworteten Spielanfrage bleiben die Publikationsstapel gesperrt. Ein nicht leerer Stapel bleibt weiterhin über `onPublicationsRequested` angebunden; seine eigene Leseansicht gehört nicht zu #47.

Ein neuer Snapshot, eine neue Startpräsentation oder das Verlassen der Szene entfernt den Hinweis. Alte Zeitabläufe dürfen eine spätere Anzeige nicht ausblenden. Die Zeitsteuerung verwendet die nicht blockierende BGW-Animation `DelayAnimation(3000)` und stoppt keine anderen Animationen. Es wird weder die Szene neu aufgebaut noch eine Spielaktion ausgeführt.

Zum manuellen Prüfen `previewGameTable` starten, die Verteilung abwarten und bei einem beliebigen Spieler auf „Publ.“ klicken. Der Hinweis muss drei Sekunden erscheinen und automatisch verschwinden. Zusätzlich bei gewähltem „Strategie anpassen“ prüfen, dass dessen Markierung, Anleitung und die Anzeige „Aktionspunkte: 2 / 2“ erhalten bleiben.

Der gezielte Browserlauf mit der tatsächlichen BGW-Oberfläche hat alle vier leeren Stapel geprüft. Der Hinweis verschwand jeweils automatisch nach ungefähr drei Sekunden; die gemessene sichtbare Dauer lag mit Frontend-/Backend-Kommunikation bei 3,04 bis 3,21 Sekunden. Auch eine erneute Anforderung blieb über den älteren Ablauf hinaus sichtbar. Aktionsmarkierung, Anleitung und AP blieben erhalten. Die Bildschirmbilder vor und nach dem Hinweis bei derselben gewählten Aktion waren pixelgleich. JavaScript-Ausnahmen und fehlgeschlagene Ressourcenabrufe traten nicht auf. Dieser Lauf prüfte die fertige Tischansicht; die Verteilanimation wurde dafür übersprungen.

## Prüfumfang

Alle aktuellen Kotlin-Haupt- und Testquellen wurden mit dem tatsächlichen BGW 0.11 und Kotlin 2.3 für JVM 11 erfolgreich kompiliert. 49 GUI-Tests sind erfolgreich durchgelaufen, einschließlich acht neuer Prüfungen für #47. Diese Prüfung verwendete Compiler und JUnit direkt; sie ersetzt nicht die SoPra-Gradle-Prüfungen. Tests ohne Fenster prüfen Formularzustand, Zielauswahl, Verteilreihenfolge, Vertraulichkeit, native GUI-Verträge und die Trennung animierter Karten von statischen Schaltflächen. Die neuen Prüfungen decken alle vier leeren Publikationsstapel, die Drei-Sekunden-Dauer, unveränderte Aktionsauswahl und AP, wiederholte Klicks, veraltete Zeitabläufe, Szenenwechsel sowie den unveränderten Callback für nicht leere Stapel ab. Der komplette Spielfluss wird nach der gemeinsamen Service-Anbindung getestet.

Zusätzlich wurde die tatsächliche BGW-Weboberfläche in Chromium mit der echten Kotlin-Vorschau und dem offiziellen WebSocket-Backend geprüft. Der Testadapter verwendet die offiziellen BGW-Bindings anstelle des eingebetteten JCEF-Fensters. Die vorherige Version reproduzierte verschobene Rahmen und doppelt verschobene Kartenrückseiten; die korrigierte Version zeigte die Literatur ohne diese Artefakte. Am Ende waren sechs Literaturkarten, fünf aktive Handkarten, 26 Nachziehkarten und eine leere Animationsschicht vorhanden. Alle sechs Aktionsrahmen lagen an ihrer vorgesehenen Position. Klicks auf „Strategie anpassen“ und „Neue Ideen gewinnen“ zeigten die erwarteten Auswahl- beziehungsweise Vorschauhinweise. Ressourcenfehler oder JavaScript-Ausnahmen traten nicht auf.

Die native Verteilsequenz der Vier-Spieler-Vorschau dauert ungefähr 20 Sekunden. Kaltstart und der abschließende Aufbau der interaktiven Ansicht benötigen zusätzliche Zeit. Die wahrgenommene Flüssigkeit wird auch im lokalen Windows-Fenster geprüft.

Die sichtbare Vorbereitung und die offenen Literaturkarten wurden zusätzlich gegen den zuvor freigegebenen Stand geprüft: Beide Läufe liefen nacheinander in derselben Ausführungsumgebung, ohne parallelen Browser und ohne CPU-Sampling.

| Messwert | Freigegebener Stand | Sichtbare Aktionen und offene Literatur |
| --- | --- | --- |
| Native Verteilsequenz | 19,909 s | 19,909 s |
| Frameabstand während des Flugs, 95. Perzentil | 16,8 ms | 16,7 ms |
| Abstände über 50 ms an Fluggrenzen | 7 | 4 |
| Übertragene Szenendaten | 3,519 MB | 3,542 MB |

In diesem vergleichbaren Lauf zeigte sich kein Leistungsrückschritt. Einzelne Frame-Spitzen treten auch im freigegebenen Stand auf; die Messung ist keine geräteübergreifende Bildratenzusage. Separate Profiling-Läufe schwankten deutlich und werden nicht als direkter Vorher-Nachher-Beleg verwendet.

Die abschließende Sichtprüfung bestätigte sechs Literaturkarten, fünf aktive Handkarten, 26 Nachziehkarten, eine leere Animationsschicht und funktionierende Aktionsauswahl. Die Tischflächen hatten einen Eckenradius von 50 Prozent. Marker, Titel und Kartenbox hielten die zwei Pixel Abstand ein; die Kartenbox endete bei y896 innerhalb der 900 Pixel hohen Szene. Ressourcenfehler oder JavaScript-Ausnahmen traten nicht auf.

Die unmittelbare native Hover-Aufhellung lag im Browsertest bei 0,5 bis 1,0 Millisekunden, ohne zusätzliche Szenenpakete oder nachträgliche Abdunklung. Die bestätigte goldene Aktionsauswahl benötigte ein Szenenpaket pro Klick; ihr gemessener Median lag bei 214 Millisekunden. Diese Bestätigung erfolgt weiterhin über den BGW-Backend-Callback und ist von der lokalen Aufhellung zu unterscheiden. Zuvor traten mehrere Aktualisierungen und gemessene Spitzen über einer Sekunde auf.
