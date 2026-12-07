# Changelog

## 0.5.2

- Fix: the build failed to compile. Settings.kt imported `androidx.compose.foundation.layout.weight`, which is internal in Compose. The import was removed; `Modifier.weight` already comes from the Column scope.
- Cleanup: the companion orb class is now named `Buddy`, so it no longer shares a name with the `companion object` inside `GameEngine`.
- Version 0.5.2 (versionCode 502).

## 0.4.0

- Music: a two-minute background track in C major. It changes chords across four sections, and its melody is new in every bar. It loops, starts with each run, stops on game over, and pauses when the app is in the background.
- Sound effects for coins, hits, shield, slow time, magnet, double points, explosions, absorbed hits, game over, and achievements. No vibration.
- Settings screen (opened from the Settings link on the start and game over screens): switches for music and sound effects (saved on the phone), a reset of progress (best score, goals, and totals, with a confirm tap), and the credit "From Novyra" with the version.

## 0.3.0

- All on-screen text is English. The Arabic hint lines on the start screen were removed.
- Build: Gradle runs without a background daemon and with a smaller heap, so it starts reliably on the CI runner.
- Fix: the spark expiry unit test no longer depends on random obstacles spawning during the test.

## 0.2.0

### Gameplay
- Power-ups: green shield (blocks one hit), violet slow time (6 seconds), pink magnet (8 seconds), and yellow double points (10 seconds).
- Obstacles: zigzag rocks (level 2+), exploding rocks that break into 4 shards (level 2+), chasing rocks (level 3+), bouncing rocks (level 2+), and divers that rush when lined up above the ball (level 4+).
- Companion orb: follows the ball, collects nearby coins, and blocks one hit every 10 seconds.
- Seven stages, changing every level: Neon City, Toxic Sea, Magma Ridge, Ice Void, Deep Space, Candy Storm, and Village.

### Goals
- 13 goals. Per run: first gold, x5 combo, reach level 3 and 5, block with the shield, use slow time, use the magnet, see 3 rocks explode, dodge 5 chasers, score 1000. Across runs: collect 100 coins, dodge 200 rocks, play 10 runs.
- The game over screen shows newly unlocked goals and the next goal with its progress.

### Look and feel
- Glowing halos, spinning coins and power-up rings, a scrolling neon grid, a twinkling star field, a motion trail, spark bursts, screen shake and a red flash on hits.
- Village stage: houses and trees, and villagers who sometimes say a short English line.
- Glowing title, and a short hint line for each power-up on the start screen.
- All on-screen text is English.

### Performance
- The screen no longer rebuilds every frame. The HUD updates only when its values change.
- Brushes, strokes, and roof paths are built once per size or stage, not every frame.
- Effects are capped (80 sparks, 10 trail points).
- Adaptive quality: if the game runs below about 40 frames per second while playing, it switches to a lighter look (no halos, no passers-by, half the stars) for the rest of the session. Pauses such as phone calls do not trigger it.

### Fixes
- Unit test for spark expiry no longer depends on random obstacles spawning during the test.
- Build: Gradle runs without a background daemon and with a smaller heap, which avoids the daemon failing to start on the CI runner.
- Pauses no longer switch the game to low quality by mistake.
- The goal progress on the game over screen uses the numbers of the last run.

## 0.1.0
- First version: dodge and collect arcade game, lives, combo, levels, saved best score.
