package com.sqlapp.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import java.util.regex.Pattern

class SqlSyntaxHighlightTransformation : VisualTransformation {
    private var lastText: String? = null
    private var lastAnnotatedString: AnnotatedString? = null

    override fun filter(text: AnnotatedString): TransformedText {
        val rawText = text.text
        if (rawText == lastText && lastAnnotatedString != null) {
            return TransformedText(lastAnnotatedString!!, OffsetMapping.Identity)
        }

        val result = highlightSql(rawText)
        lastText = rawText
        lastAnnotatedString = result
        
        return TransformedText(
            result,
            OffsetMapping.Identity
        )
    }

    private fun highlightSql(text: String): AnnotatedString {
        // Performance threshold: If text is too long, skip highlighting to prevent ANR.
        // On modern devices, 50k-80k is usually the safe limit for synchronous UI-thread regex.
        if (text.length > 80_000) {
            return AnnotatedString(text)
        }

        return buildAnnotatedString {
            append(text)
            
            val matcher = combinedPattern.matcher(text)
            while (matcher.find()) {
                val style = when {
                    matcher.group(1) != null -> ddlStyle
                    matcher.group(2) != null -> dmlStyle
                    matcher.group(3) != null -> operatorStyle
                    matcher.group(4) != null -> dataTypeStyle
                    matcher.group(5) != null -> stringStyle
                    matcher.group(6) != null -> commentStyle
                    else -> null
                }
                
                style?.let {
                    addStyle(it, matcher.start(), matcher.end())
                }
            }
        }
    }

    companion object {
        private val ddlKeywords = listOf(
            "CREATE", "DROP", "ALTER", "TABLE", "DATABASE", "INDEX", "VIEW", "TRIGGER", "PROCEDURE",
            "FUNCTION", "PRIMARY", "KEY", "FOREIGN", "REFERENCES", "CONSTRAINT", "DEFAULT",
            "CHECK", "UNIQUE", "AUTO_INCREMENT", "RETURNS", "DECLARE", "GO"
        )

        private val dmlKeywords = listOf(
            "SELECT", "FROM", "WHERE", "INSERT", "UPDATE", "DELETE", "INTO", "VALUES", "SET",
            "JOIN", "LEFT", "RIGHT", "INNER", "OUTER", "ON", "GROUP", "BY", "ORDER", "HAVING",
            "LIMIT", "OFFSET", "EXISTS", "BETWEEN", "LIKE", "DISTINCT", "UNION", "ALL", "CASE",
            "WHEN", "THEN", "ELSE", "END", "AS", "BEGIN", "IF", "WHILE", "FETCH", "OPEN", "CLOSE"
        )

        private val operatorKeywords = listOf(
            "AND", "OR", "NOT", "IN", "IS", "NULL", "ANY", "SOME", "ALL", "EXISTS"
        )

        private val dataTypeKeywords = listOf(
            "INT", "INTEGER", "VARCHAR", "TEXT", "DATE", "TIMESTAMP", "BOOLEAN", "DECIMAL",
            "FLOAT", "DOUBLE", "CHAR", "BLOB", "LONGBLOB", "MEDIUMBLOB", "TINYINT", "BIGINT",
            "NVARCHAR"
        )

        private val ddlStyle = SpanStyle(color = Color(0xFFC678DD), fontWeight = FontWeight.Bold)
        private val dmlStyle = SpanStyle(color = Color(0xFF61AFEF), fontWeight = FontWeight.Bold)
        private val operatorStyle = SpanStyle(color = Color(0xFF56B6C2))
        private val dataTypeStyle = SpanStyle(color = Color(0xFFE5C07B))
        private val stringStyle = SpanStyle(color = Color(0xFF98C379))
        private val commentStyle = SpanStyle(color = Color(0xFF7F848E))

        // Group 1: DDL, Group 2: DML, Group 3: Operators, Group 4: Data Types, Group 5: Strings, Group 6: Comments
        // Note: Removing DOTALL to prevent line comments from eating the whole file. 
        // Block comments use (?s) for internal DOTALL.
        private val combinedPattern = Pattern.compile(
            "\\b(${ddlKeywords.joinToString("|")})\\b|" +
            "\\b(${dmlKeywords.joinToString("|")})\\b|" +
            "\\b(${operatorKeywords.joinToString("|")})\\b|" +
            "\\b(${dataTypeKeywords.joinToString("|")})\\b|" +
            "('[^']*')|" +
            "(--.*|(?s)/\\*.*?\\*/)",
            Pattern.CASE_INSENSITIVE
        )
    }
}
