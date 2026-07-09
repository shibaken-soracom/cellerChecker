package com.example.cellularchecker

import com.example.cellularchecker.data.model.CellularDataPoint
import com.example.cellularchecker.data.network.toUnifiedJson
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedEndpointPayloadTest {

    @Test
    fun jsonKeysMirrorCsvHeaderNames() {
        val dataPoint = CellularDataPoint(
            timestamp = "2026-06-12T10:30:00",
            latitude = 35.6812,
            longitude = 139.7671,
            carrierName = "TestCarrier",
            ci = 123456,
            enb = 482,
            cid = 64,
            tac = 100,
            pci = 7,
            bw = 20000,
            earfcn = 1850,
            rssi = -65,
            rsrp = -95,
            rsrq = -10,
            snr = 12.5,
            cqi = 11,
            ta = 3,
            pingStatus = "OK",
            pingRtt = "42 ms",
            status = "In Service",
            networkType = CellularDataPoint.NETWORK_TYPE_LTE,
            nci = 123456789L,
            gnb = 7654L,
            trigger = CellularDataPoint.TRIGGER_PERIODIC
        )

        val json = JSONObject(dataPoint.toUnifiedJson())

        assertEquals("2026-06-12T10:30:00", json.getString("timestamp"))
        assertEquals(35.6812, json.getDouble("latitude"), 0.0)
        assertEquals(139.7671, json.getDouble("longitude"), 0.0)
        // Renamed fields follow the CSV header, not the Kotlin property names
        assertEquals("TestCarrier", json.getString("carrier"))
        assertEquals("OK", json.getString("ping_status"))
        assertEquals("42 ms", json.getString("ping_rtt"))
        assertEquals("LTE", json.getString("network_type"))
        assertEquals(123456, json.getInt("ci"))
        assertEquals(482, json.getInt("enb"))
        assertEquals(64, json.getInt("cid"))
        assertEquals(100, json.getInt("tac"))
        assertEquals(7, json.getInt("pci"))
        assertEquals(20000, json.getInt("bw"))
        assertEquals(1850, json.getInt("earfcn"))
        assertEquals(-65, json.getInt("rssi"))
        assertEquals(-95, json.getInt("rsrp"))
        assertEquals(-10, json.getInt("rsrq"))
        assertEquals(12.5, json.getDouble("snr"), 0.0)
        assertEquals(11, json.getInt("cqi"))
        assertEquals(3, json.getInt("ta"))
        assertEquals("In Service", json.getString("status"))
        assertEquals(123456789L, json.getLong("nci"))
        assertEquals(7654L, json.getLong("gnb"))
        assertEquals("periodic", json.getString("trigger"))
        assertEquals(CellularDataPoint.COLUMN_COUNT, json.length())
    }

    @Test
    fun nullFieldsAreOmitted() {
        val dataPoint = CellularDataPoint(
            timestamp = "2026-06-12T10:30:00",
            status = "Disconnected"
        )

        val json = JSONObject(dataPoint.toUnifiedJson())

        assertEquals(2, json.length())
        assertTrue(json.has("timestamp"))
        assertTrue(json.has("status"))
        assertFalse(json.has("latitude"))
        assertFalse(json.has("carrier"))
        assertFalse(json.has("rsrp"))
        assertFalse(json.has("trigger"))
    }
}
