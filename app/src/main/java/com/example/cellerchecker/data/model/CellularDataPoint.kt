package com.example.cellerchecker.data.model

data class CellularDataPoint(
    val timestamp: String,
    val latitude: Double,
    val longitude: Double,
    val ci: Int? = null,
    val enb: Int? = null,
    val cid: Int? = null,
    val tac: Int? = null,
    val pci: Int? = null,
    val bw: Int? = null,
    val earfcn: Int? = null,
    val rssi: Int? = null,
    val rsrp: Int? = null,
    val rsrq: Int? = null,
    val snr: Double? = null,
    val cqi: Int? = null,
    val ta: Int? = null,
    val status: String
) {
    fun toCsvRow(): String {
        return listOf(
            timestamp,
            latitude,
            longitude,
            ci ?: "",
            enb ?: "",
            cid ?: "",
            tac ?: "",
            pci ?: "",
            bw ?: "",
            earfcn ?: "",
            rssi ?: "",
            rsrp ?: "",
            rsrq ?: "",
            snr ?: "",
            cqi ?: "",
            ta ?: "",
            status
        ).joinToString(",")
    }
}
