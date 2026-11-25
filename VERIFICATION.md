# Verification

## Daily step tracking
- Added opt-in phone step-counter tracking with activity/notification permission requests, a health foreground service, pause/resume controls, boot/update recovery, and an unsupported-sensor fallback.
- Daily totals and sensor checkpoints are stored atomically in Room; schema 5→6 preserves existing data. JSON backups include daily totals but not device sensor checkpoints or tracking permissions/settings.
- Day displays the selected date’s total. Dashboard includes a zero-baseline Daily steps bar chart using the existing 7/30/90-day range and accessible data list; missing days remain gaps.
- Passed all 63 JVM tests and all 68 connected Android tests on the Pixel 7 Android 17 emulator. Four step UI tests also passed at font scale 1.5 with dark mode enabled.
- Added tests for initial baselines, counter deltas, reboots/resets, day rollover, persisted checkpoints, restore/reset behavior, backup compatibility/validation, schema 1→6 and 5→6 migrations, selected-date totals, and accessible graph data. Stabilized an existing meal-flow test by waiting for its asynchronous ingredient dialog before editing it.
- `assembleDebug`, `assembleDebugAndroidTest`, and `lintDebug` passed; lint reports no errors. Refreshed `artifacts/make-fit-debug.apk` and its SHA-256 checksum.
- The emulator has no step-counter sensor: real walking, foreground/background sensor delivery, power restrictions, and reboot recovery still need physical-device testing. Batched sensor readings can make midnight attribution approximate. No new visual, spoken TalkBack, or landscape review was performed.

## Workout library and daily overview
- Workouts now focuses on daily sessions and routines, with links to the exercise library and quick exercise creation. Previous-session repetition opens an on-demand picker instead of a permanent history list.
- Exercise library matches the food library structure: fixed search/create controls, a keyed lazy list of cards, empty/search states, editing, confirmed deletion, and back navigation with Workouts selected.
- Day shows completed exercise/session counts and the weekly session total, without listing exercise names.
- `testDebugUnitTest` (42 tests), `assembleDebug`, `assembleDebugAndroidTest`, and `lintDebug`: passed.
- Added library scrolling/search/back/empty-state coverage and updated routine/deletion/count-only tests. Device tests were not run: no device/emulator is connected. No visual, TalkBack, or large-text review was performed.

## Library actions and food snapshots
- Removed the library helper sentence. Search now sits above two equally sized, aligned `Add food` / `Add meal` buttons with add icons.
- Active and archived food cards display an 88dp cropped first-photo snapshot, or a themed food icon when the photo is missing/unreadable. Photos are sampled to thumbnail size and decoded off the UI thread only for composed lazy-list cards.
- `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest`, and `lintDebug`: passed.
- Added UI coverage for button labels, placeholder snapshots, asynchronous photo display, and photo removal. Device tests were not rerun; compatible-emulator verification remains blocked as described below.

## Dedicated food and meal library
- Meals links to a separate library view; daily summaries no longer include the growing library list. Existing quick-create food/meal actions remain available.
- Library retains search, creation, editing, logging, and confirmed deletion. A keyed lazy list only composes visible library entries; search stays above the list. Back returns to Meals, which stays selected in bottom navigation.
- `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest`, and `lintDebug`: passed.
- Updated logging/deletion flows for the new navigation and added a 40-food scrolling/search/back test. All 11 connected flow tests are blocked at Espresso initialization on API 37 (`NoSuchMethodException: android.hardware.input.InputManager.getInstance`); the API 35 AVD system image is absent. UI behavior still needs verification on a compatible emulator.
- No new visual, TalkBack, or large-text review was performed.

