# OmniLauncher v6 — Changelog, Bug Fixes & Remaining Limitations

## v6.0.0 Redesign Summary

### New Files Added
- `app/src/main/java/com/omnilauncher/app/core/layout/HomeGridPolicy.kt` — Authoritative grid columns/rows, dock slots, Home page count (1–6), Focus Hub pager mapping, and row-aware `effectiveGrid` calculation.
- `app/src/main/java/com/omnilauncher/app/core/util/Contrast.kt` — WCAG 2.1 relative luminance, contrast ratio, `onColor`, and `ensureContrast` utilities.
- `app/src/main/java/com/omnilauncher/app/ui/design/OmniLayoutPolicy.kt` — Compact / Medium / Expanded responsive window classes and layout caps.
- `app/src/main/java/com/omnilauncher/app/ui/design/tokens/OmniTokens.kt` — Unified One Omni semantic palette, `fontScale`-aware typography, spacing, radii, and `reducedMotion`-aware motion tokens.
- `app/src/main/java/com/omnilauncher/app/themeengine/WallpaperPaletteExtractor.kt` — IO-dispatched low-resolution wallpaper luminance sampler with LRU cache.
- `app/src/main/java/com/omnilauncher/app/themeengine/ThemeResolver.kt` — Pure resolver separating `darkThemeMode` from theme artwork darkness, computing adaptive readability veils, WCAG accents, and blur/motion budgets.
- `app/src/main/java/com/omnilauncher/app/themeengine/ThemeThumbnailCache.kt` — Bounded `LruCache` + disk WebP thumbnail cache (`Semaphore(3)` concurrency cap) and `rememberThemeThumbnail`.
- `app/src/main/java/com/omnilauncher/app/ui/design/OmniTheme.kt` — `ProvideOmniTheme`, `LocalOmniTokens`, `LocalOmniHazeState`, single-root `OmniBackdrop`, `omniGlassSurface`, and `omniPressScale`.
- `app/src/main/java/com/omnilauncher/app/ui/design/components/OmniComponents.kt` — Accessible 48dp shared controls (`OmniButton`, `OmniIconButton`, `OmniSwitchRow`, `OmniSegmentedControl`, `OmniFilterChip`, `OmniColorSwatch`, `OmniPageIndicator`, `OmniThemePreviewCard`, `OmniHeadingText`, `OmniSectionDivider`).
- `app/src/main/java/com/omnilauncher/app/ui/settings/SettingsRegistry.kt` — Structured 15-entry Settings registry with ranked token-prefix search and policy-backed status summaries.
- `app/src/test/java/com/omnilauncher/app/core/layout/HomeGridPolicyTest.kt`, `themeengine/ContrastAndThemeResolverTest.kt`, `ui/settings/SettingsRegistrySearchTest.kt`.

### Removed Legacy Files
- `app/src/main/java/com/omnilauncher/app/ui/design/PremiumGlass.kt` — Fully replaced by One Omni (`OmniTheme.kt` and `OmniComponents.kt`).

### Key Modified Files & Defects Resolved
- `ui/drawer/SmartAppDrawer.kt` & `CategoryCardsView.kt` — Fixed P0 compile error (`AiSmartAccessStrip` referencing undefined `state`), added `focusSearchOnOpen`, replaced legacy AI-branded drawer labels with honest on-device wording (`Smart Folders`, `Categories`, `SMART ACCESS · ON-DEVICE`), and upgraded controls to 48dp.
- `MainActivity.kt` — Root `ProvideOmniTheme` + single `OmniBackdrop`, `HomeGridPolicy.pagerMapping`, `showFocusPage` toggle support, `drawerFocusSearch` state, startup legacy theme favorites migration, and atomic `updateSettings`.
- `data/prefs/LauncherPreferences.kt`, `HomeRepository.kt`, `ThemeRepository.kt` — Added `favoriteThemeIds`, `showFocusPage`, one-time migration from legacy `"omni_theme_favorites"` SharedPreferences, honest `performanceModeLabel()` (`Battery saver` / `Balanced` / `High motion`), and `HomeGridPolicy` clamping.
- `ui/home/HomeViewModel.kt`, `HomeScreen.kt`, `HomeGridCanvas.kt`, `GlanceableHeader.kt`, `AdaptiveDock.kt`, `HomeLongPressMenuSheet.kt` — Removed duplicate `AnimatedThemeBackground` and `HazeState`, wired `gridRows` with overflow review sheet, replaced 21dp Edit Mode micro-buttons with a 48dp selection bar, added Undo snackbar for removals, and added page-reduction guard.
- `ui/themestore/ThemeHubScreen.kt`, `QuickThemeStrip.kt`, `CustomThemeCreatorScreen.kt`, `ui/customizer/IconPackStudioScreen.kt`, `ui/wallpaper/WallpaperStudioScreen.kt` — Switched list/grid previews to static cached thumbnails, removed banned refresh-rate claims, added delete confirmation for custom themes, and wired DataStore favorites.
- `ui/settings/SettingsScreen.kt`, `DeepCustomizationScreen.kt`, `ui/hub/FocusWidgetHub.kt` — Added Active Theme hero card, registry-backed search, Focus Hub visibility toggle, live `Aa` text-scale preview, custom Focus session duration (1–180 min), and 48dp touch targets.
- `app/src/main/AndroidManifest.xml` & `app/build.gradle.kts` — Removed `android:screenOrientation="portrait"` for landscape/tablet/foldable responsiveness; bumped `versionCode = 6`, `versionName = "6.0.0"`.

## Remaining Platform Limitations & Verification Notes
- **Android Platform Boundaries**: Wi-Fi/Internet, Bluetooth, Display, Battery, and Sound open official Android system panels/settings; Focus Mode dims distracting apps and hides launcher badges without OS-level app blocking; VPN remains explicitly `"Not configured"`.
- **Build & Device QA**: Run `./gradlew testDebugUnitTest assembleDebug lintDebug` and device/emulator checks in an Android SDK 35 + JDK 17 environment to verify live rendering, TalkBack traversal, and adaptive rotation behavior.
