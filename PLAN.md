# OmniLauncher (Loom) — Phase 3 Redesign Plan

Ranked by highest user benefit while preserving 100% of existing features, Room schemas, DataStore keys, permissions, and CI auto-update workflow.

## Priority 1 — Dynamic Edge-to-Edge System Bar Contrast (`MainActivity.kt`)
- **Problem:** `enableEdgeToEdge()` is static in `onCreate` and ignores user Light/Dark theme overrides.
- **Fix:** Add a `SideEffect` inside `ProvideOmniTheme` keyed on `tokens.colors.isDark` that calls `enableEdgeToEdge` with `SystemBarStyle.dark(Color.TRANSPARENT)` when dark and `SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)` when light.

## Priority 2 — Full Light & Dark Mode Tokenization (`SettingsScreen.kt`, `HiddenSpaceScreen.kt`, `SmartAppDrawer.kt`, `AdaptiveDock.kt`)
- **Problem:** Core launcher screens hardcode dark mineral scrims (`Color(0xFF141E22)`, `Color(0xFF1A2529)`, `Color(0xFF121C20)`) and `Color.White` text/icons/dividers even in Light mode.
- **Fix:**
  - `SettingsScreen.kt`: Derive background gradient scrim from `tokens.colors.isDark` (light frosted veil using `tokens.colors.canvas` in Light mode, mineral slate in Dark mode), and bind all title, subtitle, section header, row icon, row title, badge, chevron, and divider colors to `tokens.colors.textPrimary`, `tokens.colors.textSecondary`, `tokens.colors.textTertiary`, and `tokens.colors.divider`.
  - `HiddenSpaceScreen.kt`: Replace hardcoded dark gradient and `Color.White` header/icon tints with `tokens.colors` semantic tokens (`canvas`, `textPrimary`, `textSecondary`).
  - `SmartAppDrawer.kt`: Adapt drawer backdrop gradient to `tokens.colors.isDark` (`tokens.colors.canvas` in Light mode vs dark slate in Dark mode).
  - `AdaptiveDock.kt`: Bind Edit Dock banner text color to `tokens.colors.textPrimary` instead of hardcoded `Color.White`.

## Priority 3 — Accessibility, 48dp+ Touch Targets & TalkBack Semantics
- **`HiddenSpaceScreen.kt`:** Upgrade back button from `40.dp` to `48.dp` minimum (`Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)`), add `semantics { heading() }` to screen title, and add `Role.Button` to interactive header/lock actions.
- **`SettingsScreen.kt`:** Add `semantics { heading() }` to the `"Settings"` title and all `GlassSettingsSection` headers (`START HERE`, `APPEARANCE`, `EXPERIENCE`, `PRIVACY & FOCUS`, `SYSTEM`), and add `role = Role.Button` to `GlassSettingsRow`.
- **`SmartAppDrawer.kt`:** Ensure drawer header controls and mode/category pills meet `heightIn(min = 48.dp)` where appropriate without breaking compact grid density.

## Priority 4 — Auto-Update & Release Integrity
- **Preservation:** Keep `AppUpdateManager.kt`, `UpdateCheckWorker.kt`, `UpdateAvailableDialog.kt`, and `.github/workflows/android-apk.yml` intact. Do **not** manually edit `version.json` before pushing to `main` so GitHub Actions automatically bumps `21 -> 22` (`7.1.13 -> 7.1.14`), signs the release APK, verifies SHA-256 + cert, and publishes the GitHub Release.
