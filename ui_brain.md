# `ui_brain.md` — Messaging (`smsModule`) Presentation Knowledge Transfer

> **Audience:** Incoming UI Implementation Agent (Kotlin + XML)
> **Purpose:** Complete, concrete handoff for continuing the `smsModule` presentation layer in `/Users/elisionmac/Documents/Jatin Android/live-weather` without losing architectural discipline, design fidelity, or lessons learned.
> **Rule of Truth:** Do **not** guess or invent missing domain behavior. Anything not directly observed in code or confirmed by the TL is marked **`UNVERIFIED`**.

---

## 1. Project Snapshot

- **App Purpose:** `live-weather` (`com.jaydippatel.liveweather`) is a multi-module Android launcher/utility app containing Weather, Launcher, Calculator, and **Messaging (`smsModule`)**.
- **Tech Stack:**
  - Kotlin + **XML Views only** (no Jetpack Compose).
  - **ViewBinding** (`buildFeatures { viewBinding = true }` in `app/build.gradle.kts`).
  - **SDK:** `minSdk = 24`, `targetSdk = 36`, `compileSdk = 37`, Java 11.
  - **DI:** Dagger Hilt + KSP (`@HiltAndroidApp`, `@AndroidEntryPoint`, `@HiltViewModel`).
  - **Async & State:** Kotlin Coroutines, `StateFlow<UiState>`, `SharedFlow<Event>`, `lifecycleScope` + `repeatOnLifecycle(Lifecycle.State.STARTED)`.
  - **UI Toolkit:** Material Design 3 + AndroidX (`ConstraintLayout`, `RecyclerView` + `ListAdapter`, `DrawerLayout`, `BottomSheetDialogFragment`, `DialogFragment`).
  - **Note on Global Rules vs Project Convention:** Global user rules mention SDP/SSP and LiveData, whereas `PROJECT_KNOWLEDGE_BASE.md` and the existing `smsModule` codebase use **`dp`/`sp`** (in `dimens.xml` and `styles.xml`) and **`StateFlow`/`SharedFlow`**. Always follow `PROJECT_KNOWLEDGE_BASE.md` + existing `smsModule` patterns; ask the TL if a new screen seems to conflict.
- **Presentation-Layer Scope:** `app/src/main/java/com/jaydippatel/liveweather/smsModule/presentation/` and `app/src/main/res/`.
- **Current Messaging (`smsModule`) Status:**
  - **Implemented:** Default SMS role & permission gate, Inbox (with drawer, multi-select, swipe actions, empty/syncing bar), Chat/Compose (with scheduled draft, attachment tray, quick reply sheet, link highlighting, failed retry, scheduled send-now confirmation, SIM picker, long-press menu), Contact/Conversation Profile (saved & unsaved variants), Archive, Scheduled Messages list, Quick Messages manager, and Private Vault (PIN, Security Question, Recovery Email, Private Conversations, Private Settings).
  - **Out of Scope:** All Ads / native ad banners / "Play Free Game AD" items shown in Figma/reference screenshots are **explicitly out of scope** per TL.

---

## 2. Non-Negotiable Rules

### Layer Boundaries
- **Allowed paths (UI Agent may create/modify):**
  - `app/src/main/java/com/jaydippatel/liveweather/smsModule/presentation/**`
  - `app/src/main/res/layout/**` (SMS layouts only)
  - `app/src/main/res/drawable/**` (SMS drawables only)
  - `app/src/main/res/values/strings.xml`, `colors.xml`, `dimens.xml` (SMS sections only)
  - `app/src/main/AndroidManifest.xml` (only to register new SMS Activities)
  - `app/src/main/java/com/jaydippatel/liveweather/launcher/ui/desktop/DesktopPageFragment.kt` (only if entry-point wiring is requested)
- **Forbidden paths (UI Agent must NEVER modify without explicit TL approval):**
  - `smsModule/core/**`
  - `smsModule/domain/**`
  - `smsModule/data/**`
  - `smsModule/di/**`
  - `smsModule/receiver/**`, `smsModule/worker/**`, `smsModule/service/**`
  - `app/src/main/java/com/jaydippatel/common/**` (shared across all modules)
  - `app/build.gradle.kts`, `gradle/libs.versions.toml`
  - Other feature modules (`calculatorModule`, `launcher`, `weather`, etc.)

