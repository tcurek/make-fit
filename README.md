# Make Fit

An offline Android fitness tracker built from [PLAN.md](PLAN.md). Kotlin, Jetpack Compose/Material 3, Navigation Compose, ViewModel/Flow, and Room. Android 8.0 (API 26) or newer.

## Install

The delivered debug APK is **[`artifacts/make-fit-debug.apk`](artifacts/make-fit-debug.apk)**.

- Copy it to your phone, open it, and allow installation from that source when Android asks.
- Or enable USB debugging and run `adb install -r artifacts/make-fit-debug.apk`.
- Launch **Make Fit**. It starts empty: create foods and exercises, log entries, and optionally set your own targets in Profile.
- On New/Edit food, tap the camera square to choose photos or take a picture (up to five). Photos are saved on-device and included in JSON backups.
- On Day → Steps, tap **Enable step tracking** and allow Physical activity. Carry your phone: the selected day shows its saved step total, and Dashboard → Daily steps graphs the selected 7/30/90-day range. Tracking is optional and can be paused from Day.
- The day strip shows the last seven days with today on the right. Tap a day or use the calendar to browse history.
- Choose kg or lb when recording weight, or set Kilograms/Pounds in Profile → Edit profile and targets. The preference applies to weight records, targets, and charts; switching units preserves existing measurements.

This is a development-signed build, not a Play Store release. Export a backup before uninstalling or changing signing keys. Uninstalling deletes the app's database.

## Step tracking

- Uses the phone’s low-power step counter, not GPS or a fitness account. Devices without this sensor show an unavailable message; the rest of the app still works.
- Background counting runs as a health foreground service with an ongoing notification. Notification permission is requested on Android 13+, but denying it does not prevent tracking (Android still shows the service in its active-apps controls).
- Counts start from the first sensor baseline after enabling. Previously taken steps, steps while paused, and steps before the reboot baseline cannot be reconstructed. Reboots preserve saved daily totals; tracking attempts to resume after boot or an app update. After force-stopping the app, reopen it to resume. Phone power-management restrictions can interrupt tracking.
- Measurements use the phone’s local date at the sensor event time. Counter updates can be delayed/batched by the device, so steps around midnight or during interruptions can be approximate.
- Daily totals and the device-local counter checkpoint are persisted atomically. Totals are included in JSON backups; permissions, tracking opt-in, and sensor checkpoints are not restored from backups. Missing history days remain gaps, distinct from recorded zero-step days. Steps are not converted into exercise calories.

## Build

Use JDK 17 and an Android SDK with platform 35 and build-tools 35.0.0. Android Studio can install these, or use the Android command-line tools:

```sh
sdkmanager 'platforms;android-35' 'build-tools;35.0.0' 'platform-tools'
sdkmanager --licenses
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
./gradlew assembleDebug testDebugUnitTest lintDebug
```

Alternatively set `sdk.dir=/path/to/android-sdk` in an untracked `local.properties` file. The Gradle 8.11.1 wrapper and checksum are included. Dependencies are pinned in `build.gradle.kts` and `app/build.gradle.kts`; the first build requires internet, but the app does not.

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

### Fix `JAVA_HOME is not set`

Point your terminal at an installed JDK. On Tim's current Linux setup:

```sh
export JAVA_HOME="$HOME/.jdks/jbr-21.0.11"
export PATH="$JAVA_HOME/bin:$PATH"
java -version
./gradlew assembleDebug
```

This installed JDK 21 can run the Gradle wrapper; the app still targets Java/Kotlin 17. On another machine, replace the path with your installed JDK location. To persist these settings in zsh, add the two `export` lines to `~/.zshrc`; for bash, use `~/.bashrc`.

### Install a fresh build on your phone

1. Enable **Developer options → USB debugging** on your Android phone.
2. Connect it by USB, unlock it, and accept the computer's debugging authorization prompt.
3. From the repository root, run (adjust the SDK path if needed):

```sh
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
./gradlew assembleDebug &&
adb -d install -r app/build/outputs/apk/debug/app-debug.apk
```

