# Ogma

**Track your lifts. See your progress.**

Log sets, reps, and weights and see how your lifts change over time. No login or personal details
required. Workout logging and progress tracking work offline.

Ogma saves your workouts on your device. You can back them up to a file or connect
Google Drive for optional cloud backup.

## Features

- Start blank sessions or reusable template-based workouts.
- Track sets with reps, weight, skipped sets, session notes, and exercise notes that carry into
  the next workout, alongside separate pinned notes that stay until removed.
- Support unilateral exercises with separate left/right sets and per-side planning.
- Resume active sessions with an accurate workout timer, plus editable session timing.
- Track the weekly session goal over the last 7 local dates (today and the previous 6 days).
- Review past sessions by month with duration, sets, exercises, and volume.
- See exercise-specific stats, progress charts, session history, and personal records.
- Review compact 7, 28, and 90-day training insights, weekly muscle coverage, and exercise progress.
- Back up and preview restores from files or Google Drive, with one-step restore recovery.
- Configure display units, templates, notifications, and keep-screen-on behavior.
- Enable **Settings → Floating timer** to allow a small, draggable time counter at the top right
  above other apps and full-screen videos while the timer runs; it hides automatically while Ogma
  is active and focused. Reset/Stop stay in the notification.
  Android system surfaces and apps that explicitly block overlays can hide it.
  Switch it off to hide the overlay without stopping the timer; the choice is saved.
  A translucent dark background keeps the counter readable on light content.
  Stop removes the floating timer and notification.

## Tech Stack

- Kotlin and Jetpack Compose
- Custom dark editorial design identity (Oswald & Space Grotesk typography, warm tactical dark surfaces, high-contrast text, brand lime accent)
- Room
- Hilt
- DataStore
- WorkManager
- Google Identity Services authorization and Google Drive backup support

## Getting Started

Requirements:

- Android Studio
- JDK 17
- Android SDK with API 37

Run from Android Studio, or use Gradle:

```bash
./gradlew :app:assembleDebug
```

For device acceptance, build the optimized, locally signed, non-debuggable and shell-profileable
APK with `./gradlew :app:assembleBenchmark`. Install
`app/build/outputs/apk/benchmark/app-benchmark.apk`. This is a performance-ready build;
building it does not produce measured benchmark results.

Run unit tests:

```bash
./gradlew :app:testDebugUnitTest
```

Run the DAO SQL regression checks (Python 3 standard library, using the exported Room schema):

```bash
python3 -m unittest discover -s scripts -p 'test_*.py'
```

### Unilateral volume

Only confirmed, non-skipped sets count toward statistics and history. For unilateral exercises,
enter the weight and repetitions for each side separately. Volume sums the actual `reps × kg`
from each completed side: left 10 × 10 kg plus right 8 × 12 kg is 196 kg. An unfinished side adds
nothing. Session summaries count each completed side as a logged set; muscle coverage credits
it as 0.5 bilateral-equivalent sets (a left/right pair is 1). Secondary muscles receive half
credit. Historical set sides determine this credit even if the exercise's unilateral setting changes.

### Google Drive authorization

Drive backup requires the Google Drive API and an Android OAuth client in Google Cloud Console.
Register package `dev.lofrancolabs.gymtracker` with the SHA-1 of each signing certificate used
to install the app. Get the local debug fingerprint with:

```bash
./gradlew :app:signingReport
```

For Play Store installs, also register the **App signing key** SHA-1 shown in Play Console →
App integrity, because Google re-signs the bundle.

### Play Store release

Release builds are signed with the upload key when a root `keystore.properties` (untracked) exists:

```properties
storeFile=/absolute/path/to/upload.jks
storePassword=...
keyAlias=upload
keyPassword=...
```

Without it, release artifacts are built unsigned. `versionCode` is the git commit count and
`versionName` is `1.0.<versionCode>`, so every commit produces a higher version automatically.

```bash
./gradlew :app:bundleRelease
# app/build/outputs/bundle/release/app-release.aab
```

Every app-changing push to `main` runs `.github/workflows/release.yml`. CD checks the track's
[release lifecycle](https://developers.google.com/android-publisher/api-ref/rest/v3/applications.tracks.releases)
and waits until outstanding releases are published before submitting another one. Pushes during
review are coalesced into the latest `main`; a scheduled retry every 30 minutes resumes automatically
(GitHub schedules may run late). Intermediate versions are skipped. Rejected, draft, awaiting-submission,
awaiting-manual-publication, unknown states, and API errors block uploads and need attention.

When the gate opens, CI checks out the selected commit, runs Python regression checks and Android
unit tests, and submits the optimized signed bundle and Play listing to production.
A `play/<versionCode>` tag marks submission, not Google approval. Release notes include commit
subjects since the previous `play/*` tag. Already submitted versions and docs-only changes are skipped, including on scheduled
retries. A failed build is not uploaded; it retries on the next run. The gate reads Play state without
creating or committing an edit. With managed publishing off, Google publishes approved releases
automatically. Changing managed publishing to on requires manually publishing the approved release
before CD can continue.

Repository variables choose the destination (`gh variable set NAME --body VALUE`):

| Variable | Default | Values |
|---|---|---|
| `PLAY_TRACK` | `production` | `alpha`, `internal`, `beta`, `production` |
| `PLAY_RELEASE_STATUS` | `completed` | `completed`, `draft`, `inProgress` (staged) |
| `PLAY_USER_FRACTION` | unset | rollout share for `inProgress`, e.g. `0.2` |

Required secrets: `KEYSTORE_BASE64` (base64 upload keystore), `KEYSTORE_PASSWORD`, and
`PLAY_SERVICE_ACCOUNT_JSON` (Play Developer API service account key). The service account key is
also required for the review gate; without it, CD fails before building. To upload from your machine
instead, add
`playServiceAccount=/absolute/path/to/key.json` to `keystore.properties` and run
`./gradlew :app:publishReleaseBundle`.

Google Play only accepts each `versionCode` once, so a manual run (Actions → Play release) must be
on a commit that has not been published yet. The very first upload of a new Play app has to be done
by hand in Play Console; the Play Developer API cannot create apps.

### Tip jar (Google Play Billing)

The "Buy me a coffee" tip jar in **Settings** and the **About** dialog uses Google Play Billing
consumable one-time products. Create and activate these three product IDs in **Google Play Console →
Monetize with Play → Products → One-time products**:

- `tip_coffee_small` (Espresso)
- `tip_coffee_medium` (Coffee)
- `tip_coffee_large` (Double Shot)

Tips are voluntary and do not unlock any features or content.

## Project Structure

- `app/src/main/java/dev/francescolofranco/gymtracker/data`: database, repositories, preferences, and backup code.
- `app/src/main/java/dev/francescolofranco/gymtracker/domain`: domain models and enums.
- `app/src/main/java/dev/francescolofranco/gymtracker/service`: workout timer service and tile.
- `app/src/main/java/dev/francescolofranco/gymtracker/ui`: Compose navigation, screens, components, and theme.
- `app/src/main/java/dev/francescolofranco/gymtracker/work`: background work for backups and idle sessions.