### When Something Outside Presentation Is Missing
1. **Stop immediately.** Do not add fake repository methods, mock use cases, or modify `domain`/`data`/`di`.
2. State the exact missing contract (model field, use case, repository method, DI binding, or permission).
3. Show which screen and interaction need it.
4. Wait for TL approval or TL-side implementation.

### Approval Rules
- **Dependencies:** Never add Gradle dependencies without TL approval.
- **Shared Resources:** Never alter shared `styles.xml`, `themes.xml`, or `common/` classes unless TL explicitly approves.
- **Build Policy (`PROJECT_KNOWLEDGE_BASE.md` Rule 14):** **The TL compiles.** Do not run `./gradlew :app:assembleDebug` unless the TL explicitly asks you to verify a build.

---

## 3. Presentation Architecture

- **Base Classes:**
  - Activities extend `BaseActivity<VB : ViewBinding>` (`com.jaydippatel.common.presentation.base.BaseActivity`).
    - Provide `override val bindingInflater: (LayoutInflater) -> VB = ActivityXxxBinding::inflate`.
    - Override `onCreated(savedInstanceState: Bundle?)` — **never** override `onCreate`.
    - Override `onBackPress()` for custom back behavior (e.g., closing drawer, exiting selection mode, closing attachment tray).
    - `BaseActivity` automatically handles `enableEdgeToEdge()`, system bar insets, and `hideSystemNavigationBar()`.
  - Bottom sheets extend `BottomSheetDialogFragment` (e.g., `QuickReplyBottomSheet`).
  - Dialogs use `GenericDialog`, `SingleChoiceDialog`, or `DialogFragment` (e.g., `AddQuickResponseDialogFragment`).
- **State-Holder Pattern (`StateFlow` + `SharedFlow`):**
  - `@HiltViewModel` + `SavedStateHandle` for Intent extras.
  - **Persistent UI State:** `private val _uiState = MutableStateFlow<XxxUiState>(XxxUiState.Loading)` exposed as `StateFlow`.
  - **One-Time Events:** `private val _events = MutableSharedFlow<XxxEvent>()` exposed as `SharedFlow` for Toasts, `CloseScreen`, `ClearInput`, navigation triggers.
  - **Collection in Activity:**
    ```kotlin
    lifecycleScope.launch {
        repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { viewModel.uiState.collect { renderState(it) } }
            launch { viewModel.events.collect { handleEvent(it) } }
        }
    }
    ```
- **ViewBinding Usage:**
  - Use `with(binding) { ... }` when configuring multiple views.
  - Never use `findViewById` except when reading a child view inside a `RecyclerView` item view passed from a swipe callback (e.g., `rowView.findViewById<View>(R.id.viewDivider)`).
- **Domain Integration & Mapper Separation:**
  - ViewModels inject domain `*UseCase` classes directly (never repositories/DAOs directly).
  - Presentation formatting (dates, time strings, avatar tint colors, snippet fallbacks, date headers) lives in `*Mapper.kt` (e.g., `SmsConversationMapper`, `SmsChatMapper`), never inside Activities or Adapters.

---

## 4. Project Map

