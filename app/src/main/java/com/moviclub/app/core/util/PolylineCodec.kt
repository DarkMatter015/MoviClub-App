package com.moviclub.app.core.util

import kotlin.math.roundToInt

/** Coordenada geográfica simples desacoplada de tipos de mapa/Android SDK. */
data class LatLngPoint(
    val latitude: Double,
    val longitude: Double
)

/**
 * Compacta e descompacta coordenadas GPS usando o algoritmo Google Encoded Polyline
 * (precisão de 5 casas decimais / ~1,1m com codificação delta + VLQ Base63).
 */
object PolylineCodec {

    fun encode(points: List<LatLngPoint>): String {
        if (points.isEmpty()) return ""
        val result = StringBuilder()
        var prevLat = 0
        var prevLng = 0

        for (point in points) {
            val lat = (point.latitude * 1e5).roundToInt()
            val lng = (point.longitude * 1e5).roundToInt()
            encodeValue(lat - prevLat, result)
            encodeValue(lng - prevLng, result)
            prevLat = lat
            prevLng = lng
        }
        return result.toString()
    }

    fun decode(encoded: String): List<LatLngPoint> {
        if (encoded.isBlank()) return emptyList()
        val path = mutableListOf<LatLngPoint>()
        var index = 0
        var lat = 0
        var lng = 0
        val length = encoded.length

        while (index < length) {
            val (dLat, nextIndexAfterLat) = decodeValue(encoded, index)
            index = nextIndexAfterLat
            if (index >= length && dLat == 0) break
            val (dLng, nextIndexAfterLng) = decodeValue(encoded, index)
            index = nextIndexAfterLng

            lat += dLat
            lng += dLng
            path.add(LatLngPoint(latitude = lat / 1e5, longitude = lng / 1e5))
        }
        return path
    }

    private fun encodeValue(value: Int, out: StringBuilder) {
        var v = if (value < 0) (value shl 1).inv() else (value shl 1)
        while (v >= 0x20) {
            out.append(((0x20 or (v and 0x1f)) + 63).toChar())
            v = v ushr 5
        }
        out.append((v + 63).toChar())
    }

    private fun decodeValue(encoded: String, startIndex: Int): Pair<Int, Int> {
        var index = startIndex
        var result = 0
        var shift = 0
        while (index < encoded.length) {
            val b = encoded[index++].code - 63
            result = result or ((b and 0x1f) shl shift)
            shift += 5
            if (b < 0x20) break
        }
        val decoded = if ((result and 1) != 0) (result ushr 1).inv() else (result ushr 1)
        return decoded to index
    }
}
