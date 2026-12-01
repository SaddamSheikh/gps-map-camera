package com.gpsmapcamera.app.util

import java.util.Locale

object CountryFlagUtil {
    /**
     * Converts a 2-letter ISO 3166-1 alpha-2 country code (e.g. "IN") to its flag emoji (e.g. "🇮🇳").
     * If the input is already an emoji or not a 2-letter ASCII code, returns it as-is.
     */
    fun toFlagEmoji(input: String): String {
        val trimmed = input.trim()
        if (trimmed.length == 2 && trimmed[0].isLetter() && trimmed[1].isLetter()) {
            val upper = trimmed.uppercase(Locale.US)
            val firstChar = Character.codePointAt(upper, 0) - 0x41 + 0x1F1E6
            val secondChar = Character.codePointAt(upper, 1) - 0x41 + 0x1F1E6
            return String(Character.toChars(firstChar)) + String(Character.toChars(secondChar))
        }
        return trimmed
    }
}
