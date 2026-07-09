package com.example.cellularchecker.data.logging

import android.content.Context
import com.example.cellularchecker.data.model.CellularDataPoint
import com.example.cellularchecker.data.model.NeighborCellInfo
import java.io.File
import java.io.FileWriter
import java.io.IOException

class CSVLogger(private val context: Context) {
    private val fileName = "cell_logs.csv"
    private val header = "timestamp,latitude,longitude,carrier,ci,enb,cid,tac,pci,bw,earfcn,rssi,rsrp,rsrq,snr,cqi,ta,ping_status,ping_rtt,status,network_type,nci,gnb,trigger"
    private val neighborFileName = "neighbor_cells.csv"

    fun logDataPoint(dataPoint: CellularDataPoint) {
        val file = File(context.getExternalFilesDir(null), fileName)
        val fileExists = file.exists()

        try {
            FileWriter(file, true).use { writer ->
                if (!fileExists) {
                    writer.append(header).append("\n")
                }
                writer.append(dataPoint.toCsvRow()).append("\n")
            }
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    fun logNeighborCells(neighbors: List<NeighborCellInfo>) {
        if (neighbors.isEmpty()) return
        val file = File(context.getExternalFilesDir(null), neighborFileName)
        val fileExists = file.exists()

        try {
            FileWriter(file, true).use { writer ->
                if (!fileExists) {
                    writer.append(NeighborCellInfo.CSV_HEADER).append("\n")
                }
                neighbors.forEach { neighbor ->
                    writer.append(neighbor.toCsvRow()).append("\n")
                }
            }
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }

    fun clearLogs() {
        val file = File(context.getExternalFilesDir(null), fileName)
        try {
            // Overwrite with just the header
            FileWriter(file, false).use { writer ->
                writer.append(header).append("\n")
            }
        } catch (e: IOException) {
            e.printStackTrace()
        }
        // The neighbor log is recreated (with header) on the next write
        val neighborFile = File(context.getExternalFilesDir(null), neighborFileName)
        if (neighborFile.exists()) {
            neighborFile.delete()
        }
    }

    fun getLogFile(): File {
        return File(context.getExternalFilesDir(null), fileName)
    }

    fun getNeighborLogFile(): File {
        return File(context.getExternalFilesDir(null), neighborFileName)
    }
}
