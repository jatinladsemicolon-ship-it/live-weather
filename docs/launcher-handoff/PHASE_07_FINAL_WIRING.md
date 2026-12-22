# Phase 7 — Final Wiring & Smoke Test

## Scope
Connect the `:launcher` module to `:app`, register as the system launcher, and verify end-to-end behavior.

---

## 7A — AndroidManifest.xml (`:launcher` module)

Add to `launcher/src/main/AndroidManifest.xml`:

```xml
<activity
    android:name=".LauncherHostActivity"
    android:exported="true"
    android:launchMode="singleTask"
    android:windowSoftInputMode="adjustResize"
    android:theme="@style/Theme.Launcher">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.HOME" />
        <category android:name="android.intent.category.DEFAULT" />
    </intent-filter>
</activity>

<activity
    android:name=".LauncherActivity"
    android:exported="true"
    android:launchMode="singleTask"
    android:theme="@style/Theme.Launcher" />

<receiver
    android:name=".receivers.PackageChangeReceiver"
    android:exported="false" />
```

Theme `Theme.Launcher` defined in `res/values/themes_launcher.xml`:
```xml
<style name="Theme.Launcher" parent="Theme.MaterialComponents.DayNight.NoActionBar">
    <item name="android:windowBackground">@android:color/black</item>
    <item name="android:windowTranslucentStatus">true</item>
    <item name="android:windowTranslucentNavigation">true</item>
</style>
```

---

## 7B — `:app` build.gradle.kts

Add launcher dependency:
```kotlin
implementation(project(":launcher"))
```

---

## 7C — Remove Duplicate HOME intent from `:app`

In `app/src/main/AndroidManifest.xml`, remove (or keep but verify only one is registered):
```xml
<!-- Remove this if present in :app MainActivity intent-filter -->
<category android:name="android.intent.category.HOME" />
```

The HOME intent-filter must live only in `:launcher`'s `LauncherHostActivity`.

---

## 7D — Smoke Test Checklist

Run on a physical device or emulator with `:app` installed:

| Test | Expected |
|------|----------|
| Press Home | "Choose launcher" dialog appears (or Live Weather selected directly) |
| Select Live Weather | Setup flow starts at LAUNCHER_PERMISSION |
| Grant ROLE_HOME | Advances to LANGUAGE step |
| Complete LANGUAGE → LOCATION → MAIN_INTRO | Reaches COMPLETED, `LauncherHostActivity` opens |
| `LauncherHostActivity` default | Page 0 (DesktopPageFragment) shown |
| Swipe left | Page 1 (AppFolderFragment) shown |
| Swipe right from Page 0 | `MainFragment` (weather tabs) opens |
| Press Home from weather | Returns to `LauncherHostActivity` Page 0 |
| Swipe up | `AppDrawerFragment` slides in |
| Swipe down in drawer | Drawer closes |
| Search in drawer | Filters app list |
| Long-press icon | Popup menu shows (Open / Info / Uninstall) |
| Drag icon onto icon | Creates a folder |
| AppFolder news feed | Articles load from RSS |
| WiFi toggle | Toggles WiFi (or shows settings on API 29+) |
| Bluetooth toggle | Toggles Bluetooth |
| Flashlight toggle | Toggles torch |
| Games folder | Opens Chrome Custom Tab for game URL |

---

## 7E — Post-launch Tasks (Nice-to-have)

- Replace placeholder `android.R.drawable.ic_menu_gallery` in `GamesFolder.kt` with real `img_game1–9.webp` assets
- Add dark mode theme variants in `values-night/themes_launcher.xml`
- Localization: add translated strings for all `strings_launcher.xml` entries
- ProGuard: validate release build with `:app:assembleRelease`

---

## Completion Criteria
- `./gradlew :app:assembleDebug` passes
- Smoke test items all pass on emulator API 30+
- Phase 7 checkboxes updated in `00_MASTER_STATUS_AND_PLAN.md`
