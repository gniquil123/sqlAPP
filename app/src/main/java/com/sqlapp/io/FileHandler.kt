package com.sqlapp.io

import android.content.Context
import android.net.Uri
import java.io.BufferedReader
import java.io.InputStreamReader

object FileHandler {
    fun readFile(context: Context, uri: Uri, encoding: SqlEncoding): String {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return ""
        val reader = BufferedReader(InputStreamReader(inputStream, encoding.charsetName))
        val content = reader.use { it.readText() }
        
        return if (encoding == SqlEncoding.UTF8_BOM && content.startsWith("\uFEFF")) {
            content.substring(1)
        } else {
            content
        }
    }
}