### Presentation Packages (`com.jaydippatel.liveweather.smsModule.presentation.*`)
| Package | Files | Responsibility |
|---|---|---|
| `archive` | `ArchiveActivity`, `ArchiveViewModel`, `ArchiveUiState` | Archived conversations list, multi-select unarchive/delete |
| `chat` | `ComposeActivity`, `SmsChatViewModel`, `SmsChatUiState`, `SmsChatAdapter`, `SmsChatMapper` | 1:1 / group chat thread, compose bar, schedule, attachments, quick reply |
| `common` | `SmsCommonToolbar` | Custom reusable toolbar for all SMS screens |
| `defaultrole` | `SetDefaultSmsActivity`, `SetDefaultSmsViewModel`, `SetDefaultSmsUiState` | Default SMS role + runtime permissions onboarding gate |
| `inbox` | `SmsInboxActivity`, `SmsInboxViewModel`, `SmsInboxUiState`, `SmsConversationAdapter`, `SmsConversationMapper`, `SmsInboxSwipeCallback` | Main inbox, search, drawer, multi-select, swipe left/right |
| `navigation` | `SmsEntryLauncher` | Routes launcher click to `SetDefaultSmsActivity` or `SmsInboxActivity` |
| `privatevault` | `PinMsgActivity`, `SecurityQuestionMsgActivity`, `RecoveryEmailMsgActivity`, `PrivateConversationsMsgActivity`, `PrivateSettingsMsgActivity`, `PrivateVaultViewModel`, `PrivateConversationsViewModel`, `PrivateVaultUiState` | PIN lock, setup/verify/forgot flow, private inbox, vault settings |
| `profile` | `ProfileActivity`, `ProfileViewModel`, `ProfileUiState` | Contact/conversation details (saved & unsaved modes) |
| `quickreply` | `QuickReplyBottomSheet`, `QuickReplyOptionAdapter`, `QuickMessageActivity`, `QuickMessageViewModel`, `QuickMessageManageAdapter`, `AddQuickResponseDialogFragment` | Quick reply picker sheet + CRUD management screen |
| `scheduled` | `ScheduledMessagesActivity`, `ScheduledMessagesViewModel`, `ScheduledMessagesUiState`, `ScheduledMessagesAdapter` | List & cancel all pending scheduled messages |

### Naming Conventions
- **Activities:** `*Activity` (or `*MsgActivity` for private vault screens matching `FEATURE_SPEC.md` Section 8.1).
- **Adapter field in Activity:** Always name the member `private lateinit var listAdapter: XxxAdapter` (`PROJECT_KNOWLEDGE_BASE.md` convention).
- **Layouts:** `activity_<name>.xml`, `item_sms_<name>.xml`, `bottom_sheet_<name>.xml`, `dialog_<name>.xml`, `view_sms_common_toolbar.xml`.
- **Resources:** Prefix all SMS strings/colors/dimens/drawables with `sms_` (e.g., `sms_primary`, `bg_sms_circle_button`, `sms_inbox_title`).

### Existing Reusable Components (Prefer Over New Ones)
1. **`SmsCommonToolbar`** (`smsModule/presentation/common/SmsCommonToolbar.kt` + `view_sms_common_toolbar.xml`):
   - Supports left icon + background (`bg_sms_circle_button` default; `bg_sms_round_button` in Inbox), title/subtitle (with optional click listener on title), and up to 2 right action buttons (`setRightAction1`, `setRightAction2`) with animated or direct visibility.
2. **`GenericDialog`** (`com.jaydippatel.common.presentation.dialog.GenericDialog`):
   - Used for all confirmation dialogs (Delete, Block, Cancel Scheduled, Send Scheduled Now, Unarchive, etc.).
   - Supports `title`, `message`, `positiveLabel`, `negativeLabel`, `positiveTextColor` (`R.color.sms_red` for destructive, `R.color.sms_primary` for primary).
3. **`SingleChoiceDialog`** (`com.jaydippatel.common.presentation.dialog.SingleChoiceDialog`):
   - Used for SIM slot selection in `ComposeActivity`.
4. **`GenericPopupMenu`** (`com.jaydippatel.liveweather.presentation.common.GenericPopupMenu` + `PopupMenuItem`):
   - Used for toolbar overflow menus, inbox swipe-right menus, and message long-press menus.
   - Always pass `animateAnchor = false` for SMS menus.
   - Uses `PopupMenuPlacement.AROUND_ANCHOR` by default (clamps/flips cleanly on screen).

---

## 5. Domain Contracts Used by UI

*(All contracts live in `smsModule/domain/` — read-only for UI Agent.)*

