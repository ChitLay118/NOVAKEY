package com.novanex.novakey.typing

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

sealed class CalcResult {
    data class Success(val rawValue: String, val displayValue: String) : CalcResult()
    data class Error(val message: String) : CalcResult()
}

/**
 * Offline, precision-safe arithmetic expression evaluator for the NOVAKEY in-keyboard Calculator.
 * Supports +, -, *, ×, /, ÷, %, parentheses, implicit multiplication (e.g. 2(3+4)), and unary signs.
 */
object CalculatorEngine {

    private val mathContext = MathContext(12, RoundingMode.HALF_UP)

    fun evaluateFinal(expression: String): CalcResult {
        val cleaned = normalize(expression)
        if (cleaned.isEmpty()) return CalcResult.Error("")
        return try {
            val parser = Parser(cleaned)
            val result = parser.parseExpression()
            if (!parser.isAtEnd()) {
                return CalcResult.Error("Invalid expression")
            }
            val formatted = formatDecimal(result)
            CalcResult.Success(rawValue = formatted, displayValue = addGroupingCommas(formatted))
        } catch (e: ArithmeticException) {
            CalcResult.Error("Cannot divide by 0")
        } catch (_: Exception) {
            CalcResult.Error("Invalid expression")
        }
    }

    /**
     * Evaluates the expression for live preview while the user is typing.
     * Gracefully ignores trailing operators (e.g. "125+50+" -> previews "175")
     * and auto-closes unmatched opening parentheses.
     */
    fun evaluateLive(expression: String): String? {
        var trimmed = normalize(expression)
        if (trimmed.isEmpty()) return null

        // Strip trailing operators so live preview stays helpful mid-entry
        while (trimmed.isNotEmpty() && trimmed.last() in charArrayOf('+', '-', '*', '/', '(')) {
            trimmed = trimmed.dropLast(1)
        }
        if (trimmed.isEmpty()) return null

        // Auto-balance open parentheses for preview
        val openCount = trimmed.count { it == '(' }
        val closeCount = trimmed.count { it == ')' }
        if (openCount > closeCount) {
            trimmed += ")".repeat(openCount - closeCount)
        }

        // Only show preview if there is at least one operator or percent sign
        val hasCalculation = trimmed.drop(1).any { it in charArrayOf('+', '-', '*', '/', '%', '(') }
        if (!hasCalculation) return null

        return when (val res = evaluateFinal(trimmed)) {
            is CalcResult.Success -> res.rawValue
            is CalcResult.Error -> null
        }
    }

    fun smartAppendParenthesis(current: String): String {
        val openCount = current.count { it == '(' }
        val closeCount = current.count { it == ')' }
        val last = current.lastOrNull()
        val shouldClose = openCount > closeCount &&
            last != null &&
            (last.isDigit() || last == ')' || last == '%')
        return if (shouldClose) "$current)" else "$current("
    }

    private fun normalize(expr: String): String = expr
        .replace(" ", "")
        .replace(",", "")
        .replace("×", "*")
        .replace("÷", "/")
        .replace("−", "-")

    private fun formatDecimal(value: BigDecimal): String {
        val rounded = value.round(mathContext).stripTrailingZeros()
        return if (rounded.compareTo(BigDecimal.ZERO) == 0) {
            "0"
        } else {
            rounded.toPlainString()
        }
    }

    fun addGroupingCommas(raw: String): String {
        val negative = raw.startsWith("-")
        val body = if (negative) raw.drop(1) else raw
        val parts = body.split(".")
        val intPart = parts[0]
        val grouped = buildString {
            intPart.forEachIndexed { idx, ch ->
                if (idx > 0 && (intPart.length - idx) % 3 == 0) append(',')
                append(ch)
            }
        }
        val sign = if (negative) "-" else ""
        return if (parts.size > 1) "$sign$grouped.${parts[1]}" else "$sign$grouped"
    }

    private class Parser(private val input: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= input.length

        fun parseExpression(): BigDecimal {
            var left = parseTerm()
            while (pos < input.length) {
                when (input[pos]) {
                    '+' -> {
                        pos++
                        val right = parseTerm()
                        left = left.add(right, mathContext)
                    }
                    '-' -> {
                        pos++
                        val right = parseTerm()
                        left = left.subtract(right, mathContext)
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseTerm(): BigDecimal {
            var left = parseFactor()
            while (pos < input.length) {
                when (input[pos]) {
                    '*' -> {
                        pos++
                        val right = parseFactor()
                        left = left.multiply(right, mathContext)
                    }
                    '/' -> {
                        pos++
                        val right = parseFactor()
                        if (right.compareTo(BigDecimal.ZERO) == 0) {
                            throw ArithmeticException("Division by zero")
                        }
                        left = left.divide(right, 10, RoundingMode.HALF_UP)
                    }
                    '(' -> {
                        // Implicit multiplication: 2(3+4) or (2)(3)
                        val right = parseFactor()
                        left = left.multiply(right, mathContext)
                    }
                    else -> break
                }
            }
            return left
        }

        private fun parseFactor(): BigDecimal {
            if (pos >= input.length) throw IllegalArgumentException("Unexpected end")
            var value = when (input[pos]) {
                '+' -> {
                    pos++
                    parseFactor()
                }
                '-' -> {
                    pos++
                    parseFactor().negate()
                }
                '(' -> {
                    pos++
                    val inner = parseExpression()
                    if (pos >= input.length || input[pos] != ')') {
                        throw IllegalArgumentException("Unclosed parenthesis")
                    }
                    pos++
                    inner
                }
                else -> parseNumber()
            }

            // Postfix percent operator(s): e.g., 50% -> 0.5
            while (pos < input.length && input[pos] == '%') {
                pos++
                value = value.divide(BigDecimal(100), 10, RoundingMode.HALF_UP)
            }
            return value
        }

        private fun parseNumber(): BigDecimal {
            val start = pos
            var hasDot = false
            while (pos < input.length) {
                val c = input[pos]
                if (c.isDigit()) {
                    pos++
                } else if (c == '.' && !hasDot) {
                    hasDot = true
                    pos++
                } else {
                    break
                }
            }
            if (start == pos) throw IllegalArgumentException("Expected number at $pos")
            val token = input.substring(start, pos)
            if (token == ".") throw IllegalArgumentException("Invalid number")
            return BigDecimal(token)
        }
    }
}
