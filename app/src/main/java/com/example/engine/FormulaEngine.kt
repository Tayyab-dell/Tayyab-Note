package com.example.engine

import com.example.data.CellCoord
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.pow

/**
 * Pure Kotlin Excel-like formula evaluator.
 * Supports +, -, *, /, ^, comparisons, cell refs (A1, $B$2), ranges (A1:B5),
 * and functions: SUM, AVERAGE/AVG, MIN, MAX, COUNT, COUNTA, PRODUCT, IF, ROUND, ABS.
 */
object FormulaEngine {

    data class FormulaInfo(
        val name: String,
        val syntax: String,
        val description: String,
        val example: String,
    )

    val supportedFormulas = listOf(
        FormulaInfo("SUM", "=SUM(A1:A10)", "Add all numbers in a range or list", "=SUM(B2:B6)"),
        FormulaInfo("AVERAGE", "=AVERAGE(A1:A10)", "Calculate the mean value", "=AVERAGE(C2:C6)"),
        FormulaInfo("MIN", "=MIN(A1:A10)", "Find the smallest number", "=MIN(B2:B10)"),
        FormulaInfo("MAX", "=MAX(A1:A10)", "Find the largest number", "=MAX(B2:B10)"),
        FormulaInfo("COUNT", "=COUNT(A1:A10)", "Count cells with numbers", "=COUNT(D2:D8)"),
        FormulaInfo("COUNTA", "=COUNTA(A1:A10)", "Count all non-empty cells", "=COUNTA(A2:A10)"),
        FormulaInfo("PRODUCT", "=PRODUCT(A1:A5)", "Multiply numbers together", "=PRODUCT(B2:C2)"),
        FormulaInfo("IF", "=IF(cond, yes, no)", "Return one value if true, else another", "=IF(D2>=0,\"OK\",\"Over\")"),
        FormulaInfo("ROUND", "=ROUND(num, digits)", "Round to decimal places", "=ROUND(D6*0.05,2)"),
        FormulaInfo("ABS", "=ABS(num)", "Positive absolute value", "=ABS(D2)"),
    )

    sealed class EvalValue {
        data class NumberVal(val value: Double) : EvalValue()
        data class TextVal(val value: String) : EvalValue()
        data class BoolVal(val value: Boolean) : EvalValue()
        data object Empty : EvalValue()
        data class ErrorVal(val code: String) : EvalValue()

        fun asDoubleOrNull(): Double? = when (this) {
            is NumberVal -> value
            is BoolVal -> if (value) 1.0 else 0.0
            is TextVal -> value.trim().replace(",", "").toDoubleOrNull()
            Empty -> 0.0
            is ErrorVal -> null
        }

        fun toDisplayString(): String = when (this) {
            is NumberVal -> formatNumber(value)
            is TextVal -> value
            is BoolVal -> if (value) "TRUE" else "FALSE"
            Empty -> ""
            is ErrorVal -> code
        }
    }

