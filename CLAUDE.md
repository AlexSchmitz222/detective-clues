<!-- SPDX-License-Identifier: CC-BY-NC-4.0 -->
# Detective Clues – notes for Claude Code

Android app (Kotlin, Compose) and web app (Kotlin/JS): a note sheet for Cluedo. Speak German with the owner. Everything in the repository is English,
except `docs/plan.md`, `values-de/` and `CHANGELOG.de.md`.

- `docs/plan.md` is the approved plan, in packages; all of them are built. The web app is online at
  https://alexschmitz222.github.io/detective-clues/ (GitHub Pages, branch `gh-pages`, written only by `tools/publish_web.sh`).
- Commit, tag, push and publish only when asked.

## Commands

`tools/build.sh test|lint|debug|release|web`; `tools/emu.sh` drives an emulator of its own (port 5590, AVD `cd_test`). Never touch
other emulators or phones.

## Rules that are easy to break

- `core/` holds every rule, with tests, and is used by both apps: `commonMain` calls nothing from `java.*` or Android, and its tests
  run on the JVM and as JavaScript. What only Android needs is in `jvmMain`. `app/` and `web/` only show.
- `web/` has no framework and, apart from `tesseract.js`, no dependency. Its texts and icons are generated from the resources of
  `app/` (`web/build.gradle.kts`); the few of its own are in `web/texts/` and `web/icons/`. Its names in the browser's storage
  (`Store.kt`, `App.kt`) never change. It loads nothing from elsewhere. A page is written anew with every change, `Dom.kt` changes
  only what differs; colours and sizes are in `style.css`.
  The files of the recognition (`site/ocr`) are loaded with the first photo and have a cache of their own in `sw.js`.
- `tests/web.mjs` plays a game in a real Firefox and checks every page on four screens (width, size of the controls, contrast). After a
  change of the modules or of Kotlin: `./gradlew kotlinUpgradeYarnLock`. Put the web app online only when asked.
- `Game.entries` and `Game.marks` are the truth. What follows from them is worked out anew, never stored.
- Stored keys (cards, editions, marks, JSON) never change; the tests with files of earlier versions must stay as they are.
- Every change of a game goes through `GamesModel.save` (web: `App.save`), where `Game.record` notes it in `Game.changes`. Changes only tell the
  history; what stands in the table never depends on them. `Replay` works out the steps, also for games without changes.
- `NoteSheet` is the only place that decides what stands in a field and where it comes from; table, playback and history use it.
- `BackupJson` and `GameJson` share `content`/`readContent`. An import never changes or deletes what is there.
- `CrashLog` must work when the rest does not: the crash screen opens before the model is read. No names or cards in the trail.
- What this user has already seen of the news is `AppSettings.seenVersion`; the news come from the changelogs in the APK.
- What the user made (`Library`, `files/library.json`) has keys that begin with `own.`. A deleted mark stays in the file, for the
  games that show it. A game holds its own cards, so it never needs its edition.
- A tick means "has the card" (column solution: "is the solution"), never "I have seen it"; the eye means that a player has seen
  a card of mine (column solution: all have). Whoever changes a sign changes `HelpSheet.kt`, `Sheets.kt` of the web app and the README too.
- `Game.help` is the only switch for what the app does by itself (`Help`). With `HINTS` it may say that something follows, never where
  before the user asks: no worked out field in the table, and the counts beside the headings come from the user's own notes (`Hints`).
  A new feature that helps must say from which level on it is there. Files keep `combine` beside `help`, for older versions.
- The small numbers and the question marks for one of three cards (`OneOfSigns`) repeat what was entered, so they are there on every level of
  help, each only if its own switch is on. What is switched off is not in the `Field` at all: a screen reader does not say it, and it is no step
  of the playback. The question marks are never stored; `NoteSheet.next` skips one's own, or a tap would change nothing.
- `GameJson` writes version 2 only for a game with a `OneOf`, so that older versions can read all others.
- `Deduction` never guesses: a field that cannot be decided within the steps stays open. `:core:deductionReport` shows the time.
- The photo: `Scan` (the picture), `SheetReader` and `PhotoReading` (the lines) and `EditionMatcher` (the edition) are in `core/`; the
  apps only call Tesseract. The recognition asks or says "unknown" rather than name a wrong edition, and nothing is taken over before the
  user has seen it. Both apps read the same `deu.traineddata`. A photo taken for the app is deleted once it is decoded;
  no camera permission. `tests/photos` are drawn by ourselves: never put photos of others or of the game's artwork there.
