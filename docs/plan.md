<!-- SPDX-License-Identifier: CC-BY-NC-4.0 -->
# Detective Clues: Begleitapp für Cluedo

## Context

Du willst beim Cluedo-Spielen deine Hinweise in einer App statt auf dem Papierblock festhalten, und du brauchst sie bald. Der Plan ist deshalb so geschnitten:

- **Paket 1 ist schon die benutzbare App.** Alles, was zum Spielen nicht nötig ist, kommt danach.
- Die Pakete sind so genau beschrieben, dass Sonnet sie ohne offene Grundsatzfragen umsetzen kann.
- Android zuerst. Die PWA kommt zum Schluss, weil der gemeinsame Aufbau für den Browser noch Beta ist und den Start bremsen würde.

| Paket | Inhalt | Version |
|---|---|---|
| **1** | Notizblock: Mitspieler mit Namen, Tabelle, Verdachte, Verlauf, Hidden-Modus | **0.1.0** |
| 2 | Mitkombinieren (zuschaltbar) mit „Warum?“ | 0.2.0 |
| 3 | Eigene Markierungen, Kartensymbole, eigene Ausgaben, automatisch verdecken beim Hinlegen, Einstellungen | 0.3.0 |
| 4 | Komfort: Verlauf je Feld, Spiel abspielen, Backup, Einführung, Verdecken schon beim Hinlegen | 0.4.0 |
| | Nachtrag: beim Hochnehmen wieder zeigen, Winkel einstellbar, Einstellungen im Spiel, Suche nach Updates, versteckte Überraschungen | 0.5.0 |
| 5 | Kamera: Brett und Notizzettel erkennen, ohne Google. Dazu: Winkel zum Wiederzeigen, Plätze ziehen, leere Namen, Einstellungen wie in den anderen Apps, Markenhinweis | 0.6.0 |
| 6 | PWA als schlanke Webseite auf der gemeinsamen Logik | online seit 01.01.2027 |
| | Nachtrag: nach dem Spiel bleibt alles offen, Einführung mit Zusammenfassung | 0.8.0 |
| 7 | Hilfestufen, „hat eine von drei“, Siegesliste, Schutz der App-Übersicht | 0.9.0 |
| | Nachtrag: neue Einstellungen nach dem Update gleich zum Einstellen | 0.9.1 |
| 8 | „So benutzt du die App“: animierte Anleitung für den ersten Start | 0.10.0 |

Nach jedem Paket bekommst du eine APK, die sich über die alte installieren lässt, ohne Spiele zu verlieren. Reihenfolge ab Paket 2 kannst du jederzeit ändern.

**Name:** „Detective Clues“, in beiden Sprachen gleich (bis 0.5.0 „Clue Detective“, umbenannt am 01.01.2027). „Clue“ ist eine Marke von Hasbro. Vor PWA oder Play Store prüfen wir das noch einmal. Die unsichtbare App-ID ist neutral, damit eine Umbenennung keine Daten kostet. Keine Hasbro-Grafiken; die README sagt, dass die App nicht von Hasbro stammt.

---

## Paket 1: Notizblock (0.1.0)

### Gerüst

