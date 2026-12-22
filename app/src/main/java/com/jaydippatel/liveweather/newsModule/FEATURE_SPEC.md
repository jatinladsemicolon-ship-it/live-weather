# FEATURE SPECIFICATION: NEWS MODULE

This document is the source of truth for the launcher news feature. It describes the full product behavior and the clean-architecture split. **Current implementation scope is `core/`, `domain/`, `data/`, and `di/`.** Presentation is specified here and will be added in a later pass. Presentation files must not be changed until that pass is approved.

---

## 1. Feature Overview

News is a self-contained launcher feature. The home search bar opens the existing web-search screen. That screen will show a **Latest news** preview. **See all** opens the full news list. Tapping an article opens the article screen.

The reference behavior comes from `556 - Message`:

* Browse / web-search screen shows up to **8** preview cards.
* Preview tap opens the article screen.
* **See all** opens the news list.
* The news list has **All / Top Story / Trending** chips, retry, load more, and an offline cache badge.
* Feeds are public RSS. There is no news backend API.

Ads from the reference app are out of scope.

The existing app-library news feed (`launcher` `NewsFeedProvider`, Tech / Sports / Business / India) stays unchanged in this pass. `newsModule` owns the new browse / list / article news path.

### Current status

| Layer | Status |
|---|---|
| `core/` | Implemented |
| `domain/` | Implemented |
| `data/` | Implemented |
| `di/` | Implemented |
| `presentation/` | Directory reserved, not implemented |
| Domain unit tests | Implemented |

---

## 2. Directory and package structure

```
com.jaydippatel.liveweather.newsModule
├── FEATURE_SPEC.md                          # This document
├── core/
│   ├── NewsResult.kt                        # NewsResult, NewsError, validation reasons
│   ├── NewsConstants.kt                     # Preview 8, page size 10, timeouts, cache prefs, UA
│   └── NewsDispatcherProvider.kt            # IO / Default dispatchers
├── domain/                                  # Pure Kotlin. No android.* imports.
│   ├── model/NewsModels.kt                  # NewsArticle, NewsCategory, NewsFeed, NewsFeedCatalog
│   ├── catalog/NewsFeedCatalogs.kt          # RSS URL lists per category
│   ├── repository/NewsRepository.kt         # loadCategory, readCache
│   ├── validation/NewsFeedNormalizer.kt     # Drop blanks, dedupe, newest first
│   ├── validation/NewsPager.kt              # Preview cap and load-more pages
│   └── usecase/NewsUseCases.kt              # Preview, category, cache, article URL validation
├── data/
│   ├── parser/RssParser.kt                  # RSS / Atom pull parser
│   ├── parser/NewsHtmlUtils.kt
│   ├── parser/NewsDateUtils.kt
│   ├── remote/RssNewsDataSource.kt          # HttpURLConnection fetch
│   ├── local/NewsCacheDataSource.kt         # SharedPreferences + Gson
│   └── repository/NewsRepositoryImpl.kt
├── di/NewsModule.kt                         # Hilt binds
└── presentation/                            # Reserved
```

Domain unit tests live in `app/src/test/java/com/jaydippatel/liveweather/newsModule/NewsDomainTest.kt`.

---

## 3. Clean architecture rules

```
presentation  ->  domain  <-  data
                 ^
                 core
```

* `core/` holds result types, constants, and dispatchers. No UI.
* `domain/` holds models, repository contracts, catalogs, validation, and use cases. No `android.*` imports.
* `data/` will own RSS HTTP, XML parsing, and SharedPreferences cache. It implements `NewsRepository`.
* `di/` will bind repository, dispatchers, and data sources with Hilt.
* `presentation/` will own activities, ViewModels, UI state, and adapters.
* `launcher.ui.WebBrowseActivity` stays the search entry. It will call news use cases. It will not fetch RSS itself.
* Launcher app-library news is a separate older feed and is not moved in this pass.

---

## 4. Core layer

### 4.1 `NewsResult` / `NewsError`

Suspend operations return `NewsResult<T>`:

* `Success(data)`
* `Error(NewsError)`

`NewsError` values:

* `NetworkUnavailable` — RSS fetch failed and no cache exists
* `EmptyFeed` — fetch succeeded but produced no usable articles
* `ValidationError(reason)` — bad limit, category, or article URL
* `CacheError` — cache read/write failed
* `Unknown`

Validation reasons:

* `INVALID_CATEGORY`
* `INVALID_LIMIT`
* `BLANK_ARTICLE_URL`

### 4.2 Constants

| Constant | Value | Use |
|---|---|---|
| `PREVIEW_LIMIT` | 8 | Browse-screen carousel |
| `PAGE_SIZE` | 10 | News list first page and each See more |
| `CONNECT_TIMEOUT_MS` | 12000 | Future RSS HTTP |
| `READ_TIMEOUT_MS` | 12000 | Future RSS HTTP |
| `CACHE_PREFS_NAME` | `news_module_rss_cache` | Future cache file |
| `HTTP_USER_AGENT` | mobile Chrome UA | Future RSS and article image requests |

### 4.3 Dispatchers

`NewsDispatcherProvider` exposes `io` and `default`. Data and presentation must inject this instead of hardcoding `Dispatchers.IO`.

---

## 5. Domain layer

Pure Kotlin. No Android framework types.

### 5.1 Models

**`NewsCategory`**

* `ALL`
* `TOP_STORY`
* `TRENDING`

**`NewsArticle`**

* `id`, `title`, `description`, `articleUrl`
* `imageUrl` optional
* `publishedAtMillis`
* `sourceName`
* `category`

**`NewsFeed`**

* `category`
* `articles`
* `fromCache` — true when the list came from cache after a failed or skipped network load

