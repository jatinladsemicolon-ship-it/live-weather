# Live Weather Copilot Instructions

## Project shape

- Android application split into `:app` and `:common-base`.
- `:app` contains the product features and is the only application module:
  `core`, `data`, `domain`, `presentation`, `di`, `notification`, and `worker`.
- `:common-base` owns shared ViewBinding/BaseActivity/BaseFragment infrastructure,
  DataStore preferences, launch extensions, resources, themes, and typography.
- The app uses Kotlin, XML layouts, ViewBinding, Dagger Hilt, Kotlin Coroutines,
  Retrofit/Gson/OkHttp, Room, DataStore Preferences, WorkManager, and MapLibre.
- Gradle is Kotlin DSL with a version catalog at `gradle/libs.versions.toml`.
  Plugins and libraries must be added to the catalog before use in module scripts.
- This repository is currently XML + ViewBinding; do not introduce Jetpack Compose
  unless explicitly approved for a migration or feature.

Consult `PROJECT_KNOWLEDGE_BASE.md` before architectural or structural changes.
It is the repository's existing AI-agent and design-system guide.

## Build and test commands

The app build requires local `gradle.properties` entries:
`BASE_URL`, `WEATHER_API_KEY`, `VERSION_NAME`, and `VERSION_CODE`.
Use `gradle.properties.example` as the template; never commit real API credentials.

- Build debug APK: `./gradlew :app:assembleDebug`
- Build all modules: `./gradlew assembleDebug`
- Run app unit tests: `./gradlew :app:testDebugUnitTest`
- Run all JVM unit tests: `./gradlew testDebugUnitTest`
- Run one app test class:
  `./gradlew :app:testDebugUnitTest --tests "com.jaydippatel.liveweather.presentation.weather.WeatherConditionIconMapperTest"`
- Run Android Lint:
  `./gradlew lint` or `./gradlew :app:lintDebug`
- Run instrumented tests:
  `./gradlew :app:connectedDebugAndroidTest`
- Clean build:
  `./gradlew clean`

## Architecture and data flow

Follow the existing presentation -> domain -> data dependency direction:

- `presentation/`: Activities, fragments, ViewModels, UI state, RecyclerView
  adapters, and feature-specific XML binding code.
- `domain/`: repository interfaces, use cases, and domain models. Use cases should
  expose repository operations as `Result` or `Flow` and remain Android-independent.
- `data/`: Retrofit DTOs/API service, Room entities/DAOs/database, repository
  implementations, and feature data adapters such as radar tile URL construction.
- `di/`: Hilt modules that bind repository interfaces and provide database/network
  dependencies.
- `worker/` and `notification/`: WorkManager jobs and notification scheduling.

ViewModels use `@HiltViewModel` constructor injection and `viewModelScope`.
Mutable UI state is normally `MutableStateFlow`; expose read-only `StateFlow`.
Use `MutableSharedFlow`/`SharedFlow` for one-off events such as load errors.
Activities/fragments that receive Hilt injection use `@AndroidEntryPoint`.
The application class is `LiveWeatherApp` with `@HiltAndroidApp`.

Fragments and Activities inherit the generic base classes in `:common-base`.
ViewBinding must be accessed through `binding` in lifecycle-safe code. BaseFragment
clears `_binding` in `onDestroyView`; lifecycle collectors should use
`repeatOnLifecycle(Lifecycle.State.STARTED)` or `viewLifecycleOwner`.

## Networking and local state

- `NetworkModule` provides Retrofit, OkHttp, Gson, and `WeatherApiService`.
- The API key interceptor is qualified with `@ApiKeyInterceptor` and appends the
  key only for WeatherAPI requests. Http logging is BODY in debug and NONE in release.
- `BuildConfig.BASE_URL` and `BuildConfig.WEATHER_API_KEY` come from local
  `gradle.properties`; do not hardcode a key or add it to source-controlled files.
- Repository implementations convert DTOs/entities to domain models. Keep DTO and
  entity classes out of `domain/`.
- `AppDatabase` is Room schema version 3. Add migrations for production Room schema
  changes; do not silently fall back to destructive recreation unless explicitly requested.
- Shared preference access uses `AppPreferences` from `:common-base`, backed by
  Jetpack DataStore. Add preference keys beside the feature's existing constants.

## UI conventions

- Shared resources and design tokens live in `:common-base/src/main/res`.
  App feature resources belong in `app/src/main/res`.
- Use the existing Material 3 theme and named typography styles from
  `:common-base` (for example weight/color/size combinations and `PrimaryButton`)
  rather than duplicating styles.
- RecyclerView adapters should keep item rendering local to the adapter and avoid
  application-wide static state.
- Preserve lifecycle-safe binding access and cancellation behavior when modifying
  Activities/fragments. Collect active UI flows only while the view is STARTED.
- Use `Result`/sealed state patterns already present for async failures and one-off
  ViewModel events. CancellationException must be rethrown in coroutine handlers.

## Feature boundaries

- Radar UI is under `presentation/radar`, tile URL construction under
  `data/radar`, and supported layer identifiers under `domain/model`.
  MapLibre-specific code belongs in the Radar feature, not common repositories.
- Weather display unit/clock formatting is centralized in
  `presentation/settings/WeatherDisplayFormatter.kt` and
  `WeatherDisplaySettings.kt`.
- Saved-city policy and ordering logic is domain-owned under
  `domain/model/SavedCityPolicy.kt` and the saved-city use cases.
- Notification scheduling and worker behavior is feature-specific: inspect
  `notification/` and `worker/` together before changing scheduling or alert rules.
