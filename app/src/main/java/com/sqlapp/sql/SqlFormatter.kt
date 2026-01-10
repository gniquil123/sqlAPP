package com.sqlapp.sql

import com.github.vertical_blank.sqlformatter.SqlFormatter as InternalFormatter

object SqlFormatter {
    fun format(sql: String): String {
        val fragments = splitSql(sql)
        // Formatting can be slow, so we could theoretically parallelize this.
        // But for most cases, a sequential map is fine as long as it's on a background thread.
        // We can use a simple map here since the overall operation is already in a coroutine.
        return fragments
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { fragment ->
                try {
                    InternalFormatter.format(fragment)
                } catch (e: Exception) {
                    fragment
                }
            }
            .joinToString(";\n\n")
    }

    private fun splitSql(sql: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inString = false
        var inLineComment = false
        var inBlockComment = false
        
        var i = 0
        while (i < sql.length) {
            val c = sql[i]
            val nextC = if (i + 1 < sql.length) sql[i + 1] else ' '

            if (inString) {
                current.append(c)
                if (c == '\'') inString = false
            } else if (inLineComment) {
                current.append(c)
                if (c == '\n') inLineComment = false
            } else if (inBlockComment) {
                current.append(c)
                if (c == '*' && nextC == '/') {
                    current.append('/')
                    inBlockComment = false
                    i++
                }
            } else {
                if (c == '\'') {
                    inString = true
                    current.append(c)
                } else if (c == '-' && nextC == '-') {
                    inLineComment = true
                    current.append("--")
                    i++
                } else if (c == '/' && nextC == '*') {
                    inBlockComment = true
                    current.append("/*")
                    i++
                } else if (c == ';') {
                    result.add(current.toString())
                    current.setLength(0)
                } else {
                    current.append(c)
                }
            }
            i++
        }
        
        if (current.isNotBlank()) {
            result.add(current.toString())
        }
        
        return result
    }
}
