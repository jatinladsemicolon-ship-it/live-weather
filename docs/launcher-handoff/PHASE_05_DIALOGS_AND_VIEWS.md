# Phase 5 — Dialogs & Custom Views

## Scope
Port all dialog fragments and custom views used by the launcher.

---

## Dialogs

### AppFolderDialog
**Reference:** `dialogs/AppFolderDialog.kt`
**Target:** `dialogs/AppFolderDialog.kt`

- `BottomSheetDialogFragment` showing apps in a folder
- Receives `AppCategoryGroup` via args bundle
- Shows `IconGridAdapter` inside the bottom sheet
- Tap app → launch; long-press → `AppIconPopupMenu`
- Swipe-down dismisses

### GameAppsDialog
**Reference:** `dialogs/GameAppsDialog.kt`
**Target:** `dialogs/GameAppsDialog.kt`

- `BottomSheetDialogFragment` showing games folder
- Loads items from `GamesFolder.getGames()` (placeholder web links)
- Tap → `CustomTabLinkOpen.openTab(url)`
- Layout: `dialog_games_folder_fullscreen.xml` (copy from reference, drop any ads)

---

## Custom Views

### HomeScreenGrid
**Reference:** `views/HomeScreenGrid.kt` (700+ lines)
**Target:** `views/HomeScreenGrid.kt`

The core drag-and-drop icon grid. Key responsibilities:
- Displays a configurable-column grid of `HomeScreenGridItem` slots
- Accepts drag events (`DragEvent`) to rearrange icons
- Creates folders by dragging one icon onto another
- Communicates changes back to `DesktopPageFragment` via listener interface
- Persists layout to `HomeGridStore`

### HomeScreenGridDrawingArea
**Reference:** `views/HomeScreenGridDrawingArea.kt`
**Target:** `views/HomeScreenGridDrawingArea.kt`

Canvas overlay drawn on top of `HomeScreenGrid` during drag operations.
Draws the drag shadow / drop target highlight.

### HomeScreenRootLayout
**Reference:** `views/HomeScreenRootLayout.kt`
**Target:** `views/HomeScreenRootLayout.kt`

Root `CoordinatorLayout`-like layout for the desktop page.
Intercepts swipe-up gesture to open the app drawer, passes other touches to children.

### HomeScreenBandMetrics
**Reference:** `views/HomeScreenBandMetrics.kt`
**Target:** `views/HomeScreenBandMetrics.kt`

Data class / helper that calculates row heights, column widths, and icon sizes
based on screen dimensions and user preferences. Injected into `HomeScreenGrid`.

---

## Utility Classes (ported in this phase)

### AppIconPopupMenu
**Reference:** `util/AppIconPopupMenu.kt`
**Target:** `util/AppIconPopupMenu.kt`

Shows a popup with options: Open, Info, Uninstall. Uses `popup_app_icon_menu.xml`.

### FolderPopupMenu
**Reference:** `util/FolderPopupMenu.kt`
**Target:** `util/FolderPopupMenu.kt`

Shows a popup for a folder: Rename, Remove. Uses `popup_folder_menu.xml`.

### DeviceIconShape
**Reference:** `util/DeviceIconShape.kt`
**Target:** `util/DeviceIconShape.kt`

Reads the device's adaptive icon shape path and applies it when rendering icons
so they match the system launcher style.

### SmartSearchHistory
**Reference:** somewhere in util or store
**Target:** `util/SmartSearchHistory.kt`

Manages a capped list of recent search terms (DataStore-backed).
Exposes `addSearch(term)`, `getHistory(): List<SearchHistory>`, `removeSearch(term)`.

### WallpaperPicker
**Reference:** `util/WallpaperPicker.kt`
**Target:** `util/WallpaperPicker.kt`

Helper to launch the system wallpaper picker intent and apply a wallpaper via
`WallpaperManager`. Wraps the `:launcher`'s `LauncherWallpaperHelper`.

---

## Completion Criteria
- All dialogs and views compile
- `HomeScreenGrid` drag-and-drop compiles (behavior tested in Phase 7 smoke test)
- Phase 5 checkbox updated in `00_MASTER_STATUS_AND_PLAN.md`
