package com.example.ui.screens

import com.example.model.DeviceContact
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

sealed interface DrawerInstantResult {
    val expressionLabel: String
    val formattedAnswer: String
    val copyText: String
    val categoryLabel: String

    data class MathResult(
        override val expressionLabel: String,
        override val formattedAnswer: String,
        override val copyText: String,
        override val categoryLabel: String = "Calculation",
    ) : DrawerInstantResult

    data class UnitConversionResult(
        override val expressionLabel: String,
        override val formattedAnswer: String,
        override val copyText: String,
        override val categoryLabel: String,
    ) : DrawerInstantResult
}

internal fun evaluateDrawerQuery(rawQuery: String): DrawerInstantResult? {
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) return null
    return parseUnitConversion(trimmed) ?: evaluateMathExpression(trimmed)
}

internal fun matchDrawerContacts(
    query: String,
    contacts: List<DeviceContact>,
    maxResults: Int = 3,
): List<DeviceContact> {
    val trimmed = query.trim()
    if (trimmed.length < 2 || contacts.isEmpty()) return emptyList()
    val lower = trimmed.lowercase(Locale.getDefault())
    val queryDigits = trimmed.filter { it.isDigit() }

    return contacts.mapNotNull { contact ->
        val primaryNumber = contact.phoneNumbers.firstOrNull { it.isNotBlank() } ?: return@mapNotNull null
        val nameLower = contact.displayName.trim().lowercase(Locale.getDefault())
        if (nameLower.isEmpty()) return@mapNotNull null

        val tier = when {
            nameLower == lower -> 0
            nameLower.startsWith(lower) -> 1
            nameLower.split(Regex("\\s+")).any { part -> part.startsWith(lower) } -> 2
            nameLower.contains(lower) -> 3
            queryDigits.length >= 3 && (
                contact.normalizedNumbers.any { it.contains(queryDigits) } ||
                    primaryNumber.filter { it.isDigit() }.contains(queryDigits)
                ) -> 4
            else -> return@mapNotNull null
        }
        Triple(tier, contact, nameLower)
    }
        .sortedWith(
            compareBy<Triple<Int, DeviceContact, String>>(
                { it.first },
                { if (it.second.isStarred) 0 else 1 },
                { it.third },
            ),
        )
        .take(maxResults)
        .map { it.second }
}

private enum class UnitCategory(val label: String) {
    TEMPERATURE("Temperature"),
    LENGTH("Length"),
    WEIGHT("Weight"),
    VOLUME("Volume"),
    SPEED("Speed"),
    TIME("Time"),
    DATA("Data"),
}

private data class UnitSpec(
    val category: UnitCategory,
    val displaySymbol: String,
    val toBase: (Double) -> Double,
    val fromBase: (Double) -> Double,
)

private fun linearUnit(category: UnitCategory, symbol: String, factorToBase: Double): UnitSpec =
    UnitSpec(
        category = category,
        displaySymbol = symbol,
        toBase = { it * factorToBase },
        fromBase = { it / factorToBase },
    )

