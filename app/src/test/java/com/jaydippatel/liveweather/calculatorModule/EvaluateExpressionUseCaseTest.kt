package com.jaydippatel.liveweather.calculatorModule

import com.jaydippatel.liveweather.calculatorModule.domain.usecase.EvaluateExpressionUseCase
import com.jaydippatel.liveweather.calculatorModule.presentation.calculator.AngleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluateExpressionUseCaseTest {

    private val evaluate = EvaluateExpressionUseCase()

    private fun calc(expression: String, angleMode: AngleMode = AngleMode.DEGREES): String =
        evaluate(expression, angleMode)
            .map { EvaluateExpressionUseCase.formatResult(it) }
            .getOrElse { "Error" }

    @Test
    fun basicArithmeticAndPercent() {
        assertEquals("60", calc("1200×5%"))
        assertEquals("220", calc("200+10%"))
        assertEquals("-2", calc("3-5"))
        assertEquals("0.3", calc("0.1+0.2"))
        assertEquals("0.333333333333", calc("1÷3"))
        assertEquals("5", calc("(2+3"))
    }

    @Test
    fun unaryMinusAndImplicitMultiplication() {
        assertEquals("-5", calc("-5"))
        assertEquals("-1", calc("-2+1"))
        assertEquals("-10", calc("(-5)×2"))
        assertEquals("6", calc("2(3)"))
        assertEquals("6", calc("(2)3"))
        assertEquals("6.28318530718", calc("2π"))
        assertEquals("1", calc("2sin(30)"))
    }

    @Test
    fun trigInDegrees() {
        assertEquals("0.5", calc("sin(30)"))
        assertEquals("0.5", calc("cos(60)"))
        assertEquals("1", calc("tan(45)"))
        assertEquals("0", calc("sin(180)"))
        assertEquals("0", calc("cos(90)"))
        assertEquals("Error", calc("tan(90)"))
        assertEquals("30", calc("sin⁻¹(0.5)"))
        assertEquals("60", calc("cos⁻¹(0.5)"))
        assertEquals("45", calc("tan⁻¹(1)"))
        assertEquals("Error", calc("sin⁻¹(2)"))
    }

    @Test
    fun trigInRadians() {
        assertEquals("1", calc("sin(π÷2)", AngleMode.RADIANS))
        assertEquals("0", calc("sin(π)", AngleMode.RADIANS))
        assertEquals("-1", calc("cos(π)", AngleMode.RADIANS))
        assertEquals("0.785398163397", calc("tan⁻¹(1)", AngleMode.RADIANS))
    }

    @Test
    fun logsRootsAndAbs() {
        assertEquals("1", calc("ln(e)"))
        assertEquals("3", calc("log(1000)"))
        assertEquals("Error", calc("ln(0)"))
        assertEquals("Error", calc("log(-1)"))
        assertEquals("4", calc("√(16)"))
        assertEquals("4", calc("√16"))
        assertEquals("1.41421356237", calc("√(2)"))
        assertEquals("Error", calc("√(-4)"))
        assertEquals("6", calc("√9!"))
        assertEquals("7.5", calc("abs(-7.5)"))
    }

    @Test
    fun powersFactorialAndReciprocal() {
        assertEquals("25", calc("5²"))
        assertEquals("4", calc("(-2)²"))
        assertEquals("-4", calc("-2²"))
        assertEquals("1024", calc("2^10"))
        assertEquals("512", calc("2^3^2"))
        assertEquals("0.5", calc("2^-1"))
        assertEquals("Error", calc("(-8)^(1÷3)"))
        assertEquals("Error", calc("0^-1"))
        assertEquals("120", calc("5!"))
        assertEquals("1", calc("0!"))
        assertEquals("Error", calc("171!"))
        assertEquals("Error", calc("2.5!"))
        assertEquals("0.25", calc("4⁻¹"))
        assertEquals("Error", calc("0⁻¹"))
    }

    @Test
    fun errorsAreReported() {
        assertEquals("Error", calc(""))
        assertEquals("Error", calc("5÷0"))
        assertEquals("Error", calc("5+"))
        assertEquals("Error", calc("sin()"))
    }

    @Test
    fun formatResultHandlesLargeAndSmallValues() {
        assertEquals("1307674368000", calc("15!"))
        assertEquals("2.43290200818E18", calc("20!"))
        assertEquals("9.9999999998E21", calc("99999999999×99999999999"))
        assertEquals("1E-7", calc("10^-7"))
        assertEquals("100001", calc("1E5+1"))
        assertEquals("0.003", calc("1.5E-3×2"))
        assertTrue(EvaluateExpressionUseCase.formatResult(Double.NaN) == "Error")
    }
}
