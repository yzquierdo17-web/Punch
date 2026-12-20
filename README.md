# Punch — Work Hours (Android)

Clock in/out tracker with breaks, pay & overtime, weekly reports and CSV export.
Kotlin + Jetpack Compose, minSdk 26 (Android 8), targetSdk 35.

## Features
- **Clock in / out** with one tap, start/end unpaid breaks, optional note per shift
- **Ongoing notification** with a live timer and *Start break* / *Clock out* buttons
- **Pay & overtime**: hourly rate, weekly OT threshold (default 40 h), OT multiplier (default 1.5×)
- **Weekly reports**: bar chart per day (overtime in amber), regular/OT/total hours, est. gross pay, browse past weeks
- **Add / edit / delete shifts** by hand (overnight shifts supported)
- **CSV export**: this week, a date range or everything — Share or Save to files

Data is stored on the device (SharedPreferences, JSON).

## Build
- **Android Studio**: File → Open → this folder, let Gradle sync, press Run.
- **Command line**: `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
- **GitHub**: push this folder to a repo; the included workflow (`.github/workflows/build.yml`)
  builds the APK and attaches it to the run under *Artifacts*.

## Code map
- `Model.kt` — data classes and the weekly overtime math
- `Repo.kt` — single source of truth + JSON persistence
- `Notifier.kt` — on-the-clock notification and its action receiver
- `Csv.kt` — CSV export
- `ui/PunchApp.kt` — Clock, Reports and Settings screens

## Web version
`web/index.html` is the same tracker as a single-page web app (open it in any browser).
