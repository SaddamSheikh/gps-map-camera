package com.gpsmapcamera.app.util

import com.google.openlocationcode.OpenLocationCode

object PlusCodeUtil {
    /**
     * Generates a short local-style Plus Code (e.g., "H469+qqr") offline.
     */
    fun generateShortPlusCode(latitude: Double, longitude: Double): String {
        return try {
            val fullCode = OpenLocationCode.encode(
                latitude.coerceIn(-90.0, 90.0),
                longitude.coerceIn(-180.0, 180.0),
                11
            )
            val short = fullCode.takeLast(8)
            val parts = short.split("+")
            if (parts.size == 2) {
                "${parts[0].uppercase()}+${parts[1].lowercase()}"
            } else {
                short.lowercase()
            }
        } catch (_: Exception) {
            ""
        }
    }
}