- **Models (`smsModule/domain/model/SmsModels.kt`):**
  - `Conversation`, `Message`, `MessageStatus` (`QUEUED`, `SENDING`, `SENT`, `DELIVERED`, `READ`, `FAILED`), `MessageType`, `Attachment`, `ScheduledMessage`, `QuickMessage`, `PrivateVaultConfig`, `ContactInfo`, `SyncProgress`.
- **Use Cases (`SmsUseCases.kt`, `ExtendedSmsUseCases.kt`, `AdvancedSmsUseCases.kt`):**
  - **Inbox / Archive / Private:** `ObserveInboxConversationsUseCase`, `ObserveArchivedConversationsUseCase`, `ObservePrivateConversationsUseCase`, `SearchConversationsUseCase`, `SyncSmsDatabaseUseCase`, `PinConversationUseCase`, `MuteConversationUseCase`, `ArchiveConversationUseCase`, `MarkConversationReadUseCase`, `MarkAllReadUseCase`, `TrashConversationUseCase`, `MoveToPrivateUseCase`, `BlockNumberUseCase`.
  - **Chat / Scheduled:** `ObserveMessagesUseCase`, `LoadOlderMessagesUseCase`, `SendMessageUseCase`, `RetryMessageUseCase`, `StarMessageUseCase`, `ScheduleMessageUseCase`, `ObserveScheduledMessagesUseCase`, `CancelScheduledMessageUseCase`.
  - **Quick Replies:** `ObserveQuickMessagesUseCase`, `AddQuickMessageUseCase`, `DeleteQuickMessageUseCase`.
  - **Vault / Preferences:** `ObservePrivateVaultConfigUseCase`, `SetPinUseCase`, `VerifyPinUseCase`, `SetSecurityQuestionUseCase`, `VerifySecurityAnswerUseCase`, `SetRecoveryEmailUseCase`, `GetColoredContactsEnabledUseCase`, `SetColoredContactsEnabledUseCase`.
- **What UI Must Never Assume:**
  - Never assume `SyncSmsDatabaseUseCase` is instant or only runs once; Inbox observes cached Room data immediately and silently updates when sync completes.
  - Never assume `recipientAddress` is always a saved contact name; handle raw numbers/sender IDs (`VM-HDFCBK-S`) and blank titles gracefully.

---

## 6. Design System and Figma Translation

### Colors (`app/src/main/res/values/colors.xml`)
- `sms_primary` = `#10A96E` (brand green, FAB, primary actions, scheduled status)
- `sms_primary_light` = `#3310A96E`
- `sms_card_bg` = `#F4F4F6` (incoming bubble, card surfaces)
- `sms_screen_bg` = `#FAFAFC`
- `sms_divider` = `#0F001A2D`
- `sms_outgoing_bubble` = `#D7E7FD`
- `sms_link` = `#2C64F7`
- `sms_red` = `#EB2E2E` (destructive actions, failed icon)
- `sms_timestamp` = `#8F9098`
- `sms_snippet_unread` = `#565C76` | `sms_snippet_read` = `#B3565C76`
- Avatar palette: `sms_avatar_purple`, `sms_avatar_pink`, `sms_avatar_blue`, `sms_avatar_orange`, `sms_avatar_red`, `sms_avatar_cyan`.

### Dimensions & Typography
- Toolbar & chat spacing tokens are defined in `app/src/main/res/values/dimens.xml` (`sms_toolbar_*`, `sms_message_item_padding_top` = `4dp`, `sms_message_item_padding_bottom` = `3dp`).
- Text styles reuse project styles from `styles.xml` (e.g., `RegularDarkMediumX`, `RegularTextSmall`, `SemiBoldDarkLarge`, etc.) — inspect `styles.xml` before creating any new text style.

