package com.example.cellularchecker.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class NeighborCellInfoTest {

    @Test
    fun `toCsvRow writes all fields in header order`() {
        val info = NeighborCellInfo(
            timestamp = "2026-06-11T12:00:00",
            latitude = 35.6812,
            longitude = 139.7671,
            pci = 301,
            earfcn = 1850,
            band = 3,
            rsrp = -95,
            rsrq = -12
        )
        assertEquals(
            "2026-06-11T12:00:00,35.6812,139.7671,301,1850,3,-95,-12",
            info.toCsvRow()
        )
    }

    @Test
    fun `toCsvRow renders null fields as empty`() {
        val info = NeighborCellInfo(timestamp = "2026-06-11T12:00:00")
        assertEquals("2026-06-11T12:00:00,,,,,,,", info.toCsvRow())
    }

    @Test
    fun `csv header column count matches row column count`() {
        val headerColumns = NeighborCellInfo.CSV_HEADER.split(",").size
        val rowColumns = NeighborCellInfo(timestamp = "t").toCsvRow().split(",").size
        assertEquals(headerColumns, rowColumns)
    }
}
