package com.example.cellularchecker.data.model

data class CellularDataPoint(
    val timestamp: String,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val carrierName: String? = null,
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
    val pingStatus: String? = null,
    val pingRtt: String? = null,
    val status: String,
    // Appended to the end of the CSV row for backward compatibility
    val networkType: String? = null,
    val nci: Long? = null,
    val gnb: Long? = null,
    val trigger: String? = null
) {
    fun toCsvRow(): String {
        return listOf(
            timestamp,
            latitude ?: "",
            longitude ?: "",
            carrierName ?: "",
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
            pingStatus ?: "",
            pingRtt ?: "",
            status,
            networkType ?: "",
            nci ?: "",
            gnb ?: "",
            trigger ?: ""
        ).joinToString(",") { escapeCsvField(it.toString()) }
    }

    companion object {
        const val COLUMN_COUNT = 24

        // Rows written before the network_type/nci/gnb/trigger columns were added
        const val LEGACY_COLUMN_COUNT = 20

        const val NETWORK_TYPE_LTE = "LTE"
        const val NETWORK_TYPE_NR_NSA = "NR-NSA"
        const val NETWORK_TYPE_NR_SA = "NR-SA"

        const val TRIGGER_PERIODIC = "periodic"
        const val TRIGGER_CELL_CHANGE = "cell_change"
        const val TRIGGER_SERVICE_CHANGE = "service_change"

        fun fromCsvRow(line: String): CellularDataPoint? {
            val parts = splitCsvLine(line)
            if (parts.size < LEGACY_COLUMN_COUNT) return null
            return CellularDataPoint(
                timestamp = parts[0],
                latitude = parts[1].toDoubleOrNull(),
                longitude = parts[2].toDoubleOrNull(),
                carrierName = parts[3].ifEmpty { null },
                ci = parts[4].toIntOrNull(),
                enb = parts[5].toIntOrNull(),
                cid = parts[6].toIntOrNull(),
                tac = parts[7].toIntOrNull(),
                pci = parts[8].toIntOrNull(),
                bw = parts[9].toIntOrNull(),
                earfcn = parts[10].toIntOrNull(),
                rssi = parts[11].toIntOrNull(),
                rsrp = parts[12].toIntOrNull(),
                rsrq = parts[13].toIntOrNull(),
                snr = parts[14].toDoubleOrNull(),
                cqi = parts[15].toIntOrNull(),
                ta = parts[16].toIntOrNull(),
                pingStatus = parts[17].ifEmpty { null },
                pingRtt = parts[18].ifEmpty { null },
                status = parts[19],
                // Columns 21-24 are absent in legacy rows — fall back to null
                networkType = parts.getOrNull(20)?.ifEmpty { null },
                nci = parts.getOrNull(21)?.toLongOrNull(),
                gnb = parts.getOrNull(22)?.toLongOrNull(),
                trigger = parts.getOrNull(23)?.ifEmpty { null }
            )
        }

        private fun escapeCsvField(value: String): String {
            return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
                "\"" + value.replace("\"", "\"\"") + "\""
            } else {
                value
            }
        }

        private fun splitCsvLine(line: String): List<String> {
            val fields = mutableListOf<String>()
            val current = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val c = line[i]
                when {
                    inQuotes && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> {
                        current.append('"')
                        i++
                    }
                    c == '"' -> inQuotes = !inQuotes
                    c == ',' && !inQuotes -> {
                        fields.add(current.toString())
                        current.clear()
                    }
                    else -> current.append(c)
                }
                i++
            }
            fields.add(current.toString())
            return fields
        }
    }
}
