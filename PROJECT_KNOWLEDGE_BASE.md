now # Live Weather - Project Knowledge Base & Architecture Guide

Welcome to the single-source-of-truth knowledge base for **Live Weather**. This document maintains the architectural blueprint, standards, dependency decisions, and milestone records for developers and automated AI agents.

---

## 1. Architectural Blueprint & Design System

The application strictly enforces **Clean Architecture** combined with **MVVM** patterns and **Unidirectional Data Flow (UDF)**:

```
                  ┌────────────────────────┐
                  │    Presentation Layer  │ (UI Composables / Activities, ViewModels, UI States)
                  └───────────┬────────────┘
                              │
                              ▼
                  ┌────────────────────────┐
                  │      Domain Layer      │ (Use Cases, Domain Models, Repository Interfaces)
                  └───────────┬────────────┘
                              │
                              ▼
                  ┌────────────────────────┐
                  │       Data Layer       │ (Repository Implementations, Remote/Local DataSources)
                  └───────────┬────────────┘
```

### Project Structure & Module Layout

```
Live Weather (Root)
├── :app                        # Application module (UI, features, launcher, flashlight, DI wiring)
│   └── com.jaydippatel.liveweather
│       ├── core/               # Core Application Setup
│       ├── data/               # Data Layer (local Room database, remote Retrofit API, radar, repositories)
│       ├── di/                 # Dependency Injection Modules (Hilt)
│       ├── domain/             # Domain Layer (Use Cases, Domain Models, Repository Interfaces)
│       ├── presentation/       # Presentation Layer (activities, fragments, ViewModels, UI states, tabs)
│       ├── launcher/           # Launcher Package (merged home launcher, desktop pages, folders, tools)
│       ├── flashlightModule/   # Flashlight & battery feature module
│       ├── calculatorModule/   # Calculator feature (data / domain / presentation)
│       ├── alarmclockModule/   # Alarm + World Clock + voice-to-alarm (data / domain / presentation / voice)
│       ├── calendarModule/     # Read-only device calendar month grid (data / domain / presentation)
│       ├── worker/             # WorkManager background workers
│       └── notification/       # Weather notification helpers & schedulers
│
└── :common-base                # Android Library module (shared base classes, DataStore preferences, design system)
    └── com.jaydippatel.common
        ├── data/
        │   └── preference/
        │       ├── AppPreferences.kt     # Preferences interface (Flow reads, suspend writes)
        │       └── AppPreferencesImpl.kt # Jetpack DataStore implementation
        ├── di/
        │   └── PreferenceModule.kt       # Hilt @Module binding AppPreferences
        ├── extension/
        │   └── ActivityExtensions.kt     # launchActivity<T>(finishCurrent, Bundle.() -> Unit)
        ├── presentation/
        │   └── base/
        │       ├── BaseActivity.kt       # Generic ViewBinding, edge-to-edge, insets, system bars, back press, toast/snackbar
        │       └── BaseFragment.kt       # Generic ViewBinding, lifecycle-safe _binding cleanup, toast/snackbar
        └── res/
            ├── font/           # Inter font family (Regular, Medium, SemiBold, Bold)
            ├── values/
            │   ├── colors.xml          # Project color palette (+ primary_light, track_color)
            │   ├── dimens.xml          # Text size dimension tokens
            │   ├── styles.xml          # 140 typography style combinations + PrimaryButton
            │   ├── strings.xml         # Shared onboarding/permission strings
            │   ├── themes.xml          # Material3 DayNight.NoActionBar theme (light)
            │   ├── font_certs.xml      # GMS downloadable font certificates
            │   └── preloaded_fonts.xml # Font preload array
            └── values-night/
                └── themes.xml          # Material3 dark theme variant
```
        │       ├── AppPreferences.kt     # Preferences interface (Flow reads, suspend writes)
        │       └── AppPreferencesImpl.kt # Jetpack DataStore implementation
        ├── di/
        │   └── PreferenceModule.kt       # Hilt @Module binding AppPreferences
        ├── extension/
        │   └── ActivityExtensions.kt     # launchActivity<T>(finishCurrent, Bundle.() -> Unit)
        ├── presentation/
        │   └── base/
        │       ├── BaseActivity.kt       # Generic ViewBinding, edge-to-edge, insets, system bars, back press, toast/snackbar
        │       └── BaseFragment.kt       # Generic ViewBinding, lifecycle-safe _binding cleanup, toast/snackbar
        └── res/
            ├── font/           # Inter font family (Regular, Medium, SemiBold, Bold)
            ├── values/
            │   ├── colors.xml          # Project color palette (+ primary_light, track_color)
            │   ├── dimens.xml          # Text size dimension tokens
            │   ├── styles.xml          # 140 typography style combinations + PrimaryButton
            │   ├── strings.xml         # Shared onboarding/permission strings
            │   ├── themes.xml          # Material3 DayNight.NoActionBar theme (light)
            │   ├── font_certs.xml      # GMS downloadable font certificates
            │   └── preloaded_fonts.xml # Font preload array
            └── values-night/
                └── themes.xml          # Material3 dark theme variant
```

### Module Dependency Graph
```
:app (Single Android Application Module)
```
* `:common-base` was merged into `:app` and removed. All shared base classes (`com.jaydippatel.common.*`), DataStore preferences, assets, and design system resources now live directly in `:app`.
* **Resource & Asset Placement Rule:** All assets and resources (colors, strings, drawables, dimens, styles, etc.) live in `:app`.

### Color Palette Specification (`:common-base` → `colors.xml`)
* **Primary:** `#3B5EF6` (`primary`)
* **Primary Light:** `#C3DAF9` (`primary_light`)
* **Track Color:** `#004FF3` (`track_color`)
* **Text:** `#111E2B` (`text`)
* **Sub-Text:** `#9FA4AC` (`sub_text`)
* **Dark:** `#171B24` (`dark`)
* **Gray-1:** `#686F80` (`gray_1`)
* **Gray-3:** `#9DA3B2` (`gray_3`)
* **Gray-4:** `#9298A7` (`gray_4`)
* **Gray-5:** `#656C7D` (`gray_5`)
* **CTA-1:** `#3A5CF4` (`cta_1`)
* **CTA-2:** `#3A5CF5` (`cta_2`)
* **Card Border (Unselected):** `#E6EAF2` (`card_border_unselected`)
* **Radio Unselected:** `#C7CDD9` (`radio_unselected`)
* **Surface Background:** `#F6F8FC` (`surface_bg`)
* **Location Chip Background:** `#E9EDFE` (`location_chip_bg`)

### XML Typography & Component Styles (`:common-base` → `styles.xml` & `dimens.xml`)
Typography styles are generated using the formula `[FontWeight][Color][Size]`:
* **Font Weights:** `Regular` (Inter), `Medium` (Inter Medium), `SemiBold` (Inter SemiBold), `Bold` (Inter Bold).
* **Colors:** `Primary`, `Text`, `Subtext`, `Dark`, `White`.
* **Size Tokens:** `SmallXl` (10sp), `Small` (12sp), `Medium` (14sp), `MediumX` (16sp), `Large` (18sp), `LargeX` (24sp), `LargeXx` (32sp).
* **Component Styles:** `PrimaryButton` (Material3 Button, 48dp minHeight, 100dp cornerRadius, `primary` backgroundTint, `primary_light` ripple).
* **Usage in Layouts:** Simply pass `style="@style/[FontWeight][Color][Size]"` (e.g. `style="@style/BoldPrimaryLargeX"`, `style="@style/RegularTextMedium"`).

---

## 2. Core Technology Stack & Dependencies

