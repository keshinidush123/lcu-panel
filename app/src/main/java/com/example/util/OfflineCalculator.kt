package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * Pure Kotlin, 100% offline math expression evaluator & unit converter.
 * Supports +, -, ×, ÷, %, decimals, operator precedence, and clean formatting.
 */
object OfflineCalculator {

    fun evaluate(rawExpr: String): Double? {
        val cleaned = rawExpr
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty()) return null
        return runCatching {
            Parser(cleaned).parseExpression()
        }.getOrNull()?.takeIf { it.isFinite() }
    }

    fun format(value: Double): String {
        if (!value.isFinite()) return "0"
        if (abs(value) < 1e-12) return "0"
        val bd = BigDecimal.valueOf(value)
            .setScale(8, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        val plain = bd.toPlainString()
        return if (plain.length > 14) String.format(java.util.Locale.ENGLISH, "%.6g", value) else plain
    }

    private class Parser(private val s: String) {
        private var pos = 0

        private fun peek(): Char = if (pos < s.length) s[pos] else '\u0000'
        private fun consume(): Char = s[pos++]

        fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < s.length) {
                when (peek()) {
                    '+' -> { consume(); x += parseTerm() }
                    '-' -> { consume(); x -= parseTerm() }
                    else -> break
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (pos < s.length) {
                when (peek()) {
                    '*' -> { consume(); x *= parseFactor() }
                    '/' -> {
                        consume()
                        val d = parseFactor()
                        if (abs(d) < 1e-15) return Double.NaN
                        x /= d
                    }
                    else -> break
                }
            }
            return x
        }

        private fun parseFactor(): Double {
            if (peek() == '+') { consume(); return parseFactor() }
            if (peek() == '-') { consume(); return -parseFactor() }
            val start = pos
            var hasDot = false
            while (pos < s.length) {
                val c = peek()
                if (c in '0'..'9') {
                    consume()
                } else if (c == '.' && !hasDot) {
                    hasDot = true
                    consume()
                } else {
                    break
                }
            }
            if (start == pos) throw IllegalArgumentException("Unexpected token")
            var num = s.substring(start, pos).toDouble()
            while (peek() == '%') {
                consume()
                num /= 100.0
            }
            return num
        }
    }
}

enum class UnitCategory {
    LENGTH,
    WEIGHT,
    TEMP,
    DATA,
    SPEED,
}

data class UnitDef(
    val code: String,
    val labelEn: String,
    val labelGu: String,
    val toBaseFactor: Double,
)

object OfflineUnitConverter {

    fun unitsFor(category: UnitCategory): List<UnitDef> = when (category) {
        UnitCategory.LENGTH -> listOf(
            UnitDef("m", "Meter (m)", "મીટર (m)", 1.0),
            UnitDef("km", "Kilometer (km)", "કિલોમીટર (km)", 1000.0),
            UnitDef("cm", "Centimeter (cm)", "સેન્ટીમીટર (cm)", 0.01),
            UnitDef("ft", "Feet (ft)", "ફૂટ (ft)", 0.3048),
            UnitDef("in", "Inch (in)", "ઇંચ (in)", 0.0254),
            UnitDef("mi", "Mile (mi)", "માઇલ (mi)", 1609.344),
        )
        UnitCategory.WEIGHT -> listOf(
            UnitDef("kg", "Kilogram (kg)", "કિલો (kg)", 1.0),
            UnitDef("g", "Gram (g)", "ગ્રામ (g)", 0.001),
            UnitDef("lb", "Pound (lb)", "પાઉન્ડ (lb)", 0.45359237),
            UnitDef("oz", "Ounce (oz)", "ઔંસ (oz)", 0.028349523125),
        )
        UnitCategory.TEMP -> listOf(
            UnitDef("c", "Celsius (°C)", "સેલ્સિયસ (°C)", 1.0),
            UnitDef("f", "Fahrenheit (°F)", "ફેરનહીટ (°F)", 1.0),
            UnitDef("k", "Kelvin (K)", "કેલ્વિન (K)", 1.0),
        )
        UnitCategory.DATA -> listOf(
            UnitDef("kb", "Kilobyte (KB)", "કિલોબાઇટ (KB)", 1.0),
            UnitDef("mb", "Megabyte (MB)", "મેગાબાઇટ (MB)", 1024.0),
            UnitDef("gb", "Gigabyte (GB)", "ગીગાબાઇટ (GB)", 1024.0 * 1024.0),
            UnitDef("tb", "Terabyte (TB)", "ટેરાબાઇટ (TB)", 1024.0 * 1024.0 * 1024.0),
        )
        UnitCategory.SPEED -> listOf(
            UnitDef("kmh", "km/h", "કિમી/કલાક", 1.0 / 3.6),
            UnitDef("ms", "m/s", "મીટર/સેકન્ડ", 1.0),
            UnitDef("mph", "mph", "માઇલ/કલાક", 0.44704),
        )
    }

    fun convert(category: UnitCategory, value: Double, fromCode: String, toCode: String): Double {
        if (!value.isFinite()) return 0.0
        if (fromCode == toCode) return value
        if (category == UnitCategory.TEMP) {
            val celsius = when (fromCode) {
                "f" -> (value - 32.0) * 5.0 / 9.0
                "k" -> value - 273.15
                else -> value
            }
            return when (toCode) {
                "f" -> celsius * 9.0 / 5.0 + 32.0
                "k" -> celsius + 273.15
                else -> celsius
            }
        }
        val list = unitsFor(category)
        val from = list.firstOrNull { it.code == fromCode } ?: return value
        val to = list.firstOrNull { it.code == toCode } ?: return value
        return (value * from.toBaseFactor) / to.toBaseFactor
    }
}
