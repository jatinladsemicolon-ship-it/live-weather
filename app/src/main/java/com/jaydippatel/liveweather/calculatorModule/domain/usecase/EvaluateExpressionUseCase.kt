package com.jaydippatel.liveweather.calculatorModule.domain.usecase

import com.jaydippatel.liveweather.calculatorModule.presentation.calculator.AngleMode
import java.lang.Math.rint
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Evaluates calculator expressions with a recursive-descent parser.
 *
 * Grammar (lowest to highest precedence):
 *
 *     expression := term (('+' | '-') term)*
 *     term       := unary (('*' | '/' | <implicit multiplication>) unary)*
 *     unary      := ('+' | '-') unary | power
 *     power      := postfix ('^' unary)?                  // right-associative: 2^3^2 = 2^9
 *     postfix    := primary ('!' | '%' | '²' | '⁻¹')*
 *     primary    := number | 'π' | 'e' | '(' expression ')'
 *                 | '√' primary | function '(' expression ')'
 *
 * Notes:
 *  - `-2^2` is `-(2^2)`; `2^-1` works because the exponent is a `unary`.
 *  - `%` applies calculator percentage context: `a+b%` => `a + (a*b/100)`, `a*b%` => `a * (b/100)`.
 *  - Implicit multiplication: `2π`, `2(3)`, `(2)(3)`, `2sin(30)`, `3√(4)`.
 *  - `√` applies to the next primary, then postfix operators apply to the result: `√9!` is `(√9)!`.
 *  - Functions: sin, cos, tan, sin⁻¹, cos⁻¹, tan⁻¹ (angle mode aware), ln, log (base 10), abs.
 *  - Missing closing brackets are appended automatically.
 */
class EvaluateExpressionUseCase @Inject constructor() {

