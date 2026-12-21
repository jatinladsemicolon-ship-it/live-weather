package com.jaydippatel.liveweather.calculatorModule.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.calculatorModule.presentation.calculator.AngleMode
import com.jaydippatel.liveweather.calculatorModule.presentation.calculator.CalculatorMode
import com.jaydippatel.liveweather.calculatorModule.domain.repository.CalculatorRepository
import com.jaydippatel.liveweather.calculatorModule.presentation.calculator.CalculatorUiState
import com.jaydippatel.liveweather.calculatorModule.domain.usecase.EvaluateExpressionUseCase
import com.jaydippatel.liveweather.calculatorModule.presentation.calculator.KeypadMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CalculatorViewModel @Inject constructor(
    private val appPreferences: AppPreferences,
    private val evaluateExpression: EvaluateExpressionUseCase,
    private val repository: CalculatorRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CalculatorUiState())
    val uiState: StateFlow<CalculatorUiState> = _uiState.asStateFlow()

    init {
        // Collect Vibration, Sound and Degrees/Radians settings from central preferences
        viewModelScope.launch {
            combine(
                appPreferences.getBoolean(KEY_VIBRATION, true),
                appPreferences.getBoolean(KEY_SOUND, true),
                appPreferences.getBoolean(KEY_ANGLE_DEGREES, true)
            ) { vibration, sound, degrees ->
                Triple(vibration, sound, degrees)
            }.collect { (vibration, sound, degrees) ->
                val newAngleMode = if (degrees) AngleMode.DEGREES else AngleMode.RADIANS
                val angleModeChanged = _uiState.value.angleMode != newAngleMode
                _uiState.update {
                    it.copy(
                        isVibrationEnabled = vibration,
                        isSoundEnabled = sound,
                        angleMode = newAngleMode
                    )
                }
                if (angleModeChanged) refreshResult()
            }
        }
    }

    // region Standard keys

    fun onCursorMoved(index: Int) {
        val state = _uiState.value
        val safe = index.coerceIn(0, state.expression.length)
        if (state.cursor == safe) return
        _uiState.update { it.copy(cursor = safe) }
    }

    private fun insertAt(start: Int?, end: Int?, text: String) {
        val state = _uiState.value
        if (state.isEvaluated) {
            updateExpression(text, isEvaluated = false, cursor = text.length)
            return
        }
        val expr = state.expression
        val rawStart = start ?: expr.length
        val rawEnd = end ?: rawStart
        val s = minOf(rawStart, rawEnd).coerceIn(0, expr.length)
        val e = maxOf(rawStart, rawEnd).coerceIn(0, expr.length)
        val newExpr = expr.substring(0, s) + text + expr.substring(e)
        updateExpression(newExpr, isEvaluated = false, cursor = s + text.length)
    }

    fun onDigitClicked(digit: String, start: Int? = null, end: Int? = null) {
        val state = _uiState.value
        if (state.isEvaluated) {
            updateExpression(digit, isEvaluated = false, cursor = digit.length)
            return
        }
        insertAt(start ?: state.expression.length, end, digit)
    }

    fun onOperatorClicked(operator: String, start: Int? = null, end: Int? = null) {
        val state = _uiState.value
        if (state.isEvaluated) {
            val result = state.liveResult
            if (result.isNotEmpty() && result != ERROR) {
                val base = if (operator == "^" && result.startsWith("-")) "($result)" else result
                val next = base + operator
                updateExpression(next, isEvaluated = false, cursor = next.length)
            }
            return
        }

        val expr = state.expression
        val rawStart = start ?: expr.length
        val rawEnd = end ?: rawStart
        if (rawStart != rawEnd) {
            insertAt(rawStart, rawEnd, operator)
            return
        }

        val cursor = rawStart.coerceIn(0, expr.length)
        if (cursor == 0 || expr.isEmpty()) {
            if (operator == "-") insertAt(cursor, cursor, operator)
            return
        }
        if (expr == "-" && cursor == 1) return

        val before = expr[cursor - 1]
        when {
            before == '(' -> if (operator == "-") insertAt(cursor, cursor, operator)
            isOperatorChar(before) -> {
                val next = expr.substring(0, cursor - 1) + operator + expr.substring(cursor)
                updateExpression(next, isEvaluated = false, cursor = cursor)
            }
            before != '.' -> insertAt(cursor, cursor, operator)
        }
    }

    fun onParenthesisClicked(start: Int? = null, end: Int? = null) {
        val state = _uiState.value
        if (state.isEvaluated) {
            updateExpression("(", isEvaluated = false, cursor = 1)
            return
        }
        val expr = state.expression
        val rawStart = start ?: expr.length
        val rawEnd = end ?: rawStart
        val cursor = minOf(rawStart, rawEnd).coerceIn(0, expr.length)
        val head = expr.substring(0, cursor)
        val openCount = head.count { it == '(' }
        val closeCount = head.count { it == ')' }
        val lastChar = head.lastOrNull()
        val token = if (openCount > closeCount && lastChar != null && isOperandEnd(lastChar)) ")" else "("
        insertAt(rawStart, rawEnd, token)
    }

    fun onDecimalClicked(start: Int? = null, end: Int? = null) {
        val state = _uiState.value
        if (state.isEvaluated) {
            updateExpression("0.", isEvaluated = false, cursor = 2)
            return
        }
        val expr = state.expression
        val rawStart = start ?: expr.length
        val rawEnd = end ?: rawStart
        val cursor = minOf(rawStart, rawEnd).coerceIn(0, expr.length)
        val insert = decimalInsert(expr, cursor) ?: return
        insertAt(rawStart, rawEnd, insert)
    }

    fun onPercentClicked(start: Int? = null, end: Int? = null) {
        val state = _uiState.value
        if (state.isEvaluated) return
        val expr = state.expression
        val rawStart = start ?: expr.length
        val rawEnd = end ?: rawStart
        if (rawStart != rawEnd) return
        val cursor = rawStart.coerceIn(0, expr.length)
        if (cursor == 0) return
        val before = expr[cursor - 1]
        if (before != '%' && isOperandEnd(before)) {
            insertAt(cursor, cursor, "%")
        }
    }

    fun onClearClicked() {
        updateExpression("", isEvaluated = false, cursor = 0)
    }

    fun openCalculation(expression: String, result: String) {
        _uiState.update {
            it.copy(
                expression = expression,
                cursor = expression.length,
                liveResult = result,
                isEvaluated = true
            )
        }
    }

    fun onBackspaceClicked(start: Int? = null, end: Int? = null) {
        val state = _uiState.value
        if (state.isEvaluated) {
            updateExpression("", isEvaluated = false, cursor = 0)
            return
        }
        val expr = state.expression
        if (expr.isEmpty()) return
        val rawStart = start ?: expr.length
        val rawEnd = end ?: rawStart
        val s = minOf(rawStart, rawEnd).coerceIn(0, expr.length)
        val e = maxOf(rawStart, rawEnd).coerceIn(0, expr.length)
        if (s != e) {
            val next = expr.removeRange(s, e)
            updateExpression(next, isEvaluated = false, cursor = s)
            return
        }
        if (s == 0) return
        val (next, cursor) = deleteBeforeCursor(expr, s)
        updateExpression(next, isEvaluated = false, cursor = cursor)
    }

    fun onEqualsClicked() {
        val state = _uiState.value
        val expr = state.expression
        if (expr.isEmpty() || state.isEvaluated) return

        val resultVal = evaluateExpression(expr, state.angleMode)
        resultVal.onSuccess { value ->
            val formattedResult = EvaluateExpressionUseCase.formatResult(value)
            _uiState.update {
                it.copy(
                    liveResult = formattedResult,
                    isEvaluated = true
                )
            }

            viewModelScope.launch {
                try {
                    repository.insertHistory(expr, formattedResult)
                } catch (e: Exception) {
                    // Ignore persistence failure
                }
            }
        }.onFailure {
            _uiState.update {
                it.copy(
                    liveResult = ERROR,
                    isEvaluated = true
                )
            }
        }
    }

    // endregion

    // region Scientific keys

    fun onFunctionClicked(token: String, start: Int? = null, end: Int? = null) {
        val state = _uiState.value
        insertAt(start ?: if (state.isEvaluated) 0 else state.expression.length, end, token)
        returnToStandardKeypad()
    }

    fun onConstantClicked(token: String, start: Int? = null, end: Int? = null) {
        val state = _uiState.value
        insertAt(start ?: if (state.isEvaluated) 0 else state.expression.length, end, token)
    }

    fun onPostfixClicked(token: String, start: Int? = null, end: Int? = null) {
        val state = _uiState.value
        if (state.isEvaluated) {
            val base = postfixBase(state) ?: return
            if (!isOperandEnd(base.last())) return
            val next = base + token
            updateExpression(next, isEvaluated = false, cursor = next.length)
            return
        }
        val expr = state.expression
        val rawStart = start ?: expr.length
        val rawEnd = end ?: rawStart
        if (rawStart != rawEnd) return
        val cursor = rawStart.coerceIn(0, expr.length)
        if (cursor == 0 || !isOperandEnd(expr[cursor - 1])) return
        insertAt(cursor, cursor, token)
    }

    fun onPowerClicked(start: Int? = null, end: Int? = null) {
        onOperatorClicked("^", start, end)
        returnToStandardKeypad()
    }

    fun onKeypadToggled() {
        _uiState.update {
            val next = if (it.keypadMode == KeypadMode.STANDARD) {
                KeypadMode.SCIENTIFIC
            } else {
                KeypadMode.STANDARD
            }
            it.copy(keypadMode = next)
        }
    }

    fun onCalculatorModeSelected(mode: CalculatorMode) {
        _uiState.update { it.copy(calculatorMode = mode) }
    }

    fun onAngleModeToggled() {
        val newMode = if (_uiState.value.angleMode == AngleMode.DEGREES) {
            AngleMode.RADIANS
        } else {
            AngleMode.DEGREES
        }
        viewModelScope.launch {
            appPreferences.putBoolean(KEY_ANGLE_DEGREES, newMode == AngleMode.DEGREES)
        }
    }

    fun onVibrationToggled(enabled: Boolean) {
        viewModelScope.launch {
            appPreferences.putBoolean(KEY_VIBRATION, enabled)
        }
    }

    fun onSoundToggled(enabled: Boolean) {
        viewModelScope.launch {
            appPreferences.putBoolean(KEY_SOUND, enabled)
        }
    }

    // endregion

    private fun updateExpression(newExpr: String, isEvaluated: Boolean, cursor: Int) {
        val preview = if (newExpr.isEmpty()) {
            ""
        } else {
            val res = evaluateExpression(newExpr, _uiState.value.angleMode)
            res.map { EvaluateExpressionUseCase.formatResult(it) }.getOrElse { "" }
        }

        _uiState.update {
            it.copy(
                expression = newExpr,
                cursor = cursor.coerceIn(0, newExpr.length),
                liveResult = preview,
                isEvaluated = isEvaluated
            )
        }
    }

    private fun refreshResult() {
        val state = _uiState.value
        if (state.expression.isEmpty()) return

        if (state.isEvaluated) {
            val result = evaluateExpression(state.expression, state.angleMode)
                .map { EvaluateExpressionUseCase.formatResult(it) }
                .getOrElse { ERROR }
            _uiState.update { it.copy(liveResult = result) }
        } else {
            updateExpression(state.expression, isEvaluated = false, cursor = state.cursor)
        }
    }

    private fun returnToStandardKeypad() {
        if (_uiState.value.keypadMode == KeypadMode.SCIENTIFIC) {
            _uiState.update { it.copy(keypadMode = KeypadMode.STANDARD) }
        }
    }

    private fun postfixBase(state: CalculatorUiState): String? {
        if (state.isEvaluated) {
            val result = state.liveResult
            return if (result.isNotEmpty() && result != ERROR) result else null
        }
        return state.expression.ifEmpty { null }
    }

    private fun decimalInsert(expr: String, cursor: Int): String? {
        var start = cursor
        while (start > 0 && (isAsciiDigit(expr[start - 1]) || expr[start - 1] == '.')) start--
        val number = expr.substring(start, cursor)
        if (number.contains('.')) return null
        return if (number.isEmpty()) "0." else "."
    }

    private fun deleteBeforeCursor(expr: String, cursor: Int): Pair<String, Int> {
        val head = expr.substring(0, cursor)
        val token = DELETABLE_TOKENS.firstOrNull { head.endsWith(it) }
        val remove = token?.length ?: 1
        val start = (cursor - remove).coerceAtLeast(0)
        return expr.removeRange(start, cursor) to start
    }

    private fun isOperatorChar(c: Char): Boolean =
        c == '+' || c == '-' || c == '×' || c == '÷' || c == '*' || c == '/' || c == '^'

    private fun isOperandEnd(c: Char): Boolean =
        isAsciiDigit(c) || c == 'π' || c == 'e' || c == ')' || c == '%' || c == '!' || c == '²' || c == '¹'

    private fun isAsciiDigit(c: Char): Boolean = c in '0'..'9'

    companion object {
        const val KEY_VIBRATION = "calc_vibration"
        const val KEY_SOUND = "calc_sound"
        const val KEY_ANGLE_DEGREES = "calc_angle_degrees"
        const val ERROR = "Error"

        private val DELETABLE_TOKENS = listOf(
            "sin⁻¹(", "cos⁻¹(", "tan⁻¹(", "sin(", "cos(", "tan(", "log(", "abs(", "ln(", "√(", "⁻¹"
        )
    }
}
