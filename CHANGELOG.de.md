<!-- SPDX-License-Identifier: CC-BY-NC-4.0 -->
# Änderungen (Kurzfassung auf Deutsch)

Die vollständige, englische Liste steht in `CHANGELOG.md`. Diese hier zeigt die App.

## [Unreleased]

## [0.12.1] - 2027-01-02

### Geändert

- „Fragezeichen setzen“ steht jetzt über „Kleine Zahlen zeigen“.

## [0.12.0] - 2027-01-02

### Neu

- Die kleinen Zahlen bei „eine von drei Karten“ lassen sich ausschalten, und die Fragezeichen gehen auch ohne sie. Beide Schalter stehen unter
  „Am Tisch“ und kommen nach dem Update einmal.

## [0.11.0] - 2027-01-02

### Neu

- Fragezeichen von selbst, wenn du magst: Hat jemand eine von drei Karten, steht in den leeren Feldern neben der kleinen Zahl auch ein
  Fragezeichen. Es verschwindet, sobald eine der Karten einen Haken hat. Der Schalter steht unter „Am Tisch“.
- „Hat keine davon“ lässt sich rückgängig machen, samt den Markierungen, die vorher da waren.
- Kleine Striche unter dem Regler für die Hilfestufe markieren seine vier Stufen.
- „So benutzt du die App“ zeigt einen Mauszeiger statt eines Fingers, wenn du mit der Maus arbeitest.
- Web-App: Sie erklärt, wie du sie auf den Startbildschirm, ins Dock oder zu deinen Programmen legst, Schritt für Schritt für dein Gerät
  und deinen Browser. Der Hinweis steht auf der ersten Seite und in den Einstellungen, auf iPhone, iPad und Mac mit Safari auch in der
  Einführung vor dem ersten Spiel.

### Geändert

- Ein Schalter, der gerade nicht geht, ist jetzt als Ganzes ausgegraut. Merkt das Gerät oder der Browser nicht, wenn es hingelegt wird,
  steht das als Hinweis über den Schaltern. Die Web-App erkennt nun auch, wenn ein Browser die Sensoren zwar anbietet, aber nichts von ihnen kommt.
- Die Texte sprechen von deinem Gerät statt von deinem Handy: Die Web-App läuft auch auf Tablets und Computern.

### Behoben

- „Hat keine davon“ bei einer Karte, die der Mitspieler schon gezeigt hat, wurde stillschweigend angenommen. Jetzt sagt die App es dir, und
  der Haken bleibt.
- Auf der Stufe „Hinweise“ konnte die App eine Karte ungefragt nennen, wenn du schon einmal nach ihr gefragt hattest.
- Kleine Zahlen konnten in schmalen Feldern abgeschnitten werden und dann wie die Nummer eines anderen Eintrags aussehen.
- „So benutzt du die App“ mit großer Schrift: Jede Seite beginnt oben, und das Bild wartet, bis du zu ihm geblättert hast, statt dir den
  Text beim Lesen wegzuschieben.
- Die Übersicht der letzten Apps zeigt deine Karten nicht mehr, während du ein neues Spiel anlegst (ab Android 13).
- Web-App: Ein Feld, das du bis zum leeren Zustand weitergetippt hast, zeigte weiter sein Fragezeichen. Auch beim Abspielen eines Spiels
  konnten Zeichen stehen bleiben, die schon weg waren.

## [0.10.0] - 2027-01-01

### Neu

- „So benutzt du die App“: Ein Finger macht in einem kleinen Spiel die wichtigsten Handgriffe vor, einen pro Seite und in einfachen
  Worten. Die Anleitung kommt in einer neuen App nach der Einführung und lässt sich jederzeit überspringen. Du findest sie wieder in den
  Einstellungen, in der Hilfe eines Spiels und auf der ersten Seite, solange es noch kein Spiel gibt.

## [0.9.1] - 2027-01-01

### Geändert

- Nach einem Update zeigt die App neue Einstellungen einmalig gleich nach den Neuigkeiten, und zwar zum direkten Einstellen. Diesmal ist es
  die Hilfestufe für neue Spiele. Laufende Spiele bleiben, wie sie sind.

## [0.9.0] - 2027-01-01

### Neu

- Vier Hilfestufen, einstellbar mit einem Schieber vor dem Spiel und im Menü eines Spiels. „Papier“ trägt nur deine Karten ein,
  „Ausfüllen“ ist wie bisher, „Hinweise“ sagt, wie viele Karten noch möglich sind und dass sich etwas erschließen lässt, aber erst auf
  Nachfrage wo, und „Mitkombinieren“ füllt es aus. Das nächste Spiel beginnt mit der zuletzt gewählten Stufe.
- Tippe über der Tabelle auf einen Namen und notiere, dass dieser Mitspieler eine von drei Karten hat oder keine davon, ohne einen ganzen
  Verdacht einzutragen. In den drei Feldern steht die Nummer des Eintrags, bis du weißt, welche Karte es ist.
