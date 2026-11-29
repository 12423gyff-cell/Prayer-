package com.example.domain

/**
 * Normalizes Arabic text strictly for search indexing and query matching.
 * Displayed prayer names and Sharia texts MUST keep their original diacritics untouched.
 */
object ArabicNormalizer {
    private val tashkeelRegex = Regex("[\u064B-\u065F\u0670\u06D6-\u06ED\u0640]")
    private val whitespaceRegex = Regex("\\s+")

    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        return input
            .replace(tashkeelRegex, "")
            .replace('أ', 'ا')
            .replace('إ', 'ا')
            .replace('آ', 'ا')
            .replace('ٱ', 'ا')
            .replace('ة', 'ه')
            .replace('ى', 'ي')
            .replace('ؤ', 'و')
            .replace('ئ', 'ي')
            .trim()
            .replace(whitespaceRegex, " ")
            .lowercase()
    }
}