- Ordner `~/Documents/Projects/Android/detective-clues`, `git init -b main`, Module `:core` (Kotlin/JVM) und `:app` (Android), Paket `io.github.alexschmitz222.detective`.
- Aus `../path-quest` kopieren und Paketnamen ersetzen: `gradle/`, `gradlew`, `gradle.properties`, `settings.gradle.kts`, `build.gradle.kts`, `.gitignore`, `LICENSE`, `core/build.gradle.kts` (nur bis `tasks.test`), `app/build.gradle.kts` (ohne MapLibre, `ROADS_URL`, `copyChangelog`), `proguard-rules.pro`, `lint.xml`. `LICENSE-DATA` aus `../plate-quest` (CC-BY-NC-4.0).
- Werkzeuge kopieren und kürzen: `tools/build.sh` (ohne `roads` und Python-Tests), `tools/emu.sh` (ohne `roads`, `gps`, `move`; Port 5590, eigenes Gerät `cd_test` aus `system-images/android-34`), `check_ui.py`, `check_texts.py`, `test_report.py`, `ui_tree.py`.
- Oberfläche kopieren: aus `Components.kt` `SymbolIcon`, `pageWidth`, `SubPage`, `ListPage`, `PageHeader`, `EmptyState`, `FilledRow`, `rowColors`, `AppCard`; aus `Controls.kt` `PillButton`, `AppSheet`, `ToolButton`; aus `Theme.kt` `Spacing`, `PageWidth`, `SmallIcon`, Formen und Schrift. Farben: die Material-Grundpalette (`lightColorScheme()`, `darkColorScheme()`), sie ist violett und passt zum Logo.
- `core/Json.kt` kopieren, `Math.` durch `kotlin.math` ersetzen. **In `core/` keine `java.*`-Aufrufe**, damit die PWA die Logik übernehmen kann.
- Signaturschlüssel `~/.android/cluedetective-release.jks` mit Zufallspasswort anlegen, `keystore.properties` (nicht im Git, Rechte 600). Von Anfang an nötig, sonst löscht ein späterer Wechsel des Schlüssels deine Spiele. Bitte sichere beide Dateien.
- Logo `docs/logo.svg`: weißes MDI `card-search-outline` auf `#613583`; daraus das App-Icon. `README.md`, `CHANGELOG.md`, kurze `CLAUDE.md`; dieser Plan nach `docs/plan.md`.

### `core/`

```kotlin
enum class Category(val id: String) { PERSON("person"), WEAPON("weapon"), ROOM("room") }
data class Card(val key: String, val category: Category, val name: String, val symbol: String? = null)
data class Edition(val key: String, val cards: List<Card>)
object Editions { val builtIn: List<Edition>; fun of(key: String): Edition? }

const val SOLUTION = 0                                   // owner of the three hidden cards; players start at 1
data class Player(val id: Int, val name: String)         // the list order is the seat order
data class Cell(val card: String, val owner: Int)
object Marks { const val YES = "yes"; const val NO = "no"; const val MAYBE = "maybe"; fun next(mark: String?): String? }

sealed interface Entry { val id: Int; val cards: List<String> }      // person, weapon, room
data class Suspicion(override val id: Int, val asker: Int, override val cards: List<String>,
                     val shower: Int?, val shown: String?) : Entry
data class Accusation(override val id: Int, val player: Int, override val cards: List<String>) : Entry   // a wrong one

data class Game(val id: String, val created: Long, val edition: String, val cards: List<Card>, val players: List<Player>,
                val me: Int, val myCards: Set<String>, val openCards: Set<String> = emptySet(),
                val handSizes: Map<Int, Int> = emptyMap(), val entries: List<Entry> = emptyList(),
                val marks: Map<Cell, String> = emptyMap(), val combine: Boolean = false, val finished: Boolean = false)
fun Game.passed(s: Suspicion): List<Int>     // players after the asker up to the shower; nobody showed: all others
fun Game.fixed(): Map<Cell, String>          // follows from my and the open cards alone
object GameJson { fun write(game: Game): String; fun read(text: String): Game }   // "version": 1; a newer version throws
```

Regeln:

- Kartenschlüssel sind fest und englisch: `person.gatow`, `weapon.rope`, `room.kitchen`. Gespeichert wird der Name nur, wenn er vom mitgelieferten abweicht. Namen gehören zur Ausgabe, nicht zur App-Sprache.
- `fixed`: meine Karten ✓ bei mir und ✗ bei allen anderen und in der Lösung; alle übrigen Karten ✗ bei mir; offene Karten überall ✗.
- `next`: leer → ✗ → ✓ → ? → leer.
- `read` lehnt unbekannte Karten, Spieler und doppelte Schlüssel mit einer klaren Meldung ab.

### `app/`