`-d` selects a physical device rather than an emulator. If multiple phones are connected, use `adb devices` and replace `-d` with `-s <serial>`.

Alternatively, copy `app/build/outputs/apk/debug/app-debug.apk` to the phone, open it, and allow installation from that source. For later builds, Android should offer **Update**. The APK in `artifacts/` is a delivered snapshot; building does not refresh it automatically.

### Update without wiping data

Rebuild and repeat the same `adb -d install -r ...` command, or open the new APK on your phone and choose **Update**. In-place updates preserve the app's database and saved photos, provided that:

- The application ID stays `com.makefit` and the APK uses the **same signing key**.
- You do not uninstall the app or clear its storage.
- Database changes include tested, non-destructive Room migrations. The current app registers migrations **1 → 2 → 3 → 4 → 5 → 6**; future schema changes must extend that chain.
- The APK's `versionCode` is not lower than the installed version. Increment `versionCode` and update `versionName` in `app/build.gradle.kts` for each release.

Export a backup from **Profile → Export backup** before important updates, and keep it outside the app's private storage. Back up `~/.android/debug.keystore` securely if using debug builds long-term: losing it or building on another computer with a different key prevents in-place updates. The delivered artifact may have been signed with a different debug key than your local build.

If Android reports a signing-key mismatch, do **not** immediately uninstall. Use the original key if available. Otherwise export a backup from the installed app first, uninstall, install the newly signed APK, and restore the backup. Uninstalling deletes local data.

### Build a signed release APK

For long-term personal use or distribution, use a permanent private release keystore rather than a development key. Release signing is not configured in this repository; `./gradlew assembleRelease` alone does not produce an install-ready signed release APK.

1. Run `./gradlew testDebugUnitTest lintDebug` and export a backup from your phone.
2. Increment `versionCode` and set `versionName` in `app/build.gradle.kts`.
3. In Android Studio, choose **Build → Generate Signed Bundle / APK → APK**, select the `app` module, and create or select a release keystore.
4. Select the **release** build variant and finish the wizard. Use Android Studio's completion notification to locate the signed APK, then install it using the same `adb -d install -r /path/to/signed.apk` command.
5. Securely back up the keystore, alias, and passwords. Reuse that key for every subsequent release; never commit the keystore or passwords to Git.

A release APK signed with a new key cannot replace an existing debug-signed installation in place. Export, uninstall, install, and restore once when switching keys. Subsequent releases signed with the same release key update normally without wiping data.

For the provisioned toolchain in this workspace (temporary, not portable):

```sh
export JAVA_HOME=/tmp/make-fit-tools/java
export ANDROID_HOME=/tmp/make-fit-tools/android
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$PATH"
./gradlew assembleDebug testDebugUnitTest lintDebug
```

## Run locally for development

This is a native Android app, not a desktop or browser app. On your computer, run it in an **Android emulator**; no backend server or account is needed.

### Android Studio (recommended)

1. Install Android Studio and open this repository's root folder (the folder containing `settings.gradle.kts`).
2. In **Settings → Build, Execution, Deployment → Build Tools → Gradle**, select **JDK 17** as the Gradle JDK. Let Gradle sync finish.
3. In **Tools → SDK Manager**, install Android SDK Platform 35. Under **SDK Tools**, install Android SDK Build-Tools 35.0.0, Android SDK Platform-Tools, Android Emulator, and Android SDK Command-line Tools (latest).
4. Open **Tools → Device Manager → Create Virtual Device**. Choose a phone, then download an Android 15 / API 35 system image matching your computer: **x86_64** for Intel/AMD or **arm64-v8a** for Apple Silicon. Finish creating the device and start it.
5. Select the **app** run configuration and the emulator in the toolbar, then click **Run ▶**. Studio builds, installs, and launches Make Fit.
6. Edit Kotlin files under `app/src/main/java/com/makefit/` and click Run again to rebuild/relaunch. Use **Debug** for breakpoints and **Logcat** for runtime errors. **App Inspection → Database Inspector** lets you inspect the running app's Room database.

