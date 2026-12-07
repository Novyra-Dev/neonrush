# Neon Rush

Fast arcade game for Android. Drag to move the ball, collect gold coins, and dodge the rocks.
You have three lives, a combo multiplier up to x5, and the speed rises every 15 seconds.

## Features

- **Power-ups:** green shield (blocks one hit), violet slow time, pink magnet (pulls gold in), and yellow double points.
- **Obstacles:** red rocks, zigzag rocks, exploding rocks that break into shards, chasing rocks, bouncing rocks, and divers that rush when lined up above you.
- **Companion:** a small orb that follows the ball, collects nearby coins, and blocks one hit every 10 seconds.
- **Seven stages:** Neon City, Toxic Sea, Magma Ridge, Ice Void, Deep Space, Candy Storm, and Village. Each level changes the stage.
- **13 goals:** some are per run, some add up across runs. Unlocked goals show on the game over screen, with the next goal and your progress.
- **Music and sound:** a two-minute background track that loops, plus sound effects for coins, hits, power-ups, explosions, and achievements. The phone never vibrates.
- **Settings:** switch music and sound effects on or off, and reset saved progress.
- **Adaptive quality:** if the phone cannot keep up, the game switches to a lighter look on its own.

## Privacy

Neon Rush does not use the internet and requests no permissions. Best score, totals, and goals are saved on the phone only.

## Build and release

Push to `main`. The GitHub Actions workflow runs the unit tests, builds a signed APK, and publishes it to the Release `v<versionName>`.
The signing key lives only in repository secrets (KEYSTORE_B64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD).
Before every release raise `versionCode` and `versionName` in `app/build.gradle.kts`, and add the release notes to `CHANGELOG.md`.

Package: `org.novyra.neonrush` (never change it, or updates stop working).
