package com.example.cellularchecker

import com.example.cellularchecker.data.export.GeoJsonExporter
import com.example.cellularchecker.data.model.CellularDataPoint
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoJsonExporterTest {

    private fun point(
        timestamp: String = "2026-06-11T12:00:00",
        lat: Double? = 35.681236,
        lon: Double? = 139.767125,
        rsrp: Int? = -95
    ) = CellularDataPoint(
        timestamp = timestamp,
        latitude = lat,
        longitude = lon,
        ci = 123456789,
        rsrp = rsrp,
        rsrq = -10,
        snr = 15.0,
        status = "In Service"
    )

    @Test
    fun `coordinates are in lon lat order`() {
        val json = JSONObject(GeoJsonExporter.export(listOf(point())))
        val features = json.getJSONArray("features")
        assertEquals(1, features.length())
        val coords = features.getJSONObject(0)
            .getJSONObject("geometry")
            .getJSONArray("coordinates")
        assertEquals(139.767125, coords.getDouble(0), 1e-9)
        assertEquals(35.681236, coords.getDouble(1), 1e-9)
    }

    @Test
    fun `feature properties contain expected fields`() {
        val json = JSONObject(GeoJsonExporter.export(listOf(point())))
        val props = json.getJSONArray("features")
            .getJSONObject(0)
            .getJSONObject("properties")
        assertEquals("2026-06-11T12:00:00", props.getString("timestamp"))
        assertEquals(-95, props.getInt("rsrp"))
        assertEquals(-10, props.getInt("rsrq"))
        assertEquals(15.0, props.getDouble("snr"), 1e-9)
        assertEquals(123456789, props.getInt("ci"))
        assertEquals("In Service", props.getString("status"))
    }

    @Test
    fun `null rsrp is serialized as json null`() {
        val json = JSONObject(GeoJsonExporter.export(listOf(point(rsrp = null))))
        val props = json.getJSONArray("features")
            .getJSONObject(0)
            .getJSONObject("properties")
        assertTrue(props.has("rsrp"))
        assertTrue(props.isNull("rsrp"))
    }

    @Test
    fun `points without coordinates are skipped`() {
        val json = JSONObject(
            GeoJsonExporter.export(
                listOf(
                    point(lat = null, lon = null),
                    point(lat = 35.0, lon = null),
                    point(lat = null, lon = 139.0),
                    point()
                )
            )
        )
        val features = json.getJSONArray("features")
        assertEquals(1, features.length())
        assertEquals("Point", features.getJSONObject(0).getJSONObject("geometry").getString("type"))
    }

    @Test
    fun `two or more located points produce a track linestring`() {
        val json = JSONObject(
            GeoJsonExporter.export(
                listOf(
                    point(lat = 35.0, lon = 139.0),
                    point(lat = 35.1, lon = 139.1)
                )
            )
        )
        val features = json.getJSONArray("features")
        assertEquals(3, features.length())
        val track = features.getJSONObject(0).getJSONObject("geometry")
        assertEquals("LineString", track.getString("type"))
        val firstCoord = track.getJSONArray("coordinates").getJSONArray(0)
        assertEquals(139.0, firstCoord.getDouble(0), 1e-9)
        assertEquals(35.0, firstCoord.getDouble(1), 1e-9)
    }

    @Test
    fun `empty input produces empty feature collection`() {
        val json = JSONObject(GeoJsonExporter.export(emptyList()))
        assertEquals("FeatureCollection", json.getString("type"))
        assertEquals(0, json.getJSONArray("features").length())
    }
}