* **Language:** Kotlin 2.1.10 (Strict null safety, coroutines, value classes, Flow).
* **AGP:** 9.3.3 · compileSdk 37 · minSdk 24 · targetSdk 36.
* **Dependency Injection:** Dagger Hilt 2.60.1 via KSP (`com.google.devtools.ksp`) in both `:app` and `:common-base`.
* **Local Relational Persistence:** Jetpack Room 2.8.5 via KSP (`androidx.room:room-runtime`, `androidx.room:room-ktx`, `androidx.room:room-compiler`); database schema version 3 includes a dedicated ordered `saved_cities` table and a non-destructive migration from v2.
* **Preferences Storage:** Jetpack DataStore Preferences `1.1.4` (`androidx.datastore:datastore-preferences`) via `AppPreferences`.
* **Networking:** Retrofit `2.11.0` + Gson Converter + OkHttp Logging Interceptor `4.12.0` (`BuildConfig.BASE_URL` enabled). WeatherAPI build values are read from local project `gradle.properties` keys `BASE_URL` and `WEATHER_API_KEY`. The local file is Git-ignored; `gradle.properties.example` documents the required entries without secrets. City discovery uses WeatherAPI `GET search.json?q={query}`; saved-city summaries use `GET forecast.json?q={lat},{lon}&days=1`, cached for 30 minutes and refreshed with at most three concurrent requests. Weather alerts use a 5-minute in-memory cache with per-query in-flight request deduplication.
* **App versioning:** `VERSION_NAME` and positive integer `VERSION_CODE` are configured in the project-local `gradle.properties` and read by `app/build.gradle.kts`.
* **Image Loading:** Coil `2.7.0` (`io.coil-kt:coil`).
* **Map Rendering:** MapLibre Android SDK `13.8.0`; weather forecast tiles come directly from WeatherAPI's documented, keyless map-tile endpoint, and OpenFreeMap styles provide the base map. MapLibre renders the tiles but supplies neither basemap data nor weather data.
* **Fragments:** `androidx.fragment:fragment-ktx:1.8.6`.
* **Biometric:** AndroidX Biometric `1.4.0` (`androidx.biometric:biometric`) for fingerprint, face, and device-credential prompts from Activities and Fragments. `biometric-compose` is not used.
* **Shimmer loading:** Facebook Shimmer `0.5.0` (`com.facebook.shimmer:shimmer`). App code uses the shared wrapper in `com.jaydippatel.common.presentation.shimmer`, not raw `ShimmerFrameLayout`.
* **Concurrency:** Kotlin Coroutines (`StateFlow` for state, `SharedFlow` for one-off side effects).
* **UI:** XML + ViewBinding (`:app`) + DataBinding (`:common-base`) + ConstraintLayout. Material Design 3 (`Theme.Material3.DayNight.NoActionBar`).
* **Device calendar:** `calendarModule` reads visible device calendars through `CalendarContract` (`READ_CALENDAR` only). Creating or opening an event hands off to the system calendar app with `ACTION_INSERT` / `ACTION_VIEW`. No Room table and no `WRITE_CALENDAR`.
* **Build System:** Gradle Kotlin DSL (`build.gradle.kts`), Version Catalog (`libs.versions.toml`), KSP plugin, Configuration Cache enabled.

---

## 3. Dependency Injection Conventions (Dagger Hilt & Room)

* **Application Setup:** `LiveWeatherApp` located in `com.jaydippatel.liveweather.core` annotated with `@HiltAndroidApp`.
* **Activity / Entry Point:** Activities extending `BaseActivity` (which `@Inject`s `AppPreferences`) must be annotated with `@AndroidEntryPoint`. Do **not** add extra `@Inject` constructor/fields on Activities that inflate generated ViewBinding (Hilt/KSP race with `ActivityXxxBinding`). Prefer `EntryPointAccessors` for extra feature deps (see voice `VoiceAlarmEntryPoint`).
* **Preferences:** `PreferenceModule` (`:common-base`) annotated with `@Module @InstallIn(SingletonComponent::class)` binds `AppPreferencesImpl` as `@Singleton` for `AppPreferences`.
* **Repositories:** `RepositoryModule` (`:app`) annotated with `@Module @InstallIn(SingletonComponent::class)` binds `LanguageRepositoryImpl` as `@Singleton` for `LanguageRepository`.
  * Saved-city operations use the domain `SavedCityRepository` contract, bound to the data-layer `SavedCityRepositoryImpl`; Room entities and Retrofit DTOs remain in the data layer.
* **Networking:** `NetworkModule` (`:app`) annotated with `@Module @InstallIn(SingletonComponent::class)` provides `@Singleton` instances of `Gson`, `@ApiKeyInterceptor` (auto-appends `key=BuildConfig.WEATHER_API_KEY` only for `api.weatherapi.com`), `HttpLoggingInterceptor` (BODY in debug, NONE in release), `OkHttpClient` (30s timeouts), `Retrofit` (`BuildConfig.BASE_URL` from local project Gradle property `BASE_URL`), and `WeatherApiService`. `ApiProtectionConfig` centralizes request/cache/refresh settings; singleton `ApiRequestPolicy` normalizes REST coordinate queries, deduplicates concurrent identical forecasts, and enforces a rolling request cap only for `api.weatherapi.com`. `AlertRepositoryImpl` keeps weather alerts in memory for the configured 5-minute TTL and shares in-flight requests per normalized query. Map tiles, RainViewer, and other hosts bypass that request-rate cap; MapLibre uses a dedicated OkHttp dispatcher that queues tile calls asynchronously with a four-per-host concurrency limit. Debug logging runs before API-key injection so the key is not logged. The `WEATHER_API_KEY` property is embedded in the built client APK and is not secret against APK reverse engineering; use a backend proxy for production credential protection.
* **Database & Local Persistence:**
  * `AppDatabase` extends `RoomDatabase` located in `com.jaydippatel.liveweather.data.local`.
  * `DatabaseModule` located in `com.jaydippatel.liveweather.di` annotated with `@Module @InstallIn(SingletonComponent::class)` provides `@Singleton` instances of `AppDatabase` and `WeatherDao`.
* **Radar Map:** No Hilt bindings or additional API client are required. `RadarMapView` initializes MapLibre before the SDK's `MapView` constructor runs; tile URL construction is isolated in `data/radar`, while supported layer identities live in `domain/model`. The Activity-scoped Radar `ViewModel` retains selections across tab replacement/process recreation and stops timeline playback when the map is not visible.
* **Custom Tab Indicator & 3-Tab System:** `RightDrawerFragment` houses a `ViewPager2` and `CustomTabIndicatorView`, managing 3 tab fragments (`DialerFragment`, `QuickActionFragment`, `ToolsFragment`) with dynamic dot states, label stylings, and directional gradient swipe arrows (`ic_tab_arrow_left`, `ic_tab_arrow_right`) synchronized via `ViewPager2.OnPageChangeCallback`. A shared search bar sits on the fragment (not inside the pager) so it stays visible on every tab. It does not search: a tap or the microphone calls `DrawerSearchRedirect.open` with the current `DrawerTab` and a voice flag. Destination screens are not attached yet.
* **Reusable AppToolbar Component:** Standardized compound custom view `AppToolbar` located in `com.jaydippatel.liveweather.presentation.common`. It defaults to the standard back icon (`ic_arrow_back`) with automatic back-press handling (`ComponentActivity.onBackPressedDispatcher.onBackPressed()`) and provides flexible right-action slots (`setRightAction1`, `setRightAction2`). Must be used as the default toolbar across app activities to ensure UI/UX consistency.
* **Reusable GenericPopupMenu:** App-wide contextual menu utility in `com.jaydippatel.liveweather.presentation.common.GenericPopupMenu`. Accepts dynamic `PopupMenuItem` rows (`iconRes`, `title`, optional tints, `onClick`), reuses launcher popup row/icon/label styles, and mirrors `AppIconPopupMenu` screen-clamped placement plus anchor float/scale animation. Prefer this for new contextual menus (e.g. calculator history long-press / chevron).
* **Reusable Shimmer Loading System:** Shared first-load placeholder animation in `com.jaydippatel.common.presentation.shimmer`. See **Shimmer Loading System** below. Use it only when a screen has a real first-load wait and no cached content. Do not add it to every tab by default.

