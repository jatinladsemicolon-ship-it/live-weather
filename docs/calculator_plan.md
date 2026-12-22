# IMPLEMENTATION PLAN: BASIC CALCULATOR MODULE

This document outlines the step-by-step development and engineering implementation plan for the self-contained **Basic Calculator** feature.

---

## 1. Directory Setup & Self-Contained Scope
All class files will reside strictly inside `com.jaydippatel.liveweather.CalculatorModule`:
* **Path:** `calculatorModule`
* Placing database entities, repositories, and use cases directly in this module makes it completely self-contained, matching the design pattern requested by the Team Lead.

---

## 2. Step-by-Step Implementation Steps

### Step 2.1: Data Layer Setup (Database & Preferences)
1. **Define entity `CalculatorHistoryEntity`:**
   - Fields: `id` (Long, Primary Key, Auto-generate), `expression` (String), `result` (String), `timestamp` (Long).
2. **Define DAO `CalculatorHistoryDao`:**
   - Methods: `getAllHistory(): Flow<List<CalculatorHistoryEntity>>`, `insert(entity: CalculatorHistoryEntity)`, `delete(entity: CalculatorHistoryEntity)`, `clearAll()`.
3. **Wired into `AppDatabase`:**
   - Since we are in **development**, we will bypass database migrations by incrementing the database version directly to `5` and adding `CalculatorHistoryEntity::class` to the `@Database` entity list. Room's `.fallbackToDestructiveMigration(dropAllTables = true)` builder option will automatically recreate the database without requiring written migrations.
4. **Settings (Vibration and Keypress Sound):**
   - Read/write toggle keys (`"calculator_vibration"`, `"calculator_keypress_sound"`) via central injected `AppPreferences` from `:common-base`.

---

### Step 2.2: Domain Layer Setup (Parser & Use Cases)
1. **Implement `EvaluateExpressionUseCase`:**
   - Create a clean recursive descent parser evaluating mathematical operators, parentheses, and percentages.
   - Example parsing flow:
     - `1200+100` $\rightarrow$ `1300`
     - `1200 * 5%` $\rightarrow$ `60`
2. **Implement History Use Cases:**
   - `GetCalculatorHistoryUseCase`, `ClearCalculatorHistoryUseCase`, `DeleteHistoryItemUseCase`.

---

### Step 2.3: Presentation Layer Setup (ViewModels & State)
1. **Define UDF UI States:**
   - `CalculatorUiState` containing the current expression, the live preview result, and whether settings switches are enabled/disabled.
   - `HistoryUiState` containing the list of calculation records.
2. **Implement `CalculatorViewModel`:**
   - Manages expression building, calls `EvaluateExpressionUseCase` in a coroutine, and logs calculations to Room upon tapping `=`.
   - Listens to/updates preferences flow for vibration and sound.
3. **Implement `HistoryViewModel`:**
   - Manages the retrieval, deletion, sharing, and copying of past logs.

---

### Step 2.4: Layout Design & Assets Mapping
1. **Configure Toolbar:**
   - Use `AppToolbar` with a hamburger icon (`ic_menu` or similar) and "Calculator" title on the left.
2. **Keypad XML Design (`activity_calculator.xml`):**
   - Use standard colors and typography styles from `:common-base` (`styles.xml`, `dimens.xml`) and the app module's `colors.xml` (for calculator-specific colors).
   - Group keyboard buttons neatly in linear rows using `LinearLayout` weights to ensure responsive scaling across screen sizes.
   - Equals key (`=`) styled using `@color/calculator_green` or primary brand colors with white text.
3. **Dynamic Operator Colorizer:**
   - Custom utility to apply `ForegroundColorSpan` with `@color/calculator_green` on operators (`+`, `-`, `×`, `÷`) inside the main expression `TextView`.

---

### Step 2.5: Integration & Verification
1. **Hook Launcher Tool Click:**
   - In `DesktopPageFragment.kt`, redirect `HomeTool.Calculator` to `CalculatorActivity`:
     ```kotlin
     HomeTool.Calculator -> activity?.launchActivity<CalculatorActivity>()
     ```
2. **Register Activities:**
   - Add `CalculatorActivity` and `HistoryActivity` to `AndroidManifest.xml`.
3. **Compile & Verify:**
   - Run compilation check using `./gradlew compileDebugKotlin` or `:app:assembleDebug` to verify complete, error-free builds.
