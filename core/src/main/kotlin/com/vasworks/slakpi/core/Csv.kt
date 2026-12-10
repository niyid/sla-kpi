package com.vasworks.slakpi.core

/** RFC 4180 CSV with spreadsheet formula-injection protection (cells starting with = + - @ are neutralised). */
object Csv {
    private val DANGEROUS = charArrayOf('=', '+', '-', '@', '\t', '\r')

    fun cell(raw: Any?): String {
        var s = raw?.toString() ?: ""
        // Negative numbers are legitimate numeric data, not formulas.
        val isNumber = raw is Number
        if (!isNumber && s.isNotEmpty() && s[0] in DANGEROUS) s = "'$s"
        val needsQuote = s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuote) "\"" + s.replace("\"", "\"\"") + "\"" else s
    }

    fun row(vararg cells: Any?): String = cells.joinToString(",") { cell(it) }

    fun document(header: List<String>, rows: List<List<Any?>>): String =
        buildString {
            append(row(*header.toTypedArray())).append("\r\n")
            rows.forEach { append(row(*it.toTypedArray())).append("\r\n") }
        }
}
