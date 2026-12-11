package com.example.engine.sheets

import com.example.data.model.CellNumberFormat
import com.example.data.model.SheetCell
import com.example.data.model.SheetTab
import java.util.Locale
import kotlin.math.pow
import kotlin.math.round

object CellCoords {
    fun colIndexToName(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    fun colNameToIndex(name: String): Int {
        var result = 0
        for (ch in name.uppercase(Locale.US)) {
            if (ch !in 'A'..'Z') return -1
            result = result * 26 + (ch.code - 'A'.code + 1)
        }
        return result - 1
    }

    fun cellKey(col: Int, row: Int): String = "${colIndexToName(col)}${row + 1}"

    fun parseCellRef(ref: String): Pair<Int, Int>? {
        val clean = ref.trim().replace("$", "")
        var i = 0
        while (i < clean.length && clean[i].isLetter()) i++
        if (i == 0 || i >= clean.length) return null
        val colPart = clean.substring(0, i)
        val rowPart = clean.substring(i).toIntOrNull() ?: return null
        if (rowPart <= 0) return null
        val col = colNameToIndex(colPart)
        if (col < 0) return null
        return col to (rowPart - 1)
    }

    fun expandRange(rangeExpr: String): List<String> {
        val parts = rangeExpr.split(":")
        if (parts.size != 2) return emptyList()
        val start = parseCellRef(parts[0]) ?: return emptyList()
        val end = parseCellRef(parts[1]) ?: return emptyList()
        val c1 = minOf(start.first, end.first)
        val c2 = maxOf(start.first, end.first)
        val r1 = minOf(start.second, end.second)
        val r2 = maxOf(start.second, end.second)
        val keys = ArrayList<String>((c2 - c1 + 1) * (r2 - r1 + 1))
        for (r in r1..r2) {
            for (c in c1..c2) {
                keys.add(cellKey(c, r))
            }
        }
        return keys
    }
}

sealed class FormulaValue {
    data class NumberVal(val value: Double) : FormulaValue()
    data class TextVal(val value: String) : FormulaValue()
    data class BoolVal(val value: Boolean) : FormulaValue()
    data class ErrorVal(val code: String) : FormulaValue()
    data object EmptyVal : FormulaValue()

    fun asDoubleOrNull(): Double? = when (this) {
        is NumberVal -> value
        is BoolVal -> if (value) 1.0 else 0.0
        is TextVal -> value.trim().replace(",", ".").toDoubleOrNull()
        EmptyVal -> null
        is ErrorVal -> null
    }

    fun asBoolean(): Boolean = when (this) {
        is BoolVal -> value
        is NumberVal -> value != 0.0
        is TextVal -> value.equals("TRUE", ignoreCase = true) || value == "1"
        EmptyVal -> false
        is ErrorVal -> false
    }

    fun asPlainString(): String = when (this) {
        is NumberVal -> formatNumberPlain(value)
        is TextVal -> value
        is BoolVal -> if (value) "TRUE" else "FALSE"
        is ErrorVal -> code
        EmptyVal -> ""
    }