- Beim Mitkombinieren sagt die App, wenn die Lösung feststeht.
- Eine Siegesliste, zu finden beim Pokal über den Spielen.
- Ab Android 13 zeigt die Übersicht der zuletzt benutzten Apps kein Bild der Notizen eines laufenden Spiels mehr.

### Geändert

- Die Hilfestufe ersetzt den Schalter „Mitkombinieren“. Deine Spiele behalten, was eingestellt war.
- Ein Spiel mit einem Eintrag „hat eine davon“ braucht 0.9.0 oder neuer, auch beim Import aus einem Backup.

## [0.8.0] - 2027-01-01

### Neu

- Am Ende der Einführung stehen deine Einstellungen auf einen Blick; ein Tipp auf eine Zeile führt zurück zu ihrer Seite. Neu sind auch
  die Seite „Dein Spielstil“ mit dem Schalter „Verdachte eintragen“ und Tipps zum Foto, zum Abschließen und Abspielen eines Spiels und
  zur nächsten Runde.

### Geändert

- Ein abgeschlossenes Spiel wird nie verdeckt, auch nicht beim Hinlegen. So könnt ihr es nach dem Spiel in Ruhe zusammen anschauen. Werden
  die Notizen verdeckt, während du ein noch laufendes Spiel abspielst, kannst du es gleich dort abschließen.
- Ein abgeschlossenes Spiel ist nur noch zum Anschauen da: Ein Tipp auf ein Feld zeigt dessen Verlauf und ändert nichts. „Spiel
  fortsetzen“ im Menü öffnet es wieder.
- Der Knopf unter einem abgeschlossenen Spiel spielt es ab.
- „Farben des Hintergrundbilds“ heißt jetzt „Dynamische Farben“, wie in Path Quest und Plate Quest.

### Behoben

- Web-App: Das Hinlegen schließt nicht mehr die Frage, wer gewonnen hat, das Menü, die Hilfe oder die Meldung, dass etwas nicht gespeichert
  werden konnte. Es schließt nur noch, was Notizen zeigt.
- Web-App: Was nach einem Update neu ist, steht erst da, wenn du das laufende Spiel verlässt.

## [0.7.0] - 2027-01-01

### Neu

- Ein Knopf „Spiel abschließen“ neben „Verdacht eintragen“.
- „Verdachte eintragen“ lässt sich unter „Am Tisch“ ausschalten, wenn du nur in der Tabelle markierst. Den Verlauf gibt es dann nur noch in
  Spielen mit Einträgen.

### Geändert

- Sobald du eingetragen hast, wer gewonnen hat, geht es zurück zur Liste der Spiele, wo das nächste beginnt.

## [0.6.1] - 2027-01-01

### Neu

- Eine Web-App für jedes Handy mit Browser, auch für das iPhone. Sie kann, was die Android-App kann, nach dem ersten Öffnen auch ohne
  Internet, und beide lesen die Backups der anderen. Adresse: https://alexschmitz222.github.io/detective-clues/

### Behoben

- Solange die Notizen verdeckt sind, zeigt ein Eintrag, den du gerade änderst, nicht mehr, welche Karte du gesehen hast.
- Die Fotoerkennung stürzt nicht mehr ab, wenn in einer eigenen Ausgabe eine Karte nur ein Emoji, eine Zahl oder eine andere Schrift
  als Namen hat.
- Bilder mit durchsichtigem Hintergrund werden auch gelesen.

## [0.6.0] - 2027-01-01

### Neu

- Die Ausgabe lässt sich beim Anlegen eines Spiels per Foto vom Notizzettel oder vom Spielbrett erkennen. Die App zeigt immer, was sie
  gelesen hat, und fragt nach, wenn mehrere Ausgaben passen. Aus dem Zettel einer unbekannten Ausgabe wird eine eigene Ausgabe. Gelesen
  wird auf dem Handy, und ein dafür aufgenommenes Foto wird gleich danach gelöscht. Die App wächst dadurch von 4 auf 12 MB.
- Auch der Winkel, ab dem das Hochnehmen die Notizen wieder zeigt, lässt sich einstellen, neben dem Winkel zum Verdecken.
- Mitspieler lassen sich an ihren Platz ziehen. Die Knöpfe zum Verschieben entfallen.
- „Neue Mitspieler“ leert beim Anlegen eines Spiels alle Namen auf einmal.

### Geändert

- Die Einstellungen sind neu geordnet, mit je einer Seite für „Darstellung und Sprache“, „Am Tisch“, „Updates“, „Töne und Effekte“ und
  „Daten und Info“. „Import & Export“ steht auf der letzten.
- Unter „Daten und Info“ steht jetzt, dass Cluedo und Clue Marken von Hasbro sind.

### Behoben

