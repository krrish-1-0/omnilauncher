# OmniLauncher v6 — Screen Map & Navigation Diagram

## Top-Level Information Architecture

1. **Home (`launcher` pager pages `firstHomePagerIndex..N`)** — Full-screen launcher desktop rendered inside a single root `OmniBackdrop`: glanceable header with 48dp media controls, row-aware app grid with overflow review sheet, folders, labeled `OmniPageIndicator`, responsive `AdaptiveDock`, and 48dp contextual Edit Mode.
2. **Focus (`launcher` pager page `0`, optional via `showFocusPage`)** — Persisted focus session timer (15m / 25m / 45m / Custom 1–180m), today's real summary, quick actions, weather with explicit city picker, contextual permission cards, quick tasks with Undo, and Android widget stack.
3. **Apps (`SmartAppDrawer` overlay)** — Universal search (`focusSearchOnOpen = true` from search/swipe-down, `false` from swipe-up/dock) + Smart Folders, Categories, Grid, List, and Paged views.
4. **Studio (`theme_hub`, `theme_creator`, `wallpaper_studio`, `icon_studio`)** — Static cached theme thumbnails with single live preview in detail sheet, custom theme creator, wallpaper studio, and icon pack studio.
5. **Settings (`settings` + dedicated sub-pages)** — Active Theme hero card and `SettingsRegistry`-backed search routing directly to Home & Layout (`deep_customization`), Gestures (`gesture_studio`), Quick Controls (`quick_controls`), Digital Wellbeing (`wellbeing`), Hidden Space (`hidden_space`), and Backup & Restore (`backup`).

## Navigation Graph

```mermaid
flowchart TD
    Home["Home Desktop (OmniBackdrop + HomeGridPolicy)"] -->|"Swipe Right / Focus Chip (when enabled)"| Focus["Focus Hub (pager index 0)"]
    Home -->|"Swipe Up / Dock Apps"| Drawer["Apps Drawer (browse mode)"]
    Home -->|"Search Capsule / Swipe Down"| DrawerSearch["Apps Drawer (search focused)"]
    Home -->|"Quick Controls Gesture"| Controls["Quick Control Deck"]
    Home -->|"Pinch In"| Hidden["Hidden Space (Biometric Gate)"]
    Home -->|"Long Press / Settings"| Settings["Settings (Hero + SettingsRegistry Search)"]

    Drawer -->|"Hidden Space"| Hidden
    Drawer -->|"Theme Hub"| ThemeHub["Theme Hub (Cached Thumbnails + Live Detail Sheet)"]
    Drawer -->|"Settings"| Settings

    Focus -->|"Themes"| ThemeHub
    Focus -->|"Settings"| Settings

    Settings -->|"Home & Layout"| DeepCust["Home & Layout (HomeGridPolicy + Aa Preview)"]
    Settings -->|"Theme Hub"| ThemeHub
    Settings -->|"Custom Theme"| ThemeCreator["Custom Theme Creator"]
    Settings -->|"Wallpaper Studio"| Wallpaper["Wallpaper Studio"]
    Settings -->|"Icon Pack Studio"| IconStudio["Icon Pack Studio"]
    Settings -->|"Gestures"| Gestures["Gestures & Edge Wheel"]
    Settings -->|"Quick Controls"| Controls
    Settings -->|"Wellbeing"| Wellbeing["Digital Wellbeing & Focus"]
    Settings -->|"Hidden Space"| Hidden
    Settings -->|"Backup & Restore"| Backup["Backup & Restore"]
```
