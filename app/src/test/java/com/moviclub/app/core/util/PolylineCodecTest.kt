package com.moviclub.app.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PolylineCodecTest {

    @Test
    fun `encode and decode roundtrips coordinates accurately`() {
        val original = listOf(
            LatLngPoint(-23.55052, -46.63331),
            LatLngPoint(-23.55120, -46.63410),
            LatLngPoint(-23.55205, -46.63500)
        )

        val encoded = PolylineCodec.encode(original)
        val decoded = PolylineCodec.decode(encoded)

        assertTrue(encoded.isNotBlank())
        assertEquals(original.size, decoded.size)
        original.zip(decoded).forEach { (expected, actual) ->
            assertEquals(expected.latitude, actual.latitude, 1e-4)
            assertEquals(expected.longitude, actual.longitude, 1e-4)
        }
    }

    @Test
    fun `empty input encodes and decodes safely`() {
        assertEquals("", PolylineCodec.encode(emptyList()))
        assertTrue(PolylineCodec.decode("").isEmpty())
    }
}