### Shimmer Loading System

Light mode only. The animation is Facebook Shimmer wrapped by app classes. Screens must not talk to `com.facebook.shimmer` directly.

**Package and files**

```
com.jaydippatel.common.presentation.shimmer/
├── ShimmerLayout.kt          # Facebook shimmer host; lifecycle, RTL, reduced motion
├── SkeletonListLayout.kt     # Repeats one item skeleton to fill the height
├── LoadStateController.kt    # Switches skeleton / content / empty / error
├── LoadUiState.kt            # Loading, Content, Empty, Error
├── LoadTiming.kt             # 200 ms delay, 500 ms minimum, 200 ms crossfade
└── ShimmerMotion.kt          # Reads ANIMATOR_DURATION_SCALE
```

Shared resources only:

* Colors: `shimmer_base` `#D5DCEC`, `shimmer_highlight` `#FFFFFF`
* Theme attrs: `shimmerBaseColor`, `shimmerHighlightColor` in `themes.xml` and `values-night/themes.xml`
* Dimens: `shimmer_corner_radius`, `shimmer_card_radius`, `shimmer_line_height`, `shimmer_line_height_large`, `shimmer_circle_size`, `shimmer_block_height`
* Integers: `shimmer_duration_ms` 1200, `shimmer_angle_degrees` 20, `shimmer_show_delay_ms` 200, `shimmer_min_visible_ms` 500, `shimmer_crossfade_ms` 200
* String: `shimmer_loading`
* Styles: `Widget.App.Skeleton`, `.Block`, `.Line`, `.Circle` — `Widget.App.Skeleton` must keep `parent=""` or AAPT looks for missing `Widget.App`
* Drawables: `bg_shimmer_block`, `bg_shimmer_line`, `bg_shimmer_circle`, `bg_shimmer_card`, `bg_shimmer_home_card`

Do **not** add per-screen sizes to `dimens.xml`. Put those sizes in that screen’s `skeleton_*.xml`.

**When to use**

* Use shimmer for a first load that can take noticeable time and has no content yet. Current example: weather `HomeFragment`.
* Do **not** use shimmer when cached content is already on screen. Keep the content and use the existing refresh indicator.
* Do **not** add shimmer to a screen just because another screen has it. Weather Hourly and Daily keep their original spinner; the TL removed shimmer there as unnecessary.
* Skip screens with no loading state, such as Flashlight and calculator input.

**Timing**

| Situation | Behavior |
| --- | --- |
| Loading starts | Nothing extra for 200 ms |
| Data arrives within 200 ms | Content appears directly |
| Loading passes 200 ms | Skeleton appears and animates |
| Result arrives after skeleton shows | Keep skeleton at least 500 ms, then crossfade 200 ms |
| Refresh with content visible | `LoadStateController` ignores `Loading` and leaves content on screen |
| Repeated `Loading` emissions | Ignored while a load is already active |
| Animations disabled | Static skeleton, no crossfade |
| View hidden, paused, or destroyed | Animation stops |

**How to add it to a screen**

1. Create a hand-made skeleton that copies the real layout structure. Name it `skeleton_<screen>.xml`. Use `Widget.App.Skeleton.*` for bars, circles, and blocks. Do not auto-generate a skeleton from empty views.
2. Add `ShimmerLayout` as an overlay sibling of the real content. Keep the skeleton `gone` at runtime and in Android Studio preview so the original screen stays editable:

```xml
<com.jaydippatel.common.presentation.shimmer.ShimmerLayout
    android:id="@+id/shimmerScreen"
    android:layout_width="0dp"
    android:layout_height="0dp"
    android:visibility="gone"
    app:shimmerAutoStart="false"
    tools:visibility="gone">

    <include layout="@layout/skeleton_screen" />
</com.jaydippatel.common.presentation.shimmer.ShimmerLayout>
```

3. Keep the real content visible in preview (`tools:visibility="visible"` if runtime starts hidden). Never set `tools:visibility="visible"` on the shimmer overlay in the real screen layout. Preview the skeleton by opening `skeleton_<screen>.xml`.
4. In the Activity/Fragment, create one `LoadStateController`:

```kotlin
loadStateController = LoadStateController(
    host = binding.root,
    skeleton = binding.shimmerScreen,
    content = binding.contentView,
    emptyView = binding.emptyView,   // optional
    errorView = binding.errorView    // optional
)
if (viewModel.uiState.value.data == null) {
    binding.contentView.isVisible = false
}
```

5. Map existing screen state to `LoadUiState`. Do not invent a new ViewModel state class just for shimmer. Call `render` only when the load phase changes:

```kotlin
when {
    data == null && isLoading -> {
        binding.contentView.isVisible = false
        controller.render(LoadUiState.Loading)
    }
    data == null -> controller.render(LoadUiState.Empty) // or Content, matching the old empty/error UI
    else -> controller.render(LoadUiState.Content(data))
}
```

6. Call `loadStateController?.release()` in `onDestroyView` **before** `super.onDestroyView()`.
7. Use `isVisible` for these constrained overlays. Do not use `setVisibleAnimated` on the shimmer or content views.

**List screens**

Prefer a hand-made `skeleton_<screen>.xml` that includes the real header plus a few item placeholders. `SkeletonListLayout` can repeat one `item_skeleton_*.xml` to fill the height:

```xml
<com.jaydippatel.common.presentation.shimmer.SkeletonListLayout
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    app:skeletonItemLayout="@layout/item_skeleton_row"
    app:skeletonColumns="1"
    app:shimmerAutoStart="false" />
```

**Reference implementation**

Weather Home is the live example: `fragment_home.xml` (`shimmerHome` + `skeleton_weather_home.xml`) and `HomeFragment.renderLoadState()`. Refresh keeps `refreshHome` visible. First load with no weather hides content and lets `LoadStateController` show the skeleton.

**Do not**

* Add another shimmer library or a second custom animator.
* Put Facebook `ShimmerFrameLayout` directly in feature layouts.
* Cover cached content with a skeleton.
* Add `shimmer_<screen>_*` dimens.
* Change domain, data, or DI to make shimmer work.

### Feature-Local Clean Architecture Structure

The calculator is the reference structure for new self-contained features under `:app`. Keep each feature inside one top-level feature package and separate its implementation by responsibility:

```
calculatorModule/
├── data/
│   ├── dao/          # Room DAOs
│   ├── model/        # Persistence/data models
│   └── repository/   # Repository implementations
├── domain/
│   ├── repository/   # Repository contracts
│   └── usecase/      # Business logic and pure use cases
├── presentation/
│   ├── adapter/      # RecyclerView adapters
│   ├── calculator/   # Calculator UI entry point and UI state
│   ├── history/      # History UI entry point and UI state
│   └── viewmodel/    # Feature ViewModels
└── FEATURE_SPEC.md   # Feature behavior and implementation contract
```

Apply the same `data` / `domain` / `presentation` separation to upcoming feature packages. Keep feature-specific code inside its feature boundary, make package declarations match their directories, and place shared app-wide components only in the existing common packages or `:common-base`.

### Calculator expression line (`CalculatorExpressionField`)