private val UNIT_SPECS: Map<String, UnitSpec> = buildMap {
    fun register(spec: UnitSpec, vararg aliases: String) {
        aliases.forEach { alias -> put(alias.lowercase(Locale.US), spec) }
    }

    // Temperature (base = Kelvin)
    register(
        UnitSpec(UnitCategory.TEMPERATURE, "°C", { it + 273.15 }, { it - 273.15 }),
        "c", "°c", "degc", "celsius", "centigrade",
    )
    register(
        UnitSpec(UnitCategory.TEMPERATURE, "°F", { (it - 32.0) * 5.0 / 9.0 + 273.15 }, { (it - 273.15) * 9.0 / 5.0 + 32.0 }),
        "f", "°f", "degf", "fahrenheit",
    )
    register(
        UnitSpec(UnitCategory.TEMPERATURE, "K", { it }, { it }),
        "k", "kelvin",
    )

    // Length (base = meters)
    register(linearUnit(UnitCategory.LENGTH, "mm", 0.001), "mm", "millimeter", "millimeters", "millimetre", "millimetres")
    register(linearUnit(UnitCategory.LENGTH, "cm", 0.01), "cm", "centimeter", "centimeters", "centimetre", "centimetres")
    register(linearUnit(UnitCategory.LENGTH, "m", 1.0), "m", "meter", "meters", "metre", "metres")
    register(linearUnit(UnitCategory.LENGTH, "km", 1000.0), "km", "kilometer", "kilometers", "kilometre", "kilometres", "kms")
    register(linearUnit(UnitCategory.LENGTH, "in", 0.0254), "in", "inch", "inches")
    register(linearUnit(UnitCategory.LENGTH, "ft", 0.3048), "ft", "foot", "feet")
    register(linearUnit(UnitCategory.LENGTH, "yd", 0.9144), "yd", "yds", "yard", "yards")
    register(linearUnit(UnitCategory.LENGTH, "mi", 1609.344), "mi", "mile", "miles")

    // Weight (base = grams)
    register(linearUnit(UnitCategory.WEIGHT, "mg", 0.001), "mg", "milligram", "milligrams")
    register(linearUnit(UnitCategory.WEIGHT, "g", 1.0), "g", "gram", "grams")
    register(linearUnit(UnitCategory.WEIGHT, "kg", 1000.0), "kg", "kgs", "kilogram", "kilograms", "kilo", "kilos")
    register(linearUnit(UnitCategory.WEIGHT, "oz", 28.349523125), "oz", "ounce", "ounces")
    register(linearUnit(UnitCategory.WEIGHT, "lbs", 453.59237), "lb", "lbs", "pound", "pounds")

    // Volume (base = milliliters)
    register(linearUnit(UnitCategory.VOLUME, "ml", 1.0), "ml", "milliliter", "milliliters", "millilitre", "millilitres")
    register(linearUnit(UnitCategory.VOLUME, "L", 1000.0), "l", "liter", "liters", "litre", "litres")
    register(linearUnit(UnitCategory.VOLUME, "tsp", 4.92892159375), "tsp", "teaspoon", "teaspoons")
    register(linearUnit(UnitCategory.VOLUME, "tbsp", 14.78676478125), "tbsp", "tablespoon", "tablespoons")
    register(linearUnit(UnitCategory.VOLUME, "fl oz", 29.5735295625), "fl oz", "floz", "fluid ounce", "fluid ounces")
    register(linearUnit(UnitCategory.VOLUME, "cups", 236.5882365), "cup", "cups")
    register(linearUnit(UnitCategory.VOLUME, "pt", 473.176473), "pt", "pint", "pints")
    register(linearUnit(UnitCategory.VOLUME, "qt", 946.352946), "qt", "quart", "quarts")
    register(linearUnit(UnitCategory.VOLUME, "gal", 3785.411784), "gal", "gallon", "gallons")

    // Speed (base = m/s)
    register(linearUnit(UnitCategory.SPEED, "m/s", 1.0), "m/s", "mps")
    register(linearUnit(UnitCategory.SPEED, "km/h", 1.0 / 3.6), "km/h", "kmh", "kph")
    register(linearUnit(UnitCategory.SPEED, "mph", 0.44704), "mph")
    register(linearUnit(UnitCategory.SPEED, "knots", 0.5144444444), "knot", "knots", "kt", "kts")

    // Time (base = seconds)
    register(linearUnit(UnitCategory.TIME, "ms", 0.001), "ms", "millisecond", "milliseconds")
    register(linearUnit(UnitCategory.TIME, "s", 1.0), "s", "sec", "secs", "second", "seconds")
    register(linearUnit(UnitCategory.TIME, "min", 60.0), "min", "mins", "minute", "minutes")
    register(linearUnit(UnitCategory.TIME, "hr", 3600.0), "h", "hr", "hrs", "hour", "hours")
    register(linearUnit(UnitCategory.TIME, "days", 86400.0), "d", "day", "days")

    // Data (base = bytes, SI decimal matching Android storage)
    register(linearUnit(UnitCategory.DATA, "B", 1.0), "b", "byte", "bytes")
    register(linearUnit(UnitCategory.DATA, "KB", 1_000.0), "kb", "kilobyte", "kilobytes")
    register(linearUnit(UnitCategory.DATA, "MB", 1_000_000.0), "mb", "megabyte", "megabytes")
    register(linearUnit(UnitCategory.DATA, "GB", 1_000_000_000.0), "gb", "gigabyte", "gigabytes")
    register(linearUnit(UnitCategory.DATA, "TB", 1_000_000_000_000.0), "tb", "terabyte", "terabytes")
    register(linearUnit(UnitCategory.DATA, "KiB", 1024.0), "kib")
    register(linearUnit(UnitCategory.DATA, "MiB", 1024.0 * 1024.0), "mib")
    register(linearUnit(UnitCategory.DATA, "GiB", 1024.0 * 1024.0 * 1024.0), "gib")
    register(linearUnit(UnitCategory.DATA, "TiB", 1024.0 * 1024.0 * 1024.0 * 1024.0), "tib")
}

private val UNIT_CONVERSION_REGEX = Regex(
    """^([+-]?(?:\d+(?:\.\d+)?|\.\d+))\s*([a-zA-Z°/]+(?:\s+[a-zA-Z]+)?)\s*(?:to|in|into|as|->|=)\s*([a-zA-Z°/]+(?:\s+[a-zA-Z]+)?)$""",
    RegexOption.IGNORE_CASE,
)

private val GROUPING_COMMA_REGEX = Regex("""(?<=\d),(?=\d{3}\b)""")

