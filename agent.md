# Make Fit — Agent Guide

Offline-first Android fitness tracker built with Kotlin, Jetpack Compose (Material 3), Navigation Compose, ViewModel/Flow, and Room (`minSdk 26`, `compileSdk`/`targetSdk 35`, JVM 17).

## Feature & Coding Guidelines

- **Do not be overly verbose when adding new features.** Keep every addition clear, clean, and understandable.
- **Avoid over-engineering:** Prefer direct, readable code over extra indirection, wrapper classes, or speculative abstractions.
- **Keep UI uncluttered:** Use concise labels and straightforward layouts. Do not add long explanatory paragraphs, redundant banners, or noisy helper text when the UI can be self-evident.
- **Match the existing structure:** Everything lives in the flat `com.makefit` package (`app/src/main/java/com/makefit/`), split into focused files by domain/feature (e.g., `Feature.kt` + `FeatureUi.kt`). Follow that pattern instead of introducing deep package trees or new frameworks.
- **Stay strictly scoped:** Change only what the feature requires; do not refactor unrelated code or rewrite existing copy unless asked.

## Project Layout

- `app/src/main/java/com/makefit/`
  - `Models.kt` — Room entities, domain models, validation, serving/unit conversions, JSON backup schema.
  - `Storage.kt` — `FitDao`, `FitDatabase` (Room), migrations, JSON type converters, repository/transactions.
  - `MainActivity.kt` — Single activity, `FitViewModel`, document/file I/O.
  - `App.kt` — Theme (light/dark), navigation, shared date state, snackbars/Undo, export/restore wiring.
  - `UiComponents.kt` — Reusable Compose components and charts.
  - Feature & screen files — `DashboardUi.kt`, `FoodUi.kt`, `FoodLibraryUi.kt`, `FoodPickerUi.kt`, `FoodImport.kt`/`FoodImportUi.kt`, `FoodPhotos.kt`, `MealUi.kt`, `NutritionBreakdownUi.kt`, `ExerciseLibraryUi.kt`, `WorkoutUi.kt`, `Steps.kt`/`StepTracking.kt`/`StepsUi.kt`/`StepsBreakdownUi.kt`, `CsvExport.kt`/`CsvExportUi.kt`, `Notifications.kt`/`ReminderSettings.kt`/`NotificationSettingsUi.kt`, `DateNavigation.kt`.
- `app/schemas/` — Exported Room schema JSONs (currently v1–v9).
- `app/src/test/java/com/makefit/` — Fast JVM unit tests.
- `app/src/androidTest/java/com/makefit/` — Room migration/integration and Compose UI tests.

## Non-Negotiable Invariants

1. **Offline and private:** No network permissions, accounts, cloud sync, or analytics.
2. **Non-destructive Room migrations:** Any schema change must increment the `FitDatabase` version, add a migration to `ALL_MIGRATIONS` in `Storage.kt`, export the new schema under `app/schemas/`, and cover it with a migration test.
3. **Immutable history & local dates:** Store daily logs with local ISO calendar dates (`YYYY-MM-DD`) and frozen snapshots so timezone changes or library edits never rewrite past entries.
4. **Backup compatibility:** Persisted user data should be included in versioned JSON backup export/restore (`Models.kt` / `Storage.kt`), with full validation before transactional replacement.
5. **Explicit units and manual goals:** Only convert within compatible unit families (mass or volume); never guess food density. Targets are manual—do not auto-calculate dietary recommendations.

## Build & Verification

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
```

When an emulator or device is connected:

```sh
./gradlew connectedDebugAndroidTest
```

Add focused unit tests (`app/src/test/`) for domain/logic changes and Room/UI tests (`app/src/androidTest/`) when changing storage, migrations, or user flows.
