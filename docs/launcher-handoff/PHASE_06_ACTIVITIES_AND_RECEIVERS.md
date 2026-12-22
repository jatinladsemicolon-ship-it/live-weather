# Phase 6 — Activities, Receivers & Setup Wiring

## Scope
Port the host activities, package receiver, and wire the setup/onboarding flow.

---

## 6A — Activities

### LauncherHostActivity
**Reference:** `LauncherHostActivity.kt`
**Target:** `LauncherHostActivity.kt` (root package `com.jaydippatel.launcher`)

The thin host that inflates `activity_launcher.xml` and instantiates `HomeShellActivity` logic.
In the ported version, this IS the main launcher activity registered with `CATEGORY_HOME`.

Responsibilities:
- Hosts the `ViewPager2` with `HomePagerAdapter` (Page 0 = Desktop, Page 1 = AppFolder)
- Manages `AppDrawerFragment` slide-in/out (overlaid, not a pager page)
- Intercepts back press: if drawer open → close drawer; else stay (home key behavior)
- On first launch → delegates to `SetupFlowLauncher.startNextStep()`
- Exposes `fun openMainFragment()` and `fun isAllAppsOpen(): Boolean`
- Swipe-right on Page 0 → `openMainFragment()` or resume onboarding

### HomeShellActivity
**Reference:** `HomeShellActivity.kt` (700+ lines)
**Target:** Merge into `LauncherHostActivity.kt`

The reference splits concerns across both; for simplicity, all logic goes in one activity.
Key logic blocks to merge:
- `HomePagerAdapter` setup
- Swipe-right override (virtual PAGE_MAIN=-1)
- `HomeGestureHintsController` lifecycle
- `PackageChangeReceiver` register/unregister
- `SetupStateValidator.validate()` on resume
- Window flags (transparent status bar, edge-to-edge)

### LauncherActivity
**Reference:** `LauncherActivity.kt`
**Target:** `LauncherActivity.kt`

Thin launcher entry point. Checks `SetupStateValidator`:
- If setup not complete → start `SetupFlowLauncher.startNextStep()` via intent
- If complete → start `LauncherHostActivity`

---

## 6B — ObPermissionActivity Modification (in `:app`)

**File:** `app/src/main/java/com/jaydippatel/liveweather/presentation/permissions/ObPermissionActivity.kt`

Add `ROLE_HOME` request alongside existing permission logic:
```kotlin
// After existing permission checks:
if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
    val roleManager = getSystemService(RoleManager::class.java)
    if (!roleManager.isRoleHeld(RoleManager.ROLE_HOME)) {
        val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
        requestRoleLauncher.launch(intent)
        return
    }
}
```
- Keep existing UI unchanged
- Register `ActivityResultLauncher<Intent>` for role result
- On result: if granted → proceed to next setup step; if denied → show rationale and re-request

---

## 6C — PackageChangeReceiver

**Reference:** `receivers/PackageChangeReceiver.kt` (also in `uninstall/` subpackage)
**Target:** `receivers/PackageChangeReceiver.kt`

Listens for `ACTION_PACKAGE_ADDED`, `ACTION_PACKAGE_REMOVED`, `ACTION_PACKAGE_REPLACED`.
Calls registered listeners `(Context, action: String, packageName: String) -> Unit`.

Registration pattern (used in fragments):
```kotlin
PackageChangeReceiver.register(requireContext(), packageChangeListener)
// in onDestroyView:
PackageChangeReceiver.unregister(requireContext(), packageChangeListener)
```

---

## 6D — Setup Flow Wiring

Setup steps in order (enum `SetupStep`):
1. `LAUNCHER_PERMISSION` → `ObPermissionActivity` (modified to include ROLE_HOME)
2. `LANGUAGE` → `LanguageActivity`
3. `LOCATION` → `LocationPermissionActivity`
4. `MAIN_INTRO` → first time opening `MainFragment` tab
5. `COMPLETED` → `LauncherHostActivity` shown normally

`SetupFlowLauncher.startNextStep(context)` reads `SetupPrefs` to find the first incomplete step and fires the appropriate intent via class name string (no direct import of `:app` classes).

Mid-onboarding exit behavior:
- If user exits mid-setup (back press or home), `SetupStateValidator.validate()` runs in `LauncherActivity.onResume()`
- This re-checks which step is incomplete and re-launches from that step
- `COMPLETED` check: `SetupPrefs.isSetupComplete()` returns true only after all 5 steps done

---

## Completion Criteria
- `LauncherHostActivity` and `LauncherActivity` compile and are registered in `launcher/AndroidManifest.xml`
- `PackageChangeReceiver` compiles and can be registered dynamically
- `ObPermissionActivity` modified with ROLE_HOME logic (`:app` module)
- Phase 6 checkboxes updated in `00_MASTER_STATUS_AND_PLAN.md`
