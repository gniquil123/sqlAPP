package com.sqlapp.io

enum class SqlEncoding(val displayName: String, val charsetName: String) {
    UTF8("UTF-8", "UTF-8"),
    UTF8_BOM("UTF-8 with BOM", "UTF-8"),
    UTF16("UTF-16", "UTF-16"),
    ASCII("US-ASCII", "US-ASCII"),
    ISO_8859_1("ISO-8859-1 (Latin-1)", "ISO-8859-1")
}
