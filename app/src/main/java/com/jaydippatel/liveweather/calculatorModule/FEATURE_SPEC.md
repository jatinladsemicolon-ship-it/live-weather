# FEATURE SPECIFICATION: BASIC CALCULATOR MODULE

This document describes the design, architecture, and feature specifications for the self-contained **Basic Calculator Module** inside the Live Weather & Launcher application.

---

## 1. Feature Overview
The Basic Calculator provides a clean, highly polished mathematical utility integrated directly into the Launcher as a core utility tool.

### Core Capabilities:
* **Real-time Expression Parser:** Safe, custom recursive descent parser evaluating basic math, percentage operations, and parenthesis precedence.
* **Intelligent Operator Highlighting:** Dynamically formats operators in a distinct green color (`@color/calculator_green`) during typing.
* **History Logs (Room DB):** Persists calculation expressions and results, allowing the user to view, copy, share, or delete them.
* **Tactile Feedback:** Built-in settings for keyboard vibration (haptics) and keypress sound toggles, persistable in user preferences.
* **Material 3 UI/UX Design:** High-contrast, edge-to-edge layout following the visual standards of the launcher.

---

## 2. Directory & Module Structure
To maintain an extremely clean, self-contained architecture, all code artifacts for the calculator are placed in the `/CalculatorModule` directory:

```
com.jaydippatel.liveweather.CalculatorModule
├── FEATURE_SPEC.md               # Feature specification & system documentation (This file)
├── CalculatorActivity.kt         # Entry point, Keypad UI, Navigation Drawer controller
├── CalculatorViewModel.kt        # State container, evaluation trigger, preferences syncing
├── CalculatorUiState.kt          # Sealed states & UDF model
├── HistoryActivity.kt            # History logging screen with clear options
├── HistoryViewModel.kt           # Fetches, shares, and purges logs
├── HistoryUiState.kt             # Unidirectional state representation for History
├── HistoryAdapter.kt             # RecyclerView Adapter with DiffUtil integration
├── EvaluateExpressionUseCase.kt  # Mathematical expression parser (recursive descent)
├── CalculatorHistoryDao.kt       # Local history Room database DAO
├── CalculatorHistoryEntity.kt    # Room entity representing a log entry
├── CalculatorRepository.kt       # Interface managing calculation logs and history operations
└── CalculatorRepositoryImpl.kt   # Repository implementation bridging Room & UI
```

---

## 3. Core Algorithms & Logic Specifications

### 3.1 Expression Parsing Rules
The calculator supports numbers, decimals, basic operators (`+`, `-`, `×`, `÷`), nested parentheses `( )`, and terminal percentage `%`.
* **Standard Representation:** Multiplication is displayed as `×` and parsed as `*`. Division is displayed as `÷` and parsed as `/`.
* **The Smart Percent Operator (`%`):** Percent evaluates the preceding number or parenthetical block divided by 100 (e.g., `1200 * 5%` converts to `1200 * 0.05` which is `60`).
* **Smart Parenthesis Resolution:** The dual-parenthesis key `( )` automatically resolves to an opening `(` or closing `)` parenthesis based on:
  - If open count equals close count, insert `(`.
  - If open count exceeds close count:
    - If last char is an operator or `(`, insert `(`.
    - If last char is a digit, `%`, or `)`, insert `)`.

### 3.2 Keypress Sound and Haptic Feedback
* **Haptics:** Leverages Android's built-in view haptic feedback to ensure native, latency-free feedback:
  ```kotlin
  view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
  ```
* **Audio Feedback:** Native keypress audio is synchronized via:
  ```kotlin
  view.playSoundEffect(SoundEffectConstants.CLICK)
  ```
Both settings are synced through Hilt-injected `AppPreferences` from `:common-base`.

---

## 4. UI/UX & Design Guidelines

### Spans & Colorization:
The typed expression string inside `tvExpression` is parsed dynamically on text change. Operators (`+`, `-`, `×`, `÷`) are colored green utilizing `ForegroundColorSpan`:
```kotlin
val operatorColor = ContextCompat.getColor(context, R.color.calculator_green)
// Apply ForegroundColorSpan to index of math operators
```

### Layout Elements:
* **Background Colors:** Standard background is white (`@color/white`). Keyboard buttons use light grey/white background.
* **Layout Responsiveness:** The calculator view will use `ConstraintLayout` and `LinearLayout` weights to guarantee full scalability across multiple screen dimensions, maintaining clear tap target sizes of at least `48dp`.
* **History Items UI:** Rounded card containers with subtle borders (`@color/card_border_unselected`), containing grey expressions on top and large, bold dark evaluated results below.
