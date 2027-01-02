<!-- SPDX-License-Identifier: CC-BY-NC-4.0 -->
# Changelog

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), versions follow [SemVer](https://semver.org/).

## [Unreleased]

## [0.12.1] - 2027-01-02

### Changed

- “Set question marks” now stands above “Show small numbers”.

## [0.12.0] - 2027-01-02

### Added

- The small numbers of “one of three cards” can be switched off, and the question marks without the numbers can be switched on. Both switches
  are under “At the table” and are shown once after the update.

## [0.11.0] - 2027-01-02

### Added

- Question marks by themselves, if you want: when somebody has one of three cards, the empty fields get a question mark beside the small
  number. It goes as soon as one of the cards has a tick. The switch is under “At the table” and is shown once after the update.
- “Has none of them” can be undone, with the marks that were there before.
- Small strokes under the slider for the level of help mark its four stops.
- “How to use the app” shows the pointer of a mouse instead of a finger if you work with a mouse.
- Web app: it tells how to get it onto the home screen, into the Dock or among the programs, step by step for your device and browser. The
  hint is on the first page and in the settings; on an iPhone, iPad or Mac with Safari it is also in the introduction, before the first game.

### Changed

- A switch that cannot be used right now is grey as a whole. If the device or browser cannot tell that it is laid down, a note above the
  switches says so; the web app now also notices when a browser offers the sensors but they stay silent.
- The texts speak of your device instead of your phone: the web app also runs on tablets and computers.

### Fixed

- “Has none of them” for a card that the player has already shown was accepted without a word. Now the app says so, and the tick stays.
- On the level “Hints” the app could name a card without being asked, if you had asked for the same card before.
- Small numbers of entries in a narrow field could be cut off and then look like the number of another entry.
- “How to use the app” with large letters: every page begins at its top, and the picture waits until you have scrolled down to it instead of
  scrolling the text away while you read.
- The overview of recent apps no longer shows your cards while you set up a new game (from Android 13 on).
- Web app: a field that was tapped until it is empty kept showing its question mark. Signs that had gone could also stay visible
  while a game was played back.

## [0.10.0] - 2027-01-01

### Added

- “How to use the app”: a finger shows the most important handgrips in a small game, one on each page and in simple words. It comes after
  the introduction in a new app and can be skipped at any time. You find it again in the settings, in the help of a game, and on the
  first page as long as there is no game.

## [0.9.1] - 2027-01-01

### Changed

- After an update the app shows new settings once, right after what is new, with the control itself. This time it is the level of help for
  new games. Running games stay as they are.

## [0.9.0] - 2027-01-01

### Added

- Four levels of help, chosen with a slider before a game and in its menu. "Paper" only enters your cards, "Fill in" is how the app worked
  before, "Hints" tells how many cards are still possible and that something can be worked out, but not where until you ask, and "Combine
  clues" fills it in. The next game begins with the level of the last one.
- Tap a name above the table to note that this player has one of three cards, or none of them, without entering a whole suspicion. The
  three fields show the number of the entry until you know which card it is.
- With "Combine clues" the app tells when the solution is certain.
- A list of wins, from the trophy above the games.
- Android 13 and newer: the overview of recent apps no longer shows a picture of the notes of a running game.

### Changed

- The level of help replaces the switch "Combine clues". Your games keep what they had.
- A game with an entry "has one of these" needs 0.9.0 or newer, also when it is imported from a backup.

## [0.8.0] - 2027-01-01

### Added

- The introduction ends with a summary of your settings; a tap on a line leads back to its page. It also has a page about your way of
  playing, with the switch for entering suspicions, and tells about the photo, finishing and playing back a game, and the next round.

### Changed

- The notes of a finished game are never covered, whether the phone is laid down or not, so that you can watch the game again together.
  If the notes are covered while you play back a game that is still running, the page offers to finish it.
- A finished game is only to look at: a tap on a field shows its history and changes nothing. "Continue game" in the menu opens it again.
- The button below a finished game plays it back.
- "Colours of the wallpaper" is now called "Dynamic colours", as in Path Quest and Plate Quest.

### Fixed

- Web app: laying the phone down no longer closes the question of who has won, the menu, the help or the message that something could not be
  stored. Only what shows notes closes.
- Web app: what is new after an update waits until the running game is left.

## [0.7.0] - 2027-01-01

### Added

- A button to finish the game, beside the one for a suspicion.
- "Enter suspicions" can be switched off under "At the table", for those who only mark the table. The history then appears only in games
  with entries.

### Changed

- Once you have said who has won, the app goes back to the list of games, where the next one begins.

## [0.6.1] - 2027-01-01

### Added

- A web app for every phone with a browser, also the iPhone. It can do what the Android app can, also without a connection once it was
  opened, and both read each other's backups. It is online at https://alexschmitz222.github.io/detective-clues/.

### Fixed

- While the notes are covered, an entry that is being changed no longer shows which card you have seen.
- Reading a photo no longer ends in a crash if an edition of your own has a card whose name is only an emoji, a number or in another script.
- Pictures with a transparent background can be read too.

## [0.6.0] - 2027-01-01

### Added

- Recognise the edition from a photo of the note sheet or the board, when you set up a game. The app always shows what it has read, and
  asks if several editions fit. The sheet of an edition it does not know becomes an edition of your own. The photo is read on the
  phone, and one that you take for this is deleted right afterwards. Because of this the app grows from 4 to 12 MB.
- The angle at which picking up the phone shows the notes again can be chosen too, beside the one at which they are covered.
- Names can be dragged to their seats. The buttons for moving a player are gone.
- "New players" empties all names at once when you set up a game.

### Changed

- The settings are ordered anew, with a page each for look and language, what matters at the table, updates, sounds and effects, and data
  and about. "Import & Export" is on the last one.
- The app says under "Data and about" that Cluedo and Clue are trademarks of Hasbro.

### Fixed

- A new game never begins with covered notes.
- After an update the app shows what is new, and no longer the page about covering the notes every time.

## [0.5.1] - 2027-01-01

### Changed

- The app is now called Detective Clues instead of Clue Detective. Games, settings and backups stay as they are.

## [0.5.0] - 2026-12-31

### Added

- If you like, picking up the phone shows the notes again (off at first). It only does so if laying it down has covered them, not if
  you covered them yourself.
- The angle at which the notes are covered can be chosen: a drawing shows live how the phone is held, and the present angle can be
  taken over with one tap.
- The settings can be opened during a game, from its menu.
- Updates: when it is opened, the app asks GitHub for a newer version and shows a notice on the first page. It can be switched off, and
  asked by hand in the settings. This is the only thing the app does online, and it needs the internet permission for it.
- Hidden surprises.

### Changed

- In German, the weapons are now called "Tatwerkzeuge".

### Fixed

- Coming back to a game from another page keeps the open tab, how far it was scrolled, and an entry you have begun.

## [0.4.0] - 2026-12-31

### Added

- Every field keeps its history: hold it to see what stood there when, and which entry or mark was the cause.
- Play back a game: the table is filled in once more step by step, with a frame around what changes and the cause below it. It runs
  by itself or by hand. Games from earlier versions can be played back too, but without times of day.
- Backup: export all games, own marks, symbols and editions as a file, and import them on another phone. Nothing that is there
  already is changed.
- An introduction at the first start, and what is new after an update.
- Who has won, asked at the end of a game, with confetti and a short fanfare if it was you.
- Colours of the wallpaper instead of violet (Android 12 or newer).
- Vibration, confetti and sound can each be switched off.
- Shortcuts at the app icon: last game and new game.
- After a crash, the app offers a report to read and send. It never sends anything by itself.
- Settings: reset settings, reset the app, report a problem, latest version on GitHub.
- Pages slide in and out, and follow the finger when going back.

### Changed

- When the phone is laid down, the notes are covered already on the way down, not only once it lies still.

## [0.3.0] - 2026-12-31

### Added

- Play again with the people of an earlier round: choose it on the page for a new game and only enter your cards.
- Combining can be switched on before the game starts.
- Marks of your own for the table, with an emoji or two characters and a meaning. Hold a field to choose one.
- Symbols for weapons and rooms.
- Editions of your own: copy one, rename, add or remove cards, and choose symbols.
- Two more editions: 2008 (German) and the British classic.
- The notes can be hidden by themselves when the phone is laid down (off at first).
- Settings with appearance, language, licences and changes.

### Changed

- Hidden notes leave the page empty. Before, one could see how far the table was scrolled.
- On narrow phones all columns of a game with four players fit without scrolling again.

## [0.2.0] - 2026-12-31

### Added

- Combining, switched on in the menu of a game: the app works out from all notes which cards must be where, and never guesses.
  What it has found stands in a circle; a tap shows the entries, marks and numbers of cards it follows from.
- If the cards do not divide evenly, the app asks who has one more.
- A note when entries or marks contradict each other, with the first entry that does not fit.
- Help in the menu of a game: what each sign in the table means.
- The colour of each person as a dot before the name.

### Changed

- A tick for a player or the solution puts a cross into the open fields of the rest of the row, as a card that was shown does.
- Once all other players have seen a card of yours, the column of the solution shows an eye too.

### Fixed

- The note that the notes are hidden was out of sight above the table.

## [0.1.0] - 2026-12-31

### Added

- Games with two to six named players in the order they sit, and the cards in your hand and on the table.
- Table of all cards with marks for no, yes and maybe.
- Suspicions and wrong accusations, with a history in which every entry can be changed or deleted. A new entry saves itself with
  the last choice, and the table shows by itself who had nothing and which card you saw.
- Notes on which of your cards you showed to whom.
- Hidden mode that covers all notes.
- Editions: classic, 2015 and 2023 (German).
- English and German texts.
