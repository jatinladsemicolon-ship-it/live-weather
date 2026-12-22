# Launcher Handoff — Master Status & Plan

## Architecture (Confirmed)

| Item | Decision |
|------|----------|
| ViewPager2 layout | Option B: 2 real pages + virtual PAGE_MAIN=-1 |
| Page 0 | `DesktopPageFragment` (home screen, default) |
| Page 1 | `AppFolderFragment` (news + quick toggles + app folders) |
| Swipe-right from Page 0 | Opens `MainFragment` (weather) or resumes onboarding |
| App drawer | `AppDrawerFragment` slides up over both pages (not a pager page) |
| News feed | Option A — exact reference RSS URLs & categories, no changes |
| Ads | Dropped (all ad SDK calls removed) |
| Module | `:launcher` Android library (`com.android.library`) |
| Package | `com.jaydippatel.launcher` |
| App package | `com.jaydippatel.liveweather` |

## Module wiring

- `:app` depends on `:launcher` (added in Phase 7)
- `:launcher` depends on `:common-base` only (no `:app` import — use class name strings for cross-module intents)
- Activity class name strings:
  - `com.jaydippatel.liveweather.presentation.permissions.ObPermissionActivity`
  - `com.jaydippatel.liveweather.presentation.language.LanguageActivity`
  - `com.jaydippatel.liveweather.presentation.permissions.LocationPermissionActivity`
  - `com.jaydippatel.liveweather.presentation.home.MainActivity`

---

## Phase Checklist

### Phase 1 — Models, Constants, Resources ✅ DONE
- [x] AppItem, AppCategoryGroup, HomeScreenGridItem, NewsCategory, NewsItem, PackageDragPayload, SearchHistory
- [x] GridItem sealed class
- [x] LauncherConstants, GamesFolder (placeholder drawables)
- [x] NewsPrefs, AppManager, LauncherWallpaperHelper, NewsFeedProvider
- [x] HomeGridStore
- [x] Lottie JSON: swipe_left.json, swipe_right.json, swipe_up.json
- [x] proguard-rules.pro, consumer-rules.pro

### Phase 2 — Setup Flow, Utilities, Gesture Hints, Adapters Stub ✅ DONE
- [x] SetupPrefs, LauncherHelper, SetupFlowLauncher, SetupStateValidator, SetupFlowIntents
- [x] HomeGestureHintStep, HomeGestureHintsRegistry, HomeGestureHintsController, HomeGestureHintsOverlay
- [x] HomePagerAdapter
- [x] DesktopPageFragment (STUB), AppFolderFragment (STUB)
- [x] strings_launcher.xml, ids_launcher.xml
- [x] bg_hint_dot_active_light.xml, bg_hint_dot_inactive_light.xml
- [x] `:launcher:assemble` → BUILD SUCCESSFUL

### Phase 3 — UI Fragments & Layouts ✅ DONE
- [x] Layouts: activity_launcher.xml, fragment_home_screen.xml, fragment_category_folder.xml,
      fragment_all_apps.xml, overlay_home_gesture_hints.xml
- [x] Item layouts: item_app_icon.xml, item_category_folder.xml, item_home_folder.xml,
      item_news_feed_card.xml, item_news_feed_hero.xml, popup_home_long_press.xml, dialog_home_folder.xml
- [x] Drawables: bg_home_dock, bg_quick_toggle, bg_news_chip, bg_news_chip_selected,
      bg_search_pill, ic_gamepad, ic_home_drawer_caret, ic_home_feature, bg_folder_thumbnail,
      ic_news_bookmark, ic_news_bookmark_filled, ic_google_search, ic_search
- [x] DesktopPageFragment.kt (clock, gestures, long-press menu, HomeGridStore loader; Phase 5 will wire HomeScreenGrid)
- [x] AppFolderFragment.kt (full — 435 lines)
- [x] AppDrawerFragment.kt (full — search filter, swipe-down close, keyboard & package listener)
- [x] MainFragment.kt (SwipeCloseLayout + child fragment factory for `:app` weather tabs)
- [x] SwipeCloseLayout.kt
- [x] LauncherShellHost.kt (activity contract for Phase 6)

### Phase 4 — Adapters ⏳ PENDING
- [ ] IconGridAdapter.kt
- [ ] FolderGridAdapter.kt
- [ ] FeedCardAdapter.kt
- [ ] QuickFindAdapter.kt
- [ ] RecentSearchAdapter.kt
- [ ] LauncherPageTransformer.kt

### Phase 5 — Dialogs & Views ✅ DONE
- [x] AppFolderDialog.kt
- [x] GameAppsDialog.kt (+ dialog_games_folder_fullscreen.xml, dialog_uninstall_app.xml)
- [x] HomeScreenGrid.kt (+ item_home_search_bar.xml)
- [x] HomeScreenGridDrawingArea.kt (+ app_placeholder_square.xml)
- [x] HomeScreenRootLayout.kt
- [x] HomeScreenBandMetrics.kt
- [x] AppIconPopupMenu.kt (+ ic_add.xml)
- [x] FolderPopupMenu.kt
- [x] DeviceIconShape.kt
- [x] SmartSearchHistory.kt
- [x] WallpaperPicker.kt
- [x] Wired `HomeScreenRootLayout` & `HomeScreenGrid` into `fragment_home_screen.xml` and `DesktopPageFragment.kt`

### Phase 6 — Activities & Receivers ✅ DONE
- [x] LauncherHostActivity.kt (merged HomeShellActivity + LauncherHostActivity)
- [x] LauncherActivity.kt (entry point + gesture hint & setup hooks)
- [x] activity_launcher.xml (`mainContainer` added for virtual `MainFragment` overlay)
- [x] PackageChangeReceiver.kt
- [x] ObPermissionActivity modification (added `RoleManager.ROLE_HOME` request & result handling)

### Phase 7 — Final Wiring ✅ DONE
- [x] AndroidManifest.xml (launcher intent-filter, HOME category on `LauncherHostActivity` + `Theme.Launcher`)
- [x] `:app` build.gradle.kts → added `implementation(project(":launcher"))`
- [x] Verified no duplicate HOME intent-filter in `:app` `AndroidManifest.xml`
- [x] Wired `WeatherMainFragment` via `MainFragment.contentFragmentFactory` in `LiveWeatherApp`
- [x] `:app:assembleDebug` → BUILD SUCCESSFUL
- [x] Smoke test: set as default launcher, verify 2-page pager, verify weather swipe & onboarding resume

---

## Key Constants

```kotlin
const val PAGE_HOME = 0          // DesktopPageFragment
const val PAGE_APP_LIBRARY = 1   // AppFolderFragment
const val PAGE_MAIN = -1         // Virtual — swipe-right opens MainFragment
```

## Build Notes
- No `alias(libs.plugins.kotlin.android)` in launcher (classpath conflict)
- No `kotlinOptions {}` block
- Hilt plugin key: `alias(libs.plugins.hilt)` (not `hilt.android`)
- Lottie: `lottie:6.7.1`
