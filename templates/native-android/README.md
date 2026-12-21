# native-android — the from-scratch Android starter

A **complete, minimal Kotlin + Jetpack Compose app** you copy as the
first commit of any AppFlow project — the app-track equivalent of
`starter-index.html`. One activity, one screen, zero permissions,
release-minified, CI-ready.

**Versions pinned from `android/nowinandroid` (Apache-2.0, the
canonical Google sample) on 2026-12-08:** Gradle 9.7.1 · AGP 9.3.2 ·
Kotlin 2.3.0 · Compose BOM 2025.09.01 · compileSdk 37 · minSdk 24 ·
Java 11 (+ core library desugaring). Re-verify before release
(AppFlow law 6) by re-reading `gradle/libs.versions.toml` against
nowinandroid's catalog.

## Use it

1. Copy this directory's contents into your connected repo root (hidden
   `.gitignore` included).
2. Rename the package before your first store upload — **package ID is
   permanent** (owner GATE):
   - `settings.gradle.kts` → `rootProject.name`
   - `app/build.gradle.kts` → `namespace` and `applicationId`
     (`com.example.starter`)
   - move `app/src/main/kotlin/com/example/starter/` to the new path and
     fix the `package` line in `MainActivity.kt` / `ui/theme/Theme.kt`
   - `strings.xml` → app name
3. Build: `./gradlew assembleDebug` (JDK 17+, Android SDK via
   `sdkmanager`, or let Android Studio provision it — `local.properties`
   is git-ignored). Release: `./gradlew assembleRelease` after you wire
   signing into CI secrets — keystores never enter git.
4. CI: reuse the playbook's `templates/ci-build.yml` (assemble + lint on
   every push, APK artifact per run).

## What's inside

| File | Job |
|---|---|
| `gradle/libs.versions.toml` | **The only file you edit to upgrade** |
| `settings.gradle.kts` / `build.gradle.kts` / `gradle.properties` | Repos, plugin wiring, build flags |
| `gradlew` + `gradle/wrapper/` | Wrapper jar + scripts (from `gradle/gradle`), Gradle 9.7.1 with SHA-256 pin |
| `app/build.gradle.kts` | Compose app: release minify on, desugaring, JVM 11 |
| `MainActivity.kt` | Activity + one centered screen + preview |
| `ui/theme/Theme.kt` | Material 3, dynamic color on 12+, light/dark |
| `res/mipmap*` + `drawable/` | Adaptive icon (26+) with vector fallback (24–25) — placeholder mark, replace it |
| `AndroidManifest.xml` | Zero permissions, exported launcher activity |
| `.gitignore` | Build output + **keystores excluded by law 5** |

## Honesty notes

- This kit was written against verified current versions but **not
  compiled in the AppFlow sandbox** (no Android SDK / Maven access
  there). The real test is your first `./gradlew assembleDebug` and the
  CI run — if either fails, the plan-chat agent fixes it as phase 0
  before any feature work.
- `allowBackup="true"` and the placeholder icon/name are deliberate
  starting points — review both against your plan before release
  (privacy copy follows reality, AppFlow law 8).
- Next steps after copy: follow AppFlow `PLAN.md` — phase 1 starts the
  moment CI is green; each phase ends with an APK you can open.

Companion theory: `knowledge/native-android.md` (toolchain, file
anatomy, first-run traps).