- Ein neues Spiel beginnt nie mehr mit verdeckten Notizen.
- Nach einem Update zeigt die App, was neu ist, und nicht mehr jedes Mal die Seite zum Verdecken.

## [0.5.1] - 2027-01-01

### Geändert

- Die App heißt jetzt Detective Clues statt Clue Detective. Spiele, Einstellungen und Backups bleiben, wie sie sind.

## [0.5.0] - 2026-12-31

### Neu

- Auf Wunsch zeigt die App die Notizen wieder, wenn du das Handy hochnimmst. Das gilt nur, wenn sie beim Hinlegen verdeckt wurden,
  nicht, wenn du sie selbst verdeckt hast.
- Der Winkel, ab dem die Notizen verdeckt werden, lässt sich einstellen. Eine Zeichnung zeigt live, wie du das Handy hältst, und ein
  Tipp übernimmt den jetzigen Winkel.
- Die Einstellungen lassen sich während eines Spiels öffnen, im Menü des Spiels.
- Updates: Die App fragt beim Öffnen bei GitHub nach einer neueren Version und zeigt auf der Startseite einen Hinweis. Das lässt sich
  ausschalten und in den Einstellungen auch von Hand anstoßen. Nur dafür geht die App ins Internet.
- Versteckte Überraschungen.

### Geändert

- Die Waffen heißen jetzt Tatwerkzeuge.

### Behoben

- Wer von einer anderen Seite ins Spiel zurückkommt, findet den offenen Reiter, die Stelle in der Tabelle und einen angefangenen
  Verdacht wieder vor.

## [0.4.0] - 2026-12-31

### Neu

- Jedes Feld merkt sich seinen Verlauf: Halte es gedrückt und sieh, was wann dort stand und welcher Eintrag oder welche Markierung
  der Grund war.
- Spiel abspielen: Die Tabelle füllt sich noch einmal Schritt für Schritt. Ein Rahmen zeigt, was sich ändert, darunter steht der
  Grund. Ältere Spiele gehen auch, nur ohne Uhrzeiten.
- Backup: Sichere alle Spiele, eigenen Markierungen, Symbole und Ausgaben als Datei und hole sie auf ein anderes Handy.
- Eine Einführung beim ersten Start und die Neuigkeiten nach einem Update.
- Am Ende des Spiels: Wer hat gewonnen? Mit Konfetti und kurzer Fanfare, wenn du es warst.
- Farben des Hintergrundbilds statt Violett (ab Android 12).
- Vibration, Konfetti und Klang lassen sich einzeln ausschalten.
- Verknüpfungen am App-Symbol: letztes Spiel und neues Spiel.
- Nach einem Absturz kannst du einen Bericht lesen und melden. Die App sendet nie etwas von selbst.
- Einstellungen: zurücksetzen, Problem melden, neueste Version auf GitHub.

### Geändert

- Beim Hinlegen werden die Notizen schon auf dem Weg nach unten verdeckt, nicht erst, wenn das Handy ruhig liegt.

## [0.3.0] - 2026-12-31

### Neu

- Noch einmal mit einer früheren Runde spielen: Wähle sie beim Anlegen eines Spiels aus und gib nur deine Karten ein.
- Mitkombinieren lässt sich schon vor dem Spiel einschalten.
- Eigene Markierungen für die Tabelle, mit einem Emoji oder zwei Zeichen und einer Bedeutung. Halte ein Feld gedrückt, um eine
  auszuwählen.
- Symbole für Waffen und Räume.
- Eigene Ausgaben: eine kopieren, Karten umbenennen, hinzufügen oder entfernen und Symbole wählen.
- Zwei weitere Ausgaben: 2008 und Klassisch auf Englisch.
- Auf Wunsch werden die Notizen von selbst verdeckt, wenn du das Handy hinlegst.
- Einstellungen mit Aussehen, Sprache, Lizenzen und Änderungen.

### Geändert

- Verdeckte Notizen lassen die Seite leer. Vorher sah man, wie weit die Tabelle gescrollt war.
- Auf schmalen Handys passen bei vier Spielern wieder alle Spalten ohne Scrollen.

## [0.2.0] - 2026-12-31

### Neu

- Mitkombinieren: Die App erschließt aus allen Notizen, was sicher ist, und zeigt auf Tippen, warum.
- Sie meldet, wenn sich Notizen widersprechen.
- Hilfe zu den Zeichen im Menü des Spiels.
- Ein Farbpunkt vor jeder Person.

### Geändert

- Ein Haken setzt in der übrigen Zeile Kreuze.
- Haben alle eine Karte von dir gesehen, steht auch bei der Lösung ein Auge.

## [0.1.0] - 2026-12-31

### Neu

- Spiele mit zwei bis sechs Mitspielern, Tabelle aller Karten, Verdachte und falsche Anklagen mit Verlauf.
- Notizen, wem du welche Karte gezeigt hast.
- Verdeckte Notizen.