    companion object {
        fun formatNumberPlain(d: Double): String {
            if (d.isNaN() || d.isInfinite()) return "#NUM!"
            val rounded = round(d)
            return if (kotlin.math.abs(d - rounded) < 1e-10 && kotlin.math.abs(rounded) < 1e15) {
                rounded.toLong().toString()
            } else {
                String.format(Locale.US, "%.6f", d).trimEnd('0').trimEnd('.')
            }
        }
    }
}

class FormulaEngine(
    private val sheets: List<SheetTab>,
    private val currentSheetIndex: Int
) {
    private val cache = mutableMapOf<String, FormulaValue>()

    fun evaluateCellDisplay(sheetIndex: Int, key: String): String {
        val sheet = sheets.getOrNull(sheetIndex) ?: return ""
        val cell = sheet.cells[key] ?: return ""
        val value = evaluateCell(sheetIndex, key, emptySet())
        return formatForCell(value, cell.numberFormat)
    }

    fun evaluateCellNumeric(sheetIndex: Int, key: String): Double? {
        return evaluateCell(sheetIndex, key, emptySet()).asDoubleOrNull()
    }

    fun evaluateCell(sheetIndex: Int, key: String, visited: Set<String>): FormulaValue {
        val cacheKey = "$sheetIndex!$key"
        cache[cacheKey]?.let { return it }
        if (cacheKey in visited) return FormulaValue.ErrorVal("#CYCLE!")

        val sheet = sheets.getOrNull(sheetIndex) ?: return FormulaValue.ErrorVal("#REF!")
        val cell = sheet.cells[key] ?: return FormulaValue.EmptyVal
        val raw = cell.rawValue.trim()
        if (raw.isEmpty()) return FormulaValue.EmptyVal

        val result = if (raw.startsWith("=")) {
            val expr = raw.substring(1).trim()
            if (expr.isEmpty()) {
                FormulaValue.EmptyVal
            } else {
                evalExpression(expr, sheetIndex, visited + cacheKey)
            }
        } else {
            val num = raw.replace(",", ".").toDoubleOrNull()
            if (num != null) {
                FormulaValue.NumberVal(num)
            } else if (raw.equals("TRUE", true)) {
                FormulaValue.BoolVal(true)
            } else if (raw.equals("FALSE", true)) {
                FormulaValue.BoolVal(false)
            } else {
                FormulaValue.TextVal(cell.rawValue)
            }
        }
        cache[cacheKey] = result
        return result
    }

    fun formatForCell(value: FormulaValue, format: CellNumberFormat): String {
        if (value is FormulaValue.ErrorVal) return value.code
        if (value is FormulaValue.EmptyVal) return ""
        val num = (value as? FormulaValue.NumberVal)?.value ?: return value.asPlainString()
        return when (format) {
            CellNumberFormat.GENERAL -> FormulaValue.formatNumberPlain(num)
            CellNumberFormat.NUMBER_2 -> String.format(Locale.US, "%.2f", num)
            CellNumberFormat.CURRENCY_UAH -> String.format(Locale.US, "%.2f ₴", num)
            CellNumberFormat.PERCENT -> String.format(Locale.US, "%.1f%%", num * 100.0)
        }
    }

    private fun evalExpression(expr: String, sheetIndex: Int, visited: Set<String>): FormulaValue {
        return try {
            val tokens = tokenize(expr)
            val parser = Parser(tokens, sheetIndex, visited)
            val res = parser.parseComparison()
            if (!parser.isAtEnd()) FormulaValue.ErrorVal("#SYNTAX!") else res
        } catch (_: Exception) {
            FormulaValue.ErrorVal("#ERROR!")
        }
    }

    private sealed class Token {
        data class NumberTok(val value: Double) : Token()
        data class StringTok(val value: String) : Token()
        data class IdentTok(val value: String) : Token()
        data class OpTok(val op: String) : Token()
        data object LParen : Token()
        data object RParen : Token()
        data object Comma : Token()
        data object Colon : Token()
        data object Bang : Token()
    }

    private fun tokenize(input: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        while (i < input.length) {
            val c = input[i]
            when {
                c.isWhitespace() -> i++
                c == '(' -> { tokens.add(Token.LParen); i++ }
                c == ')' -> { tokens.add(Token.RParen); i++ }
                c == ',' || c == ';' -> { tokens.add(Token.Comma); i++ }
                c == ':' -> { tokens.add(Token.Colon); i++ }
                c == '!' -> {
                    if (i + 1 < input.length && input[i + 1] == '=') {
                        tokens.add(Token.OpTok("!=")); i += 2
                    } else {
                        tokens.add(Token.Bang); i++
                    }
                }
                c == '<' -> {
                    if (i + 1 < input.length && input[i + 1] == '=') {
                        tokens.add(Token.OpTok("<=")); i += 2
                    } else if (i + 1 < input.length && input[i + 1] == '>') {
                        tokens.add(Token.OpTok("<>")); i += 2
                    } else {
                        tokens.add(Token.OpTok("<")); i++
                    }
                }
                c == '>' -> {
                    if (i + 1 < input.length && input[i + 1] == '=') {
                        tokens.add(Token.OpTok(">=")); i += 2
                    } else {
                        tokens.add(Token.OpTok(">")); i++
                    }
                }
                c == '=' || c == '+' || c == '-' || c == '*' || c == '/' || c == '^' || c == '&' -> {
                    tokens.add(Token.OpTok(c.toString())); i++
                }
                c == '"' -> {
                    i++
                    val sb = StringBuilder()
                    while (i < input.length && input[i] != '"') {
                        sb.append(input[i]); i++
                    }
                    if (i < input.length) i++
                    tokens.add(Token.StringTok(sb.toString()))
                }
                c.isDigit() -> {
                    val start = i
                    var hasDot = false
                    while (i < input.length && (input[i].isDigit() || (!hasDot && input[i] == '.'))) {
                        if (input[i] == '.') hasDot = true
                        i++
                    }
                    tokens.add(Token.NumberTok(input.substring(start, i).toDouble()))
                }
                c == '\'' -> {
                    // Quoted sheet name e.g. 'Аркуш 2'
                    i++
                    val sb = StringBuilder()
                    while (i < input.length && input[i] != '\'') {
                        sb.append(input[i]); i++
                    }
                    if (i < input.length) i++
                    tokens.add(Token.IdentTok(sb.toString()))
                }
                c.isLetter() || c == '_' || c == '$' -> {
                    val start = i
                    while (i < input.length && (input[i].isLetterOrDigit() || input[i] == '_' || input[i] == '$' || input[i] == '.')) {
                        i++
                    }
                    tokens.add(Token.IdentTok(input.substring(start, i)))
                }
                else -> i++
            }
        }
        return tokens
    }

    private sealed class ArgItem {
        data class Single(val value: FormulaValue) : ArgItem()
        data class Range(val sheetIndex: Int, val keys: List<String>) : ArgItem()
    }

    private inner class Parser(
        private val tokens: List<Token>,
        private val sheetIndex: Int,
        private val visited: Set<String>
    ) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= tokens.size
        private fun peek(): Token? = tokens.getOrNull(pos)
        private fun peekNext(): Token? = tokens.getOrNull(pos + 1)
        private fun advance(): Token = tokens[pos++]

        fun parseComparison(): FormulaValue {
            var left = parseConcat()
            while (true) {
                val op = (peek() as? Token.OpTok)?.op
                if (op in setOf("=", "<>", "!=", "<", ">", "<=", ">=")) {
                    advance()
                    val right = parseConcat()
                    left = evalCompare(left, right, op!!)
                } else break
            }
            return left
        }

        private fun parseConcat(): FormulaValue {
            var left = parseAddSub()
            while ((peek() as? Token.OpTok)?.op == "&") {
                advance()
                val right = parseAddSub()
                if (left is FormulaValue.ErrorVal) return left
                if (right is FormulaValue.ErrorVal) return right
                left = FormulaValue.TextVal(left.asPlainString() + right.asPlainString())
            }
            return left
        }

        private fun parseAddSub(): FormulaValue {
            var left = parseMulDiv()
            while (true) {
                val op = (peek() as? Token.OpTok)?.op
                if (op == "+" || op == "-") {
                    advance()
                    val right = parseMulDiv()
                    left = evalNumericBinary(left, right, op)
                } else break
            }
            return left
        }

        private fun parseMulDiv(): FormulaValue {
            var left = parsePower()
            while (true) {
                val op = (peek() as? Token.OpTok)?.op
                if (op == "*" || op == "/") {
                    advance()
                    val right = parsePower()
                    left = evalNumericBinary(left, right, op)
                } else break
            }
            return left
        }

        private fun parsePower(): FormulaValue {
            var left = parseUnary()
            if ((peek() as? Token.OpTok)?.op == "^") {
                advance()
                val right = parsePower()
                left = evalNumericBinary(left, right, "^")
            }
            return left
        }

        private fun parseUnary(): FormulaValue {
            val op = (peek() as? Token.OpTok)?.op
            if (op == "-" || op == "+") {
                advance()
                val v = parseUnary()
                if (v is FormulaValue.ErrorVal) return v
                val d = v.asDoubleOrNull() ?: return FormulaValue.ErrorVal("#VALUE!")
                return FormulaValue.NumberVal(if (op == "-") -d else d)
            }
            return parsePrimary()
        }

        private fun parsePrimary(): FormulaValue {
            val tok = peek() ?: return FormulaValue.ErrorVal("#SYNTAX!")
            return when (tok) {
                is Token.NumberTok -> {
                    advance(); FormulaValue.NumberVal(tok.value)
                }
                is Token.StringTok -> {
                    advance(); FormulaValue.TextVal(tok.value)
                }
                Token.LParen -> {
                    advance()
                    val inner = parseComparison()
                    if (peek() == Token.RParen) advance()
                    inner
                }
                is Token.IdentTok -> {
                    // Check SheetName!Ref
                    if (peekNext() == Token.Bang) {
                        val targetSheetName = tok.value
                        advance() // sheet name
                        advance() // !
                        val targetIdx = sheets.indexOfFirst { it.name.equals(targetSheetName, ignoreCase = true) }
                        if (targetIdx < 0) return FormulaValue.ErrorVal("#REF!")
                        val cellTok = peek() as? Token.IdentTok ?: return FormulaValue.ErrorVal("#REF!")
                        advance()
                        val parsed = CellCoords.parseCellRef(cellTok.value) ?: return FormulaValue.ErrorVal("#NAME?")
                        val key = CellCoords.cellKey(parsed.first, parsed.second)
                        return evaluateCell(targetIdx, key, visited)
                    }
                    // Check FunctionCall(...)
                    if (peekNext() == Token.LParen) {
                        val fnName = tok.value.uppercase(Locale.US)
                        advance() // fn name
                        advance() // (
                        val args = mutableListOf<ArgItem>()
                        if (peek() != Token.RParen) {
                            while (true) {
                                args.add(parseArgument())
                                if (peek() == Token.Comma) {
                                    advance()
                                } else break
                            }
                        }
                        if (peek() == Token.RParen) advance()
                        return callFunction(fnName, args)
                    }
                    // Boolean literal or Cell Reference
                    advance()
                    if (tok.value.equals("TRUE", true)) return FormulaValue.BoolVal(true)
                    if (tok.value.equals("FALSE", true)) return FormulaValue.BoolVal(false)
                    val parsed = CellCoords.parseCellRef(tok.value)
                        ?: return FormulaValue.ErrorVal("#NAME?")
                    val key = CellCoords.cellKey(parsed.first, parsed.second)
                    evaluateCell(sheetIndex, key, visited)
                }
                else -> FormulaValue.ErrorVal("#SYNTAX!")
            }
        }

        private fun parseArgument(): ArgItem {
            // Look ahead for Sheet!A1:B2 or A1:B2
            val first = peek()
            if (first is Token.IdentTok && peekNext() == Token.Bang) {
                val savedPos = pos
                val sheetName = first.value
                advance() // sheet
                advance() // !
                val startTok = peek()
                if (startTok is Token.IdentTok && peekNext() == Token.Colon) {
                    advance() // startRef
                    advance() // :
                    val endTok = peek()
                    if (endTok is Token.IdentTok) {
                        advance()
                        val targetIdx = sheets.indexOfFirst { it.name.equals(sheetName, ignoreCase = true) }
                        if (targetIdx >= 0) {
                            return ArgItem.Range(targetIdx, CellCoords.expandRange("${startTok.value}:${endTok.value}"))
                        }
                    }
                }
                pos = savedPos
            } else if (first is Token.IdentTok && peekNext() == Token.Colon) {
                advance() // startRef
                advance() // :
                val endTok = peek()
                if (endTok is Token.IdentTok) {
                    advance()
                    return ArgItem.Range(sheetIndex, CellCoords.expandRange("${first.value}:${endTok.value}"))
                }
            }
            return ArgItem.Single(parseComparison())
        }

        private fun collectNumbers(args: List<ArgItem>): List<Double> {
            val nums = mutableListOf<Double>()
            for (arg in args) {
                when (arg) {
                    is ArgItem.Range -> {
                        for (k in arg.keys) {
                            val v = evaluateCell(arg.sheetIndex, k, visited)
                            if (v is FormulaValue.NumberVal) nums.add(v.value)
                            else if (v is FormulaValue.TextVal) {
                                v.value.trim().replace(",", ".").toDoubleOrNull()?.let { nums.add(it) }
                            }
                        }
                    }
                    is ArgItem.Single -> {
                        arg.value.asDoubleOrNull()?.let { nums.add(it) }
                    }
                }
            }
            return nums
        }

        private fun collectStrings(args: List<ArgItem>): List<String> {
            val list = mutableListOf<String>()
            for (arg in args) {
                when (arg) {
                    is ArgItem.Range -> {
                        for (k in arg.keys) {
                            val v = evaluateCell(arg.sheetIndex, k, visited)
                            if (v !is FormulaValue.EmptyVal) list.add(v.asPlainString())
                        }
                    }
                    is ArgItem.Single -> list.add(arg.value.asPlainString())
                }
            }
            return list
        }

        private fun firstError(args: List<ArgItem>): FormulaValue.ErrorVal? {
            for (arg in args) {
                if (arg is ArgItem.Single && arg.value is FormulaValue.ErrorVal) return arg.value
                if (arg is ArgItem.Range) {
                    for (k in arg.keys) {
                        val v = evaluateCell(arg.sheetIndex, k, visited)
                        if (v is FormulaValue.ErrorVal) return v
                    }
                }
            }
            return null
        }

        private fun callFunction(name: String, args: List<ArgItem>): FormulaValue {
            if (name != "IF") {
                firstError(args)?.let { return it }
            }
            return when (name) {
                "SUM" -> FormulaValue.NumberVal(collectNumbers(args).sum())
                "AVERAGE", "AVG" -> {
                    val nums = collectNumbers(args)
                    if (nums.isEmpty()) FormulaValue.ErrorVal("#DIV/0!")
                    else FormulaValue.NumberVal(nums.sum() / nums.size)
                }
                "MIN" -> {
                    val nums = collectNumbers(args)
                    FormulaValue.NumberVal(nums.minOrNull() ?: 0.0)
                }
                "MAX" -> {
                    val nums = collectNumbers(args)
                    FormulaValue.NumberVal(nums.maxOrNull() ?: 0.0)
                }
                "COUNT" -> {
                    var count = 0
                    for (arg in args) {
                        when (arg) {
                            is ArgItem.Range -> {
                                for (k in arg.keys) {
                                    val v = evaluateCell(arg.sheetIndex, k, visited)
                                    if (v is FormulaValue.NumberVal) count++
                                }
                            }
                            is ArgItem.Single -> {
                                if (arg.value is FormulaValue.NumberVal) count++
                            }
                        }
                    }
                    FormulaValue.NumberVal(count.toDouble())
                }
                "COUNTA" -> {
                    var count = 0
                    for (arg in args) {
                        when (arg) {
                            is ArgItem.Range -> {
                                for (k in arg.keys) {
                                    val v = evaluateCell(arg.sheetIndex, k, visited)
                                    if (v !is FormulaValue.EmptyVal) count++
                                }
                            }
                            is ArgItem.Single -> {
                                if (arg.value !is FormulaValue.EmptyVal) count++
                            }
                        }
                    }
                    FormulaValue.NumberVal(count.toDouble())
                }
                "PRODUCT" -> {
                    val nums = collectNumbers(args)
                    if (nums.isEmpty()) FormulaValue.NumberVal(0.0)
                    else FormulaValue.NumberVal(nums.fold(1.0) { acc, d -> acc * d })
                }
                "ROUND" -> {
                    if (args.isEmpty()) return FormulaValue.ErrorVal("#ARGS!")
                    val value = (args[0] as? ArgItem.Single)?.value?.asDoubleOrNull()
                        ?: return FormulaValue.ErrorVal("#VALUE!")
                    val digits = if (args.size >= 2) {
                        (args[1] as? ArgItem.Single)?.value?.asDoubleOrNull()?.toInt() ?: 0
                    } else 0
                    val factor = 10.0.pow(digits.toDouble())
                    FormulaValue.NumberVal(round(value * factor) / factor)
                }
                "IF" -> {
                    if (args.size < 2) return FormulaValue.ErrorVal("#ARGS!")
                    val condVal = (args[0] as? ArgItem.Single)?.value ?: return FormulaValue.ErrorVal("#VALUE!")
                    if (condVal is FormulaValue.ErrorVal) return condVal
                    if (condVal.asBoolean()) {
                        (args[1] as? ArgItem.Single)?.value ?: FormulaValue.EmptyVal
                    } else {
                        if (args.size >= 3) (args[2] as? ArgItem.Single)?.value ?: FormulaValue.EmptyVal
                        else FormulaValue.BoolVal(false)
                    }
                }
                "CONCATENATE", "CONCAT" -> {
                    FormulaValue.TextVal(collectStrings(args).joinToString(""))
                }
                else -> FormulaValue.ErrorVal("#NAME?")
            }
        }

        private fun evalNumericBinary(l: FormulaValue, r: FormulaValue, op: String): FormulaValue {
            if (l is FormulaValue.ErrorVal) return l
            if (r is FormulaValue.ErrorVal) return r
            val a = if (l is FormulaValue.EmptyVal) 0.0 else l.asDoubleOrNull() ?: return FormulaValue.ErrorVal("#VALUE!")
            val b = if (r is FormulaValue.EmptyVal) 0.0 else r.asDoubleOrNull() ?: return FormulaValue.ErrorVal("#VALUE!")
            return when (op) {
                "+" -> FormulaValue.NumberVal(a + b)
                "-" -> FormulaValue.NumberVal(a - b)
                "*" -> FormulaValue.NumberVal(a * b)
                "/" -> if (b == 0.0) FormulaValue.ErrorVal("#DIV/0!") else FormulaValue.NumberVal(a / b)
                "^" -> FormulaValue.NumberVal(a.pow(b))
                else -> FormulaValue.ErrorVal("#OP!")
            }
        }

        private fun evalCompare(l: FormulaValue, r: FormulaValue, op: String): FormulaValue {
            if (l is FormulaValue.ErrorVal) return l
            if (r is FormulaValue.ErrorVal) return r
            val ln = l.asDoubleOrNull()
            val rn = r.asDoubleOrNull()
            val cmp = if (ln != null && rn != null) {
                ln.compareTo(rn)
            } else {
                l.asPlainString().compareTo(r.asPlainString(), ignoreCase = true)
            }
            val result = when (op) {
                "=" -> cmp == 0
                "<>", "!=" -> cmp != 0
                "<" -> cmp < 0
                ">" -> cmp > 0
                "<=" -> cmp <= 0
                ">=" -> cmp >= 0
                else -> false
            }
            return FormulaValue.BoolVal(result)
        }
    }
}
