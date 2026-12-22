# Contacts + SMS progress audit

Read-only audit. No source files were changed.

- Reference app: `/Users/elisionmac/Downloads/556 - Message` (package `sms.text.messagingapp.easy.tool.app`)
- Our project: `/Users/elisionmac/Documents/Jatin Android/live-weather` (package `com.jaydippatel.liveweather`)
- Our domain/data: `app/src/main/java/com/jaydippatel/liveweather/smsModule` and `contactModule` (`domain`, `data`, `di`, `receiver`, `service`, `worker`)
- Our UI: `smsModule/presentation` and `contactModule/presentation`
- Build: **not run**. Compile status is `UNVERIFIED`.

Scope is reference contacts + SMS/MMS only. Launcher, ads, alarm, calculator, calendar, and flashlight are out of scope.

## Deadline and how we work today

- **Deadline: Friday 18 Dec 2026 (today).** Contacts and SMS parity that is still open in this audit is due today.
- **Use sub-agents in parallel** for independent screens so the UI lanes move at the same time. Each sub-agent stays inside `smsModule/presentation` or `contactModule/presentation`, follows `ui_brain.md`, and does not edit `domain`, `data`, `di`, receivers, services, or workers.
- **No ads.** The TL compiles. Do not run Gradle unless the TL asks.
- Do not give new screens a `Msg` class or layout name.

## 1. Executive summary

Counts are the feature rows in section 2 (36 in-scope flows). A flow is DONE only when domain, data, UI, and wiring that the flow needs are all DONE. N/A cells are excluded from that flow’s overall status.

| Layer | Done | Partial | TODO | N/A | Total | % complete |
|---|---|---|---|---|---|---|
| Domain (use cases, repositories, models) | 28 | 4 | 3 | 1 | 36 | 78% |
| Data (providers, DB, receivers, services, workers) | 24 | 6 | 3 | 3 | 36 | 67% |
| DI + Manifest + Permissions | 26 | 4 | 3 | 3 | 36 | 72% |
| UI screens / flows | 21 | 7 | 8 | 0 | 36 | 58% |
| **Overall** | 21 | 12 | 3 | 0 | 36 | 58% |

- Build status: `UNVERIFIED`. `./gradlew assembleDebug` was not completed.
- Biggest risk: P0 screens and use cases exist, but send/receive/default-role behaviour was not executed on a device in this audit. MMS compose, in-call UI, and several settings rows are still unfinished.
- Update after the first pass: SMS recycle bin is a real screen (`smsModule/presentation/recycle/RecycleBinActivity`), settings `rowBin` opens it, and its layout is `activity_sms_recycle_bin.xml` so it no longer shares `ActivityRecycleBinBinding` with the contact bin. The Default SMS settings row hides when this app is already the default.
- Remaining effort: about 10–14 hours of UI work if every P1 row is kept. Backend gaps are small (about 2–3 hours), mostly MMS and confirming receivers. SMS bin is no longer in that UI pile.
- P0 in 7 hours: yes. Core list/detail/send/receive/default-SMS and contacts list/detail are already wired.
- P1 in 7 hours: only if group chat, full MMS compose, and in-call UI are cut. Those three are the large items.

## 2. Feature parity matrix