    fun formatNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "#NUM!"
        if (value == 0.0) return "0"
        val bd = BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (bd.scale() <= 0) {
            bd.toBigInteger().toString()
        } else {
            bd.toPlainString()
        }
    }

    fun isFormula(raw: String): Boolean = raw.trimStart().startsWith("=")

    fun evaluateAll(rawCells: Map<CellCoord, String>): Map<CellCoord, EvalValue> {
        val memo = mutableMapOf<CellCoord, EvalValue>()
        val visiting = mutableSetOf<CellCoord>()

        fun evalCell(coord: CellCoord): EvalValue {
            memo[coord]?.let { return it }
            val raw = rawCells[coord] ?: return EvalValue.Empty
            if (raw.isEmpty()) return EvalValue.Empty
            if (!isFormula(raw)) {
                val trimmed = raw.trim()
                val num = parsePlainNumber(trimmed)
                val v = if (num != null) EvalValue.NumberVal(num) else EvalValue.TextVal(raw)
                memo[coord] = v
                return v
            }
            if (!visiting.add(coord)) {
                return EvalValue.ErrorVal("#CYCLE!")
            }
            val result = try {
                val expr = raw.trimStart().substring(1).trim()
                if (expr.isEmpty()) EvalValue.Empty
                else Parser(expr, ::evalCell).parse()
            } catch (e: FormulaException) {
                EvalValue.ErrorVal(e.code)
            } catch (_: Exception) {
                EvalValue.ErrorVal("#ERROR!")
            } finally {
                visiting.remove(coord)
            }
            memo[coord] = result
            return result
        }

        for (coord in rawCells.keys) {
            evalCell(coord)
        }
        return memo
    }

    fun parsePlainNumber(text: String): Double? {
        if (text.isEmpty()) return null
        val cleaned = text.replace(",", "")
        if (cleaned.startsWith("0") && cleaned.length > 1 && cleaned[1].isDigit()) {
            // Preserve phone numbers / IDs with leading zeros as text
            return null
        }
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun numericValueOrNull(raw: String, evaluated: EvalValue?): Double? {
        if (evaluated is EvalValue.NumberVal) return evaluated.value
        return parsePlainNumber(raw.trim())
    }

    private class FormulaException(val code: String) : RuntimeException(code)

    private class Parser(
        private val input: String,
        private val cellLookup: (CellCoord) -> EvalValue,
    ) {
        private var pos = 0

        fun parse(): EvalValue {
            val result = parseComparison()
            skipSpaces()
            if (pos < input.length) {
                throw FormulaException("#ERROR!")
            }
            return result
        }

        private fun skipSpaces() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        private fun parseComparison(): EvalValue {
            var left = parseAddSub()
            skipSpaces()
            while (pos < input.length) {
                val op = when {
                    input.startsWith("<=", pos) -> "<="
                    input.startsWith(">=", pos) -> ">="
                    input.startsWith("<>", pos) -> "<>"
                    input.startsWith("!=", pos) -> "!="
                    input[pos] == '=' -> "="
                    input[pos] == '<' -> "<"
                    input[pos] == '>' -> ">"
                    else -> break
                }
                pos += op.length
                val right = parseAddSub()
                left = compareValues(left, right, op)
                skipSpaces()
            }
            return left
        }

        private fun compareValues(left: EvalValue, right: EvalValue, op: String): EvalValue {
            if (left is EvalValue.ErrorVal) return left
            if (right is EvalValue.ErrorVal) return right
            val ln = left.asDoubleOrNull()
            val rn = right.asDoubleOrNull()
            val cmp = if (ln != null && rn != null && left !is EvalValue.TextVal && right !is EvalValue.TextVal) {
                ln.compareTo(rn)
            } else {
                left.toDisplayString().compareTo(right.toDisplayString(), ignoreCase = true)
            }
            val b = when (op) {
                "=" -> cmp == 0
                "<>", "!=" -> cmp != 0
                "<" -> cmp < 0
                "<=" -> cmp <= 0
                ">" -> cmp > 0
                ">=" -> cmp >= 0
                else -> throw FormulaException("#ERROR!")
            }
            return EvalValue.BoolVal(b)
        }

        private fun parseAddSub(): EvalValue {
            var left = parseMulDiv()
            skipSpaces()
            while (pos < input.length && (input[pos] == '+' || input[pos] == '-')) {
                val op = input[pos++]
                val right = parseMulDiv()
                left = numericBinaryOp(left, right) { a, b -> if (op == '+') a + b else a - b }
                skipSpaces()
            }
            return left
        }

        private fun parseMulDiv(): EvalValue {
            var left = parsePower()
            skipSpaces()
            while (pos < input.length && (input[pos] == '*' || input[pos] == '/')) {
                val op = input[pos++]
                val right = parsePower()
                left = numericBinaryOp(left, right) { a, b ->
                    if (op == '*') a * b
                    else {
                        if (b == 0.0) throw FormulaException("#DIV/0!")
                        a / b
                    }
                }
                skipSpaces()
            }
            return left
        }

        private fun parsePower(): EvalValue {
            var base = parseUnary()
            skipSpaces()
            if (pos < input.length && input[pos] == '^') {
                pos++
                val exp = parsePower()
                base = numericBinaryOp(base, exp) { a, b -> a.pow(b) }
            }
            return base
        }

        private fun parseUnary(): EvalValue {
            skipSpaces()
            if (pos < input.length && input[pos] == '+') {
                pos++
                return parseUnary()
            }
            if (pos < input.length && input[pos] == '-') {
                pos++
                val v = parseUnary()
                if (v is EvalValue.ErrorVal) return v
                val d = v.asDoubleOrNull() ?: throw FormulaException("#VALUE!")
                return EvalValue.NumberVal(-d)
            }
            return parsePrimary()
        }

        private fun parsePrimary(): EvalValue {
            skipSpaces()
            if (pos >= input.length) throw FormulaException("#ERROR!")

            val ch = input[pos]
            // Parenthesized expression
            if (ch == '(') {
                pos++
                val inner = parseComparison()
                skipSpaces()
                if (pos >= input.length || input[pos] != ')') throw FormulaException("#ERROR!")
                pos++
                return inner
            }

            // String literal
            if (ch == '"') {
                return parseStringLiteral()
            }

            // Numeric literal
            if (ch.isDigit() || ch == '.') {
                return parseNumberLiteral()
            }

            // Identifier: function name, boolean, or cell reference
            if (ch.isLetter() || ch == '$') {
                val start = pos
                while (pos < input.length && (input[pos].isLetterOrDigit() || input[pos] == '$' || input[pos] == '_')) {
                    pos++
                }
                val ident = input.substring(start, pos)
                skipSpaces()

                // Function call
                if (pos < input.length && input[pos] == '(') {
                    pos++
                    return parseFunctionCall(ident.uppercase())
                }

                // Boolean literal
                if (ident.equals("TRUE", ignoreCase = true)) return EvalValue.BoolVal(true)
                if (ident.equals("FALSE", ignoreCase = true)) return EvalValue.BoolVal(false)

                // Cell reference
                val coord = CellCoord.parseAddress(ident) ?: throw FormulaException("#NAME?")
                return cellLookup(coord)
            }

            throw FormulaException("#ERROR!")
        }

        private fun parseStringLiteral(): EvalValue {
            pos++ // skip opening "
            val sb = StringBuilder()
            while (pos < input.length) {
                val c = input[pos++]
                if (c == '"') {
                    if (pos < input.length && input[pos] == '"') {
                        sb.append('"')
                        pos++
                    } else {
                        return EvalValue.TextVal(sb.toString())
                    }
                } else {
                    sb.append(c)
                }
            }
            throw FormulaException("#ERROR!")
        }

        private fun parseNumberLiteral(): EvalValue {
            val start = pos
            var hasDot = false
            while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
                if (input[pos] == '.') {
                    if (hasDot) throw FormulaException("#ERROR!")
                    hasDot = true
                }
                pos++
            }
            var raw = input.substring(start, pos)
            val d = raw.toDoubleOrNull() ?: throw FormulaException("#ERROR!")
            skipSpaces()
            // Support % suffix like 10%
            if (pos < input.length && input[pos] == '%') {
                pos++
                return EvalValue.NumberVal(d / 100.0)
            }
            return EvalValue.NumberVal(d)
        }

        private fun parseFunctionCall(name: String): EvalValue {
            val args = mutableListOf<List<EvalValue>>()
            skipSpaces()
            if (pos < input.length && input[pos] == ')') {
                pos++
            } else {
                while (true) {
                    skipSpaces()
                    val argValues = if (name == "IF") {
                        try {
                            parseFunctionArg()
                        } catch (e: FormulaException) {
                            listOf(EvalValue.ErrorVal(e.code))
                        }
                    } else {
                        parseFunctionArg()
                    }
                    args.add(argValues)
                    skipSpaces()
                    if (pos < input.length && input[pos] == ',') {
                        pos++
                        continue
                    }
                    if (pos < input.length && input[pos] == ')') {
                        pos++
                        break
                    }
                    throw FormulaException("#ERROR!")
                }
            }

            val flat = args.flatten()
            flat.firstOrNull { it is EvalValue.ErrorVal }?.let { err ->
                if (name != "IF") return err
            }

            return when (name) {
                "SUM" -> {
                    val nums = collectNumbers(flat)
                    EvalValue.NumberVal(nums.sum())
                }
                "AVERAGE", "AVG" -> {
                    val nums = collectNumbers(flat)
                    if (nums.isEmpty()) throw FormulaException("#DIV/0!")
                    EvalValue.NumberVal(nums.average())
                }
                "MIN" -> {
                    val nums = collectNumbers(flat)
                    EvalValue.NumberVal(nums.minOrNull() ?: 0.0)
                }
                "MAX" -> {
                    val nums = collectNumbers(flat)
                    EvalValue.NumberVal(nums.maxOrNull() ?: 0.0)
                }
                "COUNT" -> {
                    EvalValue.NumberVal(collectNumbers(flat).size.toDouble())
                }
                "COUNTA" -> {
                    val count = flat.count { v ->
                        when (v) {
                            EvalValue.Empty -> false
                            is EvalValue.TextVal -> v.value.isNotEmpty()
                            else -> true
                        }
                    }
                    EvalValue.NumberVal(count.toDouble())
                }
                "PRODUCT" -> {
                    val nums = collectNumbers(flat)
                    if (nums.isEmpty()) EvalValue.NumberVal(0.0)
                    else EvalValue.NumberVal(nums.fold(1.0) { acc, v -> acc * v })
                }
                "ABS" -> {
                    val first = flat.firstOrNull() ?: throw FormulaException("#ERROR!")
                    val d = first.asDoubleOrNull() ?: throw FormulaException("#VALUE!")
                    EvalValue.NumberVal(abs(d))
                }
                "ROUND" -> {
                    if (args.isEmpty()) throw FormulaException("#ERROR!")
                    val numVal = args[0].firstOrNull()?.asDoubleOrNull() ?: throw FormulaException("#VALUE!")
                    val digits = if (args.size >= 2) {
                        args[1].firstOrNull()?.asDoubleOrNull()?.toInt() ?: 0
                    } else 0
                    val bd = BigDecimal.valueOf(numVal).setScale(digits.coerceIn(0, 8), RoundingMode.HALF_UP)
                    EvalValue.NumberVal(bd.toDouble())
                }
                "IF" -> {
                    if (args.size < 2) throw FormulaException("#ERROR!")
                    val condVal = args[0].firstOrNull() ?: EvalValue.Empty
                    if (condVal is EvalValue.ErrorVal) return condVal
                    val isTrue = when (condVal) {
                        is EvalValue.BoolVal -> condVal.value
                        is EvalValue.NumberVal -> condVal.value != 0.0
                        is EvalValue.TextVal -> condVal.value.equals("TRUE", ignoreCase = true)
                        EvalValue.Empty -> false
                        is EvalValue.ErrorVal -> false
                    }
                    if (isTrue) args[1].firstOrNull() ?: EvalValue.Empty
                    else if (args.size >= 3) args[2].firstOrNull() ?: EvalValue.Empty
                    else EvalValue.BoolVal(false)
                }
                else -> throw FormulaException("#NAME?")
            }
        }

        private fun parseFunctionArg(): List<EvalValue> {
            skipSpaces()
            // Check for range reference A1:B5
            val savedPos = pos
            val rangeMatch = Regex("^(\\$?[A-Za-z]+\\$?[1-9][0-9]*)\\s*:\\s*(\\$?[A-Za-z]+\\$?[1-9][0-9]*)")
                .find(input.substring(pos))
            if (rangeMatch != null) {
                val startCoord = CellCoord.parseAddress(rangeMatch.groupValues[1])
                val endCoord = CellCoord.parseAddress(rangeMatch.groupValues[2])
                if (startCoord != null && endCoord != null) {
                    pos = savedPos + rangeMatch.value.length
                    val rMin = minOf(startCoord.row, endCoord.row)
                    val rMax = maxOf(startCoord.row, endCoord.row)
                    val cMin = minOf(startCoord.col, endCoord.col)
                    val cMax = maxOf(startCoord.col, endCoord.col)
                    val total = (rMax - rMin + 1) * (cMax - cMin + 1)
                    if (total > 5000) throw FormulaException("#REF!")
                    val values = mutableListOf<EvalValue>()
                    for (r in rMin..rMax) {
                        for (c in cMin..cMax) {
                            values.add(cellLookup(CellCoord(r, c)))
                        }
                    }
                    return values
                }
            }
            return listOf(parseComparison())
        }

        private fun collectNumbers(values: List<EvalValue>): List<Double> {
            return values.mapNotNull { v ->
                when (v) {
                    is EvalValue.NumberVal -> v.value
                    is EvalValue.TextVal -> v.value.trim().replace(",", "").toDoubleOrNull()
                    else -> null
                }
            }
        }

        private fun numericBinaryOp(
            left: EvalValue,
            right: EvalValue,
            op: (Double, Double) -> Double,
        ): EvalValue {
            if (left is EvalValue.ErrorVal) return left
            if (right is EvalValue.ErrorVal) return right
            val a = left.asDoubleOrNull() ?: throw FormulaException("#VALUE!")
            val b = right.asDoubleOrNull() ?: throw FormulaException("#VALUE!")
            val res = op(a, b)
            return if (res.isFinite()) EvalValue.NumberVal(res) else EvalValue.ErrorVal("#NUM!")
        }
    }
}
