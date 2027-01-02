<!-- SPDX-License-Identifier: CC-BY-NC-4.0 -->
<img src="docs/logo.svg" alt="" width="96" align="right">

# Detective Clues

A note sheet for the board game Cluedo (Clue in North America), as an Android app and a small web app. Enter what happens at the table instead of
filling in the paper pad.

Detective Clues is a private project. It is not made, endorsed or supported by Hasbro, the owner of the trademarks Clue and
Cluedo, and contains no artwork of the game. You need the board game to use it.

<p>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/dark/01-table.png"><img src="docs/screenshots/01-table.png" alt="The table of a running game: ticks and crosses for each card and player, a question mark, small numbers, and in circles what the app has worked out" width="160"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/dark/02-suspicion.png"><img src="docs/screenshots/02-suspicion.png" alt="Adding a suspicion: who asks, the three cards, and who shows one" width="160"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/dark/03-why.png"><img src="docs/screenshots/03-why.png" alt="Why David has Mrs Peacock: the two entries from which it follows" width="160"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/dark/04-playback.png"><img src="docs/screenshots/04-playback.png" alt="Playing back a game: the table after entry 11, with the fields that changed in a frame" width="160"></picture>
<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/dark/05-new-game.png"><img src="docs/screenshots/05-new-game.png" alt="A new game: choosing my cards and the level of help with a slider" width="160"></picture>
</p>

## Features

- **Table** of all cards with a column for the solution and for each player by name: tap a field for no, yes or maybe.
  Your own cards are filled in, and depending on the level of help also the rest of the row beside a tick and what each suspicion shows:
  who had nothing, and the card you saw.
- **Marks of your own**, an emoji or two characters with a meaning: hold a field to choose one.
- **Colours and symbols**: every person has a dot in the colour of the piece on the board, weapons and rooms have a symbol.
- **Suspicions** in five or six taps: the three cards, who shows one, and which card it was if you saw it. Who asks is suggested,
  and the entry saves itself with the last choice. Wrong accusations too. Whoever only marks the table can switch this off.
- **Cards you showed**: an eye in the table tells who has already seen which of your cards, and you are reminded when the
  same player asks again.
- **One of three**: tap the name of a player above the table to note that they have one of three cards, or none of them, without
  entering a whole suspicion. The three fields get the same small number and, if you switch that on, a question mark for as long as they are
  empty. Each of the two has a switch of its own.
- **Four levels of help**, chosen with a slider for each game, so that it does not become too easy:

  | Level | What the app does |
  |---|---|
  | 1 Paper | only enters your cards and the cards on the table |
  | 2 Fill in | also sets the crosses beside a tick and what a suspicion shows directly |
  | 3 Hints | also tells how many cards are still possible, and that something can be worked out; where, only when you ask |
  | 4 Combine clues | also fills in everything that is certain, tells why, and when the solution is certain |

  It works this out from who passed, who showed a card, wrong accusations and the number of cards in each hand. It never guesses, and
  contradictions are pointed out.
- **History** of the game; every entry can be changed or deleted.
- **How it came about**: hold a field to see what stood there when, and why. Or play back the whole game: the table fills in once
  more, step by step, by itself or by hand. A finished game is only to look at, until you continue it.
- **Hidden mode**: one tap empties the page, the next one shows your notes again. If you like, laying the phone down does it too,
  already on the way down, and picking it up can show them again. You choose both angles. A finished game is never covered.
- **Play again** with the people of an earlier round: only your cards are new. Names are dragged to their seats.
- **Editions**: classic, 2008, 2015 and 2023 in German, the British classic in English. Copy one to make your own: rename, add
  or remove cards and choose their symbols.
- **Photo**: photograph the note sheet or the board, and the app recognises the edition by the names on it. It shows what it has read
  before you take it over, and asks if several editions fit. The sheet of an unknown edition becomes one of your own. It works best with the
  sheet; a board has only the rooms, which several editions share.
- **Backup** as a file, to keep or to take along to another device. An import never changes what is there.
- Two to six players, any number of games, and a list of who has won how often.
- **How to use the app**: a finger, or the pointer of a mouse, shows the most important handgrips in a small game, one on each page. It
  comes at the first start, can be skipped, and is in the settings and in the help of a game afterwards.
- An introduction, shortcuts at the app icon, dynamic colours from the wallpaper, and confetti for the winner. All effects can be switched off.
- A notice on the first page when there is a newer version, if you leave that on.
- English and German, light and dark, usable with a screen reader and with large fonts.

