package com.omnilauncher.app.core.search

import java.text.DecimalFormat
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Fast offline Scientific Calculator, Percentage Engine & Unit Converter for Universal Search.
 * Supports:
 * - Arithmetic & powers: "24 * 18 + 5", "2^10", "(120 + 45) / 3"
 * - Functions: "sqrt(144)", "sin(30)", "cos(60)", "log(1000)", "abs(-42)"
 * - Percentages: "15% of 2400", "20% off 1500"
 * - Units: km/mi, m/ft, cm/in, kg/lb, g/oz, c/f/k, gb/mb/kb/tb, kmh/mph, l/gal
 */
object MathEvaluator {
    private val fmtLocal = ThreadLocal.withInitial { DecimalFormat("#,##0.####") }
    private val fmt: DecimalFormat get() = fmtLocal.get()!!

    private val percentOfRegex = Regex("""^\s*([0-9]+(?:\.[0-9]+)?)\s*%\s*(of|off)\s*([0-9]+(?:\.[0-9]+)?)\s*$""", RegexOption.IGNORE_CASE)
    private val unitRegex = Regex("""^\s*(-?[0-9]+(?:\.[0-9]+)?)\s*([a-zA-Z°/]+)\s+(?:to|in)\s+([a-zA-Z°/]+)\s*$""", RegexOption.IGNORE_CASE)

    private const val MAX_INPUT_LENGTH = 200
    private const val MAX_RECURSION_DEPTH = 48

    fun evaluate(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.length < 2 || trimmed.length > MAX_INPUT_LENGTH) return null

        // 1. Percentage shortcuts ("15% of 2400", "20% off 1500")
        percentOfRegex.matchEntire(trimmed)?.let { m ->
            val pct = m.groupValues[1].toDoubleOrNull() ?: return null
            val op = m.groupValues[2].lowercase()
            val base = m.groupValues[3].toDoubleOrNull() ?: return null
            val part = base * (pct / 100.0)
            return if (op == "off") {
                "${fmt.format(base - part)} (save ${fmt.format(part)})"
            } else {
                fmt.format(part)
            }
        }

        // 2. Unit conversions ("5 km to mi", "100 f to c", "2 gb to mb")
        unitRegex.matchEntire(trimmed)?.let { m ->
            val v = m.groupValues[1].toDoubleOrNull() ?: return null
            val from = normalizeUnit(m.groupValues[2])
            val to = normalizeUnit(m.groupValues[3])
            convertUnit(v, from, to)?.let { (res, label) ->
                return "${fmt.format(res)} $label"
            }
        }

        // 3. Scientific & arithmetic expression parser
        val hasOperatorOrFunc = trimmed.any { it in "+-*/^()" } ||
            trimmed.lowercase().startsWith("sqrt") ||
            trimmed.lowercase().startsWith("sin") ||
            trimmed.lowercase().startsWith("cos") ||
            trimmed.lowercase().startsWith("tan") ||
            trimmed.lowercase().startsWith("log") ||
            trimmed.lowercase().startsWith("ln") ||
            trimmed.lowercase().startsWith("abs")
        if (!hasOperatorOrFunc) return null