Normal rebuilds/reinstalls preserve emulator data. Uninstalling the app, clearing its storage, or wiping the virtual device deletes it; export a backup first if you want to keep your development entries.

### Quick terminal launch: existing Pixel_7 emulator (Linux)

If Android Studio reports **“The emulator process for AVD Pixel_7 has terminated”**, try launching it directly with software graphics and snapshots disabled. These commands assume the `Pixel_7` virtual device already exists, the SDK is at `$HOME/Android/Sdk`, and JDK 17 is available (see Build above).

From the repository root, run this in one terminal and leave it open:

```sh
~/Android/Sdk/emulator/emulator -avd Pixel_7 -no-snapshot -gpu software
```

In a **second terminal**, also at the repository root, build, install, and launch the app:

```sh
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$ANDROID_HOME/platform-tools:$PATH"

adb -e wait-for-device
until [ "$(adb -e shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 2; done

./gradlew :app:installDebug &&
adb -e shell am start -n com.makefit/.MainActivity
```

Keep only one emulator running for these commands. If startup fails, check the first terminal's output; if building or installing fails, check the second terminal. The boot-wait loop waits until Android finishes starting; press Ctrl+C if the emulator crashes or never boots.

### Command line (Linux / Intel Mac)

The commands below assume JDK 17 and Android command-line tools are already installed. Set `ANDROID_HOME` to the SDK location shown in Android Studio's SDK Manager (commonly `$HOME/Android/Sdk` on Linux or `$HOME/Library/Android/sdk` on macOS).

```sh
# Run from the repository root. Replace these paths with your local installations.
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"

# One-time setup. Accept the SDK licenses when prompted.
sdkmanager --licenses
sdkmanager 'platforms;android-35' 'build-tools;35.0.0' 'platform-tools' \
  'emulator' 'system-images;android-35;google_apis;x86_64'
echo no | avdmanager create avd --name make-fit-dev \
  --package 'system-images;android-35;google_apis;x86_64' --device pixel_2

# Start the emulator window. Leave it running while developing.
emulator -avd make-fit-dev &
adb -e wait-for-device
until [ "$(adb -e shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 1; done

# Build from source, install, and launch.
./gradlew installDebug
adb -e shell am start -n com.makefit/.MainActivity
```

On Apple Silicon, substitute `arm64-v8a` for `x86_64` in **both** system-image package strings. On Windows, use Android Studio above or adapt the environment variables for PowerShell and use `gradlew.bat` instead of `./gradlew`.

After editing code, rerun `./gradlew installDebug` and the launch command. To force a fresh process without deleting data:

```sh
adb -e shell am force-stop com.makefit
adb -e shell am start -n com.makefit/.MainActivity
```

The `adb -e` examples assume exactly one running emulator. For multiple emulators, replace `-e` with `-s <serial>` from `adb devices`. Run `./gradlew connectedDebugAndroidTest` for device tests; these tests reset test data, so use a disposable emulator.

### Using the toolchain already provisioned in this workspace

If `/tmp/make-fit-tools/` still exists, you can skip toolchain downloads and use the existing API 35 virtual device:

```sh
export JAVA_HOME=/tmp/make-fit-tools/java
export ANDROID_HOME=/tmp/make-fit-tools/android
export PATH="$JAVA_HOME/bin:$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$PATH"
emulator -avd make-fit-test &
adb -e wait-for-device
until [ "$(adb -e shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 1; done
./gradlew installDebug
adb -e shell am start -n com.makefit/.MainActivity
```

This toolchain is temporary and may disappear after cleanup or reboot. Use the Android Studio setup for a lasting development environment.

### Troubleshooting

- **SDK location not found:** set `ANDROID_HOME`, or add `sdk.dir=/absolute/path/to/android-sdk` to `local.properties`.
- **Java/Gradle compatibility error:** check `java -version`, `JAVA_HOME`, and the Studio Gradle JDK setting. JDK 17 is the baseline; the installed JDK 21 shown above also runs this wrapper. The terminal needs its own Java configuration even if Android Studio builds successfully.
- **Emulator won't start or is very slow:** enable CPU virtualization in BIOS/UEFI. On Linux, ensure your user can access `/dev/kvm`. On Apple Silicon, use an ARM64 system image.
- **No devices available:** start the virtual device, wait for its home screen, and check `adb devices`.
- **Install fails with a signing-key mismatch:** reuse the original signing key if possible. Otherwise export existing data **before** uninstalling, install the newly signed build, and restore the backup; see **Update without wiping data** above.

