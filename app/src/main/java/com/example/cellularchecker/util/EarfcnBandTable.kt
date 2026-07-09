package com.example.cellularchecker.util

/**
 * Maps an LTE downlink EARFCN to its E-UTRA operating band number, based on the
 * DL EARFCN (N_DL) ranges in 3GPP TS 36.101 Table 5.7.3-1.
 *
 * Only bands relevant to this app are covered (see [ranges]); any EARFCN outside
 * these ranges returns null.
 */
object EarfcnBandTable {

    private data class BandRange(val band: Int, val firstEarfcn: Int, val lastEarfcn: Int)

    // DL EARFCN ranges per 3GPP TS 36.101 Table 5.7.3-1 (N_Offs-DL .. next band offset - 1)
    private val ranges = listOf(
        BandRange(1, 0, 599),
        BandRange(2, 600, 1199),
        BandRange(3, 1200, 1949),
        BandRange(4, 1950, 2399),
        BandRange(5, 2400, 2649),
        BandRange(7, 2750, 3449),
        BandRange(8, 3450, 3799),
        BandRange(11, 4750, 4949),
        BandRange(12, 5010, 5179),
        BandRange(13, 5180, 5279),
        BandRange(17, 5730, 5849),
        BandRange(18, 5850, 5999),
        BandRange(19, 6000, 6149),
        BandRange(20, 6150, 6449),
        BandRange(21, 6450, 6599),
        BandRange(25, 8040, 8689),
        BandRange(26, 8690, 9039),
        BandRange(28, 9210, 9659),
        BandRange(38, 37750, 38249),
        BandRange(39, 38250, 38649),
        BandRange(40, 38650, 39649),
        BandRange(41, 39650, 41589),
        BandRange(42, 41590, 43589),
        BandRange(43, 43590, 45589)
    )

    /**
     * Returns the E-UTRA band number for the given DL EARFCN,
     * or null if the EARFCN does not fall in any supported band.
     */
    fun earfcnToBand(earfcn: Int): Int? =
        ranges.firstOrNull { earfcn in it.firstEarfcn..it.lastEarfcn }?.band
}
