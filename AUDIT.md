# OmniLauncher (Loom) — Phase 1 Audit

## 1. Framework, Platforms & Build Configuration
- **App Name / Branding:** OmniLauncher (UI brand: Loom Launcher)
- **Package ID:** `com.omnilauncher.app` (preserved — never changed)
- **Platform:** Native Android (`compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`)
- **Stack:** Kotlin, Jetpack Compose + Material 3, Hilt DI, Room (`AppDatabase`), DataStore Preferences (`LauncherPreferences`), Coil, Haze blur, WorkManager (`UpdateCheckWorker`), AndroidX Biometric (`BiometricAuthManager`), Lottie.
- **Git & Release Pipeline:** `https://github.com/krrish-1-0/omnilauncher.git` (latest release `v7.1.13`, `versionCode = 21`). `.github/workflows/android-apk.yml` automatically increments `version.json`, runs unit tests, builds a persistently signed APK, verifies SHA-256 + cert + package, publishes GitHub Release, and commits `version.json` with `[skip ci]`.

## 2. Complete Inventory (Zero Feature Loss Contract)
### Screens & Navigation Routes (`MainActivity.kt`)
1. `launcher` — Multi-page `HorizontalPager` (Focus Hub page + Home Grid Canvas pages + `AdaptiveDock` + `OmniPageIndicator` + `GestureDetectorLayer` + `EdgeRadialWheel` + `SmartAppDrawer` overlay + `AppTourOverlay` + `UpdateAvailableDialog`)
2. `settings` — `SettingsScreen` (collapsible registry search, Feature Guide, Appearance, Experience, Privacy & Focus, System, Check for Updates)
3. `theme_hub` — `ThemeHubScreen`
4. `custom_theme_creator` — `CustomThemeCreatorScreen`
5. `icon_studio` — `IconPackStudioScreen`
6. `deep_customization` — `DeepCustomizationScreen`
7. `quick_controls` — `QuickControlDeckScreen`
8. `wellbeing` — `DigitalWellbeingScreen`
9. `wallpaper_studio` — `WallpaperStudioScreen`
10. `gesture_studio` — `GestureStudioScreen`
11. `hidden_space` — `HiddenSpaceScreen` (biometric-gated hidden apps)
12. `backup` — `BackupScreen` (local JSON backup/restore via `BackupRestoreManager`)
13. `feature_guide` — `FeatureGuideScreen`

### Core Features & Engines
- Home grid canvas, system category home canvas, cover/large folders (`FolderOverlay`, `CoverFolderTile`, `LargeFolderCard`), app widget host (`LauncherAppWidgetHost`, `WidgetManagerHelper`), adaptive dock (`AdaptiveDock`, `DockAppPickerSheet`), smart app drawer (`SmartAppDrawer`, `AZScrubber`, `CategoryCardsView`, `NoScrollCategoryDrawerView`, `UniversalSearchBar`), offline AI classifiers/predictors (`OfflineAppClassifierAI`, `OfflineHabitPredictorAI`), Focus Hub (`FocusWidgetHub` with timer, quick tasks, calendar glance, Open-Meteo weather, flashlight toggle), built-in & third-party icon packs (`BuiltInIconPackEngine`, `IconPackParser`), theme engine (`ThemeResolver`, `TonalColorSystem`, `AnimatedThemeBackground`, `ParticleCanvas`), self-updater (`AppUpdateManager`, `UpdateCheckWorker`, `UpdateInstallReceiver`).

### Permissions (`AndroidManifest.xml`)
- `QUERY_ALL_PACKAGES` (core launcher app discovery), `INTERNET`, `ACCESS_NETWORK_STATE`, `REQUEST_INSTALL_PACKAGES`, `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, `REQUEST_DELETE_PACKAGES`, `SET_WALLPAPER`, `SET_WALLPAPER_HINTS`, `READ_CALENDAR`, `READ_CONTACTS`, `USE_BIOMETRIC`, `POST_NOTIFICATIONS`, `BIND_APPWIDGET` / `BIND_ACCESSIBILITY_SERVICE` (`LockAccessibilityService`) / `BIND_NOTIFICATION_LISTENER_SERVICE` (`OmniNotificationListener`). No new permissions will be added.

### Saved Data
- Room DB (`AppDatabase`: `HomeItemEntity`, `FolderEntity`, `FolderAppCrossRef`, `AppOverrideEntity`, `FocusSessionEntity`, `QuickTaskEntity`).
- DataStore (`LauncherPreferences` / `LauncherSettings`).
- Cached APK updates in `filesDir/updates/loom-v<versionCode>.apk`.

### Payments / Ads / Tracking
- None.

## 3. Defects, Accessibility & UX Findings
1. **Static Edge-to-Edge System Bar Contrast (`MainActivity.kt`):** `enableEdgeToEdge(SystemBarStyle.auto(...))` is called once in `onCreate` and never reacts when the user switches `settings.darkThemeMode` between Light and Dark independently of the OS theme, causing light status/nav icons to become unreadable on Light mode surfaces.
2. **Broken Light Mode Contrast on Core Surfaces (`SettingsScreen.kt`, `SmartAppDrawer.kt`, `HiddenSpaceScreen.kt`, `FocusWidgetHub.kt`, `AdaptiveDock.kt`):**
   - `SettingsScreen.kt` hardcodes a dark mineral gradient (`Color(0xFF1A2529)`, `Color(0xFF121C20)`) and `Color.White` text/icons/dividers in `GlassSettingsSection`, `GlassSettingsRow`, and `GlassSettingsDivider`, ignoring `LocalOmniTokens.current.colors.isDark` and semantic color tokens (`textPrimary`, `textSecondary`, `divider`, `canvas`).
   - `SmartAppDrawer.kt` hardcodes dark slate gradient (`Color(0xFF141E22)` / `Color(0xFF10181C)`), reducing Light mode consistency and contrast.
   - `HiddenSpaceScreen.kt` hardcodes dark gradient (`Color(0xFF141E22)`) and `Color.White` text/icons regardless of Light/Dark mode.
   - `AdaptiveDock.kt` Edit Dock banner hardcodes `Color.White` text on glass surface.
3. **Touch Targets Below 48dp Minimum (`HiddenSpaceScreen.kt`, `SmartAppDrawer.kt`, `FocusWidgetHub.kt`, `AdaptiveDock.kt`):**
   - `HiddenSpaceScreen.kt`: Back `IconButton` uses `Modifier.size(40.dp)` (`< 48dp`), and header rows lack `heightIn(min = 48.dp)` and `Role.Button`.
   - `SmartAppDrawer.kt`: Several category/filter chips and action controls fall below `48dp` minimum height.
4. **Missing Screen Reader Semantics (`SettingsScreen.kt`, `HiddenSpaceScreen.kt`, `SmartAppDrawer.kt`):**
   - Screen titles and section headers (`Settings`, `START HERE`, `APPEARANCE`, `EXPERIENCE`, `PRIVACY & FOCUS`, `SYSTEM`, `Hidden Space`) lack `semantics { heading() }`.
   - `GlassSettingsRow` lacks explicit `Role.Button` semantics.
5. **Emulator / Live Device QA Gap:** No Android emulator or ADB-connected device is installed on this host, so runtime screenshots, cold-start timing, and live TalkBack verification must be recorded honestly as untested.