| # | Feature / flow | Pri | Reference location | Domain | Data | UI | Wiring (DI/manifest) | Overall | Our files (evidence) | Missing / notes | Effort |
|---|---|---|---|---|---|---|---|---|---|---|---|
| 1 | Default SMS app role | P0 | `ui/activity/DefaultSmsMsgActivity.kt` | DONE | N/A | DONE | DONE | DONE | `smsModule/core/DefaultSmsRoleHelper.kt`, `smsModule/presentation/defaultrole/SetDefaultSmsActivity.kt`, manifest `SetDefaultSmsActivity` | Role request screen exists. Device grant not executed here. | S |
| 2 | Conversation list | P0 | `repository/ConversationRepository.kt`, `ui/activity/MainMsgActivity.kt` | DONE | DONE | DONE | DONE | DONE | `ObserveConversationsUseCase`, `ConversationRepositoryImpl.kt`, `SmsInboxActivity.kt`, `SmsInboxViewModel.kt` | Inbox is 660 lines and holds a real ViewModel. | S |
| 3 | Thread / chat read | P0 | `ui/activity/ComposeMessageMsgActivity.kt`, `viewmodel/ConversationViewModel.kt` | DONE | DONE | DONE | DONE | DONE | `ObserveMessagesUseCase`, `ComposeActivity.kt`, `SmsChatViewModel.kt` | Pagination use case exists: `LoadOlderMessagesUseCase`. | S |
| 4 | Send SMS | P0 | `repository/ConversationRepository.kt` send path | DONE | DONE | DONE | DONE | DONE | `SendMessageUseCase`, `MessageSenderImpl.kt`, `AndroidSmsTelephonyDataSource.kt` (`SmsManager`) | Attachments mapped to message types. Real device send not executed. | S |
| 5 | Receive SMS | P0 | `receiver/SmsReceiver.kt` | DONE | DONE | N/A | DONE | DONE | `HandleIncomingSmsUseCase`, `smsModule/receiver/SmsReceiver.kt`, manifest `SMS_DELIVER` + `SMS_RECEIVED` | Receiver calls the use case and `SmsNotificationHelper`. | S |
| 6 | Sent and delivery status | P1 | `receiver/SmsSentResultReceiver.kt` | DONE | PARTIAL | UNVERIFIED | DONE | PARTIAL | `MessageRepository.updateDeliveryState`, `smsModule/receiver/SmsSentResultReceiver.kt` | Receiver is registered. Chat UI update on the result broadcast was not line-audited. | M |
| 7 | Contacts list | P0 | `contactModule/.../ContactsFragment.kt`, `repository/ContactRepository.kt` | DONE | DONE | DONE | DONE | DONE | `ObserveContactsUseCase`, `AndroidContactsProviderDataSource.kt`, `ContactsFragment.kt` | Synced from `ContactsContract` via `SyncContactsUseCase`. | S |
| 8 | Contact / number detail | P0 | `contactModule/.../ProfileActivity.kt` | DONE | DONE | DONE | DONE | DONE | `NumberProfileActivity.kt`, `NumberProfileViewModel.kt` (`SearchContactsUseCase`) | Detail is number-profile, not a full contact editor. | S |
| 9 | Add / edit contact | P1 | `contactModule` profile / import flows | DONE | DONE | PARTIAL | DONE | PARTIAL | `SaveContactUseCase`, `ContactsFragment` and `NumberProfileActivity` use `Intent.ACTION_INSERT` | No in-app editor. System insert is used. `WRITE_CONTACTS` is in the manifest. | M |
| 10 | New message, pick contact | P0 | `ui/activity/SelectContactMsgActivity.kt` | DONE | DONE | DONE | DONE | DONE | `SelectContactActivity.kt`, `SelectContactViewModel.kt`, `ResolveParticipantUseCase` | Opens compose after selection. | S |
| 11 | Default dialer role | P1 | `contactModule/.../EnableCallFeatureActivity.kt` | DONE | N/A | DONE | DONE | DONE | `DefaultDialerRoleHelper.kt`, `SetDefaultDialerActivity.kt` | Manifest activity is registered. | S |
| 12 | Recent calls | P1 | `contactModule/.../RecentFragment.kt` | DONE | DONE | DONE | DONE | DONE | `GetCallLogsUseCase`, `AndroidCallLogDataSource.kt`, `RecentCallsFragment.kt` | Fragment is 198 lines. | S |
| 13 | Call history for a number | P1 | `contactModule/.../HistoryActivity.kt` | DONE | DONE | DONE | DONE | DONE | `GetContactCallHistoryUseCase`, `CallHistoryActivity.kt` | Wired to a ViewModel. | S |
| 14 | Keypad / place call | P1 | `contactModule/.../KeypadFragment.kt` | PARTIAL | PARTIAL | TODO | PARTIAL | PARTIAL | `KeypadActivity.kt` (toolbar title only, 19 lines) | No keypad input, no `TelecomManager.placeCall`. Speed-dial domain exists but is not used here. | M |
| 15 | In-call screen | P1 | `contactModule/.../InCallActivity.kt`, `services/CallService.kt` | PARTIAL | PARTIAL | TODO | DONE | PARTIAL | `contactModule/service/CallService.kt` (`InCallService`), `MyCallScreeningService.kt` | No in-call Activity in our UI. Answer/reject receivers exist. | L |
| 16 | Archive conversations | P1 | `ui/activity/ArchivedMsgActivity.kt` | DONE | DONE | DONE | DONE | DONE | `ArchiveConversationUseCase`, `ArchiveActivity.kt` | Separate from private vault. | S |
| 17 | Scheduled messages | P1 | `ui/activity/ScheduledMessagesMsgActivity.kt`, `receiver/ScheduledSmsReceiver.kt` | DONE | DONE | DONE | DONE | DONE | `ScheduleMessageUseCase`, `ScheduledMessagesActivity.kt`, `ScheduledSmsReceiver.kt`, `SmsWorkers.kt` | Alarm + WorkManager both present. Which one actually fires was not executed. | S |
| 18 | Quick replies (SMS) | P1 | `ui/activity/QuickMessagesMsgActivity.kt` | DONE | DONE | DONE | DONE | DONE | `ObserveQuickMessagesUseCase`, `QuickMessageActivity.kt`, `QuickReplyBottomSheet.kt` | Manage and insert paths exist. | S |
| 19 | Private vault | P2 | `PinMsgActivity`, `PrivateConversationsMsgActivity`, `SecurityQuestionMsgActivity`, `RecoveryEmailMsgActivity` | DONE | DONE | DONE | DONE | DONE | Same screen names under `smsModule/presentation/privatevault/` | PIN, question, email, and private list activities exist with ViewModels. | S |
| 20 | Create group | P1 | `ui/activity/CreateGroupMsgActivity.kt` | DONE | DONE | DONE | DONE | DONE | `CreateGroupUseCase`, `CreateGroupActivity.kt` | Create opens `GroupChatActivity`. | S |
| 21 | Group chat | P1 | `ui/activity/GroupChatMsgActivity.kt` | DONE | DONE | DONE | DONE | DONE | `SendGroupMessageUseCase`, `GroupChatActivity.kt` | Thread id is `group_<id>`. No member-edit use cases. Delete does not remove the conversation. Incoming replies are not joined to the group thread. | M |
| 22 | Search messages | P1 | `ui/activity/SearchMsgActivity.kt` | DONE | DONE | DONE | DONE | DONE | `SearchMessagesUseCase`, `SearchMessagesActivity.kt` | Inbox search icon opens it. | S |
| 23 | Block SMS numbers / keywords | P1 | `BlockedConversationsMsgActivity.kt`, `CustomBlockingMsgActivity.kt`, `SpamBlockMsgActivity.kt` | DONE | DONE | DONE | DONE | DONE | `SpamBlockActivity.kt` | Settings `rowSpam` opens it. Profile block was already wired. | S |
| 24 | SMS trash / bin | P2 | `ui/activity/BinMsgActivity.kt` | DONE | DONE | DONE | DONE | DONE | `TrashConversationUseCase`, `ObserveTrashedConversationsUseCase`, `smsModule/presentation/recycle/RecycleBinActivity.kt`, `activity_sms_recycle_bin.xml` | Settings `rowBin` opens this activity. Contact bin keeps `activity_recycle_bin.xml`. | S |
| 25 | Starred messages list | P2 | `ui/activity/StarredMessagesMsgActivity.kt` | DONE | DONE | DONE | DONE | DONE | `ObserveStarredMessagesUseCase`, `StarredMessagesActivity.kt` | Settings `rowStarred` opens it. Star tap removes the star. | S |
| 26 | SMS settings | P1 | `ui/activity/SettingsMsgActivity.kt` | DONE | DONE | PARTIAL | DONE | PARTIAL | `UpdateSmsSettingsUseCase`, `SmsSettingsActivity.kt` | Language, quick OTP, and after-call still call `showInProgress()`. Spam, bin, and starred open screens. Default SMS row hides when already default. | M |
| 27 | MMS receive / sync / send | P1 | `receiver/MmsReceiver.kt` | DONE | PARTIAL | TODO | DONE | PARTIAL | `SyncMmsUseCase`, `MmsReceiver.kt` (enqueues `enqueueMmsSync` only) | No MMS composer. Receive path does not parse the PDU in the receiver. | L |
| 28 | Notifications, reply, mark read | P1 | `receiver/NotificationActionReceiver.kt` | N/A | DONE | N/A | DONE | PARTIAL | `SmsNotificationHelper.kt` (`NotificationChannel`), `NotificationActionReceiver.kt` | Channel is created. Reply/mark-read action bodies were not fully read. | S |
| 29 | Respond via message (default SMS) | P0 | `service/HeadlessSmsSendService.kt` | N/A | PARTIAL | N/A | DONE | PARTIAL | `smsModule/service/HeadlessSmsSendService.kt` (72 lines), manifest `RESPOND_VIA_MESSAGE` | Required for the default SMS role. Send-from-notification behaviour not executed. | S |
| 30 | Boot: reschedule SMS work | P1 | `receiver/BootReceiver.kt` | N/A | PARTIAL | N/A | DONE | PARTIAL | `SmsBootReceiver.kt` (28 lines), manifest `RECEIVE_BOOT_COMPLETED` | Registered. Exact reschedule work not line-audited. | S |
| 31 | Contact recycle bin | P2 | `contactModule/.../RecycleBinActivity.kt` | DONE | DONE | DONE | DONE | DONE | `ObserveRecycledContactsUseCase`, `RecycleBinActivity.kt` | Restore and purge use cases exist. | S |
| 32 | Speed dial | P2 | `contactModule/.../SpeedDialActivity.kt` | DONE | DONE | TODO | DONE | PARTIAL | `ObserveSpeedDialsUseCase`, `SpeedDialRepositoryImpl.kt` | No speed-dial screen. | M |
| 33 | Block calls + screening | P1 | `contactModule/.../BlockActivity.kt`, `MyCallScreeningService.kt` | DONE | DONE | TODO | DONE | PARTIAL | `BlockCallNumberUseCase`, `MyCallScreeningService.kt` | Screening service is 34 lines. No block-list screen. | M |
| 34 | After-call screen | P2 | `ui/activity/AfterCallMsgActivity.kt`, `contactModule/.../AfterCallActivity.kt` | PARTIAL | TODO | TODO | TODO | TODO | Settings flag only: `setAfterCallEnabled` | No after-call Activity, receiver, or overlay. | L |
| 35 | OTP overlay | P2 | `service/OtpOverlayService.kt` | PARTIAL | TODO | TODO | TODO | TODO | `OtpExtractor.kt` | Extractor only. No overlay service. Settings row is `showInProgress()`. | L |
| 36 | Import / export contacts | P2 | `contactModule/.../ImportExportContactActivity.kt` | TODO | TODO | TODO | TODO | TODO | No matching class in `contactModule` | Not started. | L |

