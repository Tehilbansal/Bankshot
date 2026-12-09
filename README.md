# Bankshot

**Bankshot** is a native Android portrait arcade slingshot-physics game built with Kotlin, Jetpack Compose, custom `Canvas` rendering, Room on-device storage, and DataStore preferences. It is completely offline with no sign-in, no cloud backend, no ads, and no analytics SDKs.

## Gameplay & Features

- **Slingshot Ricochet Physics**: Drag back anywhere on the arena to tension the launcher, aim with a difficulty-tuned bounce guide, and release to fire a glowing energy orb.
- **Bank Combos & Targets**: Bounce off glowing perimeter rails, angled deflector walls, magenta bumpers, and violet Boost Bumpers to build `BANK xN` multipliers before collecting golden diamond targets.
- **Emerald Exit Vortex**: Collect all targets to unlock the magnetic exit portal and clear the sector with bonus points for unused shots.
- **Three Selectable Difficulties**:
  - **Chill**: 2-bank aim preview, gentler speed, larger target hitboxes, +2 extra shots (`0.85x` score).
  - **Standard**: Balanced arcade physics, 1-bank aim preview (`1.0x` score).
  - **Expert**: High-velocity ricochets, tighter par, compact cue sight, smaller targets (`1.5x` score).
- **Deterministic Endless & Daily Challenges**:
  - Levels **1–5** are curated vertical-slice courts that introduce rails, twin bumpers, angled deflectors, boost bumpers, and diamond chambers.
  - Levels **6–∞** are generated procedurally using a pure-Kotlin `SplitMix64` PRNG (`DeterministicRandom`) with playability clearance validation so every seeded court is fair and reproducible.
  - **Daily Challenge** generates a date-seeded court (`YYYY-MM-DD`) per difficulty.
- **100% Offline On-Device Persistence**: All level unlocks, stars, best scores, daily completions (Room SQLite database `bankshot_local.db`), and sound/haptics/difficulty/tutorial preferences (Jetpack DataStore `bankshot_settings`) persist locally across app restarts with zero network access.
- **No Accounts, No Ads, No Tracking**: Built strictly without Firebase, Google Sign-In, advertising SDKs, analytics SDKs, or networking libraries.

## Architecture Overview

- `game/model`: Immutable world state, arena bounds, difficulty physics tuning (`Difficulty.kt`, `GameModels.kt`).
- `game/level`: Pure deterministic PRNG (`DeterministicRandom.kt`) and curated + endless/daily generator (`LevelGenerator.kt`).
- `game/physics`: Sub-stepped 2D physics simulation, capsule/circle collision, bank combo scoring, and swept-circle trajectory raycaster (`PhysicsEngine.kt`).
- `game/input`: Dynamic aspect-ratio `ArenaViewport` coordinate mapper and `SlingshotGestureTracker`.
- `game/render`: Custom Compose `Canvas` renderer (`BankshotRenderer.kt`).
- `game/audio`: Offline synthesized PCM arcade SFX (`AudioTrack`) + `Vibrator` haptics (`ArcadeFeedbackEngine.kt`).
- `data/local`: Room entities/DAO/database (`BankshotDatabase.kt`, `BankshotDao.kt`, `BankshotEntities.kt`, `LocalProgressRepository.kt`) and DataStore (`SettingsRepository.kt`).
- `ui`: `BankshotViewModel.kt`, reusable components, and Compose screens (`HomeScreen`, `GameScreen`, `LevelSelectScreen`, `TutorialScreen`, `SettingsScreen`).

---

## Privacy & Google Play Data Safety

Based on an audit of the compiled release runtime dependencies (`releaseRuntimeClasspath`) and `AndroidManifest.xml`:

- **Permissions Requested**: Only `android.permission.VIBRATE` (for optional haptic feedback). The app does **not** request `INTERNET`, `ACCESS_NETWORK_STATE`, location, camera, microphone, contacts, or storage permissions.
- **Runtime SDKs Included**: Only AndroidX Jetpack libraries (Compose, Activity, Lifecycle, Navigation, Room, SQLite, DataStore), Kotlin Standard Library / Coroutines / Serialization Core, Okio (local file I/O for DataStore), and JSpecify / Guava `listenablefuture` annotations. No Firebase, Google Play Services, ad networks, crash reporters, analytics, or HTTP client SDKs are packaged.
- **Data Stored Locally on Device**:
  - Unlocked endless levels, best scores, star ratings, shot counts, and daily challenge records in local Room SQLite storage (`bankshot_local.db`).
  - Sound toggle, haptics toggle, selected default difficulty, and tutorial completion flag in local Jetpack DataStore (`bankshot_settings`).
- **Data Collection & Sharing**: Bankshot does not collect, share, or transmit user data off the device to developer or third-party servers.
- **OS-Level Backup Note**: `android:allowBackup="true"` is enabled in `AndroidManifest.xml`, which allows Android's system backup service (if enabled by the user in device settings) to back up local app data to the user's personal backup account.
- **User Control**: Players can erase all locally stored game progress at any time via **Settings → Local Data → Reset Local Progress**, or by clearing app storage / uninstalling the app.

---

## Android Release Signing & Google Play Console Setup

Production Play Store publishing requires your own upload key and Play Console configuration:

1. **Confirm your final `applicationId`** in `app/build.gradle.kts` (must be globally unique on Google Play).
2. **Generate an Upload Keystore** (keep it private and never commit it to Git):
   ```bash
   keytool -genkey -v -keystore my-upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
   ```
3. **Provide Release Signing Environment Variables** (used by `signingConfigs.release` in `app/build.gradle.kts`):
   - `KEYSTORE_PATH`: path to `my-upload-key.jks`
   - `STORE_PASSWORD`: keystore password
   - `KEY_PASSWORD`: key password
4. **Build a Signed Android App Bundle (`.aab`)**:
   ```bash
   gradle :app:bundleRelease
   ```
   Output: `app/build/outputs/bundle/release/app-release.aab`.
5. **Configure Google Play Console**:
   - Create the app listing in Play Console and enable **Play App Signing**.
   - Complete the **Data Safety** form accurately reflecting that the app collects and shares no user data (all progress and settings are stored strictly on-device with no network permissions or third-party data-collecting SDKs), complete the content rating questionnaire, provide a matching privacy policy URL if required by your store listing, and upload store graphics.
   - Upload the `.aab` to Internal Testing first, verify offline play and local progress persistence across app restarts on physical devices, then promote to Closed/Production tracks.

---

## Current Limitations

- **Production Release Signing & Play Store Publishing Not Yet Configured**: This workspace does not ship with a production upload keystore (`my-upload-key.jks`) or Google Play Console credentials.
- **Device-Local Progress Only**: Progress and settings are stored locally on the device and are not synced across multiple devices by an in-app cloud service.
- **Audio Hardware Variance**: Synthesized sound effects use `AudioTrack` PCM buffers; silent/muted devices or headless test environments safely skip playback without crashing.