The expression is `CalculatorExpressionField` inside `HorizontalScrollView` (`scrollViewExpression`). `CalculatorUiState.cursor` is the caret. Keys call the ViewModel with the field selection; the field does not accept typed characters. `EvaluateExpressionUseCase` still owns the math. `%` is contextual: `200+10%` is `220`, `200×10%` is `20`, a bare `10%` is `0.1`.

Lessons from making the caret production-ready. Do not repeat these:

* A normal `EditText` opens the system keyboard. `showSoftInputOnFocus = false` plus hiding the IME after touch still flashes it. `CalculatorActivity` is `stateAlwaysHidden|adjustNothing`. The field returns no `InputConnection`. Do not set `onCheckIsTextEditor()` to false: that hides the caret.
* `inputType="none"` / `TYPE_NULL` also hides the caret. Keep a text input type, block key insertion, and let `KEYCODE_BACK` return false. Swallowing every key disables the system Back button while the field is focused.
* `View.setImportantForAutofill` is API 26. Guard it. minSdk is 24.
* Do not replace the whole line with `setText` on every key. That flashes the glyphs and restarts the caret. Patch only the changed characters. Do not clear every color span on a single digit.
* Do not scroll the `EditText` itself on every short entry. That shifts the whole line. Short text stays right-aligned at 40sp. When 40sp no longer fits, drop one step to 30sp. When it still overflows, `onMeasure` grows the field to the text width and `HorizontalScrollView` scrolls to the caret. A large trailing pad looks like a blank gap and clips the first visible digit. A 4dp caret pad is enough. On an empty screen the field must be at least the viewport width with `layout_gravity="end"`, or the caret opens on the left.
* Tap moves the caret only. No purple selection, no blue handles, no Cut/Copy/Share bar.
* Backspace: tap deletes the character or scientific token before the caret. Long press clears the expression and vibrates when the calculator Vibration switch is on (`LONG_PRESS`, with a `Vibrator` fallback). `VIBRATE` is already in the manifest.
* System Back closes an open calculator drawer first, then leaves the screen. The toolbar menu icon opens the drawer. It is not the system Back button.
* `+` on the calendar screen is unrelated: current month uses today, any other month uses the 1st at 9:00 AM.

`calendarModule` follows that split. `CalendarHiltModule` binds `DeviceCalendarRepository`. The month screen uses a calendar-specific header (month dropdown + today badge) because those controls do not fit `AppToolbar`'s icon slots. Tools → Calendar and the launcher Calendar shortcut open `CalendarActivity`. Alarm, World Clock, flashlight, and calculator routes are unchanged.

### Alarm Clock feature extras (`alarmclockModule`)

Voice-to-alarm is a **package** under `alarmclockModule/voice/` (not a new Gradle module). Isolation: scheduler, ringing, `AlarmReceiver`, and `EditAlarmViewModel` never import STT or parser internals.

```
alarmclockModule/voice/
├── domain/          # AlarmDraft, AmPm, Relative, LanguagePack, VoiceAlarmParser, SpeechToText
├── data/
│   ├── stt/         # AndroidStt (RecognizerIntent)
│   └── parser/      # EntityAlarmParser, Normalizer, LanguageDetector, English/Hindi/Hinglish packs
└── presentation/    # VoiceAlarmCoordinator, AlarmDraftMapper (draft → EditAlarm extras only)
```

* **Pipeline:** Alarm-tab `btnMic` on `AlarmClockActivity` → `RECORD_AUDIO` → `RecognizerIntent` (`ActivityResultContracts`) → parse transcript → `AlarmDraftMapper` extras → `EditAlarmActivity`. User still taps Confirm. Never call `SaveAlarmUseCase` from voice.
* **Mic UI:** `activity_alarm_clock.xml` already has `btnMic`. Show it on the Alarm tab only. Do **not** add a second mic in `AlarmFragment`.
* **Failed detect:** empty transcript or missing time / low confidence → toast `alarm_voice_didnt_catch` and **stay on the list**. Do not open Edit Alarm.
* **Days mapping:** save still rejects empty `days`. Mapper never leaves days empty: daily/`roz` → `Alarm.EVERY_DAY`; named days → those constants; tomorrow/`kal` → tomorrow’s weekday; no repeat words → next occurrence of that time as a single weekday. No `isTomorrow` field on `Alarm`.
* **Hilt:** bind `VoiceAlarmParser` / `SpeechToText` in `AlarmClockModule`. Shell uses `VoiceAlarmEntryPoint` instead of `@Inject` fields on the Activity.
* **Hilt/KSP + ViewBinding:** do not put `@Inject` constructor/fields on Activities that inflate generated `ActivityXxxBinding` (KSP `InjectProcessingStep` race). `@AndroidEntryPoint` + EntryPoint accessors is the pattern used for voice.
* **minSdk 24:** no `java.time` in this feature without core library desugaring. Voice days/next-occurrence use `Alarm.MONDAY`…`SUNDAY` and `Calendar`.
* **Compile:** TL compiles. Agents must not run Gradle assemble/test unless the TL asks.

### Default alarms (WakeX-style seed)

`AlarmLocalDataSource.seedDefaultsIfEmpty()` writes four presets (ids `9101`–`9104`) when the store is empty, when the old 3 titled seeds (`1`/`2`/`3`) are present, or when the four presets exist with **blank titles** (one-shot title backfill):

| Id | Time | Days | Enabled | Title |
| :--- | :--- | :--- | :--- | :--- |
| 9101 | 8:50 AM | `Alarm.MON_SAT` | on | Morning Alarm |
| 9102 | 9:00 AM | `Alarm.EVERY_DAY` | on | Workout Time |
| 9103 | 8:55 AM | `Alarm.MON_WED` | on | Client Meeting |
| 9104 | 12:00 AM | empty | off | Lunch Break |

Vibration off; default catalog sound. Empty-days preset is list-only until the user picks days (save still requires days).

---

## 4. Milestone & Task History Log