private fun parseUnitConversion(input: String): DrawerInstantResult.UnitConversionResult? {
    val cleaned = input.replace(GROUPING_COMMA_REGEX, "").trim()
    val match = UNIT_CONVERSION_REGEX.matchEntire(cleaned) ?: return null
    val rawValue = match.groupValues[1].toDoubleOrNull() ?: return null
    if (!rawValue.isFinite()) return null

    val fromAlias = match.groupValues[2].trim().replace(Regex("\\s+"), " ").lowercase(Locale.US)
    val toAlias = match.groupValues[3].trim().replace(Regex("\\s+"), " ").lowercase(Locale.US)

    val fromSpec = UNIT_SPECS[fromAlias] ?: return null
    val toSpec = UNIT_SPECS[toAlias] ?: return null
    if (fromSpec.category != toSpec.category) return null

    val converted = toSpec.fromBase(fromSpec.toBase(rawValue))
    if (!converted.isFinite()) return null

    val (_, sourceFormatted) = formatNumber(rawValue, maxFractionDigits = 4)
    val (displayFormatted, _) = formatNumber(converted, maxFractionDigits = 4)
    val answerText = "$displayFormatted ${toSpec.displaySymbol}"

    return DrawerInstantResult.UnitConversionResult(
        expressionLabel = "$sourceFormatted ${fromSpec.displaySymbol}",
        formattedAnswer = answerText,
        copyText = answerText,
        categoryLabel = fromSpec.category.label,
    )
}

private sealed interface MathToken {
    data class Num(val value: Double) : MathToken
    data class Op(val symbol: Char) : MathToken
    data object Percent : MathToken
    data object Of : MathToken
    data object Sqrt : MathToken
    data object LParen : MathToken
    data object RParen : MathToken
}

private fun evaluateMathExpression(input: String): DrawerInstantResult.MathResult? {
    var normalized = input
        .replace(GROUPING_COMMA_REGEX, "")
        .replace('×', '*')
        .replace('÷', '/')
        .replace('−', '-')
        .replace("percent", "%", ignoreCase = true)
        .trim()
    if (normalized.endsWith("=")) {
        normalized = normalized.dropLast(1).trim()
    }
    if (normalized.isEmpty()) return null

    val tokens = tokenizeMath(normalized) ?: return null
    if (tokens.isEmpty()) return null

    val parser = MathParser(tokens)
    val result = parser.parse() ?: return null
    if (!parser.isAtEnd || parser.operationCount == 0 || !result.isFinite()) return null

    val (displayFormatted, rawFormatted) = formatNumber(result, maxFractionDigits = 6)
    return DrawerInstantResult.MathResult(
        expressionLabel = input.trim().removeSuffix("=").trim(),
        formattedAnswer = displayFormatted,
        copyText = rawFormatted,
    )
}

private fun tokenizeMath(expr: String): List<MathToken>? {
    val tokens = mutableListOf<MathToken>()
    var i = 0
    val n = expr.length
    while (i < n) {
        val ch = expr[i]
        when {
            ch.isWhitespace() -> i++
            ch.isDigit() || ch == '.' -> {
                val start = i
                var seenDot = false
                while (i < n && (expr[i].isDigit() || expr[i] == '.')) {
                    if (expr[i] == '.') {
                        if (seenDot) return null
                        seenDot = true
                    }
                    i++
                }
                val numStr = expr.substring(start, i)
                val value = numStr.toDoubleOrNull() ?: return null
                tokens.add(MathToken.Num(value))
            }
            ch == '+' || ch == '-' || ch == '*' || ch == '/' || ch == '^' -> {
                tokens.add(MathToken.Op(ch))
                i++
            }
            ch == '%' -> {
                tokens.add(MathToken.Percent)
                i++
            }
            ch == '(' -> {
                // Implicit multiplication like 2(3+4) or (2)(3)
                val prev = tokens.lastOrNull()
                if (prev is MathToken.Num || prev is MathToken.RParen || prev is MathToken.Percent) {
                    tokens.add(MathToken.Op('*'))
                }
                tokens.add(MathToken.LParen)
                i++
            }
            ch == ')' -> {
                tokens.add(MathToken.RParen)
                i++
            }
            ch.isLetter() -> {
                val start = i
                while (i < n && expr[i].isLetter()) i++
                val word = expr.substring(start, i).lowercase(Locale.US)
                when (word) {
                    "of" -> tokens.add(MathToken.Of)
                    "sqrt" -> tokens.add(MathToken.Sqrt)
                    "x" -> {
                        val prev = tokens.lastOrNull()
                        if (prev is MathToken.Num || prev is MathToken.RParen || prev is MathToken.Percent) {
                            tokens.add(MathToken.Op('*'))
                        } else {
                            return null
                        }
                    }
                    else -> return null
                }
            }
            else -> return null
        }
    }
    return tokens
}