- Seats are changed by dragging (`Seats`); the same as actions for TalkBack and with the arrow keys in the web app.
- A finished game has no secrets and is only to look at: `Game.covered` is the only test for hidden notes, nothing covers it, no tap changes it,
  and finishing uncovers. "Continue game" makes it a running one again.
- The introduction (`Introduction.kt` in both apps) ends with a summary, as in the sibling apps. A new setting that is asked there gets its line in it.
- Every new setting is also shown once after the update, with its control and not only as news: set `since` of its page (`Step`) to the
  version of the release, in both apps, and make a page if there is none that fits.
- "How to use the app" (`Guide` in `core/`, `GuidePage.kt`, web: `Guide.kt`): the script is a small game played by the real rules, and the picture is
  built from the pieces of the app. Whoever changes a handgrip that it shows changes the guide too. One handgrip per page, simple words, no
  technical terms; the words alone must be enough, the picture is silent for TalkBack. It comes once after the introduction (`guideDue`).
  With large letters the picture is below the words: it must not begin, and nothing may scroll, before the user has scrolled down to it.
- A switch that cannot be used is grey as a whole and the user is told why: in its own line if it depends on another switch, in a note above
  (`UnavailableNote`, web: `unavailable`) if the device cannot do it. In the web app only an event of the sensors proves that there are any
  (`Motion.check`), and only the last click or touch tells whether the guide shows a mouse or a finger (`Pointing`).
- `InstallWay` (web) alone decides which words lead to the home screen. Its steps quote the menus of the browsers: check them on the pages of Apple,
  Google and Mozilla before changing them. A browser that could ask by itself and does not gets no hint: there the app is installed already.
- Two angles, one to cover and one to show; `LayDown` keeps them apart. A new game is never covered.
- A message that names what only I know goes when the notes are covered (`telling`).
- Hidden mode leaves the page empty, also for TalkBack: not even how far it was scrolled may show. Check it for every new view.
  The sheet of an entry may stay open, but tells nothing that only I know.
- The settings keep the order of the sibling apps (`SettingsPage.kt`, `SettingsPages.kt`).
- The app goes online only in `Updates.kt`: one question to GitHub, only after the introduction has shown the switch, and never with
  more than the question. No other permission or request and no new dependency without asking.
- The surprises (`LightsOut.kt`, `Sleuth`, taps on the version) stay secret: nothing about them in the README, in the changelogs
  only "hidden surprise".
- Every text in `values/` and `values-de/` in the same change. Distances and sizes come from `Theme.kt` (`tools/check_ui.py`).
- `CHANGELOG.de.md` is what the app shows in German: every release gets its section there too.
- Card names belong to the edition, not to the language of the app.
- Until 0.5.0 the app was called Clue Detective. What is stored keeps that name: the kind of a backup, the names in the browser's storage,
  the caches of the service worker, the key file.
- The signing key is `~/.android/cluedetective-release.jks`; with another key an update would delete the games.

Terms: Gerät/device (not Handy/phone: the web app runs on tablets and computers too), Anleitung „So benutzt du die App“/guide, Einführung/introduction, Spiel/game, Spiel abschließen/finish game, Mitspieler/player, Verdacht (plural Verdachte)/suspicion, falsche Anklage/wrong accusation, Lösung/solution,
Hilfestufe/level of help (Papier/paper, Ausfüllen/fill in, Hinweise/hints, Mitkombinieren/combine clues), Siegesliste/list of wins, Tabelle/table, Verlauf/history, Notizen/notes, verdeckt/hidden, Mitkombinieren/combining, erschlossen/worked out,
Tatwerkzeug/weapon, offene Karten/cards on the table, Ausgabe/edition, eigene Markierung/own mark, Runde/round, Symbol/symbol,
Update/update, Texterkennung/text recognition, Verlauf dieses Felds/history of this field, Spiel abspielen/play back the game, Schritt/step, Backup/backup.
