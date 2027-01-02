# OmniLauncher (Loom) — Phase 2 Research

## 1. Best-in-Class Android Launchers & User Complaints
- **Top Comparables:** Niagara Launcher, Nova Launcher, Smart Launcher 6, Lawnchair 15, Octopi Launcher, Kvaesitso.
  - Sources:
    - [r/Android — What launchers are you guys really happy with these days?](https://www.reddit.com/r/Android/comments/1tllcc9/what_launchers_are_you_guys_really_happy_with/)
    - [r/androidapps — Launcher Question](https://www.reddit.com/r/androidapps/comments/1q27u6v/launcher_question_again/)
    - [r/androidapps — Smart Launcher vs Niagara Launcher](https://www.reddit.com/r/androidapps/comments/1jvb0zs/help_me_choose_between_smartlauncher_and_niagara/)
- **Key User Complaints & Expectations:**
  1. **Paywalls & Bloat:** Users praise launchers that keep core customization, search, and icon packs accessible without clutter or slow performance.
  2. **Gesture Responsiveness & Predictable Back:** Gesture delays or inconsistent back navigation push users back to stock launchers.
  3. **One-Handed Reachability & Contrast:** Users expect bottom-anchored controls (dock, search) and crisp readability across both Light and Dark wallpapers/themes.
  4. **Privacy & Transparency:** Users scrutinize location/app-list permissions; offline-first AI and explicit city selection (already in OmniLauncher) are major trust advantages.

## 2. Current Android Design & Accessibility Guidelines (Material 3 / WCAG 2.2 AA)
- **Touch Targets (`>= 48dp`):** Every interactive control (buttons, chips, rows, icon buttons) must provide at least `48x48dp` touch area with `>= 8dp` spacing.
  - Sources:
    - [Material Design 3 — Touch Targets](https://m3.material.io/foundations/designing/structure)
    - [Android Accessibility Help — Touch Target Size](https://support.google.com/accessibility/android/answer/7101858?hl=en)
    - [Android App Design Guidelines (2026)](https://appmama.app/blog/android-app-design)
- **Edge-to-Edge Enforcement (Android 15 / API 35+):** System bars must dynamically match the active Light or Dark theme (`SystemBarStyle.light` vs `SystemBarStyle.dark`) so status bar and navigation bar icons never disappear against the background.
- **Semantic Color Tokens & Contrast (`>= 4.5:1`):** Avoid raw hardcoded hex colors and `Color.White` on adaptive surfaces; bind backgrounds, text, icons, and dividers to theme tokens so Light and Dark modes both meet WCAG 2.2 AA contrast.
- **UI/UX Pro Max & Accessibility Checklist (`Web-App-Builder-Skills`):** Respect `reducedMotion`, annotate headings (`heading()`) and roles (`Role.Button`), and keep empty/error states actionable.

## 3. Google Play Store Policy Notes
- **`QUERY_ALL_PACKAGES`:** Restricted permission requiring verifiable core launcher functionality and accurate Play Console declaration; must never be used for analytics/ads or data sale.
  - Sources:
    - [Google Play Console Help — QUERY_ALL_PACKAGES Policy](https://support.google.com/googleplay/android-developer/answer/10158779?hl=en)
    - [Android Developers — Package Visibility Filtering](https://developer.android.com/training/package-visibility)
