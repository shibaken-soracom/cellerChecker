package com.example.cellularchecker

import com.example.cellularchecker.data.export.KmlExporter
import com.example.cellularchecker.data.model.CellularDataPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KmlExporterTest {

    @Test
    fun `style selection follows rsrp thresholds`() {
        assertEquals("rsrp_excellent", KmlExporter.styleIdFor(-80))
        assertEquals("rsrp_good", KmlExporter.styleIdFor(-85))
        assertEquals("rsrp_mid", KmlExporter.styleIdFor(-95))
        assertEquals("rsrp_poor", KmlExporter.styleIdFor(-105))
        assertEquals("rsrp_verypoor", KmlExporter.styleIdFor(-120))
        assertEquals("rsrp_unknown", KmlExporter.styleIdFor(null))
    }

    @Test
    fun `placemark coordinates are lon comma lat`() {
        val kml = KmlExporter.export(
            listOf(
                CellularDataPoint(
                    timestamp = "2026-06-11T12:00:00",
                    latitude = 35.681236,
                    longitude = 139.767125,
                    rsrp = -95,
                    status = "In Service"
                )
            )
        )
        assertTrue(kml.contains("<Point><coordinates>139.767125,35.681236</coordinates></Point>"))
        assertTrue(kml.contains("<styleUrl>#rsrp_mid</styleUrl>"))
        assertFalse(kml.contains("<Placemark><name>Track</name>"))
    }

    @Test
    fun `points without coordinates are skipped and special chars escaped`() {
        val kml = KmlExporter.export(
            listOf(
                CellularDataPoint(timestamp = "2026-06-11T12:00:00", status = "No Service"),
                CellularDataPoint(
                    timestamp = "2026-06-11T12:01:00",
                    latitude = 35.0,
                    longitude = 139.0,
                    status = "A & B <test>"
                )
            )
        )
        assertFalse(kml.contains("No Service"))
        assertTrue(kml.contains("A &amp; B &lt;test&gt;"))
    }

    @Test
    fun `track linestring emitted for two or more located points`() {
        val kml = KmlExporter.export(
            listOf(
                CellularDataPoint(timestamp = "t1", latitude = 35.0, longitude = 139.0, status = "In Service"),
                CellularDataPoint(timestamp = "t2", latitude = 35.1, longitude = 139.1, status = "In Service")
            )
        )
        assertTrue(kml.contains("<LineString><tessellate>1</tessellate><coordinates>139.0,35.0 139.1,35.1</coordinates></LineString>"))
    }
}