| Date | Milestone / Task | Key Changes / Deliverables | Status |
| :--- | :--- | :--- | :--- |
| **2026-12-22** | Shimmer loading system | Added shared shimmer in `com.jaydippatel.common.presentation.shimmer` using Facebook Shimmer `0.5.0`. Weather Home uses it for first load with no cached weather. Refresh keeps content. Hourly and Daily keep their original spinners. Common shimmer dimens only; screen sizes stay in skeleton XML. | **Implemented; awaiting user compile/verify** |
| **2026-12-17** | SMS settings screen | Added `SmsSettingsActivity`, opened from the inbox overflow menu. Default SMS, colored contacts, private vault, archive, scheduled messages, share, rate, version, and the placeholder privacy link are live. Language, quick OTP, after call, spam, bin, and starred show an in-progress toast. No theme row and no ads. | **Implemented; awaiting user compile/verify** |
| **2026-12-17** | Unsaved number profile | Recent **Info** opens `NumberProfileActivity`. Call, message, add or edit, copy, block, and delete history use existing contact, block, and call-log use cases. View Call History opens `CallHistoryActivity`. No ad. | **Implemented; awaiting user compile/verify** |
| **2026-12-17** | Dialer denial dialog | **Set Default App** opens the system `ROLE_DIALER` picker first. Shared `PermissionRequiredDialog` appears only after the user denies it, or the picker cannot launch. **Continue** asks again. | **Implemented; awaiting user compile/verify** |
| **2026-12-17** | Select contact | Messages new-message opens `SelectContactActivity`. Favorites, A–Z / `#`, search, send-to, phone keyboard, and the letter rail follow the reference picker. Group conversation collects two or more people and **Next** opens `CreateGroupActivity`, which saves through `CreateGroupUseCase`. Ads stay out. | **Implemented; awaiting user compile/verify** |
| **2026-12-17** | Home messages subtitle | `tvMessage` on the launcher Messages card shows the inbox unread total from `ObserveConversationsUseCase` while the home page is started, and rechecks the default SMS role plus `READ_SMS` on resume. Missing role or permission, or a zero total, shows "No unread messages". Archived, trashed, and private conversations stay out of the count. Card tap is unchanged. | **Implemented; awaiting user compile/verify** |
| **2026-12-17** | Dialer Recent screen | After `ROLE_DIALER` is granted, `SetDefaultDialerActivity` and `DialerEntryLauncher` open `DialerActivity`. Recent shows All, Missed, Incoming, and Outgoing, grouped by day, and places a call from the row button. Keypad, Contacts, search, and settings do not navigate yet. No Mobile/Work label, because `CallLogEntry` has no number type. | **Implemented; awaiting user compile/verify** |
| **2026-12-17** | Dialer entry launcher | Added `DialerEntryLauncher`, matching `SmsEntryLauncher`. The home Recent card calls `openDialer()`. Both role outcomes open `SetDefaultDialerActivity` until a dialer home exists. The dock phone icon is unchanged. | **Implemented; awaiting user compile/verify** |
| **2026-12-17** | Contact set-as-default gate | Added `SetDefaultDialerActivity` mirroring the SMS default-role screen. No ads and no bottom tabs. Later rows cover the dialer home and the denial dialog. | **Implemented; awaiting user compile/verify** |
| **2026-12-17** | AndroidX Biometric dependency | Added stable `androidx.biometric:biometric:1.4.0` to `libs.versions.toml` and `:app`. No prompt wiring yet. | **Configured** |
| **2026-12-15** | Tools App Library opens the app drawer | Tools → App Library calls `LauncherShellHost.openAppLibrary()`, which shows `AppDrawerFragment`. The launcher pager returns to the home page only after the drawer covers the screen, so the desktop is not laid out during the slide. | **Implemented** |
| **2026-12-15** | Calculator expression caret | `CalculatorExpressionField` shows a caret without the system keyboard. Inserts happen at the caret. Long lines drop from 40sp to 30sp, then the horizontal scroller follows the last character. Long-press backspace clears and vibrates. System Back is not swallowed. User confirmed the caret, long-line scroll, clear, vibration, and Back. | **Completed; user confirmed working** |
| **2026-12-15** | Quick Actions section UI | `QuickActionFragment` uses the same outer section card as Tools. Inside it: New Message (`ic_tool_msg`) and Schedule Message (`ic_clock_vector` tinted orange). Both cards and all six Tools cards share `bg_tool_item` and set color with `android:backgroundTint`. Clicks are not wired. | **UI only** |
| **2026-12-15** | Calendar reloads after the system editor | Returning from the system calendar re-reads the visible month and its neighbors, so an added, edited, or deleted event shows up. In-flight reads are dropped when a newer read starts. | **Implemented; awaiting user compile/verify** |
| **2026-12-15** | Calendar opens on the current month | The month pager was treating page 0 (three years before today, December 2023 when today is December 2026) as the selected month before the initial jump. Page changes are ignored until that jump finishes. Month picker dialog uses a 24dp corner radius, a filled current-month chip, and disabled year arrows at the ends. | **Implemented; awaiting user compile/verify** |
| **2026-12-15** | Calendar month swipe | Month chips stay in a fixed strip and glide to the selected month instead of rebuilding around it. The weekday row and date grid are one horizontal pager, so a sideways swipe changes month. Neighbor months are prefetched so the next page already has its events. | **Implemented; awaiting user compile/verify** |
| **2026-12-14** | Read-only device calendar | Added `calendarModule`: Sunday-first month grid, month strip, today jump, and up to two event chips per day from `CalendarContract.Instances`. First open shows an in-app permission dialog, then the system `READ_CALENDAR` prompt. Permanent denial opens app settings. **+** launches the system create-event screen; a chip opens that event in the system calendar. Tools → Calendar and the launcher Calendar shortcut open `CalendarActivity`. No ads, no local event storage, no `WRITE_CALENDAR`. | **Implemented; awaiting user compile/verify** |
| **2026-12-14** | Voice-to-alarm (Alarm tab mic) | Isolated `alarmclockModule/voice` package: STT → English/Hindi/Hinglish parser → `AlarmDraft` → Edit Alarm extras. Existing `btnMic` on Alarm tab only. User confirms; no auto-save; ringing/scheduler untouched. Failed/empty speech stays on list with toast. Loading Lottie dialog was tried then **removed**. Manifest `RECORD_AUDIO` + `RECOGNIZE_SPEECH` queries. | **Implemented; user confirmed working** |
| **2026-12-14** | Default alarm titles | Four WakeX presets keep times/days/ids `9101`–`9104` and now have titles (Morning Alarm, Workout Time, Client Meeting, Lunch Break). Untitled existing presets get titles on next seed pass. | **Implemented** |
| **2026-12-14** | Tools World Clock opens clock tab | Tools "World Clock" launches `AlarmClockActivity` with `EXTRA_START_PAGE` = clock, so `WorldClockFragment` is the selected page. Alarm still opens the alarm page. Calendar opened the alarm page until the read-only calendar milestone. Rotation keeps the page the user last selected. | **Implemented** |
| **2026-12-14** | Right drawer shared search bar | Added one non-editable "Search Apps" bar on `RightDrawerFragment`, under the page indicator and above the inner pager, so Dialer, Quick Action, and Tools share it. Tap and microphone both call `DrawerSearchRedirect` with the open `DrawerTab` and a voice flag. No search screen is opened yet. | **Implemented; destinations pending** |
| **2026-12-14** | Alarm list + New Alarm + Set Alarm (persist only) | Filled `AlarmFragment` with seeded cards, toggle, tap-to-edit, long-press delete via `GenericPopupMenu`. Added `EditAlarmActivity` (time wheels, Mon–Fri default, block save if no days, label, sound row, snooze dialog, vibrate switch) and `AlarmSoundActivity` (reference mp3s + Silent, Add New Sound toast). DataStore JSON persistence; no `AlarmManager`/boot yet. FAB on Alarm tab opens New Alarm. | **Implemented; awaiting user compile/verify** |
| **2026-12-12** | World Clock (Alarm Clock shell, Phase 1) | Added `alarmclockModule` with calculator-style layers. Host `AlarmClockActivity` (Alarm placeholder tab + Clock tab + FAB). Clock tab matches product design: centered analog clock, digital local time with green seconds, timezone/date, city cards with compact offset. Persistence is DataStore JSON; cities from `TimeZone.getAvailableIDs()`. Select City is single-radio + confirm. Long-press delete via `GenericPopupMenu`. No launcher/tools wiring. Alarm scheduling out of scope. User refined majority of UI/clock drawing after initial pass. | **Completed; user confirmed working** |
| **2026-12-12** | Scientific Calculator + Layered Package Structure | Added standard/scientific keypad switching, scientific expression parsing, Deg/Rad persistence, scientific unit tests, and reorganized `calculatorModule` into feature-local `data`, `domain`, and `presentation` layers. Established this structure as the template for upcoming self-contained features. | **Completed; user confirmed working** |
| **2026-12-12** | GenericPopupMenu + History Long-Press | Added reusable `GenericPopupMenu` / `PopupMenuItem` in `presentation/common` with dynamic row inflation and `AppIconPopupMenu`-parity placement/animation. Wired calculator `HistoryActivity`/`HistoryAdapter` long-press and chevron to Copy / Share / Delete. | **Completed** |
| **2026-12-12** | Basic Calculator Module | Implemented self-contained `CalculatorModule` containing a pure-Kotlin recursive descent math parser with smart parentheses and percentage logic, dynamic operator green colorization, haptic and audio keyboard feedback, Room DB history logs, Left Navigation Drawer settings, custom options popup (Copy, Share, Delete), and connected launcher desktop key tools click routing. | **Completed** |
| **2026-12-09** | Reusable AppToolbar Standardization | Implemented standard compound view `AppToolbar` with default back icon and automatic back-press handling. Applied to `FlashLightActivity` and documented as the default toolbar standard for activities. | **Completed** |
| **2026-12-09** | Custom Tab Indicator & 3-Tab System | Implemented `CustomTabIndicatorView` with dynamic dot/label states and directional gradient arrows (`ic_tab_arrow_left`, `ic_tab_arrow_right`), `TabContainerFragment` with `ViewPager2`, and 3 placeholder fragments (`DialerFragment`, `QuickActionFragment`, `ToolsFragment`). Verified via successful build (`:app:assembleDebug`). | **Completed** |
| **2026-11-27** | Dagger Hilt & Knowledge Base Initialization | Configured Hilt 2.60.1 with KSP, `@HiltAndroidApp` in `LiveWeatherApp`, `@AndroidEntryPoint` in `MainActivity`, and initialized `PROJECT_KNOWLEDGE_BASE.md`. | **Completed** |
| **2026-11-27** | Room Database Integration | Integrated Room 2.8.5 with KSP, created `AppDatabase`, `WeatherDao`, `WeatherEntity`, and `DatabaseModule` for Hilt DI. | **Completed** |
| **2026-11-27** | Package Structure Refactoring | Reorganized project packages into `core`, `data/local`, `di`, and `presentation/home`. | **Completed** |
| **2026-11-27** | Color Scheme Integration | Added project color schema (`primary`, `text`, `sub_text`, `dark`, `gray_1..5`, `cta_1..2`) to `colors.xml`. | **Completed** |
| **2026-11-27** | XML Typography Design System | Built dimension tokens scale (`dimens.xml`) and complete `[FontWeight][Color][Size]` styling system (`styles.xml`). | **Completed** |
| **2026-11-27** | Design System Migration to `:common-base` | Converted `:common-base` to `com.android.library`, moved styling resources (`colors`, `dimens`, `styles`, `themes`, `fonts`, `font_certs`, `preloaded_fonts`) to `:common-base`, wired `implementation(project(":common-base"))` in `:app`. | **Completed** |
| **2026-11-27** | DataStore Preferences & `BaseActivity` | Added `AppPreferences`, `AppPreferencesImpl`, `PreferenceModule`, and `BaseActivity<VB>` (with `@Inject appPreferences`, edge-to-edge, insets, system bar theming, back press handling, toast/snackbar) in `:common-base`. Migrated `MainActivity`, `SplashActivity`, and `ObPermissionActivity` to extend `BaseActivity`. Added `PrimaryButton` style, `primary_light`/`track_color`, and onboarding strings. | **Completed** |
| **2026-11-27** | Language Selection Screen | Implemented Clean Architecture + MVVM Language screen (`AppLanguage`, `LanguageRepository`, `GetLanguagesUseCase`, `SaveLanguageUseCase`, `LanguageRepositoryImpl`, `RepositoryModule`, `LanguageViewModel`, `LanguageAdapter` with DiffUtil payload, `LanguageActivity` with `AppCompatDelegate.setApplicationLocales`). Added circular vector flags, radio/check drawables, `activity_language.xml`, and `item_language.xml`. Verified via `:app:assembleDebug`. | **Completed** |
| **2026-11-27** | Splash Screen & `launchActivity` Extension | Added `launchActivity<T>(finishCurrent, Bundle.() -> Unit)` in `:common-base` (`ActivityExtensions.kt`). Implemented `SplashViewModel` (2s progress 0→100) + `SplashUiState` + `SplashActivity` redirecting to `ObPermissionActivity`. Added `@AndroidEntryPoint` to `SplashActivity` and `ObPermissionActivity`. Set `SplashActivity` as `LAUNCHER` in `AndroidManifest.xml`. Verified via `:app:assembleDebug`. | **Completed** |
| **2026-11-27** | Onboarding Permission CTA Navigation | Wired `btnSetAsHomeApp` CTA in `ObPermissionActivity` to redirect directly to `LanguageActivity` via `launchActivity<LanguageActivity>(finishCurrent = true)` (default home app permission system deferred). Verified via `:app:assembleDebug`. | **Completed** |
| **2026-11-27** | Location Permission Screen | Implemented `LocationPermissionActivity`, `LocationPermissionViewModel`, `LocationPermissionUiState`, `activity_location_permission.xml`, and `ic_my_location.xml`. Added `ACCESS_FINE_LOCATION` & `ACCESS_COARSE_LOCATION` to `AndroidManifest.xml`, handled full runtime permission flow (granted, rationale snackbar, permanent denial settings dialog), and wired `LanguageActivity` → `LocationPermissionActivity` → `MainActivity`. Verified via `:app:assembleDebug`. | **Completed** |
| **2026-11-27** | Retrofit Networking Setup | Configured Retrofit `2.11.0`, Gson Converter, and OkHttp Logging Interceptor `4.12.0` in `libs.versions.toml` and `:app`. Enabled `buildConfig = true` with `BuildConfig.BASE_URL`, added `INTERNET` & `ACCESS_NETWORK_STATE` permissions, and created `NetworkModule` (`@Singleton` providers for `Gson`, `HttpLoggingInterceptor`, `OkHttpClient`, `Retrofit`). | **Completed** |
| **2026-11-27** | Search Location Screen | Implemented Clean Architecture + MVVM Search Location feature modeled on WeatherAPI Location schema (`LocationDto`, `LocationSearchItem`, `RecentSearchEntity` + `RecentSearchDao` in `AppDatabase` v2, `LocationSearchRepository` + `LocationSearchRepositoryImpl`, 4 use cases, `SearchLocationViewModel` with 250ms debounce, `RecentSearchAdapter`, `LocationResultAdapter`, `SearchLocationActivity`, `activity_search_location.xml`, `item_recent_search.xml`, `item_location_result.xml`). Wired `LocationPermissionActivity` `"Search Manually"` → `SearchLocationActivity` → `MainActivity`. | **Completed** |
| **2026-11-27** | WeatherAPI Search Integration | Configured WeatherAPI `BASE_URL` (`https://api.weatherapi.com/v1/`) and `WEATHER_API_KEY` in `BuildConfig`. Added `@ApiKeyInterceptor` in `NetworkModule` and `WeatherApiService` (`GET search.json` returning `List<LocationDto>`). Wired `LocationSearchRepositoryImpl` to `search.json` with `CircularProgressIndicator` loading state and Snackbar error handling. | **Completed** |
| **2026-12-02** | WeatherAPI Gradle Property Configuration | Removed the WeatherAPI base URL and key from `app/build.gradle.kts`; build reads `BASE_URL` and `WEATHER_API_KEY` from the local project `gradle.properties`, which is Git-ignored. Added `gradle.properties.example` with the non-secret setup template. | **Completed** |
| **2026-12-02** | Gradle-Configured App Version | Moved app `VERSION_NAME` and positive integer `VERSION_CODE` into project-local Gradle properties and wired them into Android `defaultConfig`. | **Completed** |
| **2026-12-03** | WeatherAPI Request Protection | Centralized API protection settings in `ApiProtectionConfig`: 20-minute forecast TTL, in-flight identical forecast deduplication, 2-minute per-query home refresh cooldown, 400ms search debounce, two-decimal coordinate normalization, and a 60-requests/minute cap for `api.weatherapi.com` REST requests only. Map tiles bypass the REST rate cap and use a separate dispatcher with a four-per-host concurrent request limit; API-key injection and debug logging are restricted to keep credentials out of logs. | **Completed** |
| **2026-12-03** | Weather Alert Request Cache | Added a centralized five-minute in-memory alert cache and per-query in-flight request deduplication to the singleton alert repository. Failed requests are not cached, and coroutine cancellation is rethrown. | **Completed** |
| **2026-12-02** | Rate Us Dialog Frontend | Added a standalone `RateUsDialogFragment` and XML layout using the supplied illustration, five-star artwork, and arrow. The close button dismisses the dialog; rating actions and app-flow triggers remain unwired. | **Frontend only** |
| **2026-11-27** | Home Screen & Forecast Integration | Added `BaseFragment<VB>` in `:common-base`, Coil `2.7.0`, and `fragment-ktx:1.8.6`. Implemented WeatherAPI `forecast.json` (`ForecastResponseDto`, `WeatherModels`, `WeatherRepository`, `WeatherRepositoryImpl`, `GetWeatherForecastUseCase`). Built `MainActivity` with `BottomNavigationView` (Home, Hourly, Daily, Radar), `HomeFragment`, `HomeViewModel`, `HomeUiState`, `HourlyForecastAdapter`, `DailyForecastAdapter`, `PlaceholderTabFragment`, and all weather/hero/detail vector drawables. | **Completed** |
| **2026-11-28** | Weather Alerts Notification Dialog | Added `POST_NOTIFICATIONS` permission in `AndroidManifest.xml`. Created `dialog_notification_permission.xml` (using `@drawable/notification_illustration`) and `NotificationPermissionDialogFragment` (reusable `@AndroidEntryPoint` `DialogFragment` with Android 13+ runtime permission request and `AppPreferences` persistence). Triggered once on first launch in `HomeFragment`. | **Completed** |
| **2026-11-28** | Language-Based Onboarding Skip | Replaced `is_onboarding_completed` with `is_language_selected` in `LanguageRepositoryImpl` (`saveSelectedLanguageCode`). `SplashViewModel` checks `is_language_selected` after the 2s splash timer to route returning users directly to `MainActivity` without showing onboarding/language again. | **Completed** |
| **2026-11-28** | First-Time-Only Location Onboarding | Added `is_location_onboarding_shown` in `AppPreferences`. `LocationPermissionViewModel` marks it `true` on grant or `"Search Manually"`, and `SplashViewModel` routes to `LocationPermissionActivity` only if not yet shown. | **Completed** |
| **2026-11-28** | `BaseActivity` Window Insets Padding Fix | Fixed `setupWindowInsets()` in `BaseActivity.kt` to preserve initial XML root padding (`initialLeft + systemBars.left`, etc.) instead of overwriting it with `0`. | **Completed** |
| **2026-11-28** | Home Sunrise/Sunset, Radar & Air Quality Cards | Added `Sunrise & Sunset` (`astro` + day length, using `@drawable/ic_sunrise`), `Weather Radar` (RainViewer `weather-maps.json` + OSM tile preview + LIVE badge), and `Air Quality` (`aqi=yes`, EPA AQI ring & status) to `HomeFragment`, `ForecastResponseDto`, `WeatherModels`, `WeatherApiService`, `WeatherRepositoryImpl`, and `fragment_home.xml`. | **Completed** |
| **2026-11-28** | Home WeatherMap Location Marker Fix | Applied the radar preview's calculated tile-relative longitude and latitude fractions to the target dot's ConstraintLayout biases so the marker follows the selected city's coordinates. | **Completed** |
| **2026-11-28** | WeatherMap Feature (Home Screen) | Added the Home screen's separate RainViewer weather-map preview, current-location marker, and LIVE badge. The dedicated Radar tab implementation is tracked separately below. | **Completed** |
| **2026-11-28** | Manage Cities | Added the Clean Architecture-backed Manage Cities flow with Room-persisted ordered unique cities, default-city selection/fallback, reorder/remove, separate city-search and add-success screens, and 30-minute cached WeatherAPI forecast summaries. Existing onboarding `SearchLocationActivity` remains unchanged. Verified with app unit tests and debug APK assembly. | **Completed** |
| **2026-11-30** | Weather Alert Module | Implemented Clean Architecture + MVVM Weather Alert screen (`AlertsResponseDto`, `WeatherApiService.getWeatherAlerts` via `GET alerts.json`, `AlertRepository`, `AlertRepositoryImpl`, `GetWeatherAlertsUseCase`, `WeatherAlertActivity`, `WeatherAlertViewModel`, `WeatherAlertUiState`, `WeatherAlertAdapter`, `activity_weather_alert.xml`, `item_weather_alert.xml`). Expanded `WeatherAlert` domain model and `AlertItemDto` with `desc`, `instruction`, `severity`, and AM/PM time formatting. Registered in `AndroidManifest.xml`. | **Completed** |
| **2026-12-01** | Background Weather Notifications (WorkManager) | Integrated WorkManager `2.10.0` + `hilt-work:1.2.0` (`Configuration.Provider` in `LiveWeatherApp`, removed default `WorkManagerInitializer` in `AndroidManifest.xml`). Created `WeatherNotificationHelper` (2 channels + deep links), `WeatherNotificationScheduler`, and the weather notification workers; wired `NotificationsActivity` with live scheduling + permission prompt on toggle. Workers use the user's saved selected-city query; if none is configured, they skip the notification rather than falling back to a hardcoded city. | **Completed** |
| **2026-12-02** | Fixed-Time, Single-Request Weather Notifications | Replaced separate alert and daily-forecast schedules with one tagged WorkManager check at each configured local-time slot (currently 08:00, 11:43, 20:00). The shared worker calls `forecast.json` once with `alerts=yes`, then uses that response for daily forecast and general/severe alert notifications; notification alert parsing no longer makes a separate `alerts.json` request. The in-app Weather Alerts screen continues to use `alerts.json`. Custom collapsed and expanded RemoteViews layouts distinguish normal and severe alerts and show forecast temperatures, condition, and matching weather artwork. The daily forecast notification shows current condition, location, current temperature, high/low, and configurable Hourly/Daily/Settings/Radar action slots; reorder actions in `ForecastNotificationActions.ordered`. The weather artwork is shown once in the custom content, not again as the system large icon. Legacy queued workers are retained as no-op migration shims; app/settings sync cancels their pending work. All three notification settings default to enabled. Debug logging uses `WeatherNotificationWorker` and `WeatherNotificationScheduler`; shared work uses tag `tag_weather_notification_checks`. `AppLogger.d`/`AppLogger.e` output is debug-build-only. | **Completed** |
| **2026-12-01** | End-to-End Onboarding & Permission Flow | Refactored initial onboarding: Splash 2s timer ➔ ObPermissionActivity ➔ LanguageActivity (with system Back press default language fallback) ➔ LocationPermissionActivity ("Use Location" with "Allow Always", custom `dialog_background_location_rationale.xml` for "While using app" foreground-only, "Don't Allow" redirecting to "Choose your location", and "Search Manually" redirection). Handled `onResume` return from Settings. Verified via `:app:assembleDebug`. | **Completed** |
| **2026-12-01** | Location Permission Denial Recovery | After a previous foreground-location permission request, tapping "Use My Location" when Android no longer shows its rationale opens app Settings; otherwise the permission request is retried. Existing granted-background path continues directly to the app without showing the background rationale. | **Completed** |
| **2026-12-01** | MapLibre + WeatherAPI Radar Forecast | Replaced only the Radar-tab placeholder with an isolated MapLibre screen using OpenFreeMap light/dark/grayscale styles and WeatherAPI precipitation forecast, temperature, wind, and pressure tiles. Added an hourly UTC timeline/playback capped at 72 hours, location search/recenter, and documented provider/source attribution. The layer/theme sheet has selectable map previews and layer cards; the map footer has layer chips, an hourly timeline, and a layer-aware legend: precipitation intensity plus approximate WeatherAPI scale ticks for temperature (°C), wind (m/s), and pressure (hPa). WeatherAPI's map tiles are forecasts, not observed radar; no snow or UV map layers are exposed. Satellite imagery remains out of scope. Existing Home RainViewer preview and normal search behavior remain unchanged. | **Implemented; user confirmed working** |
| **2026-12-09** | Onboarding Default-Home Foreground Guard | Added `SetupHomeGuard` and `SetupLockService` (`specialUse` foreground service with full-screen intent notification) in `:launcher` and wired them into `ObPermissionActivity` so Home and Recents presses re-foreground the setup screen until `ROLE_HOME` is granted (while allowing the system home picker and legal links). | **Completed** |