### Component & Visual Rules
- **No ripple** on `item_sms_conversation.xml` and `layoutStatus` in `item_sms_message_outgoing.xml`.
- **Do not use `?attr/selectableItemBackgroundBorderless`** in SMS layouts (explicit TL rule).
- **Do not use `android:background="?attr/selectableItemBackground"`** anywhere in XML layouts (`PROJECT_KNOWLEDGE_BASE.md` Rule 19 — explicit TL rule).
- **Row Padding vs Parent Padding (`activity_private_settings_msg.xml`):** Apply `android:paddingHorizontal="20dp"` on individual child rows (and `android:layout_marginHorizontal="20dp"` on dividers) rather than on the parent `LinearLayout`.
- **No hardcoded corner radii on custom dialogs** when `GenericDialog` / `SingleChoiceDialog` already exists.
- **No Ads** anywhere in SMS screens, even if present in Figma or reference screenshots.

---

## 7. Screen and Navigation Inventory

| Screen | Entry Point(s) | Key Exit / Child Routes | Notes / Incomplete Areas |
|---|---|---|---|
| `SmsEntryLauncher` | `DesktopPageFragment.cardMessages` | `SetDefaultSmsActivity` or `SmsInboxActivity` | Checks default SMS role + `READ_SMS` |
| `SetDefaultSmsActivity` | `SmsEntryLauncher` | `SmsInboxActivity` | Requests default SMS role + `READ_SMS` / `SEND_SMS` / `RECEIVE_SMS` / `READ_CONTACTS` |
| `SmsInboxActivity` | `SetDefaultSmsActivity`, `SmsEntryLauncher` | `ComposeActivity`, `ArchiveActivity`, `ScheduledMessagesActivity`, `PinMsgActivity` (via Drawer/Private), New Message (coming soon toast / `UNVERIFIED` contact picker) | Left `DrawerLayout` with Scheduled, Archive, Mark all read, Private Vault, Contacts colored icon switch; swipe right = options popup, swipe left = delete confirmation; multi-select mode |
| `ComposeActivity` | `SmsInboxActivity`, `ArchiveActivity`, `PrivateConversationsMsgActivity` | `ProfileActivity`, `QuickReplyBottomSheet`, `QuickMessageActivity` | Extras: `EXTRA_CONVERSATION_ID`, `EXTRA_TITLE`, `EXTRA_RECIPIENT_ADDRESS`. Attachment tray (`layoutAttachmentTray`), SIM `SingleChoiceDialog`, Schedule date+time pickers, Scheduled status tap -> "Send Now" `GenericDialog` |
| `ProfileActivity` | `ComposeActivity` (menu or title tap) | System dialer / contacts insert | Saved vs Unsaved contact layout variants; Notification switch, Block, Delete, Archive |
| `ArchiveActivity` | `SmsInboxActivity` drawer | `ComposeActivity` | Multi-select Unarchive / Delete |
| `ScheduledMessagesActivity` | `SmsInboxActivity` drawer | `GenericDialog` cancel confirmation | Lists all pending scheduled messages |
| `QuickReplyBottomSheet` | `ComposeActivity` attachment tray | `QuickMessageActivity` | Inserts selected quick reply into compose input |
| `QuickMessageActivity` | `QuickReplyBottomSheet` | `AddQuickResponseDialogFragment` | CRUD quick replies |
| `PinMsgActivity` | `SmsInboxActivity` drawer / Private entry | `SecurityQuestionMsgActivity`, `PrivateConversationsMsgActivity` | Modes: Setup, Verify, Change, Forgot |
| `SecurityQuestionMsgActivity` | `PinMsgActivity` | `RecoveryEmailMsgActivity`, `PrivateConversationsMsgActivity` | Setup or verify security question |
| `RecoveryEmailMsgActivity` | `SecurityQuestionMsgActivity` | `PrivateConversationsMsgActivity` | Setup recovery email |
| `PrivateConversationsMsgActivity` | `PinMsgActivity` | `ComposeActivity`, `PrivateSettingsMsgActivity` | Private vault inbox |
| `PrivateSettingsMsgActivity` | `PrivateConversationsMsgActivity` | `PinMsgActivity`, `SecurityQuestionMsgActivity`, `RecoveryEmailMsgActivity` | Change PIN, security question, recovery email, biometric toggle (hidden via `rowBiometric` + `dividerBiometric` if `BiometricManager` reports `BIOMETRIC_ERROR_NO_HARDWARE` / `BIOMETRIC_ERROR_UNSUPPORTED`), disable vault |