        return runCatching {
            val parser = ExprParser(trimmed.replace("×", "*").replace("÷", "/"))
            val result = parser.parseExpression()
            if (!parser.isAtEnd() || result.isNaN() || result.isInfinite()) null
            else fmt.format(result)
        }.getOrNull()
    }

    private fun normalizeUnit(raw: String): String = raw.lowercase().replace("°", "").trim()

    private fun convertUnit(v: Double, from: String, to: String): Pair<Double, String>? {
        if (from == to) return v to to
        // Temperature
        if (from in setOf("c", "celsius") && to in setOf("f", "fahrenheit")) return (v * 9.0 / 5.0 + 32.0) to "°F"
        if (from in setOf("f", "fahrenheit") && to in setOf("c", "celsius")) return ((v - 32.0) * 5.0 / 9.0) to "°C"
        if (from in setOf("c", "celsius") && to in setOf("k", "kelvin")) return (v + 273.15) to "K"
        if (from in setOf("k", "kelvin") && to in setOf("c", "celsius")) return (v - 273.15) to "°C"
        if (from in setOf("f", "fahrenheit") && to in setOf("k", "kelvin")) return ((v - 32.0) * 5.0 / 9.0 + 273.15) to "K"
        if (from in setOf("k", "kelvin") && to in setOf("f", "fahrenheit")) return ((v - 273.15) * 9.0 / 5.0 + 32.0) to "°F"

        // Linear conversion groups (factor to base unit)
        val groups = listOf(
            // Length -> meters
            mapOf(
                "mm" to 0.001, "cm" to 0.01, "m" to 1.0, "km" to 1000.0,
                "in" to 0.0254, "inch" to 0.0254, "inches" to 0.0254,
                "ft" to 0.3048, "feet" to 0.3048, "yd" to 0.9144,
                "mi" to 1609.344, "mile" to 1609.344, "miles" to 1609.344
            ),
            // Weight -> grams
            mapOf(
                "mg" to 0.001, "g" to 1.0, "kg" to 1000.0,
                "oz" to 28.349523, "lb" to 453.59237, "lbs" to 453.59237
            ),
            // Data -> bytes (binary 1024)
            mapOf(
                "b" to 1.0, "kb" to 1024.0, "mb" to 1024.0 * 1024.0,
                "gb" to 1024.0 * 1024.0 * 1024.0, "tb" to 1024.0 * 1024.0 * 1024.0 * 1024.0
            ),
            // Speed -> m/s
            mapOf(
                "ms" to 1.0, "kmh" to 0.27777778, "kph" to 0.27777778, "km/h" to 0.27777778,
                "mph" to 0.44704
            ),
            // Volume -> liters
            mapOf(
                "ml" to 0.001, "l" to 1.0, "liter" to 1.0, "liters" to 1.0,
                "gal" to 3.78541178, "gallon" to 3.78541178
            )
        )

        for (group in groups) {
            val f1 = group[from]
            val f2 = group[to]
            if (f1 != null && f2 != null) {
                return (v * f1 / f2) to to
            }
        }
        return null
    }

    private class ExprParser(private val s: String) {
        private var pos = 0
        private var depth = 0

        private inline fun <T> withDepth(block: () -> T): T {
            if (++depth > MAX_RECURSION_DEPTH) error("Expression too deeply nested")
            return try {
                block()
            } finally {
                depth--
            }
        }

        fun isAtEnd(): Boolean {
            skipSpaces()
            return pos >= s.length
        }

        private fun skipSpaces() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun parseExpression(): Double = withDepth {
            var x = parseTerm()
            while (true) {
                skipSpaces()
                x = when {
                    match('+') -> x + parseTerm()
                    match('-') -> x - parseTerm()
                    else -> return@withDepth x
                }
            }
            @Suppress("UNREACHABLE_CODE")
            x
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (true) {
                skipSpaces()
                x = when {
                    match('*') -> x * parsePower()
                    match('/') -> x / parsePower()
                    match('%') -> x % parsePower()
                    else -> return x
                }
            }
        }

        private fun parsePower(): Double = withDepth {
            val base = parseUnary()
            skipSpaces()
            if (match('^')) base.pow(parsePower()) else base
        }

        private fun parseUnary(): Double = withDepth {
            skipSpaces()
            when {
                match('+') -> parseUnary()
                match('-') -> -parseUnary()
                else -> parsePrimary()
            }
        }

        private fun parsePrimary(): Double = withDepth {
            skipSpaces()
            if (match('(')) {
                val x = parseExpression()
                if (!match(')')) error("Missing ')'")
                return@withDepth x
            }
            val start = pos
            if (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) {
                while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
                return@withDepth s.substring(start, pos).toDouble()
            }
            if (pos < s.length && s[pos].isLetter()) {
                while (pos < s.length && s[pos].isLetter()) pos++
                val name = s.substring(start, pos).lowercase()
                if (name == "pi") return@withDepth Math.PI
                if (name == "e") return@withDepth Math.E
                val arg = parsePrimary()
                return@withDepth when (name) {
                    "sqrt" -> sqrt(arg)
                    "sin" -> sin(Math.toRadians(arg))
                    "cos" -> cos(Math.toRadians(arg))
                    "tan" -> tan(Math.toRadians(arg))
                    "log" -> log10(arg)
                    "ln" -> ln(arg)
                    "abs" -> abs(arg)
                    else -> error("Unknown function: $name")
                }
            }
            error("Unexpected token at $pos")
        }

        private fun match(ch: Char): Boolean {
            skipSpaces()
            if (pos < s.length && s[pos] == ch) {
                pos++
                return true
            }
            return false
        }
    }
}