- `GameStore`: `files/games/<id>.json` mit `AtomicFile`. Eine unlesbare Datei steht als solche in der Liste und wird nie überschrieben. Schreiben abseits des UI-Threads, der Reihe nach.
- `GamesPage`: Spiele, neuestes oben, „Neues Spiel“ (Primary), Löschen mit Nachfrage.
- `NewGamePage`, eine scrollende Seite: Ausgabe → Mitspieler (2 bis 6 Namensfelder, hinzufügen, entfernen, nach oben und unten schieben, „Das bin ich“; letzte Runde vorausgefüllt; leere oder doppelte Namen werden am Feld gemeldet) → meine Karten → offene Karten (zugeklappt). Namen sind im Spiel änderbar.
- `GamePage` mit zwei Reitern, **Tabelle** und **Verlauf**, darunter fest „Verdacht eintragen“. Kopfzeile: Zurück, Auge, Menü (Namen ändern, falsche Anklage, Spiel beenden). Der Bildschirm bleibt an.
- `TablePage`: `LazyColumn`, Zeilen nach Personen, Waffen, Räumen; Kartenname links fest, Spalten Lösung, ich, Mitspieler in Sitzreihenfolge mit gemeinsamem waagerechtem Scrollen, Kopf bleibt stehen. Felder mindestens 48 dp. Zeichen als Icons (`check_bold`, `close_thick`, `help`), feste Felder ohne Tippfunktion. TalkBack: „Seil, Clara: hat die Karte nicht“.
- `SuspicionSheet`, alles auf einem Blatt zum Antippen: wer fragt (Vorschlag: der nächste Spieler) → Person, Waffe, Raum → wer zeigt (Sitzreihenfolge, oder „Niemand“) → welche Karte (nur wenn ich frage oder zeige; „Weiß nicht“ möglich). Die Eingabe übersteht Drehen und Beenden.
- `HistoryPage`: neueste oben, Antippen ändert, Löschen mit „Rückgängig“.
- **Hidden-Modus:** Tipp auf das Auge verdeckt Markierungen, feste Felder und Verlauf, der nächste zeigt sie wieder. Verdeckt sind Felder nicht antippbar, TalkBack sagt „verdeckt“, Verdachte eintragen geht weiter. Bleibt nach Neustart der App verdeckt.
- Kombiniert wird noch nicht. Geändert am 31.12.2026 (Wunsch: während des Spiels möglichst wenig tippen): Was ein Verdacht direkt
  sagt, steht von selbst in der Tabelle (wer passt: ✗ bei den drei Karten; wer mir eine Karte zeigt: ✓), und ein neuer Eintrag
  speichert sich mit der letzten nötigen Auswahl selbst.
- Wem ich welche Karte gezeigt habe (Wunsch vom 31.12.2026): im Verdacht oder durch Tippen auf das Feld eines Mitspielers in den
  Zeilen meiner Karten; dort steht dann ein Auge.
- Sprache und Hell/Dunkel folgen dem System. Alle Texte in `values/` und `values-de/`. Manifest ohne jede Berechtigung (seit 0.5.0: Internet, nur für die Suche nach Updates).

### Fertig, wenn

- Tests: `passed` für 2 bis 6 Spieler samt Umlauf und „Niemand“, `fixed`, `next`, JSON hin und zurück, neuere Version, beschädigte Datei.
- Im Emulator: ein Spiel mit 4 Spielern angelegt, 5 Verdachte, Drehen und Beenden mitten in der Eingabe, verdeckt und wieder offen, Neustart, 6 Spieler mit langen Namen, Deutsch und Englisch, dunkel, Schrift 200 %.
- `lint` ohne neue Meldungen, signierte APK in `dist/`, du bekommst den Pfad.

---

## Paket 2: Mitkombinieren (0.2.0)

