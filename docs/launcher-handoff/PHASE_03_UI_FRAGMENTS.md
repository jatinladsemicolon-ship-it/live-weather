# Phase 3 — UI Fragments & Layouts

## Scope
Port all fragments, layouts, and drawables needed for the 2-page launcher UI.

---

## 3A — Layouts to Copy/Adapt

| Reference layout | Launcher target | Notes |
|-----------------|----------------|-------|
| `activity_launcher.xml` | `activity_launcher.xml` | Root for LauncherHostActivity |
| `fragment_home_screen.xml` | `fragment_home_screen.xml` | DesktopPageFragment root |
| `fragment_category_folder.xml` | `fragment_category_folder.xml` | AppFolderFragment root |
| `fragment_all_apps.xml` | `fragment_all_apps.xml` | AppDrawerFragment root |
| `overlay_home_gesture_hints.xml` | `overlay_home_gesture_hints.xml` | Lottie overlay |
| `item_app_icon.xml` | `item_app_icon.xml` | Icon grid item |
| `item_category_folder.xml` | `item_category_folder.xml` | App folder card |
| `item_home_folder.xml` | `item_home_folder.xml` | Dock/grid folder item |
| `item_news_feed_card.xml` | `item_news_feed_card.xml` | News card in AppFolder |
| `item_news_feed_hero.xml` | `item_news_feed_hero.xml` | Hero news item |
| `popup_home_long_press.xml` | `popup_home_long_press.xml` | Long-press context menu |
| `dialog_home_folder.xml` | `dialog_home_folder.xml` | Folder name/edit dialog |

**Changes when copying layouts:**
- Remove all `admob_`, `ad_`, `bannerContainer` views — ads dropped
- Replace reference package drawable refs with `com.jaydippatel.launcher` equivalents
- Keep all view IDs identical to reference (binding code depends on them)

---

## 3B — Drawables to Create

| Name | Type | Description |
|------|------|-------------|
| `bg_home_dock.xml` | shape drawable | Rounded pill, translucent white/dark |
| `bg_quick_toggle.xml` | shape drawable | Rounded rect, state-aware tint |
| `bg_news_chip.xml` | shape drawable | Rounded pill, unselected state |
| `bg_news_chip_selected.xml` | shape drawable | Rounded pill, selected/accent |
| `bg_search_pill.xml` | shape drawable | Elongated pill, translucent |
| `ic_gamepad.xml` | vector | Game controller icon |
| `ic_home_drawer_caret.xml` | vector | Up-caret for app drawer handle |
| `ic_home_feature.xml` | vector | Star/feature icon for dock |
| `bg_folder_thumbnail.xml` | shape | 2×2 mini icon grid background |
| `ic_news_bookmark.xml` | vector | Outline bookmark |
| `ic_news_bookmark_filled.xml` | vector | Filled bookmark |
| `ic_google_search.xml` | vector | Google "G" or search icon |
| `ic_search.xml` | vector | Magnifying glass |
| `popup_app_icon_menu.xml` | layout | App long-press popup menu |
| `popup_folder_menu.xml` | layout | Folder long-press popup menu |

---

## 3C — Kotlin Files

### DesktopPageFragment.kt
**Reference:** `ui/DesktopPageFragment.kt` (724 lines)
**Target:** `ui/desktop/DesktopPageFragment.kt`

Key responsibilities:
- Inflate `fragment_home_screen.xml`
- Clock widget with auto-tick (Handler + BroadcastReceiver)
- App icon grid via `HomeScreenGrid` custom view
- Dock strip (bottom 5 icons)
- Search bar → opens `AppDrawerFragment`
- Swipe-up gesture → open drawer
- Long-press empty → `PopupWindow` with wallpaper/settings
- Drag-and-drop icon rearrange
- `PackageChangeReceiver` subscription for app installs/removals
- Double-tap empty → lock screen (DevicePolicyManager)

**Drops (not in Live Weather):**
- `LockDeviceAdminReceiver` — not setting up device admin
- `LauncherOptionsActivity` → route to Live Weather settings
- `ContactsContract` / `TelecomManager` calls — not a phone app
- All ad SDK calls

**Renames:**
- `HomeShellActivity` → `LauncherHostActivity` (new name in launcher module)

---

### AppFolderFragment.kt
**Reference:** `ui/AppFolderFragment.kt` (500+ lines)
**Target:** `ui/appfolder/AppFolderFragment.kt`

Key responsibilities:
- Quick toggles: WiFi, Bluetooth, Flashlight
- Dynamic folder grid (`FolderGridAdapter`) from `AppManager`
- News feed (`FeedCardAdapter`) with category chips
- Games folder (web link placeholders via `GamesFolder.kt`)
- `PackageChangeReceiver` subscription

**Drops:**
- All ad SDK calls (`AdsApp`, `AppLibraryNative`, `FirebaseRemoteConfigManager`)
- `InternetConnectionCheck` ad guard

**Keeps:**
- `CustomTabLinkOpen` for game URLs (use Chrome Custom Tab)
- Bluetooth / WiFi / Flashlight toggle logic (keep verbatim)
- All `NewsFeedProvider` RSS logic

---

### AppDrawerFragment.kt
**Reference:** `ui/AppDrawerFragment.kt`
**Target:** `ui/drawer/AppDrawerFragment.kt`

Key responsibilities:
- Full-app grid (`IconGridAdapter`)
- Search/filter EditText
- `SmartSearchHistory` for recent searches
- Swipe-down to close
- `PackageChangeReceiver` subscription

**Drops:** all ad calls

---

### MainFragment.kt
**Reference:** `ui/MainFragment.kt` (or existing `:app` MainActivity)
**Target:** `ui/main/MainFragment.kt`

The Live Weather *app* MainActivity has 4 tabs:
- Home (current weather)
- Hourly
- Daily
- Radar

MainFragment wraps those same 4 tabs inside a Fragment with its own `BottomNavigationView`, so `LauncherHostActivity` can embed it without launching a separate Activity. It hosts `ChildFragmentManager` with the same tab fragments the app already has.

**Strategy:** Duplicate the existing MainActivity layout logic inside a Fragment. Keep identical navigation IDs so deep-links continue to work.

---

### SwipeCloseLayout.kt
**Reference:** `ui/SwipeCloseLayout.kt`
**Target:** `ui/SwipeCloseLayout.kt`

Custom `FrameLayout` that detects downward swipe and calls `onSwipeDown()` callback. Used by `AppDrawerFragment` to close on swipe-down.

---

## Completion Criteria
- `./gradlew :launcher:assemble` passes with no errors
- All fragments inflate their real layouts (no `View(context)` stub)
- Phase 3 checkbox updated in `00_MASTER_STATUS_AND_PLAN.md`
