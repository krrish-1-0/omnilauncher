# OmniLauncher v6 (Redesigned)

A calm, responsive, privacy-respecting native Android launcher built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Hilt**, **Room**, and **DataStore**.

## What Changed in OmniLauncher v6.0.0

- **One Omni Design System (`OmniTokens.kt`, `OmniTheme.kt`, `OmniComponents.kt`)**: Consolidated the launcher onto a single token and component layer (`LocalOmniTokens`, `ProvideOmniTheme`, `OmniBackdrop`, `omniGlassSurface`, `omniPressScale`, and 48dp accessible controls), and removed the legacy `PremiumGlass.kt` stack.
- **Mode vs. Theme Separation & Adaptive Legibility (`ThemeResolver.kt`, `Contrast.kt`, `WallpaperPaletteExtractor.kt`)**: Separated interface mode (`Dark` / `Light` / `System`) from theme artwork, enforced WCAG 2.1 contrast minimums (`4.5:1` for text, `3.0:1` for UI accents), and added adaptive top/bottom wallpaper readability veils.
- **Authoritative Grid & Pager Policy (`HomeGridPolicy.kt`, `OmniLayoutPolicy.kt`)**: Wired `gridRows`, `gridColumns`, `dockIconCount`, `homePageCount` (1–6), `showFocusPage`, `fontScale` (85%–125%), and `reducedMotionEnabled` through a single policy with Compact/Medium/Expanded breakpoints and unlocked portrait orientation in `AndroidManifest.xml`.
- **Upgraded Home & App Drawer**: Row-aware Home grid with overflow review sheet, 48dp contextual Edit Mode selection bar (replacing 21dp micro buttons), Undo snackbar on item removal, 48dp GlanceableHeader media controls, labeled `OmniPageIndicator`, `focusSearchOnOpen` drawer search control, and honest on-device labels.
- **Static Cached Theme Previews & DataStore Favorites (`ThemeThumbnailCache.kt`)**: Replaced live shaders in `ThemeHubScreen` grid, `QuickThemeStrip`, and `IconPackStudioScreen` with static memory+disk cached thumbnails (`LruCache` + WebP cache), moved theme favorites to DataStore (`favoriteThemeIds`) with one-time legacy SharedPreferences migration, and restricted live preview to the Theme Detail bottom sheet.
- **Registry-Backed Settings Search (`SettingsRegistry.kt`)**: Added an Active Theme hero card, ranked token-prefix search with direct routing, Focus Hub page visibility toggle, live `Aa` text-scale preview, and honest visual quality budget labels (`Battery saver` / `Balanced` / `High motion`).
- **P0 Compile Fix & Expanded Unit Tests**: Fixed the `SmartAppDrawer.kt` `AiSmartAccessStrip` undefined `state` compile bug and expanded the JVM unit test suite (`HomeGridPolicyTest`, `ContrastAndThemeResolverTest`, `SettingsRegistrySearchTest`, plus updated `LauncherSettingsMappingTest` and `BackupRestoreValidationTest`).

## Download & Install (APK)

- **Latest APK (GitHub Releases):** [Download `OmniLauncher.apk` (v7.0.0)](https://github.com/krrish-1-0/omnilauncher/releases/download/v7.0.0/OmniLauncher.apk)
- **All releases:** https://github.com/krrish-1-0/omnilauncher/releases
- Package name: `com.omnilauncher.app` (debug builds use `com.omnilauncher.app.debug` so they can install alongside a release build).
- On first install or in-app update, Android may ask you to allow **Install unknown apps** for OmniLauncher — enable it and tap install.

## Self-Update via GitHub Releases (`version.json`)

OmniLauncher includes a built-in updater (`AppUpdateManager.kt` + `UpdateAvailableDialog` in `MainActivity.kt`):

1. On app launch (`LaunchedEffect` in `MainActivity`), and when tapping **Check for updates** in Settings, the app fetches:
   `https://raw.githubusercontent.com/krrish-1-0/omnilauncher/main/version.json`
2. That URL comes from `OMNI_UPDATE_MANIFEST_URL` in `gradle.properties`, which is baked into `BuildConfig.UPDATE_MANIFEST_URL` at build time.
3. `version.json` format at the repository root:
   ```json
   {
     "latest_version": 7,
     "version_name": "7.0.0",
     "apk_url": "https://github.com/krrish-1-0/omnilauncher/releases/download/v7.0.0/OmniLauncher.apk",
     "changelog": "OmniLauncher v7.0.0: Full glass redesign, stability fixes, and built-in GitHub Releases updater."
   }
   ```
4. If `latest_version` (integer `versionCode`) is **greater** than the installed app's `BuildConfig.VERSION_CODE`, the **Update Available** dialog pops up with the version name and changelog.
5. Tapping update downloads the APK from `apk_url` (HTTPS only, follows redirects, shows progress %) into `cacheDir/updates/`, then opens Android's package installer using `FileProvider` (`${applicationId}.fileprovider`) and `Intent.ACTION_VIEW`.

### Publishing a new update later
1. Bump `versionCode` (e.g. `7` → `8`) and `versionName` (e.g. `"7.0.0"` → `"7.1.0"`) in `app/build.gradle.kts`.
2. Build the APK **locally on the same machine** (`assembleDebug`) so it uses the **same `debug.keystore` signing key** as the installed APK. (APKs built by GitHub CI use a different key and will not install over a local build without uninstalling first.)
3. Upload the new APK to a new GitHub Release (e.g. tag `v7.1.0`) as asset `OmniLauncher.apk`.
4. Update `version.json` in the repo root (`latest_version: 8`, new `version_name`, `apk_url` pointing to the new release asset, and `changelog`) and push to `main`.
5. Installed apps check on next launch and prompt **Update Available**.

## Build & Run Instructions

### Prerequisites
- Android Studio Ladybug (2024.2+) or Hedgehog+ with **JDK 17**
- Android SDK Platform 35 (`compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`)
- Gradle **8.9** (this source archive does not include `./gradlew` wrapper scripts; use Android Studio's Gradle, or a local `gradle` 8.9 binary)

### Commands (Git Bash / Terminal)
```bash
# If gradlew scripts exist (after running `gradle wrapper` once):
./gradlew testDebugUnitTest --stacktrace --no-daemon
./gradlew assembleDebug --no-daemon
./gradlew lintDebug --no-daemon

# Direct local Gradle 8.9 (no wrapper script needed):
# Windows: "C:\path\to\gradle-8.9\bin\gradle.bat" assembleDebug --no-daemon
# macOS/Linux: gradle assembleDebug --no-daemon
# Output APK: app/build/outputs/apk/debug/app-debug.apk
```

### Offline local build (low-memory / offline SDK machines)
Create `local.properties` (git-ignored) pointing to your Android SDK:
```properties
sdk.dir=C:\\Users\\<you>\\AppData\\Local\\Android\\Sdk
```
Then run with Gradle 8.9 offline and in-process Kotlin compilation:
```bash
gradle --offline --no-daemon --max-workers=1 \
  -Dkotlin.compiler.execution.strategy=in-process \
  -Dorg.gradle.jvmargs="-Xmx800m -Xms64m -XX:MaxMetaspaceSize=448m -XX:TieredStopAtLevel=1 -XX:+UseSerialGC" \
  assembleDebug
```
If `--offline` reports a dependency that has never been downloaded before, run the same command once **without** `--offline` to fetch it into the local Gradle cache.