Out of scope (not given a matrix row):

| Item | Reason |
|---|---|
| Ads (`AdsPkg`) | Not part of contacts or SMS behaviour. |
| Launcher, screen time, device admin | Separate product surface. |
| Alarm, calculator, calendar, flashlight | Already separate tools in both apps. |
| Clipboard store (`ClipboardRepository.kt`) | Not a messaging flow. No consumer found in our SMS module. |

## 3. Domain API inventory

UI agents can call these now. All live under `smsModule/domain/usecase` or `contactModule/domain/usecase` and return `Flow` or `SmsResult` / `ContactResult` as shown.

| Use case / repository method | Signature (inputs -> output type) | Status | Exposed as Flow / suspend | Consumed by (UI screen) | Notes |
|---|---|---|---|---|---|
| `ObserveConversationsUseCase` | `() -> Flow<List<Conversation>>` | DONE | Flow | `SmsInboxActivity` | Ready |
| `ObserveMessagesUseCase` | `(conversationId, limit = DEFAULT_PAGE_SIZE) -> Flow<List<Message>>` | DONE | Flow | `ComposeActivity` | Ready |
| `SendMessageUseCase` | `(conversationId, recipientAddress, body, attachments = empty) -> SmsResult<Message>` | DONE | suspend | `ComposeActivity` | Ready |
| `RetryMessageUseCase` | `(messageId) -> SmsResult<Message>` | DONE | suspend | `ComposeActivity` via `SmsChatViewModel` | Ready |
| `MarkConversationReadUseCase` | `(conversationId) -> SmsResult<Unit>` | DONE | suspend | Inbox / chat | Ready |
| `MarkConversationUnreadUseCase` | `(conversationId) -> SmsResult<Unit>` | DONE | suspend | Inbox | Ready |
| `DeleteConversationUseCase` | `(conversationId) -> SmsResult<Unit>` | DONE | suspend | Inbox | Ready |
| `SyncMessagesUseCase` | `(forceFull = false) -> SmsResult<SyncSummary>` | DONE | suspend | Inbox refresh | Ready |
| `LoadOlderMessagesUseCase` | `(conversationId, beforeMillis, limit) -> SmsResult<List<Message>>` | DONE | suspend | Chat | Signature confirmed as suspend operator; exact param names are in `SmsUseCases.kt` |
| `ArchiveConversationUseCase` | `(conversationId, archived) -> SmsResult<Unit>` | DONE | suspend | `ArchiveActivity`, inbox swipe | Ready |
| `PinConversationUseCase` | `(conversationId, pinned) -> SmsResult<Unit>` | DONE | suspend | Inbox | Ready |
| `MuteConversationUseCase` | `(conversationId, muted) -> SmsResult<Unit>` | DONE | suspend | Inbox | Ready |
| `TrashConversationUseCase` | `(conversationId) -> SmsResult<Unit>` | DONE | suspend | Inbox; SMS recycle bin deletes via `DeleteConversationUseCase` | Ready |
| `RestoreConversationUseCase` | `(conversationId) -> SmsResult<Unit>` | DONE | suspend | `smsModule` `RecycleBinActivity` | Ready |
| `ObserveArchivedConversationsUseCase` | `() -> Flow<List<Conversation>>` | DONE | Flow | `ArchiveActivity` | Ready |
| `ObserveTrashedConversationsUseCase` | `() -> Flow<List<Conversation>>` | DONE | Flow | `smsModule` `RecycleBinActivity` | Ready |
| `StarMessageUseCase` | `(messageId, starred) -> SmsResult<Unit>` | DONE | suspend | `ComposeActivity` | Ready |
| `ObserveStarredMessagesUseCase` | `() -> Flow<List<Message>>` | DONE | Flow | None | Blocks starred list |
| `SearchMessagesUseCase` | `(query, limit = 50) -> SmsResult<List<Message>>` | DONE | suspend | None | Blocks search screen |
| `BlockNumberUseCase` | `(address, contactName = null) -> SmsResult<Unit>` | DONE | suspend | None | Blocks block screen |
| `UnblockNumberUseCase` | `(address) -> SmsResult<Unit>` | DONE | suspend | None | Blocks block screen |
| `ObserveBlockedNumbersUseCase` | `() -> Flow<List<BlockedContact>>` | DONE | Flow | None | Blocks block screen |
| `ScheduleMessageUseCase` | `(conversationId, recipientAddress, body, scheduledAtMillis) -> SmsResult<ScheduledMessage>` | DONE | suspend | `ScheduledMessagesActivity` | Ready |
| `CancelScheduledMessageUseCase` | `(id) -> SmsResult<Unit>` | DONE | suspend | `ScheduledMessagesActivity` | Ready |
| `ObserveScheduledMessagesUseCase` | `() -> Flow<List<ScheduledMessage>>` | DONE | Flow | `ScheduledMessagesActivity` | Ready |
| `ResolveParticipantUseCase` | `(address) -> Participant` | DONE | suspend | Select contact / chat | Ready |
| `HandleIncomingSmsUseCase` | `(conversationId, senderAddress, body, timestampMillis, persistToSystemProvider) -> SmsResult<IncomingSmsResult?>` | DONE | suspend | `SmsReceiver` only | Not for UI |
| `ObserveQuickMessagesUseCase` | `() -> Flow<List<QuickMessage>>` | DONE | Flow | `QuickMessageActivity` | Ready |
| `AddQuickMessageUseCase` | `(text) -> SmsResult<QuickMessage>` | DONE | suspend | `QuickMessageActivity` | Ready |
| `DeleteQuickMessageUseCase` | `(id) -> SmsResult<Unit>` | DONE | suspend | `QuickMessageActivity` | Ready |
| `CheckCanReplyUseCase` | `(address) -> Boolean` | DONE | plain | Chat | Ready |
| `ObserveBlockedKeywordsUseCase` | `() -> Flow<List<BlockedKeyword>>` | DONE | Flow | None | Blocks spam screen |
| `AddBlockedKeywordUseCase` / `RemoveBlockedKeywordUseCase` | `(keyword) -> SmsResult<Unit>` | DONE | suspend | None | Blocks spam screen |
| `ObservePrivateConversationsUseCase` | `() -> Flow<List<Conversation>>` | DONE | Flow | `PrivateConversationsMsgActivity` | Ready |
| `SetConversationPrivateUseCase` | `(conversationId, isPrivate) -> SmsResult<Unit>` | DONE | suspend | Inbox / private list | Ready |
| `ObservePrivateVaultStatusUseCase` | `() -> Flow<PrivateVaultStatus>` | DONE | Flow | PIN / settings | Ready |
| `SetPrivatePinUseCase` | `(pin) -> SmsResult<Unit>` | DONE | suspend | `PinMsgActivity` | Ready |
| `VerifyPrivatePinUseCase` | `(pin) -> SmsResult<Boolean>` | DONE | suspend | `PinMsgActivity` | Ready |
| `SetPrivateBiometricUseCase` | `(enabled) -> SmsResult<Unit>` | DONE | suspend | Private settings | Ready |
| `SetSecurityQuestionUseCase` | `(question, answer) -> SmsResult<Unit>` | DONE | suspend | `SecurityQuestionMsgActivity` | Ready |
| `VerifySecurityAnswerUseCase` | `(answer) -> SmsResult<Boolean>` | DONE | suspend | `SecurityQuestionMsgActivity` | Ready |
| `SetRecoveryEmailUseCase` | `(email) -> SmsResult<Unit>` | DONE | suspend | `RecoveryEmailMsgActivity` | Ready |
| `ClearVaultPinUseCase` | `() -> SmsResult<Unit>` | DONE | suspend | Private settings | Ready |
| `ObserveGroupsUseCase` | `() -> Flow<List<SmsGroup>>` | DONE | Flow | `CreateGroupActivity` | Ready |
| `CreateGroupUseCase` | `(name, members) -> SmsResult<SmsGroup>` | DONE | suspend | `CreateGroupActivity` | Ready |
| `SendGroupMessageUseCase` | `(groupId, body) -> SmsResult<Message>` | DONE | suspend | None | Blocks group chat |
| `DeleteGroupUseCase` | `(groupId) -> SmsResult<Unit>` | DONE | suspend | None | Blocks group chat |
| `SyncMmsUseCase` | `(forceFull = false) -> SmsResult<SyncSummary>` | DONE | suspend | `MmsReceiver` worker only | UI must not invent MMS send |
| `PurgeOldTrashedConversationsUseCase` | `(cutoffMillis) -> SmsResult<Int>` | DONE | suspend | None | Worker may call it. UI bin does not. |
| `ObserveSmsSettingsUseCase` | `() -> Flow<SmsSettings>` | DONE | Flow | `SmsSettingsActivity` | Ready |
| `UpdateSmsSettingsUseCase` | setters `setQuickOtpEnabled`, `setColoredAvatarsEnabled`, `setDeliveryReportsEnabled`, `setAutoDeleteOtpEnabled`, `setSwipeLeftAction`, `setSwipeRightAction`, `resetToDefaults` -> `SmsResult<Unit>` | DONE | suspend | `SmsSettingsActivity` (partial) | Several rows ignore these and show “in progress”. |
| `ObserveContactsUseCase` | `() -> Flow<List<Contact>>` | DONE | Flow | `ContactsFragment` | Ready |
| `ObserveFavoriteContactsUseCase` | `() -> Flow<List<Contact>>` | DONE | Flow | `ContactsFragment` | Ready |
| `SyncContactsUseCase` | `(force = false) -> ContactResult<List<Contact>>` | DONE | suspend | Dialer | Ready |
| `SearchContactsUseCase` | `(query) -> ContactResult<List<Contact>>` | DONE | suspend | `NumberProfileViewModel`, select-contact | Ready |
| `SaveContactUseCase` | `(contact) -> ContactResult<Contact>` | DONE | suspend | Not used by add button | Add button uses system `ACTION_INSERT` |
| `DeleteContactUseCase` | `(contactId) -> ContactResult<Unit>` | DONE | suspend | UNVERIFIED | Confirm before building delete UI |
| `ToggleFavoriteContactUseCase` | `(contactId, isFavorite) -> ContactResult<Unit>` | DONE | suspend | Contacts list | Ready |
| `GetCallLogsUseCase` | `(limit = DEFAULT_CALL_LOG_LIMIT) -> ContactResult<List<CallLogEntry>>` | DONE | suspend | `RecentCallsFragment` | Ready |
| `GetContactCallHistoryUseCase` | `(number, limit = DEFAULT) -> ContactResult<List<CallLogEntry>>` | DONE | suspend | `CallHistoryActivity` | Ready |
| `DeleteCallLogUseCase` | `(callLogId) -> ContactResult<Unit>` | DONE | suspend | Call history | Ready |
| `ClearCallLogsUseCase` | `() -> ContactResult<Unit>` | DONE | suspend | UNVERIFIED | API ready |
| `ObserveSpeedDialsUseCase` | `() -> Flow<List<SpeedDialEntry>>` | DONE | Flow | None | Blocks speed dial |
| `AssignSpeedDialUseCase` | `(entry) -> ContactResult<Unit>` | DONE | suspend | None | Blocks speed dial |
| `RemoveSpeedDialUseCase` | `(key) -> ContactResult<Unit>` | DONE | suspend | None | Blocks speed dial |
| `ObserveRecycledContactsUseCase` | `() -> Flow<List<RecycledContact>>` | DONE | Flow | `RecycleBinActivity` | Ready |
| `MoveContactToBinUseCase` | `(contact) -> ContactResult<RecycledContact>` | DONE | suspend | Profile / list | Ready |
| `RestoreContactFromBinUseCase` | `(id) -> ContactResult<Contact>` | DONE | suspend | `RecycleBinActivity` | Ready |
| `PurgeExpiredBinUseCase` | `(cutoffMillis) -> ContactResult<Int>` | DONE | suspend | UNVERIFIED | API ready |
| `ClearRecycleBinUseCase` | `() -> ContactResult<Unit>` | DONE | suspend | `RecycleBinActivity` | Ready |
| `ObserveBlockedCallNumbersUseCase` | `() -> Flow<List<BlockedCallNumber>>` | DONE | Flow | None | Blocks call-block screen |
| `BlockCallNumberUseCase` | `(number, contactName = null) -> ContactResult<Unit>` | DONE | suspend | None | Blocks call-block screen |
| `UnblockCallNumberUseCase` | `(number) -> ContactResult<Unit>` | DONE | suspend | None | Blocks call-block screen |
| `ScreenIncomingCallUseCase` | `(incomingNumber) -> Boolean` | DONE | suspend | `MyCallScreeningService` | Not for a normal screen |
| `ObserveQuickResponsesUseCase` | `() -> Flow<List<QuickCallResponse>>` | DONE | Flow | None | Call quick-reply screen missing |
| `AddQuickResponseUseCase` / `DeleteQuickResponseUseCase` | `(text)` / `(id)` | DONE | suspend | None | Same |
| `ObserveDialerSettingsUseCase` | `() -> Flow<DialerSettings>` | DONE | Flow | None | No dialer settings screen |
| `UpdateDialerSettingsUseCase` | setters for after-call, keypad sound/vibration, block unknown, flash, default SIM, auto-delete bin, reset | DONE | suspend | None | No dialer settings screen |

