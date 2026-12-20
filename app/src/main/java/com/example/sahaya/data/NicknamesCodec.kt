package com.example.sahaya.data

/**
 * Pure-Kotlin serializer/parser for [TrustedContact.nicknamesJson] so it works
 * identically on Android and in JVM unit tests without external JSON dependencies.
 */
object NicknamesCodec {

    fun fromCommaSeparated(input: String): String {
        val items = input
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        return encode(items)
    }

    fun encode(nicknames: List<String>): String {
        return nicknames.joinToString(prefix = "[", postfix = "]", separator = ",") { raw ->
            "\"${escapeJsonString(raw)}\""
        }
    }

    fun decode(nicknamesJson: String): List<String> {
        val trimmed = nicknamesJson.trim()
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) {
            return emptyList()
        }
        val result = mutableListOf<String>()
        var i = 1
        val end = trimmed.length - 1
        while (i < end) {
            while (i < end && (trimmed[i].isWhitespace() || trimmed[i] == ',')) {
                i++
            }
            if (i >= end || trimmed[i] != '"') {
                break
            }
            i++ // skip opening quote
            val sb = StringBuilder()
            while (i < end) {
                val ch = trimmed[i]
                if (ch == '\\' && i + 1 < end) {
                    val next = trimmed[i + 1]
                    when (next) {
                        '"', '\\', '/' -> sb.append(next)
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        else -> sb.append(next)
                    }
                    i += 2
                } else if (ch == '"') {
                    i++ // skip closing quote
                    break
                } else {
                    sb.append(ch)
                    i++
                }
            }
            val value = sb.toString().trim()
            if (value.isNotEmpty()) {
                result.add(value)
            }
        }
        return result
    }

    fun toCommaSeparated(nicknamesJson: String): String = decode(nicknamesJson).joinToString(", ")

    private fun escapeJsonString(value: String): String {
        val sb = StringBuilder(value.length)
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
