package com.example.ui.util

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Pure Kotlin arithmetic expression evaluator for the built-in transaction calculator keypad.
 * Supports +, -, *, / (and Unicode variants −, ×, ÷) with standard operator precedence.
 */
object CalculatorEngine {

    fun evaluate(rawExpression: String): BigDecimal? {
        val expr = rawExpression
            .replace('×', '*')
            .replace('÷', '/')
            .replace('−', '-')
            .replace(",", "")
            .replace(" ", "")
            .trimEnd('+', '-', '*', '/', '.')

        if (expr.isBlank()) return null
        val tokens = tokenize(expr) ?: return null
        val rpn = toRpn(tokens) ?: return null
        return evalRpn(rpn)
    }

    fun evaluateToFormattedAmount(rawExpression: String): String? {
        val result = evaluate(rawExpression) ?: return null
        if (result < BigDecimal.ZERO) return null
        val scaled = result.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        val plain = scaled.toPlainString()
        return if (plain == "-0") "0" else plain
    }

    private sealed interface Token {
        data class Num(val value: BigDecimal) : Token
        data class Op(val symbol: Char) : Token
    }

    private fun tokenize(expr: String): List<Token>? {
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < expr.length) {
            val ch = expr[i]
            val expectUnaryMinus = ch == '-' && (tokens.isEmpty() || tokens.last() is Token.Op)
            if (ch.isDigit() || ch == '.' || expectUnaryMinus) {
                val start = i
                if (expectUnaryMinus) i++
                var dotCount = 0
                while (i < expr.length && (expr[i].isDigit() || expr[i] == '.')) {
                    if (expr[i] == '.') dotCount++
                    if (dotCount > 1) return null
                    i++
                }
                val numStr = expr.substring(start, i)
                val parsed = numStr.toBigDecimalOrNull() ?: return null
                tokens.add(Token.Num(parsed))
            } else if (ch == '+' || ch == '-' || ch == '*' || ch == '/') {
                if (tokens.isEmpty() || tokens.last() is Token.Op) return null
                tokens.add(Token.Op(ch))
                i++
            } else {
                return null
            }
        }
        return if (tokens.lastOrNull() is Token.Op) null else tokens
    }

    private fun precedence(op: Char): Int = when (op) {
        '*', '/' -> 2
        '+', '-' -> 1
        else -> 0
    }

    private fun toRpn(tokens: List<Token>): List<Token>? {
        val output = mutableListOf<Token>()
        val ops = ArrayDeque<Token.Op>()
        for (token in tokens) {
            when (token) {
                is Token.Num -> output.add(token)
                is Token.Op -> {
                    while (ops.isNotEmpty() && precedence(ops.last().symbol) >= precedence(token.symbol)) {
                        output.add(ops.removeLast())
                    }
                    ops.addLast(token)
                }
            }
        }
        while (ops.isNotEmpty()) {
            output.add(ops.removeLast())
        }
        return output
    }

    private fun evalRpn(rpn: List<Token>): BigDecimal? {
        val stack = ArrayDeque<BigDecimal>()
        for (token in rpn) {
            when (token) {
                is Token.Num -> stack.addLast(token.value)
                is Token.Op -> {
                    if (stack.size < 2) return null
                    val b = stack.removeLast()
                    val a = stack.removeLast()
                    val res = when (token.symbol) {
                        '+' -> a.add(b)
                        '-' -> a.subtract(b)
                        '*' -> a.multiply(b)
                        '/' -> {
                            if (b.compareTo(BigDecimal.ZERO) == 0) return null
                            a.divide(b, 6, RoundingMode.HALF_UP)
                        }
                        else -> return null
                    }
                    stack.addLast(res)
                }
            }
        }
        return if (stack.size == 1) stack.single() else null
    }
}
