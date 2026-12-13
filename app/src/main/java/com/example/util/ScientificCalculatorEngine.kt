package com.example.util

import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object ScientificCalculatorEngine {

    fun evaluate(expression: String, useDegrees: Boolean = true): Result<String> {
        val cleaned = expression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", PI.toString())
            .replace("√", "sqrt")
            .replace(" ", "")

        if (cleaned.isBlank()) return Result.success("0")

        return try {
            val parser = Parser(cleaned, useDegrees)
            val value = parser.parseExpression()
            if (parser.pos < cleaned.length) {
                return Result.failure(IllegalArgumentException("Unexpected character: ${cleaned[parser.pos]}"))
            }
            if (value.isNaN() || value.isInfinite()) {
                return Result.failure(ArithmeticException("Math domain error"))
            }
            val formatted = if (value == value.toLong().toDouble() && kotlin.math.abs(value) < 1e12) {
                value.toLong().toString()
            } else {
                String.format(java.util.Locale.US, "%.8g", value)
            }
            Result.success(formatted)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private class Parser(private val s: String, private val useDegrees: Boolean) {
        var pos = 0

        fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < s.length) {
                when (s[pos]) {
                    '+' -> { pos++; x += parseTerm() }
                    '-' -> { pos++; x -= parseTerm() }
                    else -> break
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (pos < s.length) {
                when (s[pos]) {
                    '*' -> { pos++; x *= parsePower() }
                    '/' -> {
                        pos++
                        val denom = parsePower()
                        if (denom == 0.0) throw ArithmeticException("Division by zero")
                        x /= denom
                    }
                    else -> break
                }
            }
            return x
        }

        private fun parsePower(): Double {
            var x = parseUnary()
            if (pos < s.length && s[pos] == '^') {
                pos++
                val exponent = parsePower()
                x = x.pow(exponent)
            }
            return x
        }

        private fun parseUnary(): Double {
            if (pos < s.length && s[pos] == '+') {
                pos++
                return parseUnary()
            }
            if (pos < s.length && s[pos] == '-') {
                pos++
                return -parseUnary()
            }
            var x = parsePrimary()
            while (pos < s.length && s[pos] == '!') {
                pos++
                x = factorial(x)
            }
            return x
        }

        private fun parsePrimary(): Double {
            if (pos >= s.length) throw IllegalArgumentException("Incomplete expression")

            if (s[pos] == '(') {
                pos++
                val x = parseExpression()
                if (pos < s.length && s[pos] == ')') pos++
                return x
            }

            val startPos = pos
            if (s[pos].isDigit() || s[pos] == '.') {
                while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
                return s.substring(startPos, pos).toDouble()
            }

            if (s[pos].isLetter()) {
                while (pos < s.length && s[pos].isLetter()) pos++
                val name = s.substring(startPos, pos).lowercase()
                if (name == "e") return kotlin.math.E
                if (name == "pi") return PI
                val arg = parsePrimary()
                val rad = if (useDegrees) Math.toRadians(arg) else arg
                return when (name) {
                    "sin" -> sin(rad)
                    "cos" -> cos(rad)
                    "tan" -> tan(rad)
                    "asin" -> if (useDegrees) Math.toDegrees(asin(arg)) else asin(arg)
                    "acos" -> if (useDegrees) Math.toDegrees(acos(arg)) else acos(arg)
                    "atan" -> if (useDegrees) Math.toDegrees(atan(arg)) else atan(arg)
                    "log" -> log10(arg)
                    "ln" -> ln(arg)
                    "sqrt" -> sqrt(arg)
                    "exp" -> exp(arg)
                    else -> throw IllegalArgumentException("Unknown function: $name")
                }
            }
            throw IllegalArgumentException("Unexpected symbol: ${s[pos]}")
        }

        private fun factorial(v: Double): Double {
            val n = v.toInt()
            if (n < 0 || n > 20 || v != n.toDouble()) {
                throw IllegalArgumentException("Factorial requires integer 0..20")
            }
            var acc = 1.0
            for (i in 2..n) acc *= i
            return acc
        }
    }
}