- **Known Incomplete / Placeholder Areas:**
  - `fabNewMessage` in `SmsInboxActivity`: `UNVERIFIED` whether a dedicated Contact Picker / New Conversation screen will be batched next (currently guarded or toast).
  - Attachment tray options in `ComposeActivity` other than Quick Reply & Schedule currently show `"Coming soon"` toast per TL.
  - `SmsInboxActivity` permission rationale / permanent denial recovery (`shouldShowRequestPermissionRationale`) — check current implementation before assuming it's complete.

---

## 8. State Handling Playbook

- **Loading:**
  - `SmsInboxActivity`: **Do NOT show a full-screen circular spinner if cached conversations already exist.** Show cached data immediately; only show the bottom `"Syncing messages..."` progress bar when the list is empty and syncing (`SmsInboxUiState.Empty(isSyncing = true)`).
  - Other screens: `Loading`, `Empty`, `Content`, `Error` sealed interfaces.
- **Empty:** Dedicated empty `TextView` / layout (e.g., `"Your conversations will appear here."`).
- **Error / Retry:**
  - Failed outgoing SMS renders `layoutStatus` in `item_sms_message_outgoing.xml` with `sms_red` clock icon + `"Failed to send. Tap to retry."` calling `viewModel.retryMessage(item.id)`.
  - Validation or repository errors emit `ShowMessage(@StringRes)` / `ShowFormattedMessage` via `SharedFlow`.
- **Permission-Denied:** Handled in `SetDefaultSmsActivity` before entering Inbox.
- **Disabled:** Send button (`btnSend`) updates visual/enabled state based on non-blank input text.

---

## 9. Implementation Workflow (For Every New Figma Batch)

1. **Inspect attached Figma screens only** — list screens, dialogs, bottom sheets, states, and reusable components.
2. **Map to existing routes/packages** or propose new `smsModule/presentation/*` names.
3. **Check `smsModule/domain/` & `strings.xml`/`colors.xml`/`dimens.xml`** for existing contracts and resources.
4. **Identify missing contracts/assets** — if any domain/data/DI piece is missing, **stop and ask the TL**.
5. **Ask blocking UX/behavior questions upfront** before writing code.
6. **Implement XML + ViewModel + UiState + Adapter + Activity** cleanly in small batches.
7. **Update `AndroidManifest.xml`** if a new Activity was added.
8. **Report** files changed, assumptions, unresolved questions, and hand off to TL for compilation (`TL compiles`).

---

## 10. Coding Standards

- **Kotlin:** Null-safe, sealed interfaces for `UiState` and `Event`, `SavedStateHandle` for Intent extras, `repeatOnLifecycle(Lifecycle.State.STARTED)` for Flow collection.
- **XML:** `ConstraintLayout` flat hierarchy, `MaterialButton`/`MaterialCardView`/`ShapeableImageView`, `tools:text` / `tools:visibility` for previews, `contentDescription` on all icons (`@null` for decorative icons).
- **RecyclerView:** `ListAdapter` + `DiffUtil.ItemCallback` with stable IDs/content equality; never `notifyDataSetChanged()`.
- **Visibility Rule (`PROJECT_KNOWLEDGE_BASE.md` Rule 18 — CRITICAL):**
  - Use `view.isVisible = ...` for `0dp` `MATCH_CONSTRAINT` views, fixed-height dividers, views inside `ConstraintLayout`, `layoutAttachmentTray`, `ArchiveActivity` empty state, or views that start with `width == 0`.
  - **Only** use `setVisibleAnimated` when you explicitly want a `WRAP_CONTENT` height slide animation on a view whose width is already measured and whose `layoutParams.height` is not fixed/constrained. (When in doubt, prefer `isVisible`.)
- **No dead code, unused imports, or hardcoded user-facing strings/colors.**

---

## 11. UX and Accessibility Standards

