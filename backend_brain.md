# `backend_brain.md` — Messaging (`smsModule`) Backend Knowledge Transfer

> **Audience:** Incoming Backend Engineer Agent (Kotlin / Android Clean Architecture)
> **Purpose:** Complete, concrete handoff for continuing the `smsModule` non-UI engine in `C:/Users/Semicolon PC/OneDrive/Desktop/Jatin Android/live-weather` without guessing, breaking contracts, or violating layer boundaries.
> **Important Context:** `live-weather` Messaging (`smsModule`) is an **on-device, offline-first Android SMS/MMS backend** — there is **no remote HTTP/REST messaging server** in this repository. All "API contracts" are pure-Kotlin Domain interfaces (`UseCase` / `Repository`) backed by Jetpack Room, DataStore Preferences, Android Telephony (`Telephony.Sms`, `Telephony.Mms`, `SmsManager`), `AlarmManager`, and WorkManager.
> **Rule of Truth:** Do **not** invent facts. Anything not directly verified in source code or documentation is marked **`UNVERIFIED`**.

---

## 1. Project Snapshot

- **Product & Scope:** `live-weather` (`com.jaydippatel.liveweather`) is a multi-feature Android app (Weather, Launcher, Calculator, Alarm/Clock, Calendar, Contacts, Flashlight, and **Messaging / `smsModule`**). The `smsModule` backend owns all non-UI messaging logic: persistence, Telephony SMS/MMS sync, offline send queue, retry, scheduling, groups, spam/blocking, quick messages, private vault, after-call reminders, settings, notifications, and background workers.
- **Tech Stack:**
  - **Language:** Kotlin (Java 11 target, null-safe, Coroutines + `Flow`/`StateFlow`/`Mutex`).
  - **Module Layout:** Single Gradle module `:app` (`settings.gradle.kts` includes only `:app`). Shared base infrastructure lives under `com.jaydippatel.common`.
  - **SDK:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 37`.
  - **Persistence:** Jetpack Room (`AppDatabase`, `version = 10`, `exportSchema = false`, KSP compiler) + Jetpack DataStore Preferences (`sms_settings_prefs`).
  - **DI:** Dagger Hilt + KSP (`@Singleton`, `@Binds` in `SmsModule`, `@Provides` in `DatabaseModule`, `@HiltWorker`).
  - **Background Runtime:** WorkManager (`@HiltWorker` via `SmsWorkScheduler`), `AlarmManager` (`ScheduledSmsAlarmScheduler`, `AfterCallReminderAlarmScheduler`), `BroadcastReceiver`s (`@AndroidEntryPoint` + `goAsync()`), `HeadlessSmsSendService`, `OtpOverlayService`.
  - **Transport:** Android `ContentResolver` (`Telephony.Sms`, `Telephony.Mms`) + `SmsManager`.
- **Current Messaging Backend Status:**
  - **Implemented:** `core/`, `domain/` (models, repository interfaces, validation, use cases), `data/` (14 Room tables, DAOs, mappers, `RoomSmsLocalDataSource`, `AndroidSmsTelephonyDataSource`, 11 repository implementations, DataStore `SmsSettingsRepositoryImpl`), `di/SmsModule.kt`, `worker/SmsWorkers.kt`, `receiver/*`, `service/*`, `notification/SmsNotificationHelper.kt`, and JVM unit tests (`FakeSmsFixtures.kt`, `SmsValidationAndUseCaseTest.kt`, `SmsRepositoryTest.kt`, `ExtendedSmsFeaturesTest.kt`).
  - **Not Present / Deferred:** Remote cloud sync, end-to-end encryption, push notifications, server-side rate limiting, and instrumented Room DAO / migration / receiver tests.
- **Environments & Deployment:** Standard Android APK builds (`debug` / `release`). `app/build.gradle.kts` currently sets `optimization { enable = false }` for `release`. No server environments, Docker, or CI/CD deployment manifests were observed in this repo (`UNVERIFIED` whether external CI exists).

---

## 2. Non-Negotiable Rules

### Layer Boundaries
- **Allowed paths (Backend Agent may create/modify):**
  - `app/src/main/java/com/jaydippatel/liveweather/smsModule/core/**`
  - `app/src/main/java/com/jaydippatel/liveweather/smsModule/domain/**`
  - `app/src/main/java/com/jaydippatel/liveweather/smsModule/data/**`
  - `app/src/main/java/com/jaydippatel/liveweather/smsModule/di/**`
  - `app/src/main/java/com/jaydippatel/liveweather/smsModule/worker/**`
  - `app/src/main/java/com/jaydippatel/liveweather/smsModule/receiver/**`
  - `app/src/main/java/com/jaydippatel/liveweather/smsModule/service/**`
  - `app/src/main/java/com/jaydippatel/liveweather/smsModule/notification/**`
  - `app/src/test/java/com/jaydippatel/liveweather/smsModule/**`
  - `app/src/main/java/com/jaydippatel/liveweather/data/local/AppDatabase.kt` and `di/DatabaseModule.kt` *(only with explicit TL approval for schema/DAO changes)*
- **Forbidden paths (Backend Agent must NEVER modify without explicit TL approval):**
  - `app/src/main/java/com/jaydippatel/liveweather/smsModule/presentation/**` (UI agent's domain)
  - `app/src/main/res/**` (XML layouts, strings, colors, dimens, drawables, styles, themes)
  - `app/src/main/java/com/jaydippatel/common/**`
  - `app/build.gradle.kts`, `gradle/libs.versions.toml`, `settings.gradle.kts`
  - Unrelated modules/features (`launcher/`, `calculatorModule/`, `alarmclockModule/`, `calendarModule/`, `contactModule/`, `flashlightModule/`, weather)
- **Pure Kotlin Rule for `domain/`:** No `android.*` imports inside `smsModule/domain/**`.
- **Plan First Rule (`PROJECT_KNOWLEDGE_BASE.md` / `.github/copilot-instructions.md`):** Present a concrete plan (files, schema impact, data flow, edge cases) and wait for TL approval before modifying feature code.
- **Build Policy (`PROJECT_KNOWLEDGE_BASE.md` Rule 14):** **The TL compiles.** Do not run `./gradlew` assemble/test unless the TL explicitly requests verification.
- **When Something Outside Backend Scope Is Missing:**
  1. Stop immediately — do not touch `presentation/`, `res/`, or shared files.
  2. State the exact missing requirement (UI screen, runtime permission prompt, manifest entry, Gradle dependency).
  3. Explain the impacted flow and wait for TL approval.
- **Approval Gates:** Explicit TL approval is required before:
  - Adding any Gradle dependency (`gradle/libs.versions.toml` + `app/build.gradle.kts`).
  - Changing `AppDatabase` version, entities, or migrations.
  - Breaking/renaming any public `domain/repository/*`, `domain/usecase/*`, or `domain/model/*` contract consumed by `presentation/`.

---

## 3. Backend Architecture

Clean Architecture dependency direction: `presentation/` -> `domain/` <- `data/` (wired by `di/SmsModule.kt` + `di/DatabaseModule.kt`).

- **Module Responsibilities:**
  - `core/`: Cross-cutting primitives (`SmsResult`, `SmsError`, `ValidationFailureReason`, `SmsConstants`, `DispatcherProvider`, `ConnectivityObserver`, `TimeProvider`, `IdGenerator`, `AttachmentFileStore`, `DefaultSmsRoleHelper`).
  - `domain/`: Pure-Kotlin models (`SmsModels.kt`), repository interfaces (`SmsRepositories.kt`), validators (`MessageValidator`, `RetryPolicy`, `OtpExtractor`, `SmsPhoneNormalizer`, `SenderReplyabilityChecker`), and use cases (`SmsUseCases.kt`, `AdvancedSmsUseCases.kt`, `ExtendedSmsUseCases.kt`).
  - `data/`: Room entities/DAOs, `RoomSmsLocalDataSource`, `AndroidSmsTelephonyDataSource`, mappers (`SmsMappers.kt`, `SmsErrorMapper`), DataStore settings (`SmsSettingsRepositoryImpl`), and repository implementations.
  - `di/SmsModule.kt`: Hilt `@Binds` module (`SingletonComponent`) connecting interfaces to implementations.
  - `worker/`, `receiver/`, `service/`, `notification/`: Android entry points for async/background execution.
- **Typical Write Lifecycle (Outgoing SMS):**
  1. Caller invokes `SendMessageUseCase(conversationId, recipientAddress, body, attachments)`.
  2. Use case trims `body` & `recipientAddress`, validates via `MessageValidator.validateOutgoing(...)`, resolves `MessageType` from first attachment MIME type.
  3. `MessageRepository.createOutgoingMessage(...)` persists a `QUEUED` row in `sms_messages` (with any `sms_attachments`) and updates conversation preview/timestamp.
  4. `MessageSenderImpl.send(message)` checks `ConnectivityObserver.isCurrentlyConnected()`.
     - Offline: returns `SmsResult.Success(message)` leaving status `QUEUED` for later flush.
     - Online: transitions `QUEUED -> SENDING`, calls `AndroidSmsTelephonyDataSource.sendSms(...)` with `PendingIntent`s pointing to `SmsSentResultReceiver`, then transitions to `SENT` or `FAILED` (mapped via `SmsErrorMapper`).
  5. Carrier callbacks hit `SmsSentResultReceiver.onReceive(...)` (`ACTION_SMS_SENT` / `ACTION_SMS_DELIVERED`) using `goAsync()` to update `MessageStatus` (`SENT`, `DELIVERED`, or `FAILED`).
- **Typical Read / Sync Lifecycle (Incoming SMS):**
  1. `SmsReceiver` receives `SMS_DELIVER_ACTION` or `SMS_RECEIVED_ACTION`, deduplicates by `(body, DUPLICATE_WINDOW_MILLIS = 3_000L)`.
  2. If not default SMS app and action is `SMS_RECEIVED_ACTION`, triggers `SyncMessagesUseCase(forceFull = false)` and exits.
  3. Otherwise resolves `threadId` via `Telephony.Threads.getOrCreateThreadId(...)` and invokes `HandleIncomingSmsUseCase(...)`.
  4. On success, shows notification (unless `isConversationMuted`) via `SmsNotificationHelper` and starts `OtpOverlayService` if `OtpExtractor.extractOtp(body)` matches, `quickOtpEnabled == true`, and `Settings.canDrawOverlays(context)`.
- **Background Jobs & Scheduled Tasks:**
  - `SmsWorkScheduler` enqueues unique WorkManager jobs:
    - `sms_flush_queue_work` (`SmsQueueFlushWorker`, `NetworkType.CONNECTED`, `ExistingWorkPolicy.REPLACE`) — dispatches due scheduled messages, then calls `messageSender.processPendingQueue()`.
    - `sms_sync_work` (`SmsSyncWorker`, `ExistingWorkPolicy.KEEP`) — incremental SMS sync.
    - `sms_sync_mms_work` (`MmsSyncWorker`, `ExistingWorkPolicy.KEEP`) — incremental MMS sync.
    - `sms_trash_auto_purge_work` (`TrashAutoPurgeWorker`, periodic every 1 day, `ExistingPeriodicWorkPolicy.KEEP`) — purges trashed conversations older than 30 days.
  - `ScheduledSmsAlarmScheduler` + `ScheduledSmsReceiver` (`ACTION_SEND_SCHEDULED_SMS`) — exact/scheduled dispatch supporting both direct threads and `group_<id>` threads.
  - `AfterCallPhoneStateReceiver`, `AfterCallReminderAlarmScheduler`, `AfterCallReminderReceiver`, `SmsBootReceiver` (reschedule on reboot).
- **Do Not Duplicate:** Never duplicate UI formatting (date strings, avatar colors, snippet labels) in `data/` or `domain/` — that belongs in `presentation/*Mapper.kt`. Never bypass `SmsLocalDataSource` / `SmsRepositories` with raw DAO access from callers.

---

## 4. Project Map

All paths relative to `app/src/main/java/com/jaydippatel/liveweather/smsModule/` unless noted.

| Area | Files | Responsibility |
|---|---|---|
| `core/` | `SmsConstants.kt`, `SmsResult.kt`, `DispatcherProvider.kt`, `ConnectivityObserver.kt`, `TimeAndIdProviders.kt`, `AttachmentFileStore.kt`, `DefaultSmsRoleHelper.kt` | Constants, `SmsResult`/`SmsError`, injected dispatchers/clock/UUID, network & role checks |
| `domain/model/` | `SmsModels.kt` | `Conversation`, `Message`, `Participant`, `Attachment`, `DeliveryState`, `BlockedContact`, `BlockedKeyword`, `ScheduledMessage`, `QuickMessage`, `SmsGroup`, `SmsGroupMember`, `PrivateVaultStatus`, `SmsSettings`, `SmsSwipeAction`, `AfterCallReminder`, `SyncState`, `SyncSummary` |
| `domain/repository/` | `SmsRepositories.kt` | 12 repository/port interfaces + `IncomingSmsResult` |
| `domain/usecase/` | `SmsUseCases.kt`, `AdvancedSmsUseCases.kt`, `ExtendedSmsUseCases.kt` | Core, extended, and advanced SMS use cases |
| `domain/validation/` | `SmsValidation.kt`, `OtpExtractor.kt`, `SmsPhoneNormalizer.kt`, `SenderReplyabilityChecker.kt` | Outgoing validation, retry backoff policy, OTP regex, phone normalization, no-reply sender check |
| `data/local/entity/` | `SmsEntities.kt` | 14 Room `@Entity` classes + `MessageWithAttachments`, `ConversationWithParticipants`, `GroupWithMembers` |
| `data/local/dao/` | `SmsDaos.kt` | 10 Room `@Dao` interfaces |
| `data/datasource/` | `SmsLocalDataSource.kt` | `SmsLocalDataSource` contract + `RoomSmsLocalDataSource` |
| `data/telephony/` | `TelephonyModels.kt`, `AndroidSmsTelephonyDataSource.kt` | System SMS/MMS `ContentResolver` + `SmsManager` transport |
| `data/mapper/` | `SmsMappers.kt` | Entity/Telephony ↔ Domain mappers + `SmsErrorMapper` |
| `data/preference/` | `SmsSettingsRepositoryImpl.kt` | DataStore (`sms_settings_prefs`) backing `SmsSettingsRepository` |
| `data/repository/` | `ConversationRepositoryImpl.kt`, `MessageRepositoryImpl.kt`, `MessageSenderImpl.kt`, `MessageSyncRepositoryImpl.kt`, `ContactLookupRepositoryImpl.kt`, `BlockedNumberRepositoryImpl.kt`, `ScheduledMessageRepositoryImpl.kt`, `QuickMessageRepositoryImpl.kt`, `GroupRepositoryImpl.kt`, `PrivateVaultRepositoryImpl.kt`, `AfterCallReminderRepositoryImpl.kt` | All 11 repository implementations |
| `di/` | `SmsModule.kt` | Hilt `@Binds` in `SingletonComponent` |
| `worker/` | `SmsWorkers.kt` | 4 `@HiltWorker` classes + `SmsWorkScheduler` |
| `receiver/` | `SmsReceiver.kt`, `MmsReceiver.kt`, `SmsSentResultReceiver.kt`, `ScheduledSmsReceiver.kt`, `ScheduledSmsAlarmScheduler.kt`, `AfterCallPhoneStateReceiver.kt`, `AfterCallReminderReceiver.kt`, `AfterCallReminderAlarmScheduler.kt`, `NotificationActionReceiver.kt`, `SmsBootReceiver.kt` | Broadcast entry points & alarm schedulers |
| `service/` | `HeadlessSmsSendService.kt`, `OtpOverlayService.kt` | Quick-response headless send & OTP overlay |
| `notification/` | `SmsNotificationHelper.kt` | Incoming SMS notification builder |
| Shared DB (outside `smsModule`) | `data/local/AppDatabase.kt`, `di/DatabaseModule.kt` | Room DB v10 (`live_weather_db`) and DAO providers |
| Unit Tests | `app/src/test/java/com/jaydippatel/liveweather/smsModule/` (`FakeSmsFixtures.kt`, `SmsValidationAndUseCaseTest.kt`, `SmsRepositoryTest.kt`, `ExtendedSmsFeaturesTest.kt`) | Pure JVM JUnit 4 tests with hand-written fakes |

**Naming Conventions:**
- Room tables: `sms_<plural_noun>` (e.g., `sms_conversations`, `sms_messages`).
- Message IDs: synced SMS = `"sms_<providerId>"`; synced MMS = `"mms_<providerId>"`; MMS parts = `"mms_part_<partId>"`; group conversation ID = `"group_<groupId>"`.
- DataStore keys: `pref_<setting_name>` (e.g., `pref_quick_otp_enabled`).
- WorkManager unique names: `sms_<purpose>_work`.
- Broadcast actions: `com.jaydippatel.liveweather.smsModule.ACTION_<NAME>`.
- Shared utilities to always inject instead of calling statics: `DispatcherProvider`, `TimeProvider`, `IdGenerator`, `ConnectivityObserver`, `SmsErrorMapper`.

---

## 5. Data Model and Database

Hosted inside `AppDatabase` (`live_weather_db`, `version = 10`, `exportSchema = false`), shared across Weather, Calculator, Contacts, and SMS.

### Messaging Tables (14 Entities in `SmsEntities.kt`)
| Table | Primary Key | Key Indexes / Constraints | Notes |
|---|---|---|---|
| `sms_conversations` | `id` (`String`) | `updatedAtMillis`, `isPinned` | Soft-state flags: `isArchived`, `isPinned`, `isMuted`, `isTrashed`, `trashedAtMillis`, `isPrivate` |
| `sms_participants` | `id` (`String`) | `address` | `displayName`, `avatarUri`, `isSelf` |
| `sms_conversation_participants` | `(conversationId, participantId)` | `conversationId`, `participantId` | Junction table for `ConversationWithParticipants` |
| `sms_messages` | `id` (`String`) | `(conversationId, createdAtMillis)`, `localId` (**UNIQUE**), `status` | `attemptCount`, `lastAttemptAtMillis`, `failureCode`, `isRead`, `isIncoming`, `isStarred` |
| `sms_attachments` | `id` (`String`) | `messageId` (FK → `sms_messages.id`, `ON DELETE CASCADE`) | `uri`, `mimeType`, `fileName`, `sizeBytes`, `widthPx`, `heightPx`, `durationMs` |
| `sms_sync_cursors` | `key` (`String`) | PK only | SMS cursor key: `"telephony_sms_last_sync"` (`SmsConstants.SYNC_CURSOR_KEY`) |
| `sms_blocked_numbers` | `normalizedNumber` (`String`) | PK only | `displayNumber`, `contactName`, `blockedAtMillis` |
| `sms_blocked_keywords` | `normalizedKeyword` (`String`) | PK only | `keyword`, `createdAtMillis` |
| `sms_scheduled_messages` | `id` (`String`) | `scheduledAtMillis` | `isDispatched` flag (`0` = pending, `1` = sent) |
| `sms_quick_messages` | `id` (`String`) | `normalizedText` (**UNIQUE**) | `OnConflictStrategy.ABORT` enforces uniqueness |
| `sms_groups` | `id` (`String`) | PK only | `name`, `avatarUri`, `createdAtMillis` |
| `sms_group_members` | `id` (`String`) | `groupId` (FK → `sms_groups.id`, `ON DELETE CASCADE`) | `displayName`, `phoneNumber`, `avatarUri` |
| `sms_private_vault_config` | `id` (`Int = 0`) | Single-row config | `pinHash`, `isBiometricEnabled`, `securityQuestion`, `securityAnswerHash`, `recoveryEmail` |
| `sms_after_call_reminders` | `id` (`String`) | `remindAtMillis` | `isTriggered` flag |

### Soft Delete & Retention
- Conversations use soft trash (`isTrashed = 1`, `trashedAtMillis = <now>`).
- `TrashAutoPurgeWorker` runs daily and permanently deletes trashed conversations where `trashedAtMillis < now - 30 days`.
- Inbox query filters: `isArchived = 0 AND isTrashed = 0 AND isPrivate = 0 ORDER BY isPinned DESC, updatedAtMillis DESC`.

### Migrations & Schema Risk
- **CRITICAL:** Only `MIGRATION_2_3` and `MIGRATION_3_4` exist in `AppDatabase.kt`, and `DatabaseModule.kt` calls `.fallbackToDestructiveMigration(dropAllTables = true)` with `exportSchema = false`.
- **Never** bump `AppDatabase.version` or alter an `@Entity` without TL approval and an explicit `Migration` if data preservation is required.

### Transactions & Pagination
- Room `@Transaction` is used on relation reads (`ConversationDao.observeConversations`, `getConversationById`, `GroupDao.observeGroups`, `getGroupById`).
- Default page size: `SmsConstants.DEFAULT_PAGE_SIZE = 30`. Search default limit: `50`.
- `loadOlderMessages` queries Room (`createdAtMillis < beforeTimestampMillis`) first, then falls back to `Telephony.Sms` and caches results.

---

## 6. API Contracts (Internal Domain Contracts)

There are **no HTTP endpoints, status codes, or API versioning**. Clients (`presentation/` ViewModels, `worker/`, `receiver/`) call pure-Kotlin `UseCase`s / `Repository` interfaces returning:
- Reactive streams: `Flow<T>` (continuous observation from Room / DataStore / `MutableStateFlow<SyncState>`).
- One-shot operations: `suspend fun ...(): SmsResult<T>`.

### Standard Error Shape (`SmsResult` / `SmsError` in `core/SmsResult.kt`)
```kotlin
sealed interface SmsResult<out T> {
    data class Success<out T>(val data: T) : SmsResult<T>
    data class Error(val error: SmsError) : SmsResult<Nothing>
}
```
`SmsError` variants:
- `NetworkUnavailable` (IO errors)
- `PermissionDenied` (`SecurityException` / missing SMS permissions)
- `NotFound` (missing message/conversation/entity)
- `DefaultSmsAppRequired`
- `ValidationError(reason: ValidationFailureReason)` (`EMPTY_CONTENT`, `BODY_TOO_LONG`, `EMPTY_RECIPIENT`, `INVALID_CONVERSATION_ID`, `TOO_MANY_ATTACHMENTS`, `ATTACHMENT_TOO_LARGE`, `RETRY_NOT_ALLOWED`, `MAX_RETRIES_EXCEEDED`, `DUPLICATE_ENTRY`, `CANNOT_DELETE_DEFAULT`, `INVALID_PIN`)
- `DatabaseError(message: String?)` (`SQLiteException`)
- `SendFailed(errorCode: Int?, message: String?)` (`IllegalStateException` / `SmsManager` result code)
- `SyncFailed(message: String?)`
- `Unknown(message: String?)`

### Core Repository Interfaces (`domain/repository/SmsRepositories.kt`)
1. `ConversationRepository` — observe inbox/archived/trashed/private/blocked, get, mark read/unread, archive, pin, mute, private, trash/restore, purge, delete.
2. `MessageRepository` — observe (paginated), observe starred, search, star/unstar, `loadOlderMessages`, get by ID, create outgoing, save incoming, update delivery state.
3. `MessageSender` — `send(message)`, `retry(messageId)`, `processPendingQueue()`.
4. `MessageSyncRepository` — `observeSyncState()`, `sync(forceFull)`, `syncMms(forceFull)`.
5. `ContactLookupRepository` — resolve single/batch participants.
6. `BlockedNumberRepository` — observe/check/add/remove blocked numbers and blocked keywords.
7. `ScheduledMessageRepository` — observe, schedule, get by ID, cancel, get due, list pending, mark dispatched.
8. `QuickMessageRepository` — observe (default + custom), add (unique normalized text), delete custom.
9. `GroupRepository` — observe, get, create, rename, add/remove members, delete, `sendGroupMessage`.
10. `PrivateVaultRepository` — observe status, set/verify/clear PIN, biometric toggle, security question/answer, recovery email.
11. `SmsSettingsRepository` — observe `SmsSettings`, toggle each preference, swipe actions, `resetToDefaults()`.
12. `AfterCallReminderRepository` — observe, create, get by ID, mark triggered, delete.

### Backward Compatibility
- Keep existing `UseCase` constructor signatures and `SmsModels` property names stable unless coordinated with the UI agent and approved by the TL.
- New optional fields on domain models should have default values so existing callers and fakes continue to compile.

---

## 7. Messaging Business Logic

- **Validation Limits (`SmsConstants.kt` & `MessageValidator`):**
  - `MAX_MESSAGE_BODY_LENGTH = 5_000`
  - `MAX_ATTACHMENTS_PER_MESSAGE = 10`
  - `MAX_ATTACHMENT_SIZE_BYTES = 25 MB` (`25L * 1024L * 1024L`)
  - Body cannot be blank if `attachments.isEmpty()`.
  - `conversationId` and `recipientAddress` must be non-blank.
- **Delivery State Machine (`MessageStatus`):**
  - Outgoing: `QUEUED` → `SENDING` → `SENT` → `DELIVERED` (or `READ`) / `FAILED`.
  - Incoming: `DELIVERED` (unread) or `READ` (read).
  - Terminal success: `SENT`, `DELIVERED`, `READ`. Retryable: `FAILED`, `QUEUED`.
- **Retry Policy (`RetryPolicy`):**
  - `MAX_RETRY_ATTEMPTS = 3`.
  - Exponential backoff: `RETRY_BASE_BACKOFF_MILLIS * 2^(attemptCount - 1)` where base is `5_000L` (5s, 10s, 20s...), capped at `2^6` multiplier.
  - Rejects retry if status is not `FAILED`/`QUEUED`, max attempts reached, or backoff window has not elapsed.
- **Sync, Deduplication & Conflict Protection (`MessageSyncRepositoryImpl`):**
  - Guarded by `syncMutex` (`Mutex`) — concurrent sync calls serialize cleanly.
  - Incremental SMS sync queries `Telephony.Sms.DATE > cursor` using `SYNC_CURSOR_KEY = "telephony_sms_last_sync"`; `forceFull = true` resets cursor to `0`.
  - MMS sync converts `cursor` to seconds (`Telephony.Mms.DATE` is in epoch **seconds**, not milliseconds!).
  - Deduplicates by message ID (`sms_<providerId>` / `mms_<providerId>`) or content window (`conversationId`, `body`, `DUPLICATE_WINDOW_MILLIS = 3_000L`).
  - **Conflict rule:** Never overwrite local messages in `QUEUED`, `SENDING`, or `FAILED` state with provider snapshots.
- **Read Receipts & Unread Counts:**
  - `markConversationRead` clears `unreadCount = 0`.
  - `markConversationUnread` sets `unreadCount = 1` if it was `0`, preserving higher counts.
- **Scheduled Messages:**
  - Stored in `sms_scheduled_messages` (`isDispatched = false`).
  - `ScheduledSmsReceiver` and `SmsQueueFlushWorker` both check `isDispatched` / `getDueMessages` and mark dispatched only when `sendResult is SmsResult.Success`.
  - Group scheduled messages use `conversationId.startsWith("group_")` to route to `SendGroupMessageUseCase`.
- **Quick Messages:**
  - 5 built-in defaults (`SmsConstants.DEFAULT_QUICK_MESSAGES`) cannot be deleted (`QuickMessage.canDelete == isCustom`).
  - Custom entries enforce uniqueness on `normalizedText`.
- **No-Reply Sender Detection (`SenderReplyabilityChecker`):**
  - Marks sender as non-replyable if address contains letters, hyphens, is a 3–6 digit short code, or contains keywords: `OTP`, `INFO`, `ALERT`, `VERIFY`, `BANK`, `NOREPLY`, `NO-REPLY`, `NOTICE`, `CODE`.
- **Notification & OTP Triggers:**
  - `SmsReceiver` suppresses notifications when `saved.isConversationMuted == true`.
  - Starts `OtpOverlayService` only when OTP extracted, `quickOtpEnabled` is `true`, and overlay permission is granted.

---

## 8. Security and Privacy

- **Private Vault Hashing (`PrivateVaultRepositoryImpl`):**
  - PIN and normalized (`trim().lowercase()`) security answer are hashed with SHA-256 before storing in `sms_private_vault_config`.
  - **`UNVERIFIED` / Security Note:** SHA-256 is currently **unsalted** (no PBKDF2/Argon2/Keystore salt). Confirm with TL whether strengthening to salted KDF or Android Keystore is planned.
- **Permissions & Role Checks:**
  - `AndroidSmsTelephonyDataSource` calls `ensureReadPermission()` before querying Telephony providers (`SecurityException` → `SmsError.PermissionDenied`).
  - `DefaultSmsRoleHelper.isDefaultSmsApp()` gates `SMS_DELIVER` vs sync-only fallback and provider writes.
  - Overlay service gated by `Settings.canDrawOverlays(context)`.
- **PendingIntent Mutability (`SmsSentResultReceiver`):**
  - Uses `FLAG_MUTABLE | FLAG_UPDATE_CURRENT` on API 31+ (required for `SmsManager` result extras) with explicit `setPackage(context.packageName)` to prevent implicit-intent hijacking.
- **Logging & Secrets:**
  - Do not log raw message bodies, OTP codes, phone numbers, PINs, or security answers.
  - Weather API credentials live in local `gradle.properties` (`BASE_URL`, `WEATHER_API_KEY`); never commit them or reference them inside `smsModule`.
- **Spam/Abuse Protections:** Local blocked numbers (`sms_blocked_numbers`) and blocked keywords (`sms_blocked_keywords`) only. No server-side rate limiting.

---

## 9. State and Failure Handling

- **Uniform Error Mapping:** Repository methods catch exceptions and map via `SmsErrorMapper`:
  - `SecurityException` → `SmsError.PermissionDenied`
  - `SQLiteException` → `SmsError.DatabaseError`
  - `IOException` → `SmsError.NetworkUnavailable`
  - `IllegalStateException` → `SmsError.SendFailed`
  - Everything else → `SmsError.Unknown`
- **Cancellation Safety:** Per `.github/copilot-instructions.md`, `CancellationException` must be rethrown in coroutine handlers. Note that `runCatching { ... }` catches `CancellationException` — watch for this when writing new suspend code (prefer explicit `try/catch` or rethrowing `CancellationException`).
- **Retryable vs Non-Retryable:**
  - `Worker` failures: `SmsQueueFlushWorker`, `SmsSyncWorker`, `MmsSyncWorker`, and `TrashAutoPurgeWorker` return `Result.retry()` on `SmsResult.Error`.
  - Outgoing SMS: `FAILED` and `QUEUED` are retryable up to `MAX_RETRY_ATTEMPTS = 3` with exponential backoff.
  - Validation errors (`BODY_TOO_LONG`, `EMPTY_CONTENT`, etc.) are non-retryable.
- **Never Silently Swallow:** Do not swallow `SecurityException`, `SQLiteException`, or failed `SmsManager` send callbacks without updating `MessageStatus.FAILED` or returning `SmsResult.Error`.

---

## 10. Implementation Workflow (For Every New Backend Feature)

1. **Inspect & Plan:** Read existing `domain/`, `data/`, `SmsEntities.kt`, `SmsDaos.kt`, and `FEATURE_SPEC.md`. Check if a use case, DAO query, or preference key already exists.
2. **Design & Ask TL:** If schema changes (`AppDatabase`), new dependencies, or breaking domain contract changes are needed, write a brief plan and wait for TL approval.
3. **Bottom-Up Implementation:**
   - `core/` (constants/error reasons if needed)
   - `domain/model/` + `domain/repository/` + `domain/validation/` + `domain/usecase/` (pure Kotlin, no `android.*`)
   - `data/local/entity/` + `data/local/dao/` + `data/datasource/`
   - `data/mapper/` + `data/repository/` (or `data/preference/`)
   - `di/SmsModule.kt` (+ `DatabaseModule.kt` / `AppDatabase.kt` if new DAO/table)
   - `worker/` / `receiver/` if background work is required
4. **Add Unit Tests:** Add/update tests in `app/src/test/java/com/jaydippatel/liveweather/smsModule/` using `FakeSmsFixtures.kt`.
5. **Hand Off to TL:** Report exact files changed, any schema/migration impact, assumptions, and open questions. Do **not** run Gradle unless asked (`TL compiles`).

---

## 11. Coding Standards

- **Pure Kotlin in `domain/`:** No `android.*` imports.
- **Dispatchers:** Always inject `DispatcherProvider` and switch I/O work via `withContext(dispatchers.io)` or `.flowOn(dispatchers.io)`. Never hardcode `Dispatchers.IO`.
- **Clock & IDs:** Inject `TimeProvider` and `IdGenerator` for deterministic unit tests (never call `System.currentTimeMillis()` or `UUID.randomUUID()` directly inside repositories/use cases).
- **DI Scoping:** Bind stateless repositories/data sources/utilities as `@Singleton` in `SmsModule`. Use `@HiltWorker` + `@AssistedInject` for WorkManager workers.
- **BroadcastReceivers:** Use `@AndroidEntryPoint`, check `intent.action` strictly, call `goAsync()`, launch on `CoroutineScope(SupervisorJob() + dispatchers.io)`, and always call `pendingResult.finish()` inside `finally`.
- **Enums:** Parse persisted enum strings safely (see `SmsMappers.enumValueOrDefault` and `SmsSettingsRepositoryImpl.parseSwipeAction`).
- **No Dead Code / No `// TODO`:** Deliver complete, compilable, minimal implementations.

---

## 12. Testing Standards

- **Current Test Stack:** JUnit 4 + `runBlocking` + hand-written fakes (`FakeSmsFixtures.kt`). No MockK/Mockito/Turbine added.
- **Existing Test Suites (`app/src/test/java/com/jaydippatel/liveweather/smsModule/`):**
  - `SmsValidationAndUseCaseTest.kt` — `MessageValidator`, `RetryPolicy`, core use cases.
  - `SmsRepositoryTest.kt` — offline queue + flush, pagination fallback, incremental sync dedup + conflict protection, `SmsErrorMapper`.
  - `ExtendedSmsFeaturesTest.kt` — extended SMS features (archive/pin/mute/trash/starred/blocked/scheduled/quick/groups/vault/after-call).
- **Test Coverage Expectations:**
  - Validation edge cases (blank, max length, attachment limits, short codes).
  - Offline queueing & queue flush.
  - Sync deduplication & protection of `QUEUED`/`SENDING`/`FAILED`.
  - Error mapping (`SecurityException`, `SQLiteException`, `IOException`, `IllegalStateException`).
- **Known Gaps:** No instrumented Room DAO tests, migration tests (`AppDatabase`), or WorkManager/BroadcastReceiver integration tests exist yet (`UNVERIFIED` whether planned).

---

## 13. Observability and Operations

- **Logging / Metrics / Alerts:** No structured logging framework, analytics SDK, Crashlytics, or health checks are wired inside `smsModule` (`UNVERIFIED` if configured elsewhere).
- **Background-Job Monitoring:** WorkManager unique work names (`sms_flush_queue_work`, `sms_sync_work`, `sms_sync_mms_work`, `sms_trash_auto_purge_work`) prevent duplicate runs; failures return `Result.retry()`.
- **Sync Observability:** `MessageSyncRepository.observeSyncState()` emits `Idle`, `Syncing`, `Completed(SyncSummary)`, and `Failed(SmsError)` as a `StateFlow`.
- **Query Performance:** Watch `sms_messages` composite index `(conversationId, createdAtMillis)` and `sms_conversations` `(isPinned, updatedAtMillis)` when adding new queries. Avoid unbounded table scans (always use `LIMIT`).

---

## 14. UI and Client Handoff

- **What `presentation/` Relies On:**
  - Reactive `Flow`s from Room automatically emit on any DB mutation (sync, send, retry, archive, pin, mute, trash, vault changes).
  - `SyncState` drives the inbox syncing indicator without blocking cached data.
  - `SmsResult.Error(SmsError)` provides typed errors so UI maps them to localized strings.
  - `QuickMessage.canDelete` tells UI whether a quick reply row is custom/deletable.
  - `ScheduledMessage` rows remain visible while `isDispatched == false`.
- **Coordinated Changes:** Any rename/change to `SmsModels`, `SmsError`, `ValidationFailureReason`, `SmsRepositories`, or `UseCase` signatures requires informing the UI agent (`ui_brain.md`) and TL first.
- **Important Behavioral Contract:** When the user taps "Send Now" on a scheduled message from UI, the scheduled row should be canceled first before sending so two identical messages do not overlap (documented in `ui_brain.md`).

---

## 15. Decision Log

| Decision | Rationale |
|---|---|
| Offline-first queue (`QUEUED` persisted before `SmsManager.send`) | Prevents message loss when offline or sending fails; enables retry and queue flush. |
| Protect `QUEUED`/`SENDING`/`FAILED` rows during sync | Prevents stale provider snapshots from overwriting in-flight or failed local outgoing messages. |
| Separate `SmsModule` (`@Binds`) from `DatabaseModule` (`@Provides`) | Keeps `smsModule` DI self-contained while sharing the single `AppDatabase`. |
| Pure-Kotlin `domain/` with `SmsResult` sealed errors | Testable on JVM with zero Android dependencies and explicit error handling. |
| Explicit `setPackage(context.packageName)` on `SmsSentResultReceiver` `PendingIntent`s | Required alongside `FLAG_MUTABLE` on API 31+ for security and reliable delivery callbacks. |
| `Mutex` guarding `MessageSyncRepositoryImpl.sync` / `syncMms` | Eliminates race conditions between `SmsReceiver`, `SmsSyncWorker`, and UI pull-to-sync. |
| TL compiles (`PROJECT_KNOWLEDGE_BASE.md` Rule 14) | Keeps agent turns fast and avoids environment-specific Gradle issues. |

---

## 16. Known Pitfalls

1. **`Telephony.Mms.DATE` is in epoch seconds, NOT milliseconds.** `AndroidSmsTelephonyDataSource.fetchMmsSince` divides `sinceTimestampMillis / 1000L` and multiplies results by `1000L`. Never mix units.
2. **Duplicate scheduled send on "Send Now":** Sending immediately without canceling the scheduled row leaves both the outgoing message and the scheduled row active.
3. **`runCatching` swallows `CancellationException`:** Existing repositories use `runCatching { ... }`, which can accidentally catch coroutine cancellation inside structured concurrency. Avoid introducing new cancellation leaks; rethrow `CancellationException` where appropriate.
4. **Destructive DB fallback:** `DatabaseModule.kt` enables `.fallbackToDestructiveMigration(dropAllTables = true)` and `AppDatabase` has `exportSchema = false`. Bumping DB version without a `Migration` wipes user data across the entire app (Weather, Contacts, SMS, Calculator).
5. **Dual trigger path for scheduled SMS:** Both `ScheduledSmsReceiver` (`AlarmManager`) and `SmsQueueFlushWorker` (`WorkManager`) can dispatch due scheduled messages — always check `isDispatched` to prevent double sends.
6. **MMS/SMS cursor key distinction:** SMS sync uses `SmsConstants.SYNC_CURSOR_KEY` (`"telephony_sms_last_sync"`); MMS sync uses its own cursor key in `MessageSyncRepositoryImpl`. Do not overwrite one with the other.
7. **`ConnectivityObserver` checks `NET_CAPABILITY_INTERNET`:** Keep in mind SMS cellular transport doesn't strictly require IP internet — confirm with TL before changing offline-queue gating in `MessageSenderImpl`.

---

## 17. User (TL) Preferences

- **Direct, concise updates** with clickable `file://` links; no fluff.
- **Plan before coding** and wait for explicit approval on architecture/schema/contract changes.
- **TL compiles** — do not run `./gradlew` unless explicitly asked.
- **Strict layer boundaries** — never leak backend edits into `presentation/` or `res/`.
- **No `// TODO` placeholders** and no mock data hiding missing contracts.

---

## 18. Open Questions and Missing Pieces

- **`UNVERIFIED` — Remote Backend / Cloud Sync:** Confirm whether Messaging will remain 100% on-device Telephony/Room or if a remote API will ever be introduced.
- **`UNVERIFIED` — Private Vault Cryptography:** `PrivateVaultRepositoryImpl` uses unsalted SHA-256 for PIN and security answer hashing; confirm whether upgrading to salted PBKDF2 / Android Keystore is required before release.
- **`UNVERIFIED` — `ConnectivityObserver` Gating for Cellular SMS:** `MessageSenderImpl.send` and `processPendingQueue` skip sending when `connectivityObserver.isCurrentlyConnected()` is `false` (no IP internet). Confirm whether this should remain as-is or check cellular/SIM state instead.
- **`UNVERIFIED` — Room Migrations v4→v10:** Only `MIGRATION_2_3` and `MIGRATION_3_4` are defined in `AppDatabase.kt`, with `fallbackToDestructiveMigration(dropAllTables = true)`. Confirm migration strategy before any future schema change.
- **`UNVERIFIED` — MMS Outgoing Send & Attachment File Persistence:** Inbound MMS sync is implemented, but full outbound MMS transport/attachment handling should be verified before advertising attachment support.
- **`UNVERIFIED` — Automated Instrumented & Receiver Tests:** No DAO/migration/receiver/worker tests exist yet.
- **`UNVERIFIED` — Observability / Crash Reporting:** Confirm if structured logging or crash reporting hooks should be added to `smsModule`.

---

## 19. New Agent Quick Start (First 30 Minutes)

1. **Read in order:**
   1. `PROJECT_KNOWLEDGE_BASE.md`
   2. `.github/copilot-instructions.md`
   3. `app/src/main/java/com/jaydippatel/liveweather/smsModule/FEATURE_SPEC.md`
   4. This file (`backend_brain.md`)
   5. `smsModule/core/SmsResult.kt`, `smsModule/core/SmsConstants.kt`, `smsModule/di/SmsModule.kt`
   6. `smsModule/domain/model/SmsModels.kt`, `smsModule/domain/repository/SmsRepositories.kt`
   7. `smsModule/data/local/entity/SmsEntities.kt`, `smsModule/data/local/dao/SmsDaos.kt`
2. **Checks before coding:**
   - Confirm no `presentation/`, `res/`, or `common/` files are in your edit plan.
   - Confirm whether `AppDatabase` version/schema needs to change (if yes, stop and ask TL).
   - Check `FakeSmsFixtures.kt` to ensure new repository methods won't break existing tests.
3. **First safe task:** Add or review a JVM unit test in `app/src/test/java/com/jaydippatel/liveweather/smsModule/` (zero risk to production DB/UI) or resolve one of the `UNVERIFIED` items with the TL.
4. **Checklist for the first backend feature:**
   - [ ] Plan approved by TL before edits
   - [ ] Pure Kotlin in `domain/` (no `android.*` imports)
   - [ ] Injected `DispatcherProvider`, `TimeProvider`, `IdGenerator`
   - [ ] All exceptions mapped via `SmsErrorMapper` (no silent swallows; `CancellationException` respected)
   - [ ] `AppDatabase` untouched unless explicitly approved (with `Migration` if data must survive)
   - [ ] Unit tests updated using `FakeSmsFixtures.kt`
   - [ ] Handed off to TL for compilation (`TL compiles`)

---

## 20. Glossary

- **TL:** Tech Lead (the user).
- **`smsModule`:** Feature package housing the entire on-device Messaging backend and presentation layer.
- **Provider (`Telephony.Sms` / `Telephony.Mms`):** Android's system SMS/MMS `ContentProvider` database.
- **Default SMS App Role:** Android `RoleManager.ROLE_SMS` requirement to receive `SMS_DELIVER_ACTION` and write directly to `Telephony.Sms`.
- **`SmsResult<T>` / `SmsError`:** Typed sealed outcome returned by domain/repository suspend operations.
- **Sync Cursor:** Last synced timestamp token persisted in `sms_sync_cursors` to enable incremental Telephony syncs.
- **Protected Local Status:** Local message states (`QUEUED`, `SENDING`, `FAILED`) that sync must never overwrite.
- **Soft Trash:** `isTrashed = 1` + `trashedAtMillis`, auto-purged after 30 days by `TrashAutoPurgeWorker`.
- **Private Vault:** PIN/biometric-gated hidden conversations stored with `isPrivate = 1` and single-row config `sms_private_vault_config`.
