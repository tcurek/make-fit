# Make Fit

A private, offline-first Android fitness tracker for meals, workouts, body weight, and daily progress. Built with Kotlin, Jetpack Compose (Material 3), Navigation Compose, ViewModel/Flow, and Room for Android 8.0 (API 26) and newer.

No accounts, no subscriptions, no ads, and no cloud sync—your data stays on your device.

## Features

- **Daily overview (`Day`)** — See your calories, macros (protein, carbs, fat), workouts, body weight, and optional daily steps in one place. Tap through for nutrition by meal time or hourly activity breakdowns, and use quick-log shortcuts to add entries fast.
- **Meals & food library (`Meals`)** — Build your own nutrition-label food library with custom serving equivalents (e.g., weight, volume, cups, slices), tags, and up to five on-device photos per food. Save reusable multi-food meals, log across Breakfast, Lunch, Dinner, and Snacks, copy a meal or whole day to another date, and undo accidental deletions.
- **Accurate meal history** — Food entries freeze a nutrition snapshot when logged, so editing or archiving a food later never rewrites your past logs.
- **Bulk food import** — Paste a JSON array in **Profile → Import foods** to add multiple foods at once (includes a built-in prompt template for generating valid JSON).
- **Workouts & routines (`Workouts`)** — Create strength and cardio exercises with tags, assemble reusable routines, and log sets/reps/load or duration/distance/pace/incline. Mark exercises complete explicitly, repeat past sessions with values prefilled, and track weekly completed sessions (weeks start on Monday).
- **Body weight & manual goals (`Profile`)** — Record weight with optional notes in **kg** or **lb** (switching units converts cleanly without losing measurements). Set your own optional targets for calories, macros, weight, weekly workouts, and daily steps—no auto-calculated dietary advice.
- **Progress & trends (`Dashboard`)** — Explore 7-, 30-, and 90-day charts for calories, protein, carbs, fat, weight trend, weekly workout frequency, and daily steps. Missing days stay honest gaps rather than zeros, and every chart includes an expandable accessible text data list.
- **Optional reminders** — Turn on local notifications for daily weigh-ins, meal logging (breakfast, lunch, dinner), and movement breaks within your chosen active hours.
- **Backup, restore & CSV export** — Export a complete versioned JSON backup (including food photos) and restore it safely with full validation and confirmation. Export Weight, Meals, or Workouts to CSV over 2 weeks, 30 days, or 6 months.
- **Clean, date-safe UX** — Navigate with a shared 7-day strip or calendar picker using local dates (history never shifts across time zones), with Material 3 light and dark themes.

## Install

A prebuilt debug APK is included at **[`artifacts/make-fit-debug.apk`](artifacts/make-fit-debug.apk)**.

- **On your phone:** Copy the APK to your device, open it, and allow installation from that source when Android prompts you.
- **Over USB (`adb`):** Enable USB debugging and run:
  ```sh
  adb install -r artifacts/make-fit-debug.apk
  ```

When you launch **Make Fit**, it starts clean and empty—add your favorite foods and exercises, log your day, and optionally set your personal targets in **Profile**.

> **Note:** This is a development-signed build, not a Play Store release. Uninstalling the app removes its local database, so export a backup before uninstalling or switching signing keys.

## Using Make Fit

- **Shared date bar:** Available on Day, Meals, Workouts, and Dashboard. Tap any day in the 7-day strip, jump to Today, or pick any date from the calendar.
- **Flexible units without guesswork:** Weight units (`g`, `kg`, `oz`, `lb`) and volume units (`ml`, `l`, `cup`, `tablespoon`, `teaspoon`) convert within their own families. Add food-specific equivalents in the food editor (for example, `g=50` for 1 egg or `cup=0.5` for 100 g) whenever you want to log a food across unit families—density is never guessed.
- **Archiving vs. deleting:** Archive foods you no longer log regularly to hide them from pickers without touching your history; unarchive them anytime.
- **Session completion:** Starting a routine creates a planned session. Check off exercises as you go; a session counts as complete once all of its exercises are checked off.

