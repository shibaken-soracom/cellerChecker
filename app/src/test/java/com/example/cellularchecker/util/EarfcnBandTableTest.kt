package com.example.cellularchecker.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EarfcnBandTableTest {

    // band -> (lower DL EARFCN bound, upper DL EARFCN bound) per 3GPP TS 36.101 Table 5.7.3-1
    private val bandBoundaries = mapOf(
        1 to (0 to 599),
        2 to (600 to 1199),
        3 to (1200 to 1949),
        4 to (1950 to 2399),
        5 to (2400 to 2649),
        7 to (2750 to 3449),
        8 to (3450 to 3799),
        11 to (4750 to 4949),
        12 to (5010 to 5179),
        13 to (5180 to 5279),
        17 to (5730 to 5849),
        18 to (5850 to 5999),
        19 to (6000 to 6149),
        20 to (6150 to 6449),
        21 to (6450 to 6599),
        25 to (8040 to 8689),
        26 to (8690 to 9039),
        28 to (9210 to 9659),
        38 to (37750 to 38249),
        39 to (38250 to 38649),
        40 to (38650 to 39649),
        41 to (39650 to 41589),
        42 to (41590 to 43589),
        43 to (43590 to 45589)
    )

    @Test
    fun `lower boundary of each band maps to that band`() {
        bandBoundaries.forEach { (band, bounds) ->
            assertEquals(
                "lower bound ${bounds.first} should map to B$band",
                band,
                EarfcnBandTable.earfcnToBand(bounds.first)
            )
        }
    }

    @Test
    fun `upper boundary of each band maps to that band`() {
        bandBoundaries.forEach { (band, bounds) ->
            assertEquals(
                "upper bound ${bounds.second} should map to B$band",
                band,
                EarfcnBandTable.earfcnToBand(bounds.second)
            )
        }
    }

    @Test
    fun `typical Japanese carrier EARFCNs map to expected bands`() {
        assertEquals(1, EarfcnBandTable.earfcnToBand(75))       // B1 (2.1 GHz)
        assertEquals(3, EarfcnBandTable.earfcnToBand(1850))     // B3 (1.8 GHz)
        assertEquals(8, EarfcnBandTable.earfcnToBand(3750))     // B8 (900 MHz)
        assertEquals(19, EarfcnBandTable.earfcnToBand(6100))    // B19 (800 MHz)
        assertEquals(28, EarfcnBandTable.earfcnToBand(9560))    // B28 (700 MHz)
        assertEquals(41, EarfcnBandTable.earfcnToBand(40340))   // B41 (2.5 GHz TDD)
        assertEquals(42, EarfcnBandTable.earfcnToBand(42590))   // B42 (3.5 GHz TDD)
    }

    @Test
    fun `negative earfcn returns null`() {
        assertNull(EarfcnBandTable.earfcnToBand(-1))
    }

    @Test
    fun `earfcn in gap between band 5 and band 7 returns null`() {
        // 2650..2749 is band 6 (not supported)
        assertNull(EarfcnBandTable.earfcnToBand(2650))
        assertNull(EarfcnBandTable.earfcnToBand(2749))
    }

    @Test
    fun `earfcn in gap between band 8 and band 11 returns null`() {
        // 3800..4749 covers bands 9/10 (not supported)
        assertNull(EarfcnBandTable.earfcnToBand(3800))
        assertNull(EarfcnBandTable.earfcnToBand(4749))
    }

    @Test
    fun `earfcn in gap between band 11 and band 12 returns null`() {
        // 4950..5009 is unallocated
        assertNull(EarfcnBandTable.earfcnToBand(4950))
        assertNull(EarfcnBandTable.earfcnToBand(5009))
    }

    @Test
    fun `earfcn in gap between band 13 and band 17 returns null`() {
        // 5280..5729 covers bands 14/17-gap (not supported)
        assertNull(EarfcnBandTable.earfcnToBand(5280))
        assertNull(EarfcnBandTable.earfcnToBand(5729))
    }

    @Test
    fun `earfcn in gap between band 21 and band 25 returns null`() {
        // 6600..8039 covers bands 22-24 (not supported)
        assertNull(EarfcnBandTable.earfcnToBand(6600))
        assertNull(EarfcnBandTable.earfcnToBand(8039))
    }

    @Test
    fun `earfcn in gap between band 26 and band 28 returns null`() {
        // 9040..9209 is band 27 (not supported)
        assertNull(EarfcnBandTable.earfcnToBand(9040))
        assertNull(EarfcnBandTable.earfcnToBand(9209))
    }

    @Test
    fun `earfcn between fdd block and tdd block returns null`() {
        // 9660..37749 covers bands 29-37 (not supported)
        assertNull(EarfcnBandTable.earfcnToBand(9660))
        assertNull(EarfcnBandTable.earfcnToBand(36000)) // band 33 start
        assertNull(EarfcnBandTable.earfcnToBand(37749))
    }

    @Test
    fun `earfcn above band 43 returns null`() {
        assertNull(EarfcnBandTable.earfcnToBand(45590))
        assertNull(EarfcnBandTable.earfcnToBand(65535))
    }
}