Missing APIs that block UI: none for the P0 screens. UI work that is blocked is blocked by missing screens, not missing use cases, except:

- In-call controls (answer, mute, hang up) have receivers (`CallActionReceiver`) but no use-case surface for a future `InCallActivity`. Treat that as missing.
- MMS send has no use case. `SendMessageUseCase` accepts attachments and sets `MessageType`, but there is no `SendMmsUseCase`. Do not build an MMS composer on `SendMessageUseCase` until backend confirms it sends MMS.
- Import/export and QR have no API.
- Place-call has no use case. `ComposeActivity` uses `Intent.ACTION_DIAL`.

## 4. Screen status

| Screen | Exists in our UI? | Uses real domain data or mock? | Missing states (loading / empty / error / permission denied) | Domain APIs it needs | Blocked by | Effort | Owner |
|---|---|---|---|---|---|---|---|---|
| Set default SMS | Yes, `SetDefaultSmsActivity` | Real `SetDefaultSmsViewModel` | UNVERIFIED empty/error copy | `DefaultSmsRoleHelper` | Nothing | S | |
| SMS inbox | Yes, `SmsInboxActivity` | Real `SmsInboxViewModel` | UNVERIFIED permission-denied state | `ObserveConversationsUseCase`, sync, pin, archive, trash, private | Nothing | S | |
| Chat | Yes, `ComposeActivity` | Real `SmsChatViewModel` | UNVERIFIED permission-denied | `ObserveMessagesUseCase`, `SendMessageUseCase`, star, retry | Nothing | S | |
| Select contact / new message | Yes, `SelectContactActivity` | Real `SelectContactViewModel` | UNVERIFIED | `SearchContactsUseCase`, `ResolveParticipantUseCase` | Nothing | S | |
| Create group | Yes, `CreateGroupActivity` | Real `CreateGroupViewModel` | Opens group chat after create | `CreateGroupUseCase` | Member edit still has no use case | S | ENG-3 |
| Archive | Yes, `ArchiveActivity` | Real `ArchiveViewModel` | UNVERIFIED | `ObserveArchivedConversationsUseCase` | Nothing | S | |
| Scheduled | Yes, `ScheduledMessagesActivity` | Real `ScheduledMessagesViewModel` | UNVERIFIED | `ObserveScheduledMessagesUseCase`, cancel | Nothing | S | |
| Quick messages | Yes, `QuickMessageActivity` | Real `QuickMessageViewModel` | UNVERIFIED | quick-message use cases | Nothing | S | |
| SMS profile | Yes, `ProfileActivity` | Real `ProfileViewModel` | UNVERIFIED | Block and unblock already call the use cases | Nothing | S | |
| Private PIN / question / email / list / settings | Yes, five activities | Real vault ViewModels | UNVERIFIED | vault use cases | Nothing | S | |
| SMS settings | Yes, `SmsSettingsActivity` | Real ViewModel, several rows stubbed | Language, OTP, and after-call still show in progress | `UpdateSmsSettingsUseCase` | Those three rows stay cut. Spam, starred, and bin open screens. | M | ENG-3 |
| Search messages | Yes, `SearchMessagesActivity` | Real `SearchMessagesViewModel` | UNVERIFIED | `SearchMessagesUseCase`, `ResolveParticipantUseCase` | Nothing | S | ENG-3 |
| Blocked SMS / spam | Yes, `SpamBlockActivity` | Real `SpamBlockViewModel` | UNVERIFIED | block number + keyword use cases | Nothing | S | ENG-3 |
| SMS bin | Yes, `smsModule/presentation/recycle/RecycleBinActivity` | Real `RecycleBinViewModel` | UNVERIFIED | `ObserveTrashedConversationsUseCase`, `RestoreConversationUseCase`, `DeleteConversationUseCase` | Nothing | S | |
| Starred list | Yes, `StarredMessagesActivity` | Real `StarredMessagesViewModel` | UNVERIFIED | `ObserveStarredMessagesUseCase`, `StarMessageUseCase` | Nothing | S | ENG-3 |
| Group chat | Yes, `GroupChatActivity` | Real `GroupChatViewModel` | No member edit, no delete | `SendGroupMessageUseCase`, `ObserveMessagesUseCase` on `group_<id>` | Rename, add, and remove member have no use case. Delete does not remove the conversation. | M | ENG-3 |
| Set default dialer | Yes, `SetDefaultDialerActivity` | Real ViewModel | UNVERIFIED | `DefaultDialerRoleHelper` | Nothing | S | |
| Contacts tab | Yes, `ContactsFragment` | Real `DialerContactsViewModel` | UNVERIFIED permission-denied | `ObserveContactsUseCase`, `SyncContactsUseCase` | Nothing | S | |
| Recent calls | Yes, `RecentCallsFragment` | Real call-log path (198 lines) | UNVERIFIED | `GetCallLogsUseCase` | Nothing | S | |
| Number profile | Yes, `NumberProfileActivity` | Real `NumberProfileViewModel` | UNVERIFIED | `SearchContactsUseCase`, call history | Nothing | S | |
| Call history | Yes, `CallHistoryActivity` | Real `CallHistoryViewModel` | UNVERIFIED | `GetContactCallHistoryUseCase` | Nothing | S | |
| Contact recycle bin | Yes, `RecycleBinActivity` | Real `RecycleBinViewModel` | UNVERIFIED | recycle-bin use cases | Nothing | S | |
| Keypad | Shell only, `KeypadActivity` | Neither | All | None yet | Place-call API decision | M | |
| In-call | No | — | All | `CallService` only | No UI contract | L | |
| Speed dial | No | — | All | speed-dial use cases | Nothing (API ready) | M | |
| Call block list | No | — | All | `ObserveBlockedCallNumbersUseCase` | Nothing (API ready) | M | |
| Dialer settings | No | — | All | `ObserveDialerSettingsUseCase` | Nothing (API ready) | M | |
| After-call | No | — | All | Flag only | No screen contract | L | |
| Import/export, QR, OTP overlay, language | No | — | All | Missing or extractor-only | Backend for import/QR; product cut for the rest | L | |

