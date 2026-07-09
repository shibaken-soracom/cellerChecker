package com.example.cellularchecker

import com.example.cellularchecker.data.model.CellularDataPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CellularDataPointTest {

    private val fullPoint = CellularDataPoint(
        timestamp = "2026-06-11T12:34:56.789",
        latitude = 35.681236,
        longitude = 139.767125,
        carrierName = "SORACOM",
        ci = 123456789,
        enb = 482253,
        cid = 21,
        tac = 1234,
        pci = 101,
        bw = 20000,
        earfcn = 1850,
        rssi = -70,
        rsrp = -95,
        rsrq = -10,
        snr = 15.0,
        cqi = 12,
        ta = 3,
        pingStatus = "Success",
        pingRtt = "42.3",
        status = "In Service",
        networkType = CellularDataPoint.NETWORK_TYPE_LTE,
        nci = null,
        gnb = null,
        trigger = CellularDataPoint.TRIGGER_PERIODIC
    )

    @Test
    fun `round trip preserves all fields`() {
        assertEquals(fullPoint, CellularDataPoint.fromCsvRow(fullPoint.toCsvRow()))
    }

    @Test
    fun `round trip preserves nulls`() {
        val sparse = CellularDataPoint(timestamp = "2026-06-11T00:00:00", status = "No Service")
        assertEquals(sparse, CellularDataPoint.fromCsvRow(sparse.toCsvRow()))
    }

    @Test
    fun `carrier name containing comma does not shift columns`() {
        val point = fullPoint.copy(carrierName = "Foo, Bar Mobile")
        val parsed = CellularDataPoint.fromCsvRow(point.toCsvRow())
        assertEquals(point, parsed)
    }

    @Test
    fun `carrier name containing quotes round trips`() {
        val point = fullPoint.copy(carrierName = "He said \"LTE\"")
        assertEquals(point, CellularDataPoint.fromCsvRow(point.toCsvRow()))
    }

    @Test
    fun `row written by previous unescaped format still parses`() {
        val legacy = "2026-06-11T12:34:56,35.6,139.7,SORACOM,123,4,5,6,7,8,9,-70,-95,-10,15.0,12,3,Success,42.3,In Service"
        val parsed = CellularDataPoint.fromCsvRow(legacy)!!
        assertEquals("SORACOM", parsed.carrierName)
        assertEquals(-95, parsed.rsrp)
        assertEquals("In Service", parsed.status)
    }

    @Test
    fun `legacy 20-column row parses with null extended fields`() {
        val legacy = "2026-06-11T12:34:56,35.6,139.7,SORACOM,123,4,5,6,7,8,9,-70,-95,-10,15.0,12,3,Success,42.3,In Service"
        val parsed = CellularDataPoint.fromCsvRow(legacy)!!
        assertEquals("In Service", parsed.status)
        assertNull(parsed.networkType)
        assertNull(parsed.nci)
        assertNull(parsed.gnb)
        assertNull(parsed.trigger)
    }

    @Test
    fun `trigger round trips for each event type`() {
        listOf(
            CellularDataPoint.TRIGGER_PERIODIC,
            CellularDataPoint.TRIGGER_CELL_CHANGE,
            CellularDataPoint.TRIGGER_SERVICE_CHANGE
        ).forEach { trigger ->
            val point = fullPoint.copy(trigger = trigger)
            assertEquals(point, CellularDataPoint.fromCsvRow(point.toCsvRow()))
        }
    }

    @Test
    fun `null trigger round trips as null`() {
        val point = fullPoint.copy(trigger = null)
        val parsed = CellularDataPoint.fromCsvRow(point.toCsvRow())!!
        assertNull(parsed.trigger)
        assertEquals(point, parsed)
    }

    @Test
    fun `NR data point with 36-bit NCI round trips`() {
        val nr = CellularDataPoint(
            timestamp = "2026-06-11T12:34:56.789",
            latitude = 35.681236,
            longitude = 139.767125,
            carrierName = "SORACOM",
            tac = 54321,
            pci = 500,
            earfcn = 633984, // NRARFCN carried in the earfcn field
            rsrp = -100,     // SS-RSRP
            rsrq = -11,      // SS-RSRQ
            snr = 20.0,      // SS-SINR
            pingStatus = "Success",
            pingRtt = "28.1",
            status = "In Service",
            networkType = CellularDataPoint.NETWORK_TYPE_NR_SA,
            nci = 68719476735L,            // max 36-bit NCI (2^36 - 1)
            gnb = 68719476735L shr 12      // 24-bit gNB ID assumption
        )
        assertEquals(nr, CellularDataPoint.fromCsvRow(nr.toCsvRow()))
    }

    @Test
    fun `full point csv row has all columns`() {
        val parts = fullPoint.toCsvRow().split(",")
        assertEquals(CellularDataPoint.COLUMN_COUNT, parts.size)
    }

    @Test
    fun `short row returns null`() {
        assertNull(CellularDataPoint.fromCsvRow("2026-06-11T12:34:56,35.6,139.7"))
    }
}
