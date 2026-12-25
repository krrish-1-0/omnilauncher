# OmniLauncher v6 — Feature Status Matrix

Status categories: **Working**, **Requires Permission**, **Android Settings Panel**, **Not Supported**, or **Not Configured**.

| Feature | Status | Honest Behavior & Notes |
|---|---|---|
| One Omni theme & mode separation | Working | `Dark` / `Light` / `System` controls chrome independently from theme artwork; WCAG contrast checks & adaptive wallpaper veils. |
| Home grid, rows, pages (1–6), dock, folders, edit mode | Working | `HomeGridPolicy`-backed row-aware grid with overflow review sheet, 48dp edit bar, page-reduction guard, and Undo snackbar. |
| Responsive layout & orientation | Working | Compact / Medium / Expanded window classes (`OmniLayoutPolicy`); portrait orientation lock removed. |
| Focus Hub page toggle | Working | Optional Focus Hub page on the left of Home (`showFocusPage`), toggleable in Settings & Home & Layout. |
| Theme Hub & Quick Theme Strip | Working | Static memory+disk cached thumbnails (`ThemeThumbnailCache`); single live preview inside detail sheet; DataStore-backed favorites with legacy migration. |
| Visual Quality & Motion Budget | Working | `Battery saver`, `Balanced`, and `High motion` budgets + `Reduced Motion` toggle (no refresh-rate promises). |
| Universal search (apps, shortcuts, math/units, web) | Working | Debounced `flatMapLatest` search, `focusSearchOnOpen` routing, and thread-safe `MathEvaluator`. |
| Universal search — Contacts | Requires Permission | Requires `READ_CONTACTS`; emits inline explanation when denied without blocking app search. |
| Smart Folders & Categories | Working | Deterministic on-device keyword/lexicon scoring (labeled honestly as Smart Folders / Categories). |
| Next-app suggestions | Working | Local launch-history heuristic owned by ViewModel; displays only suggestions backed by real history. |
| Focus session timer (presets + custom 1–180m) & daily total | Working | Persisted Room `FocusSessionEntity` using wall-clock timestamps; starts at 0 min ("No completed sessions yet"). |
| Quick tasks | Working | Persisted Room `QuickTaskEntity` with add, toggle, delete, and Undo snackbar. |
| Flashlight | Working | Unified `DeviceControlManager` with `TorchCallback` & `FLASH_INFO_AVAILABLE`; reports Unsupported/Busy/Error cleanly. |
| Media, Ring & Alarm volume sliders | Working | Live `AudioManager` sliders committed on release and refreshed on `ON_RESUME`. |
| Internet / Wi-Fi | Android Settings Panel | Opens Android connectivity panel (`Settings.Panel.ACTION_INTERNET_CONNECTIVITY` on API 29+). |
| Bluetooth | Android Settings Panel | Opens Android Bluetooth device settings (`Settings.ACTION_BLUETOOTH_SETTINGS`). |
| Display, Battery & Sound settings | Android Settings Panel | Opens the corresponding Android system settings screens. |
| Battery, RAM & Storage telemetry | Working | Read-only estimates (`BatteryManager`, `ActivityManager`, `StatFs`) with `"Unavailable"` fallbacks. |
| Focus Mode | Working | Dims distracting apps and hides launcher unread badges; does not block app launches. |
| Digital Wellbeing screen time | Requires Permission | Requires Android Usage Access (`PACKAGE_USAGE_STATS`). |
| Weather glanceable | Not Configured (until city set) | Uses Open-Meteo only after user selects a city via built-in geocoding picker. |
| Calendar glanceable | Requires Permission | Requires `READ_CALENDAR`; shows contextual `OmniPermissionCard` when denied. |
| Notification badges & media controls | Requires Permission | Requires Android Notification Listener access (`OmniNotificationListener`). |
| Double-tap screen lock | Requires Permission | Requires `LockAccessibilityService` (Android 9+). |
| Hidden Space & App Lock | Working | Mandatory biometric auth, `FLAG_SECURE`, auto-relock on pause/stop & inactivity timeout. |
| Backup & Restore (v1–v2 schema) | Working | ZIP-slip/bomb & PNG checks, pre-restore inspection, atomic commit/rollback, preserves v5 backups and v6 fields (`favoriteThemeIds`, `showFocusPage`). |
| VPN Tunnel | Not Configured | Explicitly marked `"Not configured"` in Settings; no bundled VPN service. |