    operator fun invoke(
        rawExpression: String,
        angleMode: AngleMode = AngleMode.DEGREES
    ): Result<Double> {
        if (rawExpression.isBlank()) {
            return Result.failure(IllegalArgumentException("Expression is empty"))
        }

        val cleaned = cleanExpression(rawExpression)
        if (cleaned.isBlank()) {
            return Result.failure(IllegalArgumentException("Expression is empty"))
        }

        return try {
            val value = Parser(cleaned, angleMode).parse()
            if (value.isInfinite() || value.isNaN()) {
                Result.failure(ArithmeticException("Math Error"))
            } else {
                Result.success(value)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun cleanExpression(expr: String): String {
        var cleaned = expr
            .replace("×", "*")
            .replace("÷", "/")
            .replace(",", "") // Strip thousand separators
            .trim()

        // Balance parentheses dynamically: auto-append missing closing brackets
        val openCount = cleaned.count { it == '(' }
        val closeCount = cleaned.count { it == ')' }
        if (openCount > closeCount) {
            cleaned += ")".repeat(openCount - closeCount)
        }
        return cleaned
    }

    private class Parser(
        private val input: String,
        private val angleMode: AngleMode
    ) {
        private var pos = 0
        private var depth = 0
        private val len = input.length

        fun parse(): Double {
            val value = parseExpression()
            if (pos < len) {
                throw IllegalArgumentException("Unexpected character: ${input[pos]}")
            }
            return value
        }

        private fun peek(): Char = if (pos < len) input[pos] else NUL

        private fun enter() {
            if (++depth > MAX_DEPTH) throw IllegalArgumentException("Expression is too deeply nested")
        }

        private fun leave() {
            depth--
        }

        // Expression = Term (( '+' | '-' ) Term)*
        private fun parseExpression(): Double {
            enter()
            var (value, hasPercent) = parseTerm()
            if (hasPercent) {
                value /= 100.0
            }
            while (true) {
                val next = peek()
                if (next == '+' || next == '-') {
                    val op = next
                    pos++
                    val (rightVal, rightHasPercent) = parseTerm()
                    if (rightHasPercent) {
                        value = if (op == '+') {
                            value + (value * rightVal / 100.0)
                        } else {
                            value - (value * rightVal / 100.0)
                        }
                    } else {
                        value = if (op == '+') value + rightVal else value - rightVal
                    }
                } else {
                    break
                }
            }
            leave()
            return value
        }

        // Term = Unary (( '*' | '/' | implicit ) Unary)*
        private fun parseTerm(): Pair<Double, Boolean> {
            var (value, hasPercent) = parseUnary()
            while (true) {
                val next = peek()
                when {
                    next == '*' -> {
                        pos++
                        if (hasPercent) {
                            value /= 100.0
                            hasPercent = false
                        }
                        val (rightVal, rightHasPercent) = parseUnary()
                        val adjustedRight = if (rightHasPercent) rightVal / 100.0 else rightVal
                        value *= adjustedRight
                    }
                    next == '/' -> {
                        pos++
                        if (hasPercent) {
                            value /= 100.0
                            hasPercent = false
                        }
                        val (rightVal, rightHasPercent) = parseUnary()
                        val adjustedRight = if (rightHasPercent) rightVal / 100.0 else rightVal
                        if (adjustedRight == 0.0) {
                            throw ArithmeticException("Division by zero")
                        }
                        value /= adjustedRight
                    }
                    startsOperand(next) -> {
                        if (hasPercent) {
                            value /= 100.0
                            hasPercent = false
                        }
                        val (rightVal, rightHasPercent) = parseUnary()
                        val adjustedRight = if (rightHasPercent) rightVal / 100.0 else rightVal
                        value *= adjustedRight
                    }
                    else -> break
                }
            }
            return Pair(value, hasPercent)
        }

        // Unary = ( '+' | '-' ) Unary | Power
        private fun parseUnary(): Pair<Double, Boolean> {
            enter()
            val result = when (peek()) {
                '-' -> {
                    pos++
                    val (v, p) = parseUnary()
                    Pair(-v, p)
                }
                '+' -> {
                    pos++
                    parseUnary()
                }
                else -> parsePower()
            }
            leave()
            return result
        }

        // Power = Postfix ( '^' Unary )?
        private fun parsePower(): Pair<Double, Boolean> {
            var (base, baseHasPercent) = parsePostfix()
            if (peek() == '^') {
                if (baseHasPercent) {
                    base /= 100.0
                    baseHasPercent = false
                }
                pos++
                val (exponent, _) = parseUnary()
                base = base.pow(exponent)
            }
            return Pair(base, baseHasPercent)
        }

        // Postfix = Primary ( '!' | '%' | '²' | '⁻¹' )*
        private fun parsePostfix(): Pair<Double, Boolean> {
            var value = parsePrimary()
            var hasPercent = false
            while (true) {
                when {
                    peek() == '!' -> {
                        pos++
                        value = factorial(value)
                    }
                    peek() == '%' -> {
                        pos++
                        hasPercent = true
                    }
                    peek() == '²' -> {
                        pos++
                        value *= value
                    }
                    input.startsWith("⁻¹", pos) -> {
                        pos += 2
                        if (value == 0.0) throw ArithmeticException("Division by zero")
                        value = 1.0 / value
                    }
                    else -> break
                }
            }
            return Pair(value, hasPercent)
        }

        private fun parsePrimary(): Double {
            val c = peek()
            return when {
                c == '(' -> {
                    pos++
                    val value = parseExpression()
                    expectClosingParenthesis()
                    value
                }
                c == 'π' -> {
                    pos++
                    Math.PI
                }
                c == 'e' -> {
                    pos++
                    Math.E
                }
                c == '√' -> {
                    pos++
                    val value = parsePrimary()
                    if (value < 0.0) throw ArithmeticException("Math Error")
                    sqrt(value)
                }
                isAsciiDigit(c) || c == '.' -> parseNumber()
                c.isLetter() -> parseFunction()
                else -> throw IllegalArgumentException("Unexpected token at position $pos")
            }
        }

        private fun parseFunction(): Double {
            val name = FUNCTION_NAMES.firstOrNull { input.startsWith(it, pos) }
                ?: throw IllegalArgumentException("Unknown function at position $pos")
            pos += name.length
            if (peek() != '(') throw IllegalArgumentException("Expected '(' after $name")
            pos++
            val argument = parseExpression()
            expectClosingParenthesis()
            return applyFunction(name, argument)
        }

        private fun applyFunction(name: String, argument: Double): Double = when (name) {
            "sin" -> snapToZero(sin(toRadians(argument)))
            "cos" -> snapToZero(cos(toRadians(argument)))
            "tan" -> {
                val radians = toRadians(argument)
                if (abs(cos(radians)) < EPSILON) throw ArithmeticException("Math Error")
                snapToZero(tan(radians))
            }
            "sin⁻¹" -> {
                requireUnitRange(argument)
                fromRadians(asin(argument))
            }
            "cos⁻¹" -> {
                requireUnitRange(argument)
                fromRadians(acos(argument))
            }
            "tan⁻¹" -> fromRadians(atan(argument))
            "ln" -> {
                if (argument <= 0.0) throw ArithmeticException("Math Error")
                ln(argument)
            }
            "log" -> {
                if (argument <= 0.0) throw ArithmeticException("Math Error")
                log10(argument)
            }
            "abs" -> abs(argument)
            else -> throw IllegalArgumentException("Unknown function: $name")
        }

        private fun parseNumber(): Double {
            val start = pos
            while (pos < len && (isAsciiDigit(input[pos]) || input[pos] == '.')) {
                pos++
            }
            if (start == pos) {
                throw IllegalArgumentException("Expected a number at position $pos")
            }

            if (peek() == 'E') {
                var p = pos + 1
                if (p < len && (input[p] == '+' || input[p] == '-')) p++
                if (p < len && isAsciiDigit(input[p])) {
                    while (p < len && isAsciiDigit(input[p])) p++
                    pos = p
                }
            }

            val numStr = input.substring(start, pos)
            return numStr.toDoubleOrNull() ?: throw NumberFormatException("Invalid number: $numStr")
        }

        private fun expectClosingParenthesis() {
            if (peek() == ')') pos++ else throw IllegalArgumentException("Unbalanced parenthesis")
        }

        private fun startsOperand(c: Char): Boolean =
            isAsciiDigit(c) || c == '.' || c == '(' || c == 'π' || c == '√' || c.isLetter()

        private fun isAsciiDigit(c: Char): Boolean = c in '0'..'9'

        private fun toRadians(value: Double): Double =
            if (angleMode == AngleMode.DEGREES) Math.toRadians(value) else value

        private fun fromRadians(value: Double): Double =
            if (angleMode == AngleMode.DEGREES) Math.toDegrees(value) else value

        private fun requireUnitRange(value: Double) {
            if (value < -1.0 || value > 1.0) throw ArithmeticException("Math Error")
        }

        private fun snapToZero(value: Double): Double = if (abs(value) < EPSILON) 0.0 else value

        private fun factorial(value: Double): Double {
            val rounded = rint(value)
            if (abs(value - rounded) > INTEGER_TOLERANCE || rounded < 0.0 || rounded > MAX_FACTORIAL) {
                throw ArithmeticException("Math Error")
            }
            var result = 1.0
            for (i in 2..rounded.toInt()) result *= i
            return result
        }
    }

    companion object {
        private const val NUL = '\u0000'
        private const val MAX_DEPTH = 200
        private const val EPSILON = 1e-12
        private const val INTEGER_TOLERANCE = 1e-9
        private const val MAX_FACTORIAL = 170.0

        private val FUNCTION_NAMES = listOf(
            "sin⁻¹", "cos⁻¹", "tan⁻¹", "sin", "cos", "tan", "log", "abs", "ln"
        )

        private const val SIGNIFICANT_DIGITS = 12
        private const val PLAIN_INTEGER_LIMIT = 1e15
        private const val MIN_PLAIN_EXPONENT = -6
        private const val MAX_PLAIN_EXPONENT = 14

        fun formatResult(value: Double): String {
            if (value.isInfinite() || value.isNaN()) return "Error"

            if (value % 1.0 == 0.0 && abs(value) < PLAIN_INTEGER_LIMIT) {
                return value.toLong().toString()
            }

            val rounded = BigDecimal(value)
                .round(MathContext(SIGNIFICANT_DIGITS, RoundingMode.HALF_UP))
                .stripTrailingZeros()
            val exponent = rounded.precision() - rounded.scale() - 1
            if (exponent in MIN_PLAIN_EXPONENT..MAX_PLAIN_EXPONENT) {
                return rounded.toPlainString()
            }

            val digits = rounded.unscaledValue().abs().toString()
            val mantissa = if (digits.length > 1) "${digits[0]}.${digits.substring(1)}" else digits
            val sign = if (rounded.signum() < 0) "-" else ""
            return "$sign${mantissa}E$exponent"
        }
    }
}