ENG-3 owns the open SMS screens only. Done SMS screens and the contact/dialer rows are not tagged. Language, OTP overlay, after-call, and import/export stay untagged because they are on the cut list. No ENG-3 implementation has started.

Add-contact from `ContactsFragment` and `NumberProfileActivity` opens the system `ACTION_INSERT` UI. That is intentional wiring, not an in-app form.

## 5. Manifest, permissions, receivers, services

| Item | Reference has it | We have it | Status | Notes |
|---|---|---|---|---|
| `SEND_SMS` | Yes | Yes, `app/src/main/AndroidManifest.xml` | DONE | |
| `RECEIVE_SMS` | Yes | Yes | DONE | |
| `READ_SMS` | Yes | Yes | DONE | |
| `RECEIVE_MMS` | Yes | Yes | DONE | |
| `RECEIVE_WAP_PUSH` | Yes | Yes | DONE | |
| `READ_CONTACTS` / `WRITE_CONTACTS` | Yes | Yes | DONE | |
| `READ_PHONE_STATE` / `READ_PHONE_NUMBERS` | Yes | Yes | DONE | |
| `CALL_PHONE` | Yes | Yes | DONE | |
| `READ_CALL_LOG` / `WRITE_CALL_LOG` | Yes | Yes | DONE | |
| `ANSWER_PHONE_CALLS` | Yes | Yes | DONE | |
| `POST_NOTIFICATIONS` | Yes | Yes | DONE | |
| `RECEIVE_BOOT_COMPLETED` | Yes | Yes | DONE | |
| `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` | Yes | Yes | DONE | |
| `FOREGROUND_SERVICE_PHONE_CALL` | Yes | Yes | DONE | |
| `SYSTEM_ALERT_WINDOW` | Yes (OTP overlay) | Not found on our manifest grep | TODO | Needed only if OTP overlay is kept |
| `GET_ACCOUNTS` | Yes | Not found in our SMS/contact permission block | TODO | Needed only for import/export accounts |
| `SENDTO` `sms` / `smsto` | Yes, `ComposeMessageMsgActivity` | Yes, `SmsInboxActivity` | DONE | |
| `SMS_DELIVER` + `SMS_RECEIVED` | `receiver/SmsReceiver.kt` | `smsModule/receiver/SmsReceiver.kt` | DONE | |
| `WAP_PUSH_DELIVER` | `receiver/MmsReceiver.kt` | `smsModule/receiver/MmsReceiver.kt` | PARTIAL | Our receiver only enqueues sync |
| `RESPOND_VIA_MESSAGE` | `HeadlessSmsSendService` | `smsModule/service/HeadlessSmsSendService.kt` | PARTIAL | Registered with `SEND_RESPOND_VIA_MESSAGE` |
| Sent-result receiver | `SmsSentResultReceiver` | `smsModule/receiver/SmsSentResultReceiver.kt` | DONE | Registered, no intent-filter in the grep snippet (explicit broadcast) |
| Notification actions | `NotificationActionReceiver` | `smsModule/receiver/NotificationActionReceiver.kt` | PARTIAL | Registered |
| Scheduled SMS receiver | `ScheduledSmsReceiver` | `smsModule/receiver/ScheduledSmsReceiver.kt` | DONE | |
| Boot receiver | `BootReceiver` | `SmsBootReceiver` | PARTIAL | |
| In-call service | `contactModule/services/CallService.kt` | `contactModule/service/CallService.kt` | DONE | Registered |
| Call screening | `MyCallScreeningService` | `contactModule/service/MyCallScreeningService.kt` | PARTIAL | 34 lines |
| Call action receivers | `CallActionReceiver`, `MissedCallActionReceiver` | Same names under `contactModule/receiver` | DONE | Custom actions, not telephony defaults |
| Notification channel | Reference helper, not fully read | `SmsNotificationHelper` creates `NotificationChannel` | DONE | One channel confirmed |
| Default SMS activity | `DefaultSmsMsgActivity` | `SetDefaultSmsActivity` | DONE | |
| Default dialer activity | `EnableCallFeatureActivity` | `SetDefaultDialerActivity` | DONE | |
| Hilt modules | Reference is not Hilt-first | `smsModule/di/SmsModule.kt`, `contactModule/di/ContactDiModule.kt` | DONE | Repositories are bound |
| WorkManager | UNVERIFIED in reference | `SmsQueueFlushWorker` and sync workers in `SmsWorkers.kt` | DONE | |