## Compact meal summaries and details
- Meal-period cards show total calories/macros and counts of logged foods/saved meals, without individual entry lists.
- Tap a card to open a scrollable detail view with portion editing, duplication, deletion, ingredient breakdowns, and food logging.
- `testDebugUnitTest` (42 tests), `assembleDebug`, `assembleDebugAndroidTest`, and `lintDebug`: passed.
- Connected UI tests could not be verified: 23 of 33 tests fail during Espresso initialization on the installed Android 17/API 37 emulator (`NoSuchMethodException: android.hardware.input.InputManager.getInstance`). Rerun on a compatible emulator before treating UI coverage as passed.
- Updated flow tests for detail navigation and added summary/count/duplicate/empty-state coverage. No new visual, TalkBack, or large-text review was performed. The UI skill search did not yield relevant disclosure guidance; existing Material 3 patterns and general accessibility defaults were used.
- Refreshed `artifacts/make-fit-debug.apk` and its checksum.
## Food photos, trailing week, and weight units
- `testDebugUnitTest`, `connectedDebugAndroidTest`, `assembleDebug`, and `lintDebug`: passed with JBR 21 and the API 35 emulator.
- 29 JVM tests and 24 Android tests passed with no failures; lint reports no errors.
- Added coverage for the five-photo limit and removal, photo source choices, photo/unit backup compatibility, pound input conversion, persisted unit preference, and Room schema 1→4 migration.
- New/Edit food starts with a camera square and supports up to five compact photos from the system picker or camera. Both requested explanatory paragraphs were removed.
- Day navigation now ends on the current date and retains its displayed range when selecting another day in that range. Day initials come from the actual dates.
- Weight entry and profile support kg/lb; records remain stored in kilograms, with consistent conversion for targets, progress, history, and records.
- Images are compressed with orientation normalization and per-photo size bounds, embedded in backups, and kept out of Activity saved-state Bundles. The existing 10 MB restore safety limit still applies to image-containing backups.
- Camera capture and external photo-provider flows are wired but were not manually exercised on a physical phone. No new TalkBack, large-text, or landscape checks were performed for this update.
- Refreshed `artifacts/make-fit-debug.apk` and its SHA-256 checksum.


## Day tab and dashboard history update

- Added Day as the leftmost/default tab, with daily nutrition, food logging, movement, and weight entry. Dashboard now contains history only.
- Replaced the history range choices with a full-width single-select 7/30/90-day segmented control.
- Calories, protein, carbs, and fat history use zero-baseline bar charts; weight retains a line chart and missing-entry gaps. Chart data lists remain available.
- Passed `testDebugUnitTest`, `assembleDebug`, `assembleDebugAndroidTest`, and `lintDebug`.
- Passed all 29 connected emulator tests. An additional eight dashboard/navigation tests passed with font scale 1.3 and dark mode enabled.
- Visually checked Day and Dashboard on the 360dp-wide emulator. Physical-device, spoken TalkBack, and landscape review were not performed for this update.
- Updated `artifacts/make-fit-debug.apk` and its SHA-256 checksum.

## Nutrition-label and portion update

- `assembleDebug`, `testDebugUnitTest`, `connectedDebugAndroidTest`, and `lintDebug`: passed.
- 20 JVM tests and 16 Android device tests passed with no failures.
- Added coverage for fractional label portions, egg-to-weight equivalents, food-specific volume mappings, incompatible units, description backup compatibility, and Room schema 1→2 migration preserving existing labels.
- Compose flow creates an egg label with description and a 50 g equivalent, logs 1.5 portions at lunch, changes to 100 g, and verifies 144 cal on the dashboard.
- UI uses existing Material 3 form conventions; the skill search returned no verified form-specific Compose guidance. No new physical-device, TalkBack, landscape, or large-text checks were performed for this update.
- Refreshed `artifacts/make-fit-debug.apk` and its checksum.

Earlier verification below describes the previous baseline.

## Passed

Toolchain provisioned locally: JDK 17, Gradle 8.11.1, Android SDK/platform 35, build-tools 35.0.0. Device tests used a headless Android 15 / API 35 x86_64 emulator with hardware acceleration.

