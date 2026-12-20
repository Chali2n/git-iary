# git-iary — Stage 1

One folder of Markdown files, three views over the same files:

- **Notes** — note list + search, create / rename / delete, editor with Markdown preview.
- **Timeline** — diary entries newest first, Today entry point, mood picker (1–5).
- **Inbox** — chat-style captures with categories, filter chips, and "File it" into Notes or Timeline.

Everything is fully offline. The app declares no network permission. Files live in
`filesDir/vaults/default/` and the app seeds four ordinary sample files on first run.

## Toolchain pins

| Component | Version |
| --- | --- |
| JDK | 17 |
| Gradle (wrapper) | 8.2 |
| Android Gradle Plugin | 8.2.2 |
| Kotlin | 1.9.22 |
| Compose compiler | 1.5.8 |
| Compose BOM | 2024.02.02 |
| compileSdk / targetSdk / minSdk | 34 / 34 / 26 |

Versions live in `gradle/libs.versions.toml`; builds always go through the committed
Gradle wrapper (`./gradlew`).

## Reproduce the build locally

Requirements: JDK 17 and Android SDK Platform 34 + Build-Tools 34.0.0.

1. Point Gradle at your local Android SDK (this file is git-ignored):

   ```properties
   # local.properties
   sdk.dir=/path/to/android-sdk
   ```

2. Run unit tests and build the debug APK:

   ```bash
   ./gradlew testDebugUnitTest
   ./gradlew assembleDebug
   ```

3. APK output:

   ```text
   app/build/outputs/apk/debug/app-debug.apk
   ```

## CI

`.github/workflows/build.yml` runs on pushes to `main` and manual dispatch. It pins
JDK 17 (Temurin), caches Gradle, runs `./gradlew testDebugUnitTest` and
`./gradlew assembleDebug`, and uploads `app-debug.apk` as the
`git-iary-debug-apk` workflow artifact (14-day retention). Concurrency cancels
older in-flight builds on the same ref. `permissions: contents: read`.

## File shapes

- Note: `note-YYYYMMDD-HHmmss.md` with `type: note`, `title`, `created`, `category`.
- Diary: `YYYY-MM-DD.md` with `type: diary`, `date`, `title`, `mood` (optional 1–5), `category`.
- Inbox capture: `inbox-YYYYMMDD-HHmmss.md` with `type: inbox`, `category`, `created`; body is exact captured text.
- "File it" changes only `type` (to `note` or `diary`); filename, category, and body stay byte-identical.
- Unknown front-matter keys/lines are preserved; files without front matter save back in their original shape.
