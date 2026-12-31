<!-- SPDX-License-Identifier: CC-BY-NC-4.0 -->
# Clue Detective – notes for Claude Code

Android app (Kotlin, Compose): a note sheet for Cluedo. Speak German with the owner. Everything in the repository is English,
except `docs/plan.md` and `values-de/`.

- `docs/plan.md` is the approved plan, in packages. One package after the other; package 1 is done.
- Commit, tag, push and publish only when asked.

## Commands

`tools/build.sh test|lint|debug|release`; `tools/emu.sh` drives an emulator of its own (port 5590, AVD `cd_test`). Never touch
other emulators or phones.

## Rules that are easy to break

- `core/` holds every rule, with tests, and calls nothing from `java.*` or Android: the PWA is to use it too. `app/` only shows.
- `Game.entries` and `Game.marks` are the truth. What follows from them is worked out anew, never stored.
- Stored keys (cards, editions, marks, JSON) never change; the test with a file of the first version must stay as it is.
- Hidden mode covers everything that tells which cards I have or what I noted, also for TalkBack. Check it for every new view.
- No permissions, no network, no new dependency without asking.
- Every text in `values/` and `values-de/` in the same change. Distances and sizes come from `Theme.kt` (`tools/check_ui.py`).
- Card names belong to the edition, not to the language of the app.
- The signing key is `~/.android/cluedetective-release.jks`; with another key an update would delete the games.

Terms: Spiel/game, Mitspieler/player, Verdacht/suspicion, falsche Anklage/wrong accusation, Lösung/solution, Tabelle/table,
Verlauf/history, Notizen/notes, verdeckt/hidden, offene Karten/cards on the table, Ausgabe/edition.
