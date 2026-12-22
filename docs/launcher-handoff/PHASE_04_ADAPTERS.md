# Phase 4 — Adapters

## Scope
Port all RecyclerView adapters used by the launcher UI.

---

## Adapter Map

| Reference class | Target class | Used by |
|----------------|-------------|---------|
| `IconGridAdapter.kt` | `adapter/IconGridAdapter.kt` | AppDrawerFragment |
| `FolderGridAdapter.kt` | `adapter/FolderGridAdapter.kt` | AppFolderFragment |
| `FeedCardAdapter.kt` | `adapter/FeedCardAdapter.kt` | AppFolderFragment news feed |
| `QuickFindAdapter.kt` | `adapter/QuickFindAdapter.kt` | AppDrawerFragment search results |
| `RecentSearchAdapter.kt` | `adapter/RecentSearchAdapter.kt` | AppDrawerFragment search history |
| `LauncherPageTransformer.kt` | `adapter/LauncherPageTransformer.kt` | ViewPager2 page transition |

---

## IconGridAdapter
- Displays all installed apps in a grid
- Supports drag-start payload (`PackageDragPayload`)
- Long-press → `AppIconPopupMenu`
- Item click → launch app
- Accepts filter string (substring match on label)
- Uses `AppItem` model; loads icons via `AppManager.getAppIcon()`

## FolderGridAdapter
- Displays `AppCategoryGroup` list
- Each row: folder thumbnail (2×2 mini icons) + folder name
- Click → opens `AppFolderDialog`
- Long-press → `FolderPopupMenu`

## FeedCardAdapter
- Displays `NewsItem` list
- Two view types: hero card (position 0) and regular card
- Uses Coil to load article thumbnail
- Click → `CustomTabLinkOpen.openTab()`
- **Drop:** ad injection between items

## QuickFindAdapter
- Displays filtered `AppItem` list as compact rows
- Shows app icon (small) + label
- Click → launch app
- Used specifically for the search bar in AppDrawerFragment

## RecentSearchAdapter
- Displays `SearchHistory` list
- Each row: search term + "X" remove button
- Click on row → fill search bar with term

## LauncherPageTransformer
- `ViewPager2.PageTransformer` implementation
- Applies scale + alpha transition between Page 0 and Page 1
- Reference: fade + subtle slide with 0.85f min scale

---

## Completion Criteria
- All adapters compile without errors
- Phase 4 checkbox updated in `00_MASTER_STATUS_AND_PLAN.md`