## Backups & privacy

Make Fit has **no internet permission**, no accounts, no analytics, and no automatic cloud backup or device transfer.

- **Export backup:** Go to **Profile → Export backup** and save the versioned JSON file somewhere you trust (remember that Android's document picker may list cloud storage apps if you choose to send it there).
- **Restore backup:** Go to **Profile → Restore backup**. The app validates the full file (up to a 10 MB safety limit), shows a summary, and asks for confirmation before atomically replacing local data. Export your current data first—restoring cannot be undone.
- **CSV export:** Go to **Profile → Export CSV** to export Weight, Meals, or Workouts for 2 weeks, 30 days, or 6 months for spreadsheets or personal analysis.

## Build & develop locally

Make Fit is a native Android app (no backend required). You'll need **JDK 17** (or newer JDK compatible with Gradle 8.11.1; the app targets Java/Kotlin 17) and the **Android SDK** with platform 35 and build-tools `35.0.0`.

### Quick command-line build

```sh
sdkmanager 'platforms;android-35' 'build-tools;35.0.0' 'platform-tools'
sdkmanager --licenses
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug testDebugUnitTest lintDebug
```

You can also set `sdk.dir=/path/to/android-sdk` in an untracked `local.properties` file. The Gradle 8.11.1 wrapper is included—the first build downloads pinned dependencies, while the app itself runs completely offline.

Built APK path: `app/build/outputs/apk/debug/app-debug.apk`.

### Android Studio (recommended)

1. Open the repository root folder (containing `settings.gradle.kts`) in Android Studio.
2. In **Settings → Build, Execution, Deployment → Build Tools → Gradle**, select **JDK 17** as the Gradle JDK and let Gradle sync finish.
3. In **Tools → SDK Manager**, install **Android SDK Platform 35**, **Android SDK Build-Tools 35.0.0**, **Android SDK Platform-Tools**, **Android Emulator**, and **Android SDK Command-line Tools (latest)**.
4. Create an Android 15 (API 35) virtual device in **Tools → Device Manager** (`x86_64` on Intel/AMD or `arm64-v8a` on Apple Silicon).
5. Select the **app** configuration and your emulator, then click **Run ▶**.

Normal rebuilds keep emulator data intact; uninstalling or wiping the emulator clears it.

### Install a fresh build on your phone

1. Enable **Developer options → USB debugging** on your phone.
2. Connect via USB, unlock the phone, and accept the debugging prompt.
3. Run from the repository root:
   ```sh
   export ANDROID_HOME="$HOME/Android/Sdk"
   export PATH="$ANDROID_HOME/platform-tools:$PATH"
   ./gradlew assembleDebug &&
   adb -d install -r app/build/outputs/apk/debug/app-debug.apk
   ```

Use `-s <serial>` (from `adb devices`) instead of `-d` if multiple physical devices are connected. Note that building does not automatically update the snapshot APK in `artifacts/`.

### Updating without losing data

Reinstalling with `adb -d install -r ...` or tapping **Update** on a newer APK preserves your database and saved photos as long as:

- The application ID stays `com.makefit` and the APK uses the **same signing key**.
- You don't uninstall the app or clear its storage.
- Any database schema change adds a tested, non-destructive Room migration (the current chain covers **v1 → v9**).
- `versionCode` in `app/build.gradle.kts` is greater than or equal to the installed build (increment `versionCode` and update `versionName` for each release).

> **Tip:** Export a backup from **Profile → Export backup** before major updates, and keep `~/.android/debug.keystore` backed up if you install debug builds long-term. If Android reports a signing-key mismatch, export a backup from the installed app **before** uninstalling, install the new APK, and restore.

### Building a signed release APK

For long-term personal use or distribution, sign releases with your own private keystore (`./gradlew assembleRelease` alone does not sign the APK):

1. Run `./gradlew testDebugUnitTest lintDebug` and export a backup from your phone.
2. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
3. In Android Studio, open **Build → Generate Signed Bundle / APK → APK**, select the `app` module, and create or choose your release keystore.
4. Choose the **release** build variant, finish the wizard, and install the signed APK via `adb -d install -r /path/to/signed.apk`.
5. Back up your keystore, alias, and passwords securely—never commit them to Git.

Switching from a debug-signed build to a release-signed build requires a one-time export → uninstall → install → restore. Subsequent builds signed with the same release key update in place.

### Command-line emulator setup (Linux / macOS)

```sh
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"

# One-time setup (use arm64-v8a instead of x86_64 on Apple Silicon)
sdkmanager --licenses
sdkmanager 'platforms;android-35' 'build-tools;35.0.0' 'platform-tools' \
  'emulator' 'system-images;android-35;google_apis;x86_64'
echo no | avdmanager create avd --name make-fit-dev \
  --package 'system-images;android-35;google_apis;x86_64' --device pixel_2

# Start the emulator and wait for boot
emulator -avd make-fit-dev &
adb -e wait-for-device
until [ "$(adb -e shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 1; done

# Build, install, and launch
./gradlew installDebug
adb -e shell am start -n com.makefit/.MainActivity
```

On Windows, use Android Studio or adapt the environment variables for PowerShell and run `gradlew.bat`.

### Troubleshooting

- **`JAVA_HOME is not set` or Java/Gradle mismatch:** Point `JAVA_HOME` at an installed JDK (17+) and add `$JAVA_HOME/bin` to `PATH` (for example in `~/.bashrc` or `~/.zshrc`), then verify with `java -version`.
- **SDK location not found:** Set `ANDROID_HOME` or add `sdk.dir=/absolute/path/to/android-sdk` to `local.properties`.
- **Emulator crashes on launch or runs slowly:** Enable CPU virtualization in BIOS/UEFI, verify `/dev/kvm` permissions on Linux, use an `arm64-v8a` image on Apple Silicon, or try launching from a terminal with `emulator -avd <name> -no-snapshot -gpu software`.
- **No devices available:** Wait for the emulator home screen or unlock your phone, then check `adb devices`.
- **Signing-key mismatch on install:** Reuse the original signing key if available; otherwise export a backup from the installed app first, uninstall, install the new build, and restore.

## Project structure

All application code lives in `app/src/main/java/com/makefit/`:

- `Models.kt` — Room entities, domain models, unit conversions, snapshot calculations, validation, and backup schema.
- `Storage.kt` — Room `FitDao`, `FitDatabase` (v9), migrations, JSON converters, and repository flows (`app/schemas/`).
- `MainActivity.kt` — Single activity, `FitViewModel`, and document I/O.
- `App.kt` — Material 3 light/dark theme, navigation, shared date state, snackbars/Undo, and restore confirmation.
- Feature & UI files — `DashboardUi.kt`, `FoodUi.kt`, `FoodLibraryUi.kt`, `FoodPickerUi.kt`, `FoodImport.kt`, `FoodImportUi.kt`, `FoodPhotos.kt`, `MealUi.kt`, `NutritionBreakdownUi.kt`, `ExerciseLibraryUi.kt`, `WorkoutUi.kt`, `Steps.kt`, `StepTracking.kt`, `StepsUi.kt`, `StepsBreakdownUi.kt`, `CsvExport.kt`, `CsvExportUi.kt`, `Notifications.kt`, `ReminderSettings.kt`, `NotificationSettingsUi.kt`, `DateNavigation.kt`, `UiComponents.kt`.
- `app/src/test/` — JVM unit tests.
- `app/src/androidTest/` — Room migration/integration and Compose UI tests.

## Verify

Run unit tests, lint, and debug build:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

With an emulator or disposable test device connected (instrumented tests reset test data):

```sh
./gradlew connectedDebugAndroidTest
```

Reports are written under `app/build/reports/`. See [VERIFICATION.md](VERIFICATION.md) for verification details.