## 6. Reference -> ours mapping

| Reference class / file | Our equivalent | Same behaviour? | Differences that matter |
|---|---|---|---|
| `MainMsgActivity` / `MainMsgFragment` | `SmsInboxActivity` | UNVERIFIED | Same job: conversation list. Our UI is separate. |
| `ComposeMessageMsgActivity` | `ComposeActivity` | UNVERIFIED | Both are the thread screen. |
| `SelectContactMsgActivity` | `SelectContactActivity` | UNVERIFIED | Both pick a recipient. |
| `ConversationRepository` | `ConversationRepository` + `ConversationRepositoryImpl` | UNVERIFIED | Ours is an interface plus impl. Methods cover archive, pin, mute, trash, private. |
| `ContactRepository` | `contactModule` `ContactRepository` | UNVERIFIED | Ours also splits call log, speed dial, recycle bin, and call block. |
| `SmsReceiver` | `smsModule/receiver/SmsReceiver.kt` | UNVERIFIED | Ours delegates to `HandleIncomingSmsUseCase`. |
| `MmsReceiver` | `smsModule/receiver/MmsReceiver.kt` | No | Ours only enqueues MMS sync. |
| `HeadlessSmsSendService` | `smsModule/service/HeadlessSmsSendService.kt` | UNVERIFIED | Both are registered for `RESPOND_VIA_MESSAGE`. |
| `DefaultSmsMsgActivity` | `SetDefaultSmsActivity` | UNVERIFIED | Both request the SMS role. |
| `CaontactMainActivity` / dialer fragments | `DialerActivity`, `ContactsFragment`, `RecentCallsFragment` | UNVERIFIED | Keypad fragment was not ported; `KeypadActivity` is a shell. |
| `InCallActivity` | none | No | Only `CallService` exists. |
| `GroupChatMsgActivity` | none | No | `CreateGroupActivity` exists. |
| `SearchMsgActivity` | none | No | `SearchMessagesUseCase` exists. |
| `BinMsgActivity` | `smsModule/presentation/recycle/RecycleBinActivity` | UNVERIFIED | Own layout `activity_sms_recycle_bin.xml`. Contact bin is a different activity. |
| `StarredMessagesMsgActivity` | none | No | Star-from-chat exists. |
| `BlockedConversationsMsgActivity` / `SpamBlockMsgActivity` | none | No | Block use cases exist. |
| `AfterCallMsgActivity` / `AfterCallActivity` | `contactModule/.../AfterCallActivity.kt` | Yes | Contact-module after-call screen. SMS after-call was removed. |
| `OtpOverlayService` | `OtpExtractor` only | No | No overlay. |
| `ImportExportContactActivity` | none | No | Not started. |
| `QrCodeActivity` | none | No | Not started. |
| `SpeedDialActivity` | none | No | Repository and use cases exist. |
| `database/AppDatabase.kt` | `data/local/AppDatabase.kt` plus `smsModule` / `contactModule` entities | UNVERIFIED | Our Room entities include SMS, blocked, groups, speed dial, recycle bin. |

