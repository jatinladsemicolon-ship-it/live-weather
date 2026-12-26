# FEATURE SPECIFICATION: RECENT APPS MODULE

This document is the source of truth for the launcher Recents feature. It describes the full product behavior and the clean-architecture split. **Current implementation scope is `core/`, `domain/`, `data/`, and `di/`.** Presentation is specified here and will be added in a later pass. Presentation files must not be changed until that pass is approved.

---

## 1. Feature Overview

Recents is a self-contained launcher feature. While this app is the default launcher, the Recents key or Recents gesture opens a custom overview of recently opened apps. The user can jump back into an app, open All Apps, return Home, or clear launcher recent history.

The reference behavior comes from `556 - Message`:

* Recents overview titled **Recents**, subtitle **Jump back into what you opened last**.
* Horizontal list of recently opened apps. Tap launches the app.
* **All Apps** returns to the launcher and opens the drawer.
* **Home Screen** returns to the launcher home page.
* **Clear Recent Apps** confirms, then clears launcher history only. It does not close system tasks.
* Empty state when there is no history.
* All Apps drawer shows a recently-used strip while browsing with an empty search.
* History comes from **both** launcher opens and `UsageStatsManager` when usage access is granted.

Ads from the reference app are out of scope.

Dialer call-log Recents in `contactModule` is a different feature and stays unchanged.

### Locked product decisions

* Use both launcher history and usage stats.
* Clear writes `clearedAt` and ignores usage events at or before that time.
* Drawer recents follow the reference: visible while browsing All Apps.
* Ads are out of scope.

### Current status

| Layer | Status |
|---|---|
| `core/` | Implemented |
| `domain/` | Implemented |
| `data/` | Implemented |
| `di/` | Implemented |
| Launch recording + uninstall cleanup | Implemented |
| `presentation/` | Implemented |
| Domain unit tests | Implemented |

---

## 2. Directory and package structure

```
com.jaydippatel.liveweather.recentAppsModule
├── FEATURE_SPEC.md
├── core/
│   ├── RecentAppsResult.kt
│   ├── RecentAppsConstants.kt
│   ├── RecentAppsDispatcherProvider.kt
│   └── RecentAppsTimeProvider.kt
├── domain/                                  # Pure Kotlin. No android.* imports.
│   ├── model/RecentAppsModels.kt
│   ├── repository/RecentAppsRepository.kt
│   ├── validation/RecentAppsMerger.kt
│   └── usecase/RecentAppsUseCases.kt
├── data/
│   ├── local/RecentAppsHistoryDataSource.kt
│   ├── local/RecentAppsLegacyHistoryDataSource.kt
│   ├── system/RecentAppsPackageCatalog.kt
│   ├── system/RecentAppsUsageStatsDataSource.kt
│   ├── RecentAppsLaunchRecorder.kt
│   └── repository/RecentAppsRepositoryImpl.kt
├── di/
│   ├── RecentAppsModule.kt
│   └── RecentAppsEntryPoint.kt
└── presentation/                            # Reserved
```

Domain unit tests live in `app/src/test/java/com/jaydippatel/liveweather/recentAppsModule/RecentAppsDomainTest.kt`.

---

## 3. Clean architecture rules

```
presentation  ->  domain  <-  data
                 ^
                 core
```

* `core/` holds result types, constants, dispatchers, and the clock. No UI.
* `domain/` holds models, repository contract, merge rules, and use cases. No `android.*` imports.
* `data/` owns SharedPreferences history, legacy migrate, PackageManager checks, and UsageStats.
* `di/` binds repository, dispatchers, clock, and data sources with Hilt.
* `presentation/` will own the Recents activity, ViewModel, UI state, adapters, layouts, and usage-access grant UI.
* Launcher shell files stay integration points only: record launches, remove uninstalled packages, later intercept Recents/Home and host the overview.

---

## 4. Core layer

### 4.1 `RecentAppsResult` / `RecentAppsError`

Suspend operations return `RecentAppsResult<T>`:

* `Success(data)`
* `Error(RecentAppsError)`

`RecentAppsError` values:

* `ValidationError(reason)` — blank package or invalid limit
* `AppUnavailable` — package is no longer launchable
* `Unknown`

Validation reasons:

* `EMPTY_PACKAGE`
* `INVALID_LIMIT`

### 4.2 Constants

| Constant | Value | Use |
|---|---|---|
| `OVERVIEW_LIMIT` | 48 | Recents overview and stored history cap |
| `DRAWER_LIMIT` | 6 | All Apps drawer strip |
| `USAGE_STATS_LOOKBACK_DAYS` | 7 | UsageStats query window |
| `PREFS_NAME` | `recent_apps_prefs` | History, clearedAt, migrate flag |
| `LEGACY_PREFS_NAME` | `launcher_settings_prefs` | Old `recent_packages` list |
| `LEGACY_PACKAGES_KEY` | `recent_packages` | Old comma-separated packages |

### 4.3 Dispatchers and clock

`RecentAppsDispatcherProvider` exposes `io` and `default`. Data and presentation must inject this instead of hardcoding `Dispatchers.IO`.

`RecentAppsTimeProvider` supplies `nowMillis()` so record, clear, and tests do not call the system clock directly.

---

## 5. Domain layer

Pure Kotlin. No Android framework types. Labels and icons are presentation concerns.

### 5.1 Models

**`RecentAppEntry`**

* `packageName`
* `lastOpenedTime`

**`RecentApp`**

* `packageName`
* `lastOpenedTime`

**`RecentAppsLoad`**

* `apps`
* `usageAccessGranted`

### 5.2 Repository contract

