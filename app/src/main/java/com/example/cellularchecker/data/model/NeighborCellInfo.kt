package com.example.cellularchecker.data.model

/**
 * A non-registered (neighbor) LTE cell observed at the same instant as a main
 * [CellularDataPoint] row. timestamp/latitude/longitude are copied from the main
 * row so the two CSV files can be joined offline.
 */
data class NeighborCellInfo(
    val timestamp: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val pci: Int? = null,
    val earfcn: Int? = null,
    val band: Int? = null,
    val rsrp: Int? = null,
    val rsrq: Int? = null
) {
    fun toCsvRow(): String {
        return listOf(
            timestamp,
            latitude ?: "",
            longitude ?: "",
            pci ?: "",
            earfcn ?: "",
            band ?: "",
            rsrp ?: "",
            rsrq ?: ""
        ).joinToString(",")
    }

    companion object {
        const val CSV_HEADER = "timestamp,latitude,longitude,pci,earfcn,band,rsrp,rsrq"
    }
}