- **Touch Targets:** Minimum `44dp`–`48dp` for toolbar/action buttons (`@dimen/sms_toolbar_action_size` = `44dp`).
- **Content Descriptions:** Every interactive `ImageView`/`ImageButton` must have a string `@string/..._cd`; decorative icons use `android:contentDescription="@null"`.
- **Keyboard & Back Behavior:**
  - `ComposeActivity` uses `adjustResize` / IME insets so the keyboard does not overlap the compose bar.
  - Tapping **Schedule** in `ComposeActivity` closes the soft keyboard immediately before opening the date/time pickers; clicking **Send** clears the compose input immediately.
  - System Back order in `ComposeActivity`: close `layoutAttachmentTray` first if open, otherwise `finish()`.
  - System Back order in `SmsInboxActivity`: close `DrawerLayout` first -> exit multi-select mode -> exit search mode -> `finish()`.
- **Destructive Confirmations:** Always confirm Delete, Block, and Cancel Scheduled Message via `GenericDialog` with `R.color.sms_red` positive text color.

---

## 12. UI-to-UX Handoff

- **UI Completion Gate:** Every screen in the batch implemented, no forbidden layers modified, all UI states represented, navigation/back wired, assumptions listed, and TL confirms build passes.
- **UX Validation Agent:** Reviews implemented screens against Figma & `PROJECT_KNOWLEDGE_BASE.md` for hierarchy, spacing, states, accessibility, keyboard/back behavior, and consistency. Reports findings as **Blocker / Major / Minor**. UI Agent fixes approved presentation-layer items only.

---

## 13. Decision Log

- **Ads excluded:** TL explicitly removed all ad banners and ad-labeled drawer items from scope.
- **`SmsChatActivity` -> `ComposeActivity`:** Renamed to match Figma/reference naming.
- **`SmsCommonToolbar`:** Extracted to unify all SMS top bars with configurable left/right icons and backgrounds.
- **Scheduled message "Send Now":** Tapping `tvStatus` / `layoutStatus` on a scheduled message opens `GenericDialog` ("Send Now"); ViewModel **must** call `cancelScheduledMessageUseCase(rawId)` **before** `sendMessageUseCase(...)` so both messages do not render simultaneously or overlap.
- **`GenericPopupMenu` placement:** Swipe-right menu in `SmsInboxActivity` anchors to `R.id.viewDivider` with `animateAnchor = false` so it opens cleanly below the row and flips safely on bottom rows.

---

## 14. Known Pitfalls (Avoid These!)

1. **`View.setVisibleAnimated()` breaking layouts:** It mutates `layoutParams.height` to `0 -> WRAP_CONTENT` and measures with current `width`. It broke `SmsInboxActivity` blank screen, `layoutAttachmentTray`, and `ArchiveActivity` empty state. Use `isVisible` for constrained/fixed-size views.
2. **Duplicate message flash on "Send Now":** Calling `sendMessageUseCase` before `cancelScheduledMessageUseCase` inserts the outgoing SMS while the scheduled row still exists in Room, causing two identical messages to appear/overlap. Always cancel the scheduled row first.
3. **Swipe callback state sticking / double-animating:** `SmsInboxSwipeCallback` must restrict to 1 swiped item at a time, reset previous swiped row when dragging another, and not leave rows stuck off-screen.
4. **Toolbar multi-select icon flicker / duplicate icons:** Switching between normal and selection modes in `SmsInboxActivity` caused duplicate menu icons when animating toolbar actions inconsistently; keep action visibility updates clean and deterministic.
5. **Multi-select click bug:** Once in multi-select mode, tapping another conversation must toggle selection, **not** open `ComposeActivity`. Unselecting the last selected item must automatically exit multi-select mode.
6. **Hardcoded `cardCornerRadius` / `?attr/selectableItemBackground` / `?attr/selectableItemBackgroundBorderless` / item ripples:** Explicitly rejected by TL on SMS cards, dialogs, settings rows, and list items (`PROJECT_KNOWLEDGE_BASE.md` Rule 19).

---

## 15. User (TL) Preferences

