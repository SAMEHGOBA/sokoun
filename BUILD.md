# Building سُكون (sokoun)

Android app, package `com.sam.sokoun`. Plain Java, no Kotlin. Gradle with the Android Gradle Plugin.

## Versions this tree was built and tested with

| Piece | Version |
| --- | --- |
| JDK | 17 (Temurin 17.0.21.1) |
| Gradle | 8.7 |
| Android SDK platform | android-34 |
| Android build-tools | 34.0.0 |
| AGP | 8.5.2 |
| compileSdk / minSdk / targetSdk | 34 / 26 / 34 |
| appcompat / core / recyclerview / material | 1.7.0 / 1.13.1 / 1.3.2 / 1.12.0 |
| JUnit / Robolectric / androidx.test:core | 4.13.2 / 4.11.1 / 1.5.0 |

Newer SDK or AGP versions will probably work; these are the ones the shipped build used.

## Set up

1. Install JDK 17, Gradle 8.7, and the Android SDK with platform `android-34` and build-tools `34.0.0`.
2. Create `local.properties` in the project root (it is not in this archive, because it holds a machine-specific path):

   ```
   sdk.dir=/path/to/android-sdk
   ```

3. **The release key is not in this tree.** It, and its passwords, are held outside the source and read from the environment:

   ```
   export SOKOUN_KEYSTORE=/path/to/release-key.jks
   export SOKOUN_KEY_ALIAS=sokoun
   export SOKOUN_STORE_PASS=...
   export SOKOUN_KEY_PASS=...
   ```

   Without those variables `assembleRelease` still builds, signed with the debug key, so the app can be installed and exercised locally. A build signed that way must never be published: Android will refuse to install it over a copy signed with the real key, so the in-app updater would fail on every phone that already has the app.

## Build

```
gradle assembleRelease     # -> app/build/outputs/apk/release/app-release.apk
gradle assembleDebug
```

## Test

```
gradle testDebugUnitTest
```

67 tests. The HTML report lands in `app/build/reports/tests/testDebugUnitTest/index.html`.

Two kinds of test live in `app/src/test`:

- **Pure JVM logic**: `PacketParserTest`, `TunnelPumpTest`, `ScheduleEngineTest`, `BlockEngineTest`, `AggregatorTest`, `UpdateCheckTest`, `PluralTest`. These cover packet parsing (including 20k random-garbage fuzz), the tunnel drop loop, schedule windows and boundaries, the allow/block lists, the log rules, the update-offer rules, and Arabic plural forms.
- **Robolectric, with real Android resources**: `LaunchTest` opens every screen and asserts its content; `LogStoreTest` runs the real SQLite log including its row and age caps; `BlockerServiceTest` starts the service; `TunnelToLogTest` feeds real packet bytes through the tunnel into the log; `ScreenshotTest` draws each screen with the real layout engine to PNGs under `/tmp/shots/` (outside the tree).

`ScreenshotTest` needs Robolectric's native graphics runtime, which it downloads on first run; it is the slowest test.

## What the tests do not cover

The app has never run on a physical Android device from this tree. There is no emulator in the environment it was built in (no `/dev/kvm`), so these are unproven on hardware: the system VPN consent dialog, real packet blocking on a phone, the socket-owner lookup that names the app in the log, the API 34 foreground-service type, and the update download plus the handoff to the system installer.

## Releasing (house rules for this account)

- The release body's first two lines, each on its own line and above everything else:

  ```
  versionCode: N
  SHA-256: <sha256 of the published apk>
  ```

- `versionCode` in `app/build.gradle` must be bumped for every published build, and must match the release body.
- The in-app updater (`UpdateCheck.java`) refuses to offer a release when the `versionCode:` line is missing, unparsable, present twice with different numbers, or not strictly higher than the installed code. Do not loosen that: a card offering a build it could not read is worse than no card.
- The updater checks `SHA-256` from the body after downloading and deletes the file on a mismatch.