- Schalter „Mitkombinieren“ im Menü des Spiels, anfangs aus. Beim Einschalten berechnet die App die Kartenzahlen; geht es nicht auf, fragt sie, wer eine Karte mehr hat.
- `Deduction.kt`: `solve(game): Result(cells: Map<Cell, Boolean>, conflict: Conflict?)` und `why(game, cell): Reason(entries, marks, handSizes)`.
- Je Karte eine Bitmaske möglicher Orte. Regeln bis zum Stillstand: eine Karte liegt an genau einem Ort; je Kategorie genau eine in der Lösung; Kartenzahl je Spieler; passen = keine der drei; zeigen = mindestens eine der drei; falsche Anklage = nicht alle drei in der Lösung. Eigene ✓ und ✗ zählen als Tatsachen, „?“ nicht.
- Danach je offenem Feld: Ist das Gegenteil unmöglich? Suche über die Karte mit den wenigsten Orten. Jede gefundene Verteilung belegt viele Felder als offen, nur die übrigen werden geprüft. Höchstens 20.000 Schritte je Frage, sonst bleibt das Feld offen. Nie raten.
- „Warum?“: Einträge und Markierungen nacheinander weglassen, solange der Schluss gilt; der Rest ist die Begründung. Widerspruch: der erste Eintrag, ab dem es nicht mehr aufgeht.
- Erschlossene Felder: gleiches Zeichen in einem Kreis, also Form statt nur Farbe. Antippen öffnet „Warum?“. Im Hidden-Modus ebenfalls verdeckt.
- **Bedeutung der Zeichen** (Wunsch vom 31.12.2026): Haken = der Spieler hat die Karte, in der Spalte „Lösung“ = sie ist die Lösung; er heißt nie „gesehen“. Kreuz = das Gegenteil, Auge = der Spieler hat meine Karte gesehen, Kreis = erschlossen. Steht in der App unter „Hilfe“ im Menü des Spiels.
- **Auge bei der Lösung** (Wunsch vom 31.12.2026): Haben alle Mitspieler eine Karte von mir gesehen, steht auch in der Spalte „Lösung“ ein Auge.
- **Farben der Personen** (Wunsch vom 31.12.2026): ein Farbpunkt vor jedem Namen, in der Farbe der Spielfigur.
- **Haken füllt die Zeile** (Wunsch vom 31.12.2026): Steht bei jemandem ein Haken, bekommen die Lösung und die übrigen Spieler in dieser Zeile ein Kreuz, auch ohne Mitkombinieren.
- Tests: gegen vollständiges Durchprobieren (3 Spieler, 2+2+3 Karten, mindestens 500 Zufallsspiele); 200 simulierte ganze Spiele, kein Schluss widerspricht der echten Verteilung; Widersprüche; Rechenzeit bei 6 Spielern und 40 Verdachten messen und nennen.

## Paket 3: Anpassen (0.3.0)

- **Eigene Markierungen:** Zeichen oder Emoji plus Bedeutung, Schlüssel `own.<n>`. Langes Drücken auf ein Feld zeigt alle zur Auswahl. Reine Notiz; in erschlossenen Feldern klein in der Ecke. Gelöschte bleiben in alten Spielen lesbar.
- **Kartensymbole:** `mdi:<name>` oder `emoji:<zeichen>`, mitgeliefert und änderbar (`pistol`, `knife-military`, `lasso`, `candelabra`, `pipe-wrench`, `pipe`, `stove`, `piano`, `greenhouse`, `silverware-fork-knife`, `billiards`, `bookshelf`, `sofa`, `door-open`, `desk`; Verfügbarkeit geprüft).
- **Eigene Ausgaben:** mitgelieferte kopieren, Karten umbenennen, hinzufügen, entfernen. Dazu die Ausgabe 2008 und Klassisch auf Englisch.
- **Automatisch verdecken** (anfangs aus): Handy flach und etwa 1 s still → verdeckt. Beim Hochnehmen bleibt es verdeckt, bis du auf das Auge tippst. Im Liegen geöffnet, bleibt es offen bis zum nächsten Hinlegen. Nur die App wird verdeckt, die Bildschirmsperre bleibt unberührt. Regel in `core/LayDown.kt` mit Tests, Sensor nur bei offenem Spiel.
- **Ganze Seite verdecken** (Wunsch vom 31.12.2026): Verdeckt ist die Seite leer. Vorher war zu sehen, wie weit die Tabelle gescrollt war.
- **Mit derselben Runde spielen** (Wunsch vom 31.12.2026): Beim Anlegen eines Spiels eine frühere Runde auswählen; Ausgabe, Mitspieler, Sitzreihenfolge, „Das bin ich“ und Mitkombinieren werden übernommen, nur die Karten sind neu. Heute ist schon die letzte Runde vorausgefüllt, ohne Auswahl und ohne Mitkombinieren.
- **Einstellungen:** Sprache, Design, Markierungen, Verdecken, Über, Lizenzen, Änderungen (`AppLanguage.kt`, `AboutPages.kt`, `Changelog.kt`, `SettingToggle`, `ChoiceGroup` aus Path Quest).

## Paket 4: Komfort (0.4.0)

Nachträglich gewünscht:

- **Verdecken schon während des Hinlegens**, nicht erst im Liegen. Kein Ausschalten des Bildschirms. Schalter bleibt, anfangs aus.
- **Verlauf je Feld:** Jede Änderung wird mit Uhrzeit und Ursache gespeichert. Halten zeigt den Verlauf des Felds, ein Tipp darauf
  die Tabelle von damals. **Spiel abspielen:** alle Schritte nacheinander, von selbst oder von Hand.
