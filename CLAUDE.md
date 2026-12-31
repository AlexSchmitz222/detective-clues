<!-- SPDX-License-Identifier: CC-BY-NC-4.0 -->
# Clue Detective – notes for Claude Code

Android app (Kotlin, Compose): a note sheet for Cluedo. Speak German with the owner. Everything in the repository is English,
except `docs/plan.md` and `values-de/`.

- `docs/plan.md` is the approved plan, in packages. One package after the other; packages 1 and 2 are done.
- Commit, tag, push and publish only when asked.

## Commands

`tools/build.sh test|lint|debug|release`; `tools/emu.sh` drives an emulator of its own (port 5590, AVD `cd_test`). Never touch
other emulators or phones.

## Rules that are easy to break

- `core/` holds every rule, with tests, and calls nothing from `java.*` or Android: the PWA is to use it too. `app/` only shows.
- `Game.entries` and `Game.marks` are the truth. What follows from them is worked out anew, never stored.
- Stored keys (cards, editions, marks, JSON) never change; the test with a file of the first version must stay as it is.
- A tick means "has the card" (column solution: "is the solution"), never "I have seen it"; the eye means that a player has seen
  a card of mine (column solution: all have). Whoever changes a sign changes `HelpSheet.kt` and the README too.
- `Deduction` never guesses: a field that cannot be decided within the steps stays open. `:core:deductionReport` shows the time.
- Hidden mode covers everything that tells which cards I have or what I noted, also for TalkBack. Check it for every new view.
- No permissions, no network, no new dependency without asking.
- Every text in `values/` and `values-de/` in the same change. Distances and sizes come from `Theme.kt` (`tools/check_ui.py`).
- Card names belong to the edition, not to the language of the app.
- The signing key is `~/.android/cluedetective-release.jks`; with another key an update would delete the games.

Terms: Spiel/game, Mitspieler/player, Verdacht/suspicion, falsche Anklage/wrong accusation, Lösung/solution, Tabelle/table,
Verlauf/history, Notizen/notes, verdeckt/hidden, Mitkombinieren/combining, erschlossen/worked out,
offene Karten/cards on the table, Ausgabe/edition.
