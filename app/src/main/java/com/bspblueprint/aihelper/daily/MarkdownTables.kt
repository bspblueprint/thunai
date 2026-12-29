package com.bspblueprint.aihelper.daily

import com.bspblueprint.aihelper.web.TableCard

/** The tables that a model writes with lines and dashes, so that the chat can draw them. Free of Android. */
object MarkdownTables {
    sealed interface Piece {
        data class Words(val text: String) : Piece
        data class Table(val card: TableCard) : Piece
    }

    private val rule = Regex("^[ \\t]*\\|?[ \\t]*:?-{2,}:?[ \\t]*(?:\\|[ \\t]*:?-{2,}:?[ \\t]*)*\\|?[ \\t]*$")

    /** What stands in a table that the AI wrote and that has numbers in it. */
    const val UNCHECKED = "The AI wrote this table, and the app didn't check its figures."

    /** The cells of a line. A bar in backticks or after a backslash is a part of its cell, as in `ls | grep x`. */
    private fun cells(line: String): List<String> {
        val out = mutableListOf<String>(); val cell = StringBuilder(); var code = false; var i = 0
        val s = line.trim()
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && s.getOrNull(i + 1) == '|') { cell.append('|'); i += 2; continue }
            if (c == '`') code = !code
            if (c == '|' && !code) { out += cell.toString(); cell.clear() } else cell.append(c)
            i++
        }
        out += cell.toString()
        if (s.startsWith("|")) out.removeAt(0)
        if (s.endsWith("|") && !s.endsWith("\\|") && out.isNotEmpty() && out.last().isBlank()) out.removeAt(out.lastIndex)
        return out.map { it.trim().replace("**", "").replace("`", "") }
    }

    private fun startsAt(lines: List<String>, i: Int) = i + 1 < lines.size && '|' in lines[i] && '|' in lines[i + 1] && rule.matches(lines[i + 1]) && cells(lines[i]).size >= 2

    fun has(text: String) = text.lines().let { l -> l.indices.any { startsAt(l, it) } }

    /** [text] in its order: what is words, and what is a table. */
    fun split(text: String): List<Piece> {
        val lines = text.lines()
        val out = mutableListOf<Piece>(); val words = mutableListOf<String>(); var i = 0
        fun flush() { val t = words.joinToString("\n").trim('\n'); if (t.isNotBlank()) out += Piece.Words(t); words.clear() }
        while (i < lines.size) {
            if (!startsAt(lines, i)) { words += lines[i++]; continue }
            val columns = cells(lines[i]); i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && '|' in lines[i] && lines[i].isNotBlank()) {
                val c = cells(lines[i++])
                rows += List(columns.size) { n -> if (n == columns.lastIndex && c.size > columns.size) c.drop(n).joinToString(" | ") else c.getOrElse(n) { "" } }
            }
            flush()
            val widths = columns.indices.map { n -> (rows.map { it[n].length } + columns[n].length).max().coerceIn(5, 20) / 5f }
            val figures = rows.isNotEmpty() && (1 until columns.size).all { n -> rows.all { r -> r[n].isEmpty() || r[n].matches(Regex("[₹$]? ?-?[0-9][0-9,.]* ?%?")) } }
            out += Piece.Table(TableCard(columns, rows, if (rows.any { r -> r.any { c -> c.any(Char::isDigit) } }) UNCHECKED else "", widths, figures, words = !figures))
        }
        flush()
        return out
    }
}