From Android 13 on, the overview of recent apps shows no picture of a running game; older versions and browsers cannot leave it out.

Games stay on the phone, unless you export them; Android's cloud backup leaves them out. Photos are read on the phone, and one that was
taken for the app is deleted right after it was read. The app has one permission, the internet,
and one use for it: when it is opened, it asks GitHub for the number of the latest version and shows a notice if yours is older.
GitHub then sees your IP address; nothing is downloaded or installed. The introduction shows the switch for this, and before that the
app does not go online. After a crash the app keeps a report on the phone, which you can read, send or delete. Links to GitHub open in the browser.

The card names of the 2008 and 2023 editions were not compared with the cards: please report what differs from yours. The recognition was
tried with drawn sheets and boards and with free photos from the internet, but not yet with a German game on a table.

## Web app

**https://alexschmitz222.github.io/detective-clues/**

For phones without Android, such as the iPhone, there is a web app with the same rules, texts and signs. It can do what the Android app
can, except for what a browser does not offer: dynamic colours, shortcuts at the app icon and, on an iPhone, vibration.
It has no search for updates and no crash reports, because it is always the version that is online. An iPhone asks once whether the app may
use the motion sensors, if you want the notes to be covered when you lay it down. Where there are no such sensors, as on most computers, the
app says so beside the switch.

<picture><source media="(prefers-color-scheme: dark)" srcset="docs/screenshots/dark/06-web.png"><img src="docs/screenshots/06-web.png" alt="The web app on a computer: the same table across the whole window" width="640"></picture>

It works without a connection once it was opened and can be put on the home screen; the app tells how, in the words of your browser. It asks
for nothing but its own files. Those for reading photos, about 5 MB, are only loaded with the first photo, and kept. Photos are read in the
browser and not sent anywhere. Games are only in the browser: if you clear its website data, they are gone, so export a backup now and then.
On an iPhone, put it on the home screen before the first game, because it has a storage of its own there. The page is served by GitHub,
which sees your IP address when it is loaded.

## Signs in the table

| Sign | Beside a player | In the column "Solution" |
|---|---|---|
| Tick | has the card | is the solution |
| Cross | does not have the card | is not the solution |
| Question mark | may have it; only a note, or also set by the app for one of three cards, if you want that | may be the solution; only a note |
| Small number | has one of three cards, according to the entry with this number; can be switched off | – |
| Eye | has seen this card of mine | all have seen this card of mine |
| Tick or cross in a circle | worked out by the app | worked out by the app |
| A sign of your own | what you wrote down for it; only a note | what you wrote down for it; only a note |

A tick never means "seen": what was shown to you is in the history. The app explains the signs under "Help" too.

## Install

Download the APK from the [latest release](https://github.com/AlexSchmitz222/detective-clues/releases/latest) and open it on a phone with
Android 10 or newer. On any other phone, open the [web app](https://alexschmitz222.github.io/detective-clues/).

## Build

JDK 21 and the Android SDK are needed. Gradle fetches the tools for the web app (Node.js, webpack) by itself; its test also needs Node.js,
Firefox and geckodriver.

```sh
tools/build.sh test      # tests and checks
tools/build.sh lint
tools/build.sh debug     # app/build/outputs/apk/debug/app-debug.apk
tools/build.sh release   # dist/detective-clues-<version>.apk, needs keystore.properties
tools/build.sh web       # web/build/site, tested in Firefox
tools/publish_web.sh     # the same, and then puts it online (GitHub Pages)

python3 -m http.server --directory web/build/site   # opens the web app at http://localhost:8000
```

`tools/emu.sh` drives the app in an emulator of its own (AVD `cd_test`).

## License

Copyright (c) 2026 Alex Schmitz

- Code: [PolyForm Noncommercial 1.0.0](LICENSE)
- Texts, documentation, data and graphics: [CC BY-NC 4.0](LICENSE-DATA)
- Icons and the symbol in the logo: [Material Design Icons](https://pictogrammers.com/library/mdi/) by Pictogrammers, Apache License 2.0
- Text recognition: [Tesseract](https://github.com/tesseract-ocr/tesseract) with its German training data, in
  [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) and [Tesseract.js](https://github.com/naptha/tesseract.js), Apache License 2.0;
  its libraries, with their licences, are named in the app under "Licences"

The first two are not open source licences in the sense of the OSI: commercial use is not allowed.