## Use

- **Date selector:** shared by all four tabs; Previous/Next, Today, or enter an ISO calendar date. Historical entries never shift with time zone changes.
- **Meals:** enter a nutrition label with a title, optional description/brand, and required serving size, serving units, calories, protein, carbs, and fat (enter zero where appropriate). Log it for the selected day and meal using 0.5, 1, 1.5, 2, 2.5, or 3 portions, or any positive quantity in an available unit. One portion equals one label serving.
- **Food-specific equivalents:** each editor line describes what one label serving equals: for a 1 egg label, `g=50` means one egg weighs 50 g; for a 100 g label, `cup=0.5` means that serving is half a cup. Weight units (g/kg/oz/lb) and volume units (ml/l) convert within their own families. A named food can use weight or volume only after that family is explicitly mapped. Cups need a food-specific mapping; density is never guessed, so apples do not offer liters by default. Existing equivalents are preserved and shown using this label-oriented format.
- **Historical food entries:** nutrition and serving mappings are frozen when logged. Portion edits use that snapshot. Food edits apply to future entries. Archive hides a food from logging without removing history; Unarchive restores it.
- **Copying:** copy one meal or a whole day to any date. Copies append without replacing existing entries. Individual entries can be duplicated or removed with Undo.
- **Workouts:** create strength/cardio exercises with comma-separated tags, then create a session or an ordered routine. Edit each exercise's sets or cardio targets independently. Blank strength load means unweighted. Cardio pace is calculated from duration/distance when both exist; otherwise optional manual pace is used.
- **Completion:** starting a routine creates a planned session. Mark exercises complete explicitly; a nonempty session counts only when every exercise is complete. Repeating a session resets completion and preserves values as editable defaults. Monday starts each week.
- **Weight:** select a date and record/edit its one weight and optional note. Delete the selected date's record in Profile. Charts retain missing-weight gaps and offer expandable text data lists.
- **Goals:** optional manual targets only. No calculated dietary recommendations or invented personal goals.

## Backups and privacy

Profile → **Export backup** opens Android's document picker. Backups are versioned, unencrypted JSON containing all library data, snapshots, routines, sessions, weights, and profile targets. Choose a trusted destination. The document picker may offer third-party storage apps; sending an export there is your explicit choice.

**Restore backup** reads and validates the entire file (10 MB safety limit), shows a summary, and requires confirmation before replacing the database. Unsupported versions, invalid/missing fields, inconsistent snapshots, duplicate IDs, and invalid numbers are rejected. Restore is transactional: a database write failure rolls back all changes. Export current data before restoring; successful replacement cannot be undone.

The app has no network permission, accounts, analytics, cloud sync, or automatic Android backup/device transfer. Keep your manual exports safe: they are the recovery mechanism if the device is lost or the app is uninstalled.

## Source map

- `Models.kt`: models, units/servings, snapshot calculations, validation, backup schema, dates.
- `Storage.kt`: Room entities/DAO wiring, JSON type converters for nested snapshots, transaction boundaries, repository flows. Schema: `app/schemas/`.
- `MainActivity.kt`: single activity, ViewModel, bounded document I/O.
- `App.kt`: theme, navigation, shared date, snackbars/Undo, restore confirmation.
- `*Ui.kt`, `UiComponents.kt`: screens, charts with text alternatives, scrollable editors.
- `app/src/test/`: JVM domain tests.
- `app/src/androidTest/`: Room integration and Compose food/routine/weight flow tests.

## Verify

With an emulator or USB-connected device:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
./gradlew connectedDebugAndroidTest
```

Reports are under `app/build/reports/`. See [VERIFICATION.md](VERIFICATION.md) for the checks actually run and remaining manual checks.