private class MathParser(
    private val tokens: List<MathToken>,
) {
    private var pos = 0
    var operationCount = 0
        private set

    val isAtEnd: Boolean
        get() = pos >= tokens.size

    fun parse(): Double? = parseAddSub()

    private fun peek(offset: Int = 0): MathToken? = tokens.getOrNull(pos + offset)

    private fun parseAddSub(): Double? {
        var left = parseMulDiv() ?: return null
        while (true) {
            val op = peek() as? MathToken.Op ?: break
            if (op.symbol != '+' && op.symbol != '-') break
            pos++

            // Handle "100 + 15%" / "100 - 15%" as percentage of left operand
            val isTrailingPercentTerm = peek() is MathToken.Num &&
                peek(1) is MathToken.Percent &&
                peek(2) !is MathToken.Of &&
                (peek(2) == null || peek(2) is MathToken.RParen || (peek(2) as? MathToken.Op)?.symbol in setOf('+', '-'))

            if (isTrailingPercentTerm) {
                val pct = (peek() as MathToken.Num).value / 100.0
                pos += 2 // consume Num and Percent
                operationCount++
                left = if (op.symbol == '+') left * (1.0 + pct) else left * (1.0 - pct)
            } else {
                val right = parseMulDiv() ?: return null
                operationCount++
                left = if (op.symbol == '+') left + right else left - right
            }
        }
        return left
    }

    private fun parseMulDiv(): Double? {
        var left = parsePower() ?: return null
        while (true) {
            val next = peek()
            if (next is MathToken.Op && (next.symbol == '*' || next.symbol == '/')) {
                pos++
                val right = parsePower() ?: return null
                operationCount++
                left = if (next.symbol == '*') {
                    left * right
                } else {
                    if (abs(right) < 1e-12) return null
                    left / right
                }
            } else if (next is MathToken.Percent && isModuloOperatorNext()) {
                pos++
                val right = parsePower() ?: return null
                operationCount++
                if (abs(right) < 1e-12) return null
                left %= right
            } else {
                break
            }
        }
        return left
    }

    private fun isModuloOperatorNext(): Boolean {
        val after = peek(1) ?: return false
        return after is MathToken.Num || after is MathToken.LParen || after is MathToken.Sqrt
    }

    private fun parsePower(): Double? {
        val base = parseUnary() ?: return null
        val op = peek() as? MathToken.Op
        if (op != null && op.symbol == '^') {
            pos++
            val exponent = parsePower() ?: return null
            operationCount++
            return base.pow(exponent)
        }
        return base
    }

    private fun parseUnary(): Double? {
        val op = peek() as? MathToken.Op
        if (op != null && (op.symbol == '+' || op.symbol == '-')) {
            pos++
            val inner = parseUnary() ?: return null
            return if (op.symbol == '-') -inner else inner
        }
        return parsePostfix()
    }

    private fun parsePostfix(): Double? {
        var value = parsePrimary() ?: return null
        while (peek() is MathToken.Percent && !isModuloOperatorNext()) {
            pos++
            operationCount++
            value /= 100.0
            if (peek() is MathToken.Of) {
                pos++
                val target = parseMulDiv() ?: return null
                operationCount++
                value *= target
            }
        }
        return value
    }

    private fun parsePrimary(): Double? {
        return when (val token = peek()) {
            is MathToken.Num -> {
                pos++
                token.value
            }
            is MathToken.Sqrt -> {
                pos++
                if (peek() !is MathToken.LParen) return null
                pos++
                val inner = parseAddSub() ?: return null
                if (peek() !is MathToken.RParen) return null
                pos++
                if (inner < 0.0) return null
                operationCount++
                sqrt(inner)
            }
            is MathToken.LParen -> {
                pos++
                val inner = parseAddSub() ?: return null
                if (peek() !is MathToken.RParen) return null
                pos++
                inner
            }
            else -> null
        }
    }
}

private fun formatNumber(value: Double, maxFractionDigits: Int): Pair<String, String> {
    val clean = if (abs(value) < 1e-10) 0.0 else value
    val rounded = BigDecimal.valueOf(clean)
        .setScale(maxFractionDigits, RoundingMode.HALF_UP)
        .stripTrailingZeros()
    val effective = if (rounded.compareTo(BigDecimal.ZERO) == 0) BigDecimal.ZERO else rounded

    val symbols = DecimalFormatSymbols(Locale.US)
    val patternFrac = "#".repeat(maxFractionDigits.coerceAtLeast(1))
    val displayFmt = DecimalFormat("#,##0.$patternFrac", symbols)
    val rawFmt = DecimalFormat("0.$patternFrac", symbols)

    return displayFmt.format(effective) to rawFmt.format(effective)
}