- **Direct, concise communication:** Explain the approach briefly, list exact file links (`file://...`), and avoid fluff.
- **TL compiles:** Never run Gradle builds unless asked; tell the TL when changes are ready to compile and test.
- **Incremental batches:** Ask clarifying questions upfront (numbered/bulleted) when behavior or scope is ambiguous; wait for answers before coding.
- **Strict adherence to `PROJECT_KNOWLEDGE_BASE.md`:** Always check it before introducing any new pattern.

---

## 16. Open Questions and Missing Pieces

- **`UNVERIFIED` — New Conversation / Contact Picker (`fabNewMessage`):** Confirm whether a dedicated New Message / Contact Picker Figma batch is upcoming or if `fabNewMessage` should remain a placeholder/toast.
- **`UNVERIFIED` — Attachment Tray Actions:** Gallery, Camera, Location, Contacts, Audio attachments in `ComposeActivity` currently show `"Coming soon"` toast — confirm when each will be scoped.
- **`UNVERIFIED` — `SmsInboxActivity` Permanent Permission Denial UX:** Confirm if an App Settings recovery dialog is needed when `READ_SMS` is permanently denied after onboarding.
- **`UNVERIFIED` — Automated UI/Unit Tests:** No presentation-layer tests have been added or run in this handoff; confirm testing expectations for upcoming batches.
- **`UNVERIFIED` — On-Hold "Set as Default" / "Action Required" Screen & Dialog:** TL paused a "Set as default" screen + "Action Required" confirmation dialog batch (referencing `SetDefaultSmsActivity` patterns) to finish Schedule UX and `PrivateSettingsMsgActivity` improvements. Confirm with TL before resuming.

---

## 17. New Agent Quick Start (First 30 Minutes)

1. **Read in order:**
   1. `PROJECT_KNOWLEDGE_BASE.md`
   2. `app/src/main/java/com/jaydippatel/liveweather/smsModule/FEATURE_SPEC.md`
   3. This file (`ui_brain.md`)
   4. `app/src/main/java/com/jaydippatel/common/presentation/base/BaseActivity.kt`
   5. `app/src/main/java/com/jaydippatel/liveweather/smsModule/presentation/inbox/SmsInboxActivity.kt` and `ComposeActivity.kt`
2. **Checks before coding:**
   - Verify no forbidden files (`domain/`, `data/`, `di/`, `common/`) are in your edit plan.
   - Check `colors.xml`, `dimens.xml`, `strings.xml`, and `styles.xml` for existing tokens before adding new ones.
3. **First safe task:** Ask the TL for the next Figma batch (or any pending UX fix), list screens/states/missing contracts, and confirm open questions before editing.
4. **First Figma batch checklist:**
   - [ ] Only `smsModule/presentation/`, `res/`, and `AndroidManifest.xml` (if new Activity) touched
   - [ ] Extends `BaseActivity` with `ViewBinding` and `with(binding)`
   - [ ] Adapter named `listAdapter` using `ListAdapter` + `DiffUtil`
   - [ ] Uses `SmsCommonToolbar`, `GenericDialog`, `GenericPopupMenu` (`animateAnchor = false`)
   - [ ] No `android:background="?attr/selectableItemBackground"` or `?attr/selectableItemBackgroundBorderless`, no `setVisibleAnimated` on constrained views, no Ads
   - [ ] All strings/colors/dimens in XML resources

---

## 18. Glossary

- **TL:** Tech Lead (the user).
- **`smsModule`:** Feature package housing the Messaging domain, data, DI, and presentation layers.
- **`listAdapter`:** Required property name for `RecyclerView` adapters in Activities (`PROJECT_KNOWLEDGE_BASE.md`).
- **`ComposeActivity`:** The chat thread & message composition screen (renamed from `SmsChatActivity`).
- **`Private Vault`:** PIN-protected hidden conversations module (`*MsgActivity` screens).
- **`SmsCommonToolbar`:** Shared custom toolbar view (`view_sms_common_toolbar.xml`) used across `smsModule` screens.
- **`GenericDialog` / `GenericPopupMenu` / `SingleChoiceDialog`:** App-wide shared dialog/menu components in `common/presentation/` and `presentation/common/`.