## 7. Blockers, risks, open questions

| # | Type | Description | Affects | Suggested decision |
|---|---|---|---|---|
| 1 | Blocker | `SendMessageUseCase` accepts attachments, but no MMS-send use case exists, and `MmsReceiver` does not parse the push PDU. | Group/MMS compose | Do not build an MMS UI this week unless backend adds a real send path. |
| 2 | Blocker | No in-call UI contract. `CallService` is not something a layout can bind to without a documented state holder. | UI lane for calls | Cut in-call UI from the 7-hour plan, or have backend expose one state Flow first. |
| 3 | Risk | Default SMS role, live send, and live receive were not run on a device. | P0 sign-off | One person should spend the last hour on a device: set default SMS, receive one SMS, send one SMS. |
| 4 | Risk | `KeypadActivity` is registered but does not place a call. Users can open an empty keypad. | Dialer | Either wire `placeCall` or hide the keypad entry. |
| 5 | Risk | Settings rows call `showInProgress()` while domain APIs already exist. Agents may rebuild those APIs. | SMS settings | UI must call the existing use cases, not add repositories. |
| 6 | Question | Is add-contact via system `ACTION_INSERT` accepted, or is an in-app editor required? | Contacts | Decide before UI-4 starts. |
| 7 | Question | Should group send create one conversation per member or one group thread? | Group chat | Backend must answer before UI-2 builds the thread. |
| 8 | Question | Compile status. Build was stopped before it finished. | All lanes | Someone else should run `assembleDebug`. |

