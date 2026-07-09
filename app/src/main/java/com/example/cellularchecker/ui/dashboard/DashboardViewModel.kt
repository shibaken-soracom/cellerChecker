package com.example.cellularchecker.ui.dashboard

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cellularchecker.data.export.GeoJsonExporter
import com.example.cellularchecker.data.export.KmlExporter
import com.example.cellularchecker.data.logging.CSVLogger
import com.example.cellularchecker.data.model.CellularDataPoint
import com.example.cellularchecker.data.repository.TrackingRepository
import com.example.cellularchecker.data.settings.SettingsRepository
import com.example.cellularchecker.service.TrackingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

enum class ExportFormat(val label: String, val mimeType: String) {
    CSV("CSV", "text/csv"),
    GEOJSON("GeoJSON", "application/geo+json"),
    KML("KML", "application/vnd.google-earth.kml+xml")
}

class DashboardViewModel : ViewModel() {

    val currentDataPoint = TrackingRepository.currentDataPoint
    val neighborCells = TrackingRepository.neighborCells
    val isServiceRunning = TrackingRepository.isServiceRunning
    val unifiedSendStatus = TrackingRepository.unifiedSendStatus
    val airState = TrackingRepository.airState

    private val _recentLogs = MutableStateFlow<List<CellularDataPoint>>(emptyList())
    val recentLogs: StateFlow<List<CellularDataPoint>> = _recentLogs.asStateFlow()

    private val _mapLogs = MutableStateFlow<List<CellularDataPoint>>(emptyList())
    val mapLogs: StateFlow<List<CellularDataPoint>> = _mapLogs.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun loadRecentLogs(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            _recentLogs.value = readLoggedPoints(context, limit = 20).reversed()
        }
    }

    fun loadMapLogs(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            _mapLogs.value = readLoggedPoints(context, limit = 500)
        }
    }

    fun startTracking(context: Context) {
        ContextCompat.startForegroundService(context, Intent(context, TrackingService::class.java))
    }

    // stopService (not an ACTION_STOP intent) so a stopped service is never
    // momentarily started just to stop it; onDestroy performs the full teardown.
    fun stopTracking(context: Context) {
        context.stopService(Intent(context, TrackingService::class.java))
    }

    fun refreshStatus(context: Context) {
        // startService on a stopped service would start it — refresh only applies
        // to a running service.
        if (!TrackingRepository.isServiceRunning.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            val intent = Intent(context, TrackingService::class.java).apply {
                action = TrackingService.ACTION_REFRESH
            }
            context.startService(intent)
            // Small delay to simulate loading/feedback
            kotlinx.coroutines.delay(1000)
            _isRefreshing.value = false
        }
    }

    fun setUnifiedEndpointEnabled(context: Context, enabled: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            SettingsRepository.setUnifiedEndpointEnabled(context, enabled)
        }
    }

    fun clearLogs(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            CSVLogger(context).clearLogs()
            loadRecentLogs(context)
        }
    }

    fun exportLogs(context: Context, format: ExportFormat = ExportFormat.CSV) {
        viewModelScope.launch(Dispatchers.IO) {
            val logger = CSVLogger(context)
            val csvFile = logger.getLogFile()
            if (!csvFile.exists()) return@launch
            val prefix = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
            val dir = context.getExternalFilesDir(null)!!
            val files = when (format) {
                ExportFormat.CSV -> {
                    val main = csvFile.copyTo(File(dir, "${prefix}_cell_logs.csv"), overwrite = true)
                    val neighbor = logger.getNeighborLogFile().takeIf { it.exists() }
                        ?.copyTo(File(dir, "${prefix}_neighbor_cells.csv"), overwrite = true)
                    listOfNotNull(main, neighbor)
                }
                ExportFormat.GEOJSON -> listOf(
                    File(dir, "${prefix}_cell_logs.geojson")
                        .apply { writeText(GeoJsonExporter.export(readLoggedPoints(context))) }
                )
                ExportFormat.KML -> listOf(
                    File(dir, "${prefix}_cell_logs.kml")
                        .apply { writeText(KmlExporter.export(readLoggedPoints(context))) }
                )
            }
            withContext(Dispatchers.Main) {
                shareFiles(context, files, format.mimeType)
            }
        }
    }

    private fun shareFiles(context: Context, files: List<File>, mimeType: String) {
        val uris = ArrayList(
            files.map { file ->
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }
        )
        val intent = if (uris.size > 1) {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = mimeType
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uris.first())
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Export Logs"))
    }

    private fun readLoggedPoints(context: Context, limit: Int = Int.MAX_VALUE): List<CellularDataPoint> {
        val file = CSVLogger(context).getLogFile()
        if (!file.exists()) return emptyList()
        return try {
            file.readLines()
                .drop(1)
                .takeLast(limit)
                .mapNotNull { line -> CellularDataPoint.fromCsvRow(line) }
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}