**`NewsFeedCatalog`**

* `category`
* `feedUrls`

### 5.2 RSS catalogs

`NewsFeedCatalogs.catalogFor(category)` returns the reference feed set:

| Category | Feeds |
|---|---|
| ALL | BBC World, The Hindu national, Times of India top stories, Google News India |
| TOP_STORY | BBC, Times of India |
| TRENDING | BBC Tech, The Hindu sci-tech, BBC entertainment |

### 5.3 Repository contract

```kotlin
interface NewsRepository {
    suspend fun loadCategory(category: NewsCategory, forceRefresh: Boolean = false): NewsResult<NewsFeed>
    suspend fun readCache(category: NewsCategory): List<NewsArticle>
}
```

Expected data-layer behavior, to be implemented later:

1. If `forceRefresh` is false and a fresh in-memory load is not required, cache may be returned first by the UI. The repository `loadCategory` always tries network.
2. Fetch every URL in the category catalog in parallel.
3. Parse RSS / Atom items.
4. If at least one feed succeeds, merge, normalize, save cache, return `fromCache = false`.
5. If every feed fails and cache is non-empty, return cache with `fromCache = true`.
6. If every feed fails and cache is empty, return `NewsError.NetworkUnavailable`.
7. Never invent placeholder headlines.

### 5.4 Business rules

**`NewsFeedNormalizer`**

* Drop articles with blank title or blank URL.
* Sort by `publishedAtMillis` descending.
* Treat as duplicate when URL matches, or id matches, or title matches, case-insensitive.
* Keep the first remaining article after the newest-first sort.

**`NewsPager`**

* Preview takes at most 8 articles.
* First list page is 10 articles.
* Load more adds 10 more from the already-fetched list. It does not hit the network again.
* `canLoadMore` is true while visible count is below the full list size.

**Article open**

* `ValidateNewsArticleUseCase` rejects a blank `articleUrl`.
* Presentation will later open a preview (title, summary, time, image) and then the full article in a WebView.

### 5.5 Use cases

| Use case | Input | Output | Rule |
|---|---|---|---|
| `LoadNewsPreviewUseCase` | `forceRefresh`, `limit` default 8 | `NewsResult<NewsFeed>` | Always loads `ALL`. Caps the list. Rejects `limit <= 0`. |
| `LoadNewsCategoryUseCase` | `category`, `forceRefresh` | `NewsResult<NewsFeed>` | Full normalized list for the news screen. |
| `ReadCachedNewsUseCase` | `category` | `List<NewsArticle>` | Cache only. Empty list if none. |
| `ValidateNewsArticleUseCase` | `NewsArticle` | `NewsResult<NewsArticle>` | Blank URL is an error. |

---

## 6. Full feature behavior (later layers)

This section is the contract for data, DI, and UI. Those layers are not implemented yet.

### 6.1 Browse / web-search screen

Entry: launcher home search bar and mic already open `WebBrowseActivity`.

Planned additions:

* Keep current search field, history, and web search.
* Add **Latest news** header and **See all**.
* Horizontal preview of up to 8 `ALL` articles.
* Show cache immediately if present, then refresh.
* Hide the news block only when there is no cache and the load failed.
* Preview tap opens `NewsArticleActivity`.
* **See all** opens `NewsActivity`.

Search submit still opens Google / Bing / DuckDuckGo / Yahoo. Search does not filter news.

### 6.2 News list screen

`NewsActivity`:

* Chips: All, Top Story, Trending.
* First page 10 items.
* **See more** reveals the next 10.
* Retry on error.
* Offline badge when `fromCache == true`.
* Row tap opens `NewsArticleActivity`.

### 6.3 Article screen

`NewsArticleActivity`:

* If opened from a news item: show preview first.
* **Read full article** loads `articleUrl` in an in-app WebView.
* Back from WebView history goes back in the page, then finishes.
* Blank URL finishes immediately.

### 6.4 Images

Use Coil, already in the app. Do not add Glide. Missing image shows a placeholder.

### 6.5 Persistence

No Room table. No `AppDatabase` version change. Cache is per-category JSON in SharedPreferences.

### 6.6 Network

No new Gradle dependency. RSS uses `HttpURLConnection` or the existing OkHttp stack. `INTERNET` is already declared.

### 6.7 Out of scope

* Ads
* App-library Tech / Sports / Business / India feed rewrite
* Remote news API
* User-picked RSS sources for this new module

---

## 7. Data and DI (implemented) / presentation (not started)

Implemented:

1. `data/parser/RssParser.kt` — RSS and Atom
2. `data/remote/RssNewsDataSource.kt` — fetch one feed
3. `data/local/NewsCacheDataSource.kt` — read/write per category
4. `data/repository/NewsRepositoryImpl.kt` — merge, normalize, cache fallback
5. `di/NewsModule.kt` — Hilt binds

Still reserved for a later presentation pass:

6. Presentation screens, adapters, ViewModels, layouts, strings, manifest entries
7. Wire `WebBrowseActivity` to `LoadNewsPreviewUseCase`

---

## 8. Testing

Current JVM tests in `NewsDomainTest`:

* Dedupe keeps the newest unique article
* Preview cap is 8
* Pager returns 10 then 20
* Preview use case caps the repository feed
* Blank article URL is rejected
* Cache read returns repository cache

Later tests:

* RSS parser fixtures
* Repository cache fallback
* ViewModel paging and offline badge

TL compiles. Do not run Gradle unless asked.

---

## 9. Integration notes

* Do not copy reference package names, ads, or Samsung fonts.
* Keep `domain/` free of Android imports.
* Do not change `AppDatabase`.
* Do not change app-library news in this pass.
* `WebBrowseActivity` currently has no news UI. That wiring waits for the presentation pass.
