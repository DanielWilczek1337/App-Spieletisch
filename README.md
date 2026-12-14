# Pass Timer

Android app (Kotlin + Jetpack Compose) with a start menu offering two tools:
**Jonathan Timer** and **Game Roulette**. The system back button returns to the menu.

## Game Roulette
- Type a game name and press **Add** (or the keyboard's Done). New games start checked.
- Tap a row or its checkbox to check/uncheck; ✕ deletes; Select all / none at the top.
- The list is saved on the phone.
- With at least 2 games checked, press **Spin** to open the wheel.
- Tap the wheel: it spins clockwise while a marble rolls the other way along the rim,
  then bounces into a pocket. The pocket it lands in is the winner (shown below the wheel).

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