- **Annehmlichkeiten der anderen Apps:** Einführung und Neuigkeiten, Backup, Farben des Hintergrundbilds, Effekte, Konfetti, Klang,
  Verknüpfungen am App-Symbol, Absturzbericht, Zurücksetzen, Seitenübergänge.
- **Suche nach Updates** (gewünscht am 31.12.2026, in 0.5.0): eine Frage an GitHub beim Öffnen, abschaltbar, erst nachdem die
  Einführung den Schalter gezeigt hat. Dafür die Internetberechtigung, sonst keine.

## Paket 5: Kamera (0.6.0)

- **Abweichung (01.01.2027):** Echte Fotos vom Spiel gibt es nicht. Getestet wurde stattdessen mit 48 gezeichneten Zetteln und Brettern und mit
  67 freien Fotos aus dem Netz: Die App hat nie eine falsche Ausgabe genannt. Ein echtes deutsches Spiel auf dem Tisch ist noch zu prüfen.
- Brett und Zettel werden mit demselben Knopf gelesen, beim Anlegen eines Spiels in der Liste der Ausgaben.

- **Zuerst testen, dann bauen.** Dafür brauche ich von dir etwa 3 Fotos vom Brett und 3 vom Zettel (verschiedenes Licht, leicht schräg); sie bleiben in einem ignorierten Ordner. Bedingung: Bei allen stimmt die Ausgabe oder die App fragt nach, nie wählt sie falsch. Klappt das beim Brett nicht, bekommst du die Zahlen und entscheidest neu.
- `tesseract4android` 4.9.0 (Apache-2.0) über JitPack, nur für diese Gruppe freigeschaltet, deutsche Sprachdaten (1,5 MB) in der App. Foto über die Kamera-App oder Bildauswahl, daher keine Kameraberechtigung.
- `core/EditionMatcher.kt` vergleicht gelesene Zeilen mit allen Kartennamen, tolerant bei Lesefehlern. Ein Knopf „Per Foto erkennen“; ob Brett oder Zettel, ergibt sich aus den Namen.
- Klassisch, 2015 und 2023 haben dieselben Räume. Beim Brett fragt die App deshalb nach: „Frau Weiß, Dr. Orchidee oder Köchin Weiß?“ Ein Zettel einer unbekannten Ausgabe wird zur eigenen Ausgabe.
- Immer mit Prüfseite vor dem Übernehmen, danach wird das Foto gelöscht.

## Paket 6: PWA

- Zuerst eine Probetabelle mit Compose für den Browser: Ladegröße, Scrollen, Screenreader. Reicht das, wird die Oberfläche geteilt; sonst bekommt die PWA eine eigene schlanke Weboberfläche auf derselben Logik. Du bekommst die Zahlen und entscheidest.
- Installierbar, nach dem ersten Laden offline, Spiele nur im Browser des Geräts, Fotoerkennung mit mitgeliefertem `tesseract.js`. Veröffentlichung (GitHub Pages) nur auf deinen Wunsch.
- **Entscheidung (31.12.2026):** eigene schlanke Weboberfläche (`web/`), die `core/` und die Texte und Icons der Android-App benutzt.
- **Erste Stufe:** Spiel anlegen, auch aus einer früheren Runde, Tabelle, Verdachte und falsche Anklagen, Verlauf, Mitkombinieren mit „Warum?“, verdecken, Hilfe, Sprache, Hell/Dunkel, Backup in beide Richtungen mit der Android-App, offline, installierbar.
- **Zweite Stufe (01.01.2027):** eigene Markierungen und Ausgaben, Verlauf je Feld und Abspielen, verdecken beim Hinlegen (das iPhone fragt dafür um Erlaubnis), Effekte, Einführung, Fotoerkennung.
- **Gibt es dort nicht:** Farben des Hintergrundbilds, Verknüpfungen am App-Symbol, Suche nach Updates und Absturzberichte.

## Paket 7: Hilfestufen (0.9.0)

Gewünscht am 01.01.2027: mehr Funktionen, aber es soll nicht zu einfach werden.

