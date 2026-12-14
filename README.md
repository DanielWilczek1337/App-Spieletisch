# Stammtisch

Android app (Kotlin + Jetpack Compose) with a start menu offering three tools:
**Jonathan Timer**, **Game Roulette** and **Chess Clock**. The system back button returns to the menu.

## Game Roulette
- Type a game name and press **Add** (or the keyboard's Done). New games start checked.
- The list is sorted alphabetically (Ä/Ö/Ü sort next to A/O/U).
- The same field searches: while typing, the list only shows matching games (Select all / none then only affect those).
- Tap a row or its checkbox to check/uncheck; press and hold a row to edit its name and player count (min/max, e.g. 👥 2–4); ✕ deletes (together with its history entries, after asking); Select all / none at the top.
- Game names are limited to 40 characters, and each game can only be in the list once (ignoring upper/lower case).
- The list is saved on the phone.
- **👥 Players tonight** (below the list, "any" = off): the roulette only offers games whose player
  count fits; the others are marked "Not for N players".
- With at least 2 games checked, press **Spin** to open the wheel.
- Tap the wheel: it spins clockwise while a marble rolls the other way along the rim,
  then bounces into a pocket. The pocket it lands in is the winner (shown below the wheel).
- **✓ We play this** saves the pick to the history. **📜 History** (on the games screen) lists played
  games with date; **+ We played a game** adds one by hand from the game list, ✕ removes an entry.
- **Roulette skips** (in History, default 1, 0 = off): games from the last N plays are left off the wheel
  and marked "Played recently" in the game list.
- **📊 Statistics** (tab in History): how often each game was played, when last, how often the roulette
  picked it, and which games were never played.

## Chess Clock
- Setup: time per player, seconds added after each move, 2–8 players with names.
  The list order is the turn order (▲/▼ to move), the radio button picks who starts. Settings are saved.
- Tap the big card to start; the player to move taps it when their move is done
  (their increment is added, the next player's clock starts). Pause/Resume freezes the clock.
- When a clock runs out the phone buzzes once; tap to pass on. Out-of-time players are skipped.
  When only one player has time left, the game is over.
- **Reset all** (with confirmation) puts every clock back to the start time.

## Score Sheet
- One column per player in its own soft colour (tap the name to change colour, press and hold to rename, ✕ removes, **+ Player** adds up to 10).
- First choose the sheet type:
  - **Continuous Rows**: rows are numbered and scroll endlessly; a new empty row appears whenever the last one is used.
  - **Named Rows**: each row gets its own name (e.g. one per scoring rule). Tap a row name to rename or delete it,
    **+ Add row** at the bottom adds one. **💾 Save as template** stores the row names (e.g. "Kniffel");
    templates appear on the sheet type screen to start a new sheet with those rows (✕ deletes a template).
- The header (names) and the Σ row (totals) always stay visible. Totals update while typing;
  the leader gets a 👑. Anything that isn't a number (e.g. "x") is shown in red and ignored.
- Turn the phone sideways for a landscape view (only the score sheet rotates; follows the auto-rotate setting).
- **New game** clears all scores but keeps the players (and row names); from there **Change sheet type**
  goes back to the type selection. For a few seconds an **Undo** button brings the old sheet back.
  Everything is saved on the phone.

## Jonathan Timer
- **Set time** with the −/+ buttons (minutes, 10 s, 1 s). Default 00:30.
- **Tap the timer** → resets to the set time and counts down immediately. Works in every state (running, paused, finished).
- **Pause** → freezes the countdown; the same button shows **Resume** to continue.
- **At 00:00** the timer stops and the phone vibrates 5 × 0.5 s (with 0.5 s gaps).
- **Set time** (shown when paused or finished) goes back to choosing the time.
- The screen stays on while a countdown is running or paused.

## Build
1. Install Android Studio and open this folder (File → Open).
2. Let Gradle sync, connect a phone with USB debugging (or start an emulator), press Run.
3. Or: Build → Build App Bundle(s) / APK(s) → Build APK(s), and copy the APK to the phone.
