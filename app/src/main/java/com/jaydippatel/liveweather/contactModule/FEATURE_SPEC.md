# FEATURE SPECIFICATION: CONTACT & DIALER MODULE

This document describes the architecture, contracts, data flow, persistence, DI wiring, and remaining work for `contactModule` inside the Live Weather & Launcher application.

---

## 1. Feature Overview & Current Scope

`contactModule` implements the **Contacts, Call Logs, Speed Dial, Recycle Bin, Call Blocking/Screening, Quick Call Responses, and Dialer Settings** engine built bottom-up with Clean Architecture + MVVM:
* **Implemented:** `Core`, `Domain` (pure Kotlin), `Data` (Room + `ContactsContract` + `CallLog.Calls` + DataStore), `System Services & Receivers` (`CallStateController`, `CallService` / `InCallService`, `MyCallScreeningService`, `CallActionReceiver`, `MissedCallActionReceiver`, `CallNotificationHelper`), `DI` (Hilt), and `Unit/Repository Tests`.
* **Pending / Upcoming:**
  * Presentation / UI Layer (Contacts, Recents, Keypad, InCall, AfterCall, Profile, Settings, Search, SpeedDial, RecycleBin, Block, QuickResponse, QrCode, ImportExport, and `tel:`/`DIAL`/`CALL` intent filters on main Dialer Activity). `SetDefaultDialerActivity` is implemented in `presentation/defaultrole` and uses the existing `DefaultDialerRoleHelper`. **Set Default App** opens the system dialer-role picker immediately. `PermissionRequiredDialog` opens only after that request is denied or cannot be launched. **Continue** asks again. After `ROLE_DIALER` is granted it opens `DialerActivity`. Ads stay off that flow. `DialerEntryLauncher` mirrors `SmsEntryLauncher`. The home Recent card calls `openDialer()`. A missing `ROLE_DIALER` opens `SetDefaultDialerActivity`. A granted role opens `DialerActivity`, the Recent list. Keypad, Contacts, search, and settings are visible on that screen and do not open other screens yet. `tel:` / `DIAL` / `CALL` filters are registered on `DialerActivity`. Number-type labels such as Mobile and Work are not on `CallLogEntry`.
  * Instrumented Room DAO tests.

---

## 2. Directory & Package Structure

```
com.jaydippatel.liveweather.contactModule
├── FEATURE_SPEC.md
├── core/
│   ├── ContactConstants.kt              # Speed dial 1..9, retention days, default quick responses
│   ├── ContactProviders.kt              # ContactDispatcherProvider, ContactTimeProvider, ContactIdGenerator, PhoneNumberNormalizer
│   ├── ContactResult.kt                 # ContactResult<T>, ContactError, ContactValidationFailureReason
│   └── DefaultDialerRoleHelper.kt       # RoleManager (API 29+) / ACTION_CHANGE_DEFAULT_DIALER
├── domain/                              # Pure Kotlin only (no android.* imports)
│   ├── model/ContactModels.kt           # Contact, CallLogEntry, CallType, SpeedDialEntry, RecycledContact, BlockedCallNumber, QuickCallResponse, DialerSettings
│   ├── repository/ContactRepositories.kt# 7 repository contracts
│   ├── usecase/ContactUseCases.kt       # Contacts, CallLogs, SpeedDial, RecycleBin, CallBlock/Screen, QuickResponses, DialerSettings
│   └── validation/ContactValidator.kt   # Contact & speed dial validation rules
├── data/
│   ├── datasource/ContactLocalDataSource.kt
│   ├── local/
│   │   ├── dao/ContactDaos.kt           # ContactDao, SpeedDialDao, RecycleBinDao, BlockedCallNumberDao, QuickCallResponseDao
│   │   └── entity/ContactEntities.kt    # 5 Room entities (contact_*)
│   ├── mapper/ContactMappers.kt         # Entity <-> Domain + ContactErrorMapper
│   ├── preference/DialerSettingsRepositoryImpl.kt  # Jetpack DataStore (contact_dialer_prefs)
│   ├── provider/
│   │   ├── AndroidContactsProviderDataSource.kt    # ContactsContract query/insert/update/delete/favorite
│   │   └── AndroidCallLogDataSource.kt             # CallLog.Calls query/delete/mark-read
│   └── repository/                      # 6 repository implementations
└── di/
    └── ContactDiModule.kt               # Hilt @Binds for Core, DataSources, and Repositories
├── notification/
│   └── CallNotificationHelper.kt        # Incoming, ongoing, and missed call notifications
├── receiver/
│   ├── CallActionReceiver.kt            # Notification Answer / Reject / HangUp actions
│   └── MissedCallActionReceiver.kt      # Missed call notification & direct Call Back
├── service/
│   ├── CallService.kt                   # InCallService foreground call lifecycle & audio routing
│   ├── CallStateController.kt           # Active call StateFlow holder & audio/DTMF controller
│   └── MyCallScreeningService.kt        # CallScreeningService delegating to ScreenIncomingCallUseCase
└── presentation/
    ├── defaultrole/                     # SetDefaultDialerActivity; denial uses shared PermissionRequiredDialog
    ├── dialer/                          # DialerActivity recent list
    └── navigation/                      # DialerEntryLauncher
```

Room tables are registered in `AppDatabase` (`version = 9`) and DAOs are exposed via `DatabaseModule`.
Unit tests live under `app/src/test/java/com/jaydippatel/liveweather/contactModule/`.
