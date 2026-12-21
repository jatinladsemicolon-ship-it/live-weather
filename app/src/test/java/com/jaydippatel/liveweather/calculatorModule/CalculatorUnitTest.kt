package com.jaydippatel.liveweather.calculatorModule

import com.jaydippatel.liveweather.calculatorModule.domain.usecase.EvaluateExpressionUseCase
import com.jaydippatel.liveweather.calculatorModule.presentation.calculator.AngleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorUnitTest {

    private val evaluateExpression = EvaluateExpressionUseCase()

    @Test
    fun testRequiredPercentageRegressionSuite() {
        // 1. 100 + 10% = 110
        val r1 = evaluateExpression("100+10%", AngleMode.DEGREES)
        assertTrue(r1.isSuccess)
        assertEquals(110.0, r1.getOrNull()!!, 0.0001)

        // 2. 100 - 10% = 90
        val r2 = evaluateExpression("100-10%", AngleMode.DEGREES)
        assertTrue(r2.isSuccess)
        assertEquals(90.0, r2.getOrNull()!!, 0.0001)

        // 3. 200 * 10% = 20
        val r3 = evaluateExpression("200*10%", AngleMode.DEGREES)
        assertTrue(r3.isSuccess)
        assertEquals(20.0, r3.getOrNull()!!, 0.0001)

        // 4. 200 / 10% = 2000
        val r4 = evaluateExpression("200/10%", AngleMode.DEGREES)
        assertTrue(r4.isSuccess)
        assertEquals(2000.0, r4.getOrNull()!!, 0.0001)

        // 5. 50% = 0.5
        val r5 = evaluateExpression("50%", AngleMode.DEGREES)
        assertTrue(r5.isSuccess)
        assertEquals(0.5, r5.getOrNull()!!, 0.0001)

        // 6. 100 + 10% + 10% = 121
        val r6 = evaluateExpression("100+10%+10%", AngleMode.DEGREES)
        assertTrue(r6.isSuccess)
        assertEquals(121.0, r6.getOrNull()!!, 0.0001)

        // 7. 100 + 10% - 10% = 99
        val r7 = evaluateExpression("100+10%-10%", AngleMode.DEGREES)
        assertTrue(r7.isSuccess)
        assertEquals(99.0, r7.getOrNull()!!, 0.0001)
    }

    @Test
    fun testBasicAddition() {
        val result = evaluateExpression("2+3", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(5.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testBasicSubtraction() {
        val result = evaluateExpression("9-4", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(5.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testBasicMultiplication() {
        val result = evaluateExpression("6*7", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(42.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testBasicDivision() {
        val result = evaluateExpression("8/2", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(4.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testDecimalAddition() {
        val result = evaluateExpression("0.1+0.2", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(0.3, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testPrecisionCheck() {
        val result = evaluateExpression("1/3*3", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(1.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testNegativeNumberOperations() {
        val r1 = evaluateExpression("-5+3", AngleMode.DEGREES)
        assertTrue(r1.isSuccess)
        assertEquals(-2.0, r1.getOrNull()!!, 0.0001)

        val r2 = evaluateExpression("3-7", AngleMode.DEGREES)
        assertTrue(r2.isSuccess)
        assertEquals(-4.0, r2.getOrNull()!!, 0.0001)

        val r3 = evaluateExpression("-4*5", AngleMode.DEGREES)
        assertTrue(r3.isSuccess)
        assertEquals(-20.0, r3.getOrNull()!!, 0.0001)

        val r4 = evaluateExpression("-10/2", AngleMode.DEGREES)
        assertTrue(r4.isSuccess)
        assertEquals(-5.0, r4.getOrNull()!!, 0.0001)
    }

    @Test
    fun testOperatorPrecedence() {
        val result = evaluateExpression("2+3*4", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(14.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testBrackets() {
        val result = evaluateExpression("(2+3)*4", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(20.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testNestedBrackets() {
        val result = evaluateExpression("((2+3)*2)-1", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(9.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testSquareRoot() {
        val result = evaluateExpression("√9", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(3.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testPower() {
        val result = evaluateExpression("2^3", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(8.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testNegativeExponent() {
        val result = evaluateExpression("2^-2", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(0.25, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testFractionalExponent() {
        val result = evaluateExpression("9^(1/2)", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(3.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testFactorial() {
        val result = evaluateExpression("5!", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(120.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testZeroFactorial() {
        val result = evaluateExpression("0!", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(1.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testDecimalFactorialError() {
        val result = evaluateExpression("3.5!", AngleMode.DEGREES)
        assertTrue(result.isFailure)
    }

    @Test
    fun testSquarePostfix() {
        val result = evaluateExpression("5²", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(25.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testReciprocalPostfix() {
        val result = evaluateExpression("4⁻¹", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(0.25, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testAbsoluteValue() {
        val result = evaluateExpression("abs(-5)", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(5.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testConstants() {
        val piRes = evaluateExpression("π", AngleMode.DEGREES)
        assertTrue(piRes.isSuccess)
        assertEquals(Math.PI, piRes.getOrNull()!!, 0.0001)

        val eRes = evaluateExpression("e", AngleMode.DEGREES)
        assertTrue(eRes.isSuccess)
        assertEquals(Math.E, eRes.getOrNull()!!, 0.0001)
    }

    @Test
    fun testImplicitMultiplication() {
        val result = evaluateExpression("2(3)", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(6.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testSineDegrees() {
        val result = evaluateExpression("sin(30)", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(0.5, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testCosineDegrees() {
        val result = evaluateExpression("cos(60)", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(0.5, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testTangentDegrees() {
        val result = evaluateExpression("tan(45)", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(1.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testSineRadians() {
        val result = evaluateExpression("sin(1.57079632679)", AngleMode.RADIANS)
        assertTrue(result.isSuccess)
        assertEquals(1.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testDegreeRadianToggleSimulation() {
        val radResult = evaluateExpression("sin(30)", AngleMode.RADIANS)
        assertTrue(radResult.isSuccess)
        assertEquals(-0.9880, radResult.getOrNull()!!, 0.001)
    }

    @Test
    fun testInverseSineDegrees() {
        val result = evaluateExpression("sin⁻¹(0.5)", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(30.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testInverseCosineDegrees() {
        val result = evaluateExpression("cos⁻¹(0.5)", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(60.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testInverseTangentDegrees() {
        val result = evaluateExpression("tan⁻¹(1)", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(45.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testLog10() {
        val result = evaluateExpression("log(100)", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(2.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testNaturalLog() {
        val result = evaluateExpression("ln(2.718281828459045)", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(1.0, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testMixedScientificExpression() {
        val result = evaluateExpression("sin(30)+2^2", AngleMode.DEGREES)
        assertTrue(result.isSuccess)
        assertEquals(4.5, result.getOrNull()!!, 0.0001)
    }

    @Test
    fun testDivisionByZero() {
        val result = evaluateExpression("5/0", AngleMode.DEGREES)
        assertTrue(result.isFailure)
    }

    @Test
    fun testNegativeSquareRoot() {
        val result = evaluateExpression("√-1", AngleMode.DEGREES)
        assertTrue(result.isFailure)
    }

    @Test
    fun testLogZero() {
        val result = evaluateExpression("log(0)", AngleMode.DEGREES)
        assertTrue(result.isFailure)
    }

    @Test
    fun testInvalidInverseTrigRange() {
        val result = evaluateExpression("sin⁻¹(2)", AngleMode.DEGREES)
        assertTrue(result.isFailure)
    }

    @Test
    fun testReciprocalOfZero() {
        val result = evaluateExpression("0⁻¹", AngleMode.DEGREES)
        assertTrue(result.isFailure)
    }
}
