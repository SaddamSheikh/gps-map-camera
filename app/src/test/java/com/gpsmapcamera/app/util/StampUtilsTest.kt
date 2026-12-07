package com.gpsmapcamera.app.util

import com.gpsmapcamera.app.model.MapAttribution
import com.gpsmapcamera.app.model.StampUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StampUtilsTest {

    @Test
    fun `PlusCodeUtil generates expected local short code`() {
        val code = PlusCodeUtil.generateShortPlusCode(19.562135, 79.119111)
        assertTrue("Expected '+' in code: $code", code.contains("+"))
        assertEquals(8, code.length)
        assertEquals(code.substringBefore("+").uppercase(), code.substringBefore("+"))
        assertEquals(code.substringAfter("+").lowercase(), code.substringAfter("+"))
    }

    @Test
    fun `CountryFlagUtil converts ISO codes to flag emojis`() {
        assertEquals("\uD83C\uDDEE\uD83C\uDDF3", CountryFlagUtil.toFlagEmoji("IN"))
        assertEquals("\uD83C\uDDEE\uD83C\uDDF3", CountryFlagUtil.toFlagEmoji("in"))
        assertEquals("\uD83C\uDDFA\uD83C\uDDF8", CountryFlagUtil.toFlagEmoji("US"))
        assertEquals("🌍", CountryFlagUtil.toFlagEmoji("🌍"))
    }

    @Test
    fun `StampUiState formats coordinates, address, note, and attribution`() {
        val state = StampUiState(
            latitude = 19.562135,
            longitude = 79.119111,
            plusCode = "H469+qqr",
            fullAddress = "Himayatnagar, Maharashtra 442908, India",
            noteText = "Site A",
            showNotePrefix = true,
            mapAttribution = MapAttribution.HIDDEN
        )
        assertEquals("Lat 19.562135\u00B0 Long 79.119111\u00B0", state.formattedCoordinates)
        assertEquals("H469+qqr, Himayatnagar, Maharashtra 442908, India", state.formattedAddressLine)
        assertEquals("Note : Site A", state.formattedNoteLine)
        assertNull(state.resolvedAttributionText)
    }
}