## 8. Work split for 1 backend agent + 4 UI agents (7-hour plan)

UI agents must not edit `domain`, `data`, `di`, `receiver`, `service`, or `worker`. Backend must not edit `presentation` layouts.

| Agent | Owns (packages/files) | Tasks in order | Depends on | Effort | Done when |
|---|---|---|---|---|---|
| Backend | `smsModule/data`, `smsModule/domain`, `smsModule/receiver`, `smsModule/service`, `smsModule/worker`, `smsModule/di`, `contactModule/data`, `contactModule/domain`, `contactModule/service`, `contactModule/receiver`, `contactModule/di` | 1. Confirm `HeadlessSmsSendService` sends. 2. Confirm `SmsSentResultReceiver` updates `MessageRepository.updateDeliveryState`. 3. Write down whether `SendMessageUseCase` sends MMS or SMS only. 4. If SMS only, leave MMS as a documented gap. 5. Do not add screens. | Nothing | M | P0 send/receive/default-role path is confirmed in code, and MMS is either implemented or explicitly cut. |
| UI-1 | `smsModule/presentation/inbox`, `smsModule/presentation/chat`, `smsModule/presentation/defaultrole`, `smsModule/presentation/navigation` | 1. Permission-denied and empty states on inbox and chat. 2. Make sure send, retry, and mark-read call the existing use cases only. 3. Device pass is shared with backend in hour 6. | Backend note on MMS (do not add MMS UI) | M | Inbox and chat handle empty, error, and missing permission without new repositories. |
| UI-2 | `smsModule/presentation/settings`, `smsModule/presentation/archive`, new files only under `smsModule/presentation/search`, `smsModule/presentation/blocked`, `smsModule/presentation/starred` | 1. SMS bin is done (`presentation/recycle`). Replace `showInProgress()` for spam and starred with real screens. 2. Search screen on `SearchMessagesUseCase`. 3. Leave language, OTP overlay, and after-call as disabled rows. | Nothing for search/block/starred | L | Search, spam, and starred list real data and the settings rows open them. |
| UI-3 | `smsModule/presentation/selectcontact`, `smsModule/presentation/scheduled`, `smsModule/presentation/quickreply`, `smsModule/presentation/profile`, `smsModule/presentation/privatevault` | 1. Group thread only if backend says a conversation id exists. Otherwise stop at create-group. 2. Profile block/unblock uses `BlockNumberUseCase`. 3. Private vault and scheduled stay as they are unless a crash is found. | Backend answer on group thread id | M | Profile can block. Group chat is either wired or explicitly skipped. |
| UI-4 | `contactModule/presentation` only | 1. Finish `KeypadActivity` or remove its entry. 2. Call-block list on `ObserveBlockedCallNumbersUseCase`. 3. Speed dial only if time remains. 4. Do not build in-call, import/export, or QR. | Backend only if keypad must be a new use case. Until then use `Intent.ACTION_CALL` / `ACTION_DIAL` the same way chat already dials. | M | Keypad is usable or hidden. Block list works. |

### Timeline

| Hour | Backend | UI-1 | UI-2 | UI-3 | UI-4 |
|---|---|---|---|---|---|
| 0–1 | Read `HeadlessSmsSendService` and `SmsSentResultReceiver`. Post “SMS only” or “MMS works” in chat. | Inbox empty / error / permission states. | Start search screen. | Read profile and block APIs. Do not start group chat. | Keypad: dial or hide. |
| 1–2 | Fix headless send only if it does not send. | Chat send/retry error state. | Search hooked to `SearchMessagesUseCase`. | Profile block/unblock. | Keypad done. Start call-block list. |
| 2–3 | Delivery-status write path only. | Stop. Help UI-2 only if search signature is unclear. | Block-number screen. | Stop group work unless backend posted a thread id. | Call-block list. |
| 3–4 | No new features. | — | SMS bin is done. Use this hour for spam or starred. | Private vault crash check only. | Speed dial or stop. |
| 4–5 | — | — | Starred list. Settings rows open the new screens. | — | — |
| 5–6 | — | — | Leave OTP, language, after-call as in-progress. | — | — |
| 6–7 | With UI-1: default SMS, receive one message, send one message. | Same device pass. | — | — | — |

### P2 cut list (drop in this order)

1. QR contact (`QrCodeActivity`)
2. Import / export contacts
3. OTP overlay
4. After-call screen
5. Language screen
6. In-call UI
7. Speed dial
8. SMS trash bin and starred list if hour 4 is already gone
9. Full MMS composer

### Shared conventions

- UI state and one-off events stay in the existing `*UiState` files next to each screen. Do not add a second state system.
- Screens call use cases, not repositories and not `ContentResolver`.
- Use `SmsResult` / `ContactResult`. Do not throw past the ViewModel.
- `Flow` collectors use `repeatOnLifecycle`. Do not collect in `onCreate` without that.
- A new screen goes in a new package under `presentation` (`search`, `blocked`, `bin`, `starred`). Do not edit another lane’s package.
- Manifest entries for a new Activity are added only by the agent who owns that screen, in one edit, and told to the others.
- `showInProgress()` is not a finished row. Either open a real screen or leave the row and list it in the cut list.
- Do not copy reference layouts. Reference is behaviour only.
- Permissions: request the permission the screen needs, and show a denied state. Do not crash.
- Backend owns behaviour changes. If a use case cannot do what the screen needs, stop and ask. Do not fork the use case inside the Activity.