### Radar Feature Boundary and Removal

The Radar map is a feature-scoped integration: MapLibre is used only by `presentation/radar`, provider tile URLs are built in `data/radar`, and the layer identifiers are in `domain/model/RadarWeatherLayer.kt`. To remove the experiment, remove the Radar route/import from `MainActivity`, the MapLibre catalog/dependency entries, the `presentation/radar` and `data/radar` feature files/layouts, and Radar-only strings/tests. Also remove the opt-in Radar result contract from `SearchLocationActivity`; preserve its normal city-search path. Do not remove the Home screen's separate RainViewer preview or WeatherAPI forecast API integration.

---

## 5. Guidelines for Future Agents

1. **Always Consult This Knowledge Base:** Before making architectural or structural changes, review existing conventions.
2. **Update After Milestones:** Whenever a new feature, module, or architecture component (Retrofit, Jetpack Compose, etc.) is added, update Section 2, 3, and 4 accordingly.
3. **Strict Compliance:** Adhere to SOLID principles, UDF, and zero-assumption planning workflow.
4. **Design System Ownership:** All shared styling resources (colors, typography, themes, fonts) live in `:common-base`. The `:app` module should **not** duplicate these resources.
5. **DRY & Scope Functions:** Avoid receiver redundancy and repetitive code. Always utilize Kotlin scope functions (`with`, `apply`, `run`, `let`) when operating on objects or ViewBinding instances. Do **not** repeat `binding.` on every line in an Activity/Fragment. Wrap the block in `with(binding)` / `binding.apply` (and nest `view.apply` for a single view). Qualify the host with `this@ActivityName` only when the receiver is ambiguous. Wrong: `binding.tabAlarm.setOnClickListener { binding.vpAlarmClock.currentItem = 0 }`. Right: `with(binding) { tabAlarm.setOnClickListener { vpAlarmClock.currentItem = 0 } }`.
6. **Ask Before Assuming:** If there is any ambiguity in requirements, design decisions, or scope — ask the TL before implementing.
7. **Never Overwrite User Modifications Uninspected:** Always read the current state of a file using the `Read` tool before performing any replacements or modifications. This prevents overwriting recent user improvements, customizations, or package naming structures.
8. **Leverage Pre-existing Solutions First (DRY):** Always research and reuse pre-existing framework utilities, base-class features (e.g., `BaseActivity`'s native status/navigation-bar insets handler), or extension functions instead of duplicating logic or writing conflicting custom handlers.
9. **Reuse Custom Platform Components (Switches & Widgets):** Always analyze existing setting layout structures (such as `activity_drawer_setting.xml`) to identify and reuse custom custom-styled widgets (such as `<Switch style="@style/Widget.Launcher.Switch">`) instead of declaring standard platform switches. This keeps the application layout and theme perfectly unified.
10. **Reuse GenericPopupMenu for Contextual Menus:** For new long-press / overflow option menus, use `presentation.common.GenericPopupMenu` with `PopupMenuItem` instead of creating one-off `PopupWindow` layouts. Keep destructive/destructive-looking rows configurable via optional tint colors when needed.
11. **Feature-Local Layering:** Structure new self-contained features like `calculatorModule`: `data` owns DAOs, data models, and repository implementations; `domain` owns repository contracts and use cases; `presentation` owns activities/fragments, UI state, adapters, and ViewModels. Package declarations must mirror physical directories, and feature-specific classes must not leak into unrelated root packages.
12. **No Redundant ViewBinding Access:** In `alarmclockModule` and all future screens, treat repeating `binding.foo` / `binding.bar` as a style defect. Setup and `render` methods should use `with(binding) { ... }` (or `with(binding.child)` when only one child is updated) as a **block that returns Unit** — do not use `override fun onCreated(...) = with(binding)` if the last line is `launch {}` (`Job` is not `Unit`).
13. **RecyclerView adapter name clash:** Never name a class property `adapter` and then write `recyclerView.apply { adapter = adapter }`. Inside `apply`/`with` that receiver is the RecyclerView, so that assigns `null` to itself. Use a distinct property (`listAdapter`) and set `rvXxx.adapter = listAdapter` (or `this@Host.listAdapter`). TL caught this on World Clock / Select City / Alarm list.
14. **TL compiles:** Do not run Gradle assemble/test unless the TL asks. Implementation stays in source; compile is the TL’s job.
15. **No `@Inject` on ViewBinding Activities:** Hilt/KSP can race on generated `ActivityXxxBinding`. Keep `@AndroidEntryPoint` and use `EntryPointAccessors` / constructor-injected ViewModels instead of field-injecting into those Activities.
16. **Voice isolation:** Alarm scheduling and ringing must not import `voice` parser/STT. Prefill Edit Alarm via extras only. Do not add a mic on `AlarmFragment`. Failed detect must not open the editor.
17. **Calculator caret:** Follow the `Calculator expression line` notes in Section 3. Do not put the expression back on a normal `EditText`, `inputType="none"`, or an `EditText` that scrolls itself on every key. Do not consume `KEYCODE_BACK`. Long-press backspace clears. `setImportantForAutofill` stays behind an API 26 check.
18. **Animated Visibility (`setVisibleAnimated`):** For `WRAP_CONTENT` container, empty/error, and tray visibility transitions in Activities, Fragments, and BottomSheets, use `View.setVisibleAnimated(...)` (`com.jaydippatel.common.extension`). Do **not** use `setVisibleAnimated` on `0dp` (`MATCH_CONSTRAINT`) views, fixed-size views (like `FloatingActionButton` or icons), or recycled `RecyclerView.ViewHolder` items, because `expandAnimated` measures with `UNSPECIFIED` height and resets `layoutParams.height = WRAP_CONTENT`.
19. **No `selectableItemBackground`:** Do **not** use `android:background="?attr/selectableItemBackground"` (or `?attr/selectableItemBackgroundBorderless`) anywhere in XML layouts.
20. **Plan, then wait for approval:** Before changing feature code or implementing a new behavior, give the TL a concrete plan (what changes, which files, how data moves, edge cases, and anything that needs a domain/data/DI change). Start that work only after the TL approves the plan. Do not treat the request to investigate or “make it real” as approval to edit. Updating this knowledge base when the TL asks for a rule is allowed in the same turn as the plan.
21. **Reuse the shimmer system:** For a first load with no content, follow **Shimmer Loading System** in Section 3. Use `ShimmerLayout` + `LoadStateController`. Do not add shimmer to a screen unless that screen needs it. Keep Android Studio preview showing the real layout, not the skeleton overlay. Do not add per-screen shimmer dimens.
