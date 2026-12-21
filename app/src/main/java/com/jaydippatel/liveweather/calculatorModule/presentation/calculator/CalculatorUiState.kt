package com.jaydippatel.liveweather.calculatorModule.presentation.calculator

enum class KeypadMode { STANDARD, SCIENTIFIC }

enum class CalculatorMode { BASIC, SCIENTIFIC }

enum class AngleMode { DEGREES, RADIANS }

data class CalculatorUiState(
    val expression: String = "",
    val cursor: Int = 0,
    val liveResult: String = "",
    val isEvaluated: Boolean = false,
    val isVibrationEnabled: Boolean = true,
    val isSoundEnabled: Boolean = true,
    val keypadMode: KeypadMode = KeypadMode.STANDARD,
    val calculatorMode: CalculatorMode = CalculatorMode.BASIC,
    val angleMode: AngleMode = AngleMode.DEGREES
)
