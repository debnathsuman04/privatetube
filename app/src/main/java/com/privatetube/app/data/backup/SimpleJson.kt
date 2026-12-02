package com.privatetube.app.data.backup

internal sealed interface JsonVal {
    data class Obj(val entries: Map<String, JsonVal>) : JsonVal
    data class Arr(val items: List<JsonVal>) : JsonVal
    data class Str(val value: String) : JsonVal
    data class Num(val raw: String) : JsonVal {
        fun asLong(): Long = raw.toDouble().toLong()
        fun asInt(): Int = raw.toDouble().toInt()
        fun asFloat(): Float = raw.toFloat()
    }
    data class Bool(val value: Boolean) : JsonVal
    data object Null : JsonVal
}

internal object SimpleJson {
    private const val MAX_DEPTH = 64

    fun parse(input: String): JsonVal {
        val parser = Parser(input)
        val value = parser.parseValue()
        parser.skipWhitespace()
        if (!parser.isEnd()) {
            throw IllegalArgumentException("Unexpected trailing characters at index ${parser.pos}")
        }
        return value
    }

    fun stringify(value: JsonVal): String {
        val sb = StringBuilder()
        write(value, sb)
        return sb.toString()
    }

    private fun write(v: JsonVal, sb: StringBuilder) {
        when (v) {
            is JsonVal.Obj -> {
                sb.append('{')
                v.entries.entries.forEachIndexed { idx, (k, child) ->
                    if (idx > 0) sb.append(',')
                    writeString(k, sb)
                    sb.append(':')
                    write(child, sb)
                }
                sb.append('}')
            }
            is JsonVal.Arr -> {
                sb.append('[')
                v.items.forEachIndexed { idx, child ->
                    if (idx > 0) sb.append(',')
                    write(child, sb)
                }
                sb.append(']')
            }
            is JsonVal.Str -> writeString(v.value, sb)
            is JsonVal.Num -> sb.append(v.raw)
            is JsonVal.Bool -> sb.append(v.value)
            JsonVal.Null -> sb.append("null")
        }
    }

    private fun writeString(s: String, sb: StringBuilder) {
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u%04x".format(ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
    }

    private class Parser(private val s: String) {
        var pos = 0
        private var depth = 0

        fun isEnd(): Boolean = pos >= s.length

        fun skipWhitespace() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        fun parseValue(): JsonVal {
            if (++depth > MAX_DEPTH) throw IllegalArgumentException("JSON nesting exceeds maximum depth of $MAX_DEPTH")
            try {
            skipWhitespace()
            if (isEnd()) throw IllegalArgumentException("Unexpected end of JSON")
            return when (val ch = s[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> JsonVal.Str(parseString())
                't', 'f' -> parseBoolean()
                'n' -> parseNull()
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected character '$ch' at index $pos")
            }
            } finally {
                depth--
            }
        }

        private fun parseObject(): JsonVal.Obj {
            pos++
            skipWhitespace()
            val map = LinkedHashMap<String, JsonVal>()
            if (!isEnd() && s[pos] == '}') {
                pos++
                return JsonVal.Obj(map)
            }
            while (true) {
                skipWhitespace()
                if (isEnd() || s[pos] != '"') throw IllegalArgumentException("Expected string key at $pos")
                val key = parseString()
                skipWhitespace()
                if (isEnd() || s[pos] != ':') throw IllegalArgumentException("Expected ':' at $pos")
                pos++
                map[key] = parseValue()
                skipWhitespace()
                if (isEnd()) throw IllegalArgumentException("Unterminated object")
                when (s[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return JsonVal.Obj(map)
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun parseArray(): JsonVal.Arr {
            pos++
            skipWhitespace()
            val list = mutableListOf<JsonVal>()
            if (!isEnd() && s[pos] == ']') {
                pos++
                return JsonVal.Arr(list)
            }
            while (true) {
                list.add(parseValue())
                skipWhitespace()
                if (isEnd()) throw IllegalArgumentException("Unterminated array")
                when (s[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return JsonVal.Arr(list)
                    }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun parseString(): String {
            pos++
            val sb = StringBuilder()
            while (pos < s.length) {
                val ch = s[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= s.length) throw IllegalArgumentException("Unterminated escape")
                        when (val esc = s[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > s.length) throw IllegalArgumentException("Invalid unicode escape")
                                val hex = s.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun parseBoolean(): JsonVal.Bool {
            return when {
                s.startsWith("true", pos) -> {
                    pos += 4
                    JsonVal.Bool(true)
                }
                s.startsWith("false", pos) -> {
                    pos += 5
                    JsonVal.Bool(false)
                }
                else -> throw IllegalArgumentException("Invalid boolean at $pos")
            }
        }

        private fun parseNull(): JsonVal.Null {
            if (s.startsWith("null", pos)) {
                pos += 4
                return JsonVal.Null
            }
            throw IllegalArgumentException("Invalid null at $pos")
        }

        private fun parseNumber(): JsonVal.Num {
            val start = pos
            if (s[pos] == '-') pos++
            while (pos < s.length && s[pos].isDigit()) pos++
            if (pos < s.length && s[pos] == '.') {
                pos++
                while (pos < s.length && s[pos].isDigit()) pos++
            }
            if (pos < s.length && (s[pos] == 'e' || s[pos] == 'E')) {
                pos++
                if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) pos++
                while (pos < s.length && s[pos].isDigit()) pos++
            }
            val raw = s.substring(start, pos)
            raw.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number '$raw'")
            return JsonVal.Num(raw)
        }
    }
}