```kotlin
interface RecentAppsRepository {
    suspend fun recordOpened(packageName: String, timestampMillis: Long)
    suspend fun loadRecentApps(limit: Int): RecentAppsLoad
    suspend fun removePackage(packageName: String)
    suspend fun clearHistory(clearedAtMillis: Long)
    suspend fun isLaunchable(packageName: String): Boolean
    fun hasUsageAccess(): Boolean
    suspend fun migrateLegacyHistoryIfNeeded()
}
```

Expected data-layer behavior:

1. Persist local history as package + timestamp, newest first, cap 48.
2. Skip blank packages and this app's own package.
3. On load, migrate legacy `recent_packages` once if the new store is empty.
4. Merge local history with usage stats when usage access is granted.
5. Drop usage events with `lastOpenedTime <= clearedAt`.
6. Drop packages that are disabled or have no launch intent.
7. Newest timestamp wins when the same package appears in both sources.
8. Persist the resolved launchable list back to local history.
9. Clear wipes local history and stores `clearedAt`.
10. Never invent placeholder apps.

### 5.3 Business rules

**`RecentAppsMerger`**

* Drop blank packages, own package, and non-positive timestamps.
* Drop any event at or before `clearedAt`.
* Keep the newest timestamp per package.
* Sort newest first.
* Cap to the requested limit.

**Record**

* Trim the package name.
* Blank package is a validation error.
* Own package is ignored as success.

**Launch check**

* If the package is no longer launchable, remove it and return `AppUnavailable`.

### 5.4 Use cases

| Use case | Input | Output | Rule |
|---|---|---|---|
| `RecordRecentAppUseCase` | package name | `RecentAppsResult<Unit>` | Reject blank. Ignore own package. |
| `LoadRecentAppsUseCase` | limit, default 48 | `RecentAppsResult<RecentAppsLoad>` | Reject `limit <= 0`. Migrate first. |
| `LaunchRecentAppUseCase` | package name | `RecentAppsResult<String>` | Unavailable apps are removed. |
| `RemoveRecentAppUseCase` | package name | `Unit` | Used on uninstall or invalid launch. |
| `ClearRecentAppsUseCase` | none | `Unit` | Clears history and writes `clearedAt`. |
| `HasUsageAccessUseCase` | none | `Boolean` | True when usage stats can be read. |
| `MigrateLegacyRecentAppsUseCase` | none | `Unit` | One-time import from old prefs. |

---

## 6. Full feature behavior (later presentation)

This section is the contract for UI. Those layers are not implemented yet.

### 6.1 Recents overview

`RecentAppsActivity`:

* Title **Recents**, subtitle **Jump back into what you opened last**.
* Close button and back finish the screen.
* Horizontal recently-opened list, up to 48.
* Empty state when the list is empty.
* **All Apps** opens the launcher drawer.
* **Home Screen** returns to launcher home.
* **Clear Recent Apps** confirms, then clears.
* If usage access is missing, show a grant action that opens system usage-access settings.
* After returning with access granted, reload and merge usage stats.
* Exclude this activity from system Recents.
* No ads.

### 6.2 Open and close policy

Only while this app is the default launcher:

* 3-button Recents intercepts `KEYCODE_APP_SWITCH`.
* Gesture Recents listens for `recentapps`, then confirms the launcher lost focus.
* Ignore Recents shortly after Home, because swipe-home can emit `recentapps` first.
* Home dismisses custom Recents.
* A second Recents press closes custom Recents so the system overview can appear.
* Setup / onboarding keeps `SetupHomeGuard` and does not open custom Recents.

### 6.3 Drawer

* Empty search while browsing All Apps: show the top 6 recents above the grid.
* Typing a query hides recents and shows search results.
* Load recents on drawer open, resume, and package change.

### 6.4 Persistence

No Room table. No `AppDatabase` version change. History, `clearedAt`, and the migrate flag live in SharedPreferences.

### 6.5 Permissions

* `PACKAGE_USAGE_STATS` is declared for usage-stats merge.
* Recents still works from launcher history when usage access is not granted.
* Usage access is a special settings grant, not a runtime permission dialog.

### 6.6 Out of scope

* Ads
* Dialer call-log Recents
* Screen-time dashboard
* Killing or dismissing system tasks

---

## 7. Data and DI (implemented) / presentation (not started)

Implemented:

1. History SharedPreferences store
2. Legacy `recent_packages` migrate
3. PackageManager launchable checks
4. UsageStats merge when access is granted
5. Repository merge, cap, clear, and uninstall removal
6. Hilt binds and EntryPoint for non-Hilt launcher callers
7. `AppManager` records launches into this module
8. `PackageChangeReceiver` removes uninstalled packages

Still reserved for a later presentation pass:

9. Recents activity, ViewModel, layouts, strings, grant-access UI
10. Launcher Recents/Home intercept and All Apps / Home routing
11. Drawer strip switched to `LoadRecentAppsUseCase(limit = 6)` and shown while browsing All Apps

---

## 8. Testing

Current JVM tests in `RecentAppsDomainTest`:

* Merge keeps the newest timestamp per package
* Own package and blanks are dropped
* Events at or before `clearedAt` are dropped
* Limit cap is applied
* Record rejects a blank package
* Load rejects a non-positive limit
* Launch of an unavailable package returns `AppUnavailable`
* Clear use case asks the repository to clear

TL compiles. Do not run Gradle unless asked.

---

## 9. Integration notes

* Do not copy reference package names, ads, or Samsung fonts.
* Keep `domain/` free of Android imports.
* Do not change `AppDatabase`.
* Do not change dialer Recents.
* Drawer and Recents overview UI wait for the presentation pass.
* `LauncherConfig.recentPackages` remains readable for migrate, but launches now record into `recentAppsModule`.