| Stufe | Was die App macht |
|---|---|
| 1. Papier | trägt nur deine Karten und die offenen Karten ein |
| 2. Ausfüllen (bisher ohne Mitkombinieren) | setzt auch Kreuze neben einem Haken und was ein Verdacht direkt zeigt |
| 3. Hinweise | sagt auch, wie viele Karten noch möglich sind und dass sich etwas erschließen lässt; wo, erst auf Nachfrage |
| 4. Mitkombinieren (wie bisher) | füllt Erschlossenes aus, erklärt warum, und meldet, wenn die Lösung feststeht |

- Schieber statt Schalter, je Spiel, beim Anlegen und im Menü. Ein neues Spiel beginnt mit der zuletzt gewählten Stufe, das allererste mit
  Stufe 2. Alte Spiele behalten ihr Verhalten.
- „Hat eine davon“ und „Hat keine davon“ gibt es auf jeder Stufe: Tipp auf den Namen über der Spalte.
- Siegesliste und Schutz der App-Übersicht (ab Android 13) hängen nicht an der Stufe.
- **Verworfen:** „Runde teilen“ per QR-Code und alles im lokalen Netz. Es nützt nur, wenn mehrere am Tisch die App benutzen.

## Paket 8: „So benutzt du die App“ (0.10.0)

Für Leute, die sich mit Technik nicht gut auskennen. Ein Finger macht in der echten Tabelle vor, was zu tun ist; darüber stehen ein oder zwei einfache Sätze.

- Ein Handgriff pro Seite, neun Seiten: Spiel beginnen, eigene Karten, Kreuz, Haken, was die App selbst macht, Vertippt, Verdacht eintragen
  (oder Tipp auf den Namen), Lösung, Auge.
- Passt sich an: Auf Stufe „Papier“ macht der Finger alle Kreuze selbst. Ohne „Verdachte eintragen“ zeigt er den Tipp auf den Namen.
- Weiter geht es erst mit „Weiter“, damit niemand hetzen muss. Jede Seite läuft zweimal von selbst, danach mit „Noch einmal zeigen“.
- Kommt nach der Einführung, auch wenn diese übersprungen wurde, aber nicht, wenn jemand Spiele mitbringt. Später in den Einstellungen, in der
  Hilfe eines Spiels und auf der leeren ersten Seite.
- Ohne Animationen steht je Seite ein Bild mit dem Ergebnis. Für TalkBack sagt der Text alles, das Bild bleibt stumm.

---

## Mitgelieferte Ausgaben in Paket 1

| Ausgabe | Personen |
|---|---|
| Klassisch | Oberst von Gatow, Professor Bloom, Reverend Grün, Baronin von Porz, Fräulein Gloria, Frau Weiß |
| 2015 | wie klassisch, aber Dr. Orchidee statt Frau Weiß |
| 2023 | Oberst von Gatow, Professor Bloom, Bürgermeister Grün, Anwältin Porz, Lady Gloria, Köchin Weiß |

- **Waffen** (alle drei): Pistole, Dolch, Seil, Leuchter, Rohrzange, Heizungsrohr
- **Räume** (alle drei): Küche, Musikzimmer, Wintergarten, Speisezimmer, Billardzimmer, Bibliothek, Salon, Halle, Arbeitszimmer

Quellen: Wikipedia (de) und der inFranken-Test. Für 2023 sind dort nur 6 der 9 Räume genannt, der Rest ist angenommen. Bitte mit deinem Spiel vergleichen.

## Arbeitsweise

- Pakete nacheinander, nach jedem kurz Bescheid mit APK-Pfad und dem, was nicht geprüft wurde. Weicht etwas vom Plan ab oder ist es offen: nachfragen statt raten.
- Code, Kommentare, README und CHANGELOG Englisch; SPDX-Zeile in jeder Datei; keine weiteren Abhängigkeiten als genannt.
- Commit, Tag, GitHub-Repo und Veröffentlichung erst, wenn du es sagst.

## Prüfung

- `tools/build.sh test`, `lint` und `release` laufen in jedem Paket fehlerfrei durch.
- Im Emulator je Paket: frische Installation, Update über die vorige APK mit vorhandenem Spiel, ein Spiel komplett durchgespielt.
- **Nur du kannst prüfen:** Bedienung am Spieltisch, Hinlegen auf deinem Handy, echtes Fotografieren, PWA auf einem iPhone.
