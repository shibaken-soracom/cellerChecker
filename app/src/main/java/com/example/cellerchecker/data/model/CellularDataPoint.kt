package com.example.cellerchecker.data.model

data class CellularDataPoint(
    val timestamp: String,
    val latitude: Double,
    val longitude: Double,
    val rsrp: Int,
    val rsrq: Int,
    val status: String
) {
    fun toCsvRow(): String {
        return "$timestamp,$latitude,$longitude,$rsrp,$rsrq,$status"
    }
}