| Check | Result |
| --- | --- |
| `assembleDebug` | Pass; installable, development-signed APK delivered |
| `testDebugUnitTest` | 16 tests, 0 failures |
| `connectedDebugAndroidTest` | 9 tests, 0 failures (6 Room integration + 3 Compose flows) |
| `lintDebug` | Pass; 0 errors, 12 dependency-update notices only |
| 360 × 640 dp, normal text, light theme | All 9 device tests pass |
| 360 × 640 dp, 200% text, dark theme | All 3 Compose flows pass |
| 640 × 360 dp landscape, 200% text, dark theme | All 3 Compose flows pass |
| APK signature | Verified with `apksigner`; Android Debug certificate |
| APK permissions | No network permission; only AndroidX's app-private receiver permission |
| Manual document-picker export | Pass; exported version 1 JSON with all sections and the recorded weight |
| Manual document-picker restore | Pass; file opens, validated counts shown, explicit replacement confirmation, successful return to app |
| Manual process restart | A recorded 72.5 kg weight survives `am force-stop` and a new activity/process launch |

The large-text checks caught a full-screen editor window panning behind the keyboard. Editors now use explicit edge-to-edge inset handling and scroll their entire contents, including actions. Tests also wait for asynchronous persistence and validation results rather than assuming a button click immediately completes them.

## Coverage

**Domain:** nutrition scaling/aggregation; g/kg/oz/lb and ml/l conversions; explicitly mapped and named servings; incompatible dimensions; zero-calorie foods; nonfinite/negative/invalid numbers and integer reps; overflowing totals; historical nutrition and exercise snapshots; independent strength sets and optional loads; derived/manual cardio pace; explicit workout completion and repeat resets; Monday weeks, leap days and calendar boundaries; missing-weight gaps; complete backup round trips, malformed/missing fields, unsupported versions and inconsistent snapshots.

**Room:** copying appends and preserves historical snapshots after archival/library edits; same-date copies; overflow rejection without partial writes; one weight per date/replacement/deletion; routine creation, session completion/repetition and snapshot preservation; restore round trip and unsupported-version rejection; injected SQLite failure after restore deletes rolls back the entire transaction.

**Compose:** create a food, reject a zero portion without losing form contents, log a scaled portion, check dashboard totals, remove/undo; create an exercise/routine, start planned, explicitly complete and check session status; enter weight and reopen the activity to verify persistence.

Native text labels, decorative icons, touch controls, scrollable editors, system/keyboard insets, theme switching and chart text alternatives were inspected through the screens and Compose semantics. Weight chart gaps are additionally tested in the domain layer.

## Remaining manual checks / limits

- No hands-on spoken TalkBack session or physical-phone test was performed. Check spoken focus order, keyboard navigation, and chart data-list reading on a real device.
- Android 8–14 runtime compatibility is not emulator-tested here. Minimum API 26 is enforced by the build and API compatibility lint passes.
- File-provider cancellation, revoked permissions, actual device disk-full conditions, and unusual vendor document providers are not exhaustively tested. Transaction rollback is tested with an injected SQLite failure.
- Restore validates in memory and rejects files larger than 10 MB. A larger exported history needs this safety limit raised (and memory use evaluated) before it can be restored.
- No Play Store/release signing or publishing, per the plan. The debug APK is for direct installation/testing.

## Delivered files

- `artifacts/make-fit-debug.apk`
- `artifacts/make-fit-debug.apk.sha256`
- `README.md`: build, install, usage, privacy and backup instructions.
- Source, Gradle wrapper with distribution checksum, Room schema, JVM tests and device tests.

Generated detailed reports: `app/build/reports/tests/testDebugUnitTest/`, `app/build/reports/androidTests/connected/`, and `app/build/reports/lint-results-debug.html`. Connected reports reflect the most recent selected test run; the complete nine-test run and both large-text flow runs were executed separately.
