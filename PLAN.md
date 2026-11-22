# Make Fit — Android fitness tracker

## Summary

Build a native Android app using Kotlin and Jetpack Compose. Track food, workouts, and weight by day, with a dashboard showing progress toward manually configured goals.

The app works offline without an account. Data stays on the device, with manual backup and restore. Use a calm, clean interface with light and dark themes following the phone.

## App behavior

### Dashboard and daily navigation

- Four main tabs: Dashboard, Meals, Workouts, and Profile.
- A shared date selector defaults to today and lets users view or edit previous days.
- Dashboard shows daily calories and macros against targets, completed exercises, and the selected day’s weight.
- Show calorie and macro history, weight trends, and weekly workout frequency, with 7-, 30-, and 90-day ranges.
- Missing weight entries remain gaps rather than zero values. Charts include readable summaries and accessible data lists.
- Start with an empty state and clear actions to add food, log a workout, or record weight.

### Foods and meals

- Maintain a searchable food library with name, optional brand, calories, protein, carbs, and fat.
- Nutrition can be entered per 100 g, per 100 ml, or per named serving.
- Support grams, kilograms, milliliters, liters, ounces, and pounds. Cups, tablespoons, teaspoons, pieces, and other named servings use explicitly configured food-specific equivalents.
- Convert only compatible units automatically. Never infer a food’s density or the weight of a cup.
- Log a food with quantity and unit under Breakfast, Lunch, Dinner, or Snack.
- Show totals for each meal and the whole day; scale nutrition by the logged portion.
- Support searching, recent foods, editing portions, removing entries with undo, duplicating entries, and copying a meal or an entire day to another date. Copying adds entries without replacing existing logs.
- Editing library nutrition affects future entries only. Historical logs retain their original nutrition.
- Archive foods without deleting historical entries.

### Exercises and routines

- Create exercises with a name, short description, strength/cardio type, and multiple free-form tags such as `Day 3`, `Chest`, or `Legs`.
- Search and filter exercises by name or tag.
- Strength logs support multiple independently editable sets, reps, and optional load in kg. Unweighted sets are supported.
- Cardio logs support duration, optional distance in km, pace in min/km, and incline percentage. Derive pace from distance and duration when both are provided.
- Save named routines containing ordered exercises and default strength sets or cardio targets.
- Starting a routine creates an editable daily session. Planned exercises do not count as completed until explicitly marked complete.
- Allow multiple sessions per day, adding or removing exercises, adjusting sets, and repeating a previous session.
- Repeated sessions reuse previous values as editable defaults, with completion reset.
- Routine and exercise edits preserve historical workout records.

### Profile and weight

- Store display name and optional targets: weight, daily calories, protein, carbs, fat, and workout sessions per week.
- Targets are entered manually; no calculated nutrition advice.
- Record one weight per date in kg, with an optional note; allow editing or deleting it.
- Show latest recorded weight with its date, weight change over the selected period, and progress toward target weight.
- Count completed workout sessions against the weekly target, using Monday-start weeks.
- Provide explicit backup export and restore through Android’s document picker.

## Implementation

- Use a single-activity Kotlin app with Jetpack Compose, Material 3, Navigation Compose, ViewModels, coroutines/Flow, and Room.
- Support Android 8.0 and newer. Pin compatible stable build dependencies and include a Gradle wrapper.
- Use Room as the source of truth for food definitions, serving conversions, meal entries, exercise definitions, tags, routines, workout sessions and sets, weight records, and profile targets.
- Store daily entries using local calendar dates so timezone changes do not move historical logs.
- Store nutrition and exercise snapshots in completed logs; derive dashboard totals from persisted entries rather than maintaining duplicate counters.
- Use transactions for copying meals, creating routine sessions, and restoring backups.
- Validate required names, finite numeric values, positive portions and durations, integer reps, and nonnegative nutrition and loads. Allow zero-calorie foods.
- Keep form contents when validation or persistence fails, and show actionable errors.
- Export a versioned JSON backup containing all user data. Validate the complete file before restore; show a summary and require confirmation before replacing current data. Invalid backups leave existing data untouched.
- Disable automatic cloud backup to honor the on-device storage choice. No analytics, account services, or network permissions.
- Use accessible native controls, at least 48 dp touch targets, scalable text, scrollable forms, and layouts respecting system bars and keyboard space.

## Verification and delivery

- Test portion scaling, compatible unit conversion, custom serving mappings, calorie/macro aggregation, and invalid numeric inputs.
- Test historical snapshots after library edits, meal copying across dates, and archive behavior.
- Test independent strength sets, cardio pace calculations, routine completion, and repeated sessions resetting completion.
- Test daily weight replacement, missing chart data, weekly session counts, and date boundaries.
- Test backup round trips, unsupported versions, malformed files, and atomic restore failure.
- Run Android build, unit tests, Room integration tests, and Compose flow tests for food logging, routine logging, and weight entry.
- Check a small phone and landscape layout, large font settings, dark theme, TalkBack labels, and persistence after app restart.
- Deliver source, build instructions, a debug APK, and installation instructions. The current environment lacks Java and an Android SDK, so toolchain setup is required before build and emulator verification.

## Defaults and boundaries

- Single-user, offline-first app; metric bodyweight and exercise measurements.
- Goals are optional, with no invented personal targets or seeded tracking history.
- No barcode scanning, external food database, cloud sync, wearable integration, social features, or Play Store publishing in this version.
- Manual exports are the recovery mechanism if the app is uninstalled or the phone is lost.
