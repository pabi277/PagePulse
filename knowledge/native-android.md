# Native Android from scratch — the toolchain, the anatomy, the traps

> The **process** lives in `PLAN.md` (phase chats, gates); this file is
> the *material* knowledge: what a native app is made of, which current
> versions the starter pins, and where first runs usually break. Every
> version and link verified **2026-12-08** against Google's canonical
> sample `android/nowinandroid` (Apache-2.0, pushed same day).

## 1. The stack (and why each layer exists)

| Layer | Choice | Why |
|---|---|---|
| Language | **Kotlin 2.3.0** | The Android default; coroutine-safe, first-party |
| UI | **Jetpack Compose** (BOM 2025.09.01, Material 3) | Declarative screens; previews; dynamic color free |
| Build | **Gradle 9.7.1** (wrapper, SHA-pinned) + **AGP 9.3.2** | Reproducible builds; wrapper jar travels with the repo |
| Module | single `:app` until a real split is evidenced | Law 3: don't create structure you don't need |
| Runtime | minSdk 24 / compileSdk 37 / Java 11 + desugaring | Covers virtually all devices, modern APIs, no legacy baggage |
| Tests | JUnit on JVM; the real gate is CI + your phone | Don't buy a test framework before a feature needs it |

The **one-file upgrade ritual**: edit `gradle/libs.versions.toml` → CI
green → record the change in `docs/DECISIONS.md`. Never mix an upgrade
with a feature in the same phase (reversible steps, law 7).

## 2. Anatomy of a from-scratch app (every file the starter ships)

```
settings.gradle.kts      → which modules exist, where artifacts come from
build.gradle.kts         → plugin versions (apply false)
gradle/libs.versions.toml→ ALL versions — the upgrade file
gradle.properties        → JVM memory, caching, AndroidX flags
gradlew + wrapper/       → the pinned Gradle launcher (binary is fine in git)
app/build.gradle.kts     → namespace, SDK levels, build types, dependencies
app/src/main/AndroidManifest.xml → activity graph, icon, theme, permissions
app/src/main/kotlin/…    → MainActivity (entry) + ui/theme (tokens)
app/src/main/res/        → strings, theme XML, launcher icons (adaptive+v24)
```

Growth rule: a new screen = new `@Composable` + (if state deserves it)
its own file under `ui/` — no architecture ceremony until the plan's
phase record shows the need.

## 3. First-run traps (fix in this order when the build breaks)

1. **JDK mismatch** — AGP 9 wants JDK 17+; point `org.gradle.java.home`
   or Studio's Gradle JDK at 17/21, not 8.
2. **SDK components** — `compileSdk 37` needs that platform installed
   (`sdkmanager "platforms;android-37"`); CI images lag — set it up in
   the workflow before blaming code.
3. **Wrapper vs local Gradle** — always `./gradlew`, never `gradle`; the
   SHA in `gradle-wrapper.properties` is the integrity check.
4. **Dependency resolution** — `google()` and `mavenCentral()` are
   declared once in settings (`FAIL_ON_PROJECT_REPOS`); adding a repo in
   a module build file fails by design — record new sources in
   `docs/DECISIONS.md` instead.
5. **Kotlin/Compose mismatch** — the compose compiler plugin version must
   equal the Kotlin version (both `2.3.0` in the catalog — keep them
   twin-pinned).
6. **R8 shrinking surprises** — release-only crashes usually mean a
   library needs a keep rule; fix in `proguard-rules.pro` with a comment
   saying why.

## 4. Where the real "from scratch" work happens

The starter gives you a green hello screen; **your plan writes the
app**: phase 1 onwards, one feature per chat, each ending with an APK
(`PLAN.md` §5). Research before build stays law 2 — check
`knowledge/open-source-references.md` for a library that already does
the job before writing 500 lines.

## 5. Verification sources

Versions read from `android/nowinandroid` (`gradle/libs.versions.toml`,
`gradle-wrapper.properties`, `KotlinAndroid.kt`) on **2026-12-08**:
Gradle 9.7.1 (SHA-256 `acd53f1e…`), AGP 9.3.2, Kotlin 2.3.0, Compose
BOM 2025.09.01, compileSdk 37, minSdk 24, Java 11. The starter itself
was **not compiled in the AppFlow sandbox** (no SDK/Maven there) — your
first CI run is the compile test; re-verify the pins quarterly with the
other dated claims.
