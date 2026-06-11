package com.example.cellerchecker.ui.dashboard

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cellerchecker.data.logging.CSVLogger
import com.example.cellerchecker.data.model.CellularDataPoint
import com.example.cellerchecker.data.repository.TrackingRepository
import com.example.cellerchecker.service.TrackingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

class DashboardViewModel : ViewModel() {

    val currentDataPoint = TrackingRepository.currentDataPoint
    val neighborCells = TrackingRepository.neighborCells
    val isServiceRunning = TrackingRepository.isServiceRunning

    private val _recentLogs = MutableStateFlow<List<CellularDataPoint>>(emptyList())
    val recentLogs: StateFlow<List<CellularDataPoint>> = _recentLogs.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    fun loadRecentLogs(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = CSVLogger(context).getLogFile()
            if (file.exists()) {
                try {
                    val lines = file.readLines()
                    if (lines.size > 1) {
                        val logs = lines.drop(1).takeLast(20)
                            .mapNotNull { line -> CellularDataPoint.fromCsvRow(line) }
                            .reversed()
                        _recentLogs.value = logs
                    } else {
                        _recentLogs.value = emptyList()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            } else {
                _recentLogs.value = emptyList()
            }
        }
    }

    fun refreshStatus(context: Context) {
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

    fun clearLogs(context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            CSVLogger(context).clearLogs()
            loadRecentLogs(context)
        }
    }

    fun exportLogs(context: Context) {
        val logger = CSVLogger(context)
        val files = listOf(logger.getLogFile(), logger.getNeighborLogFile())
            .filter { it.exists() }
        if (files.isEmpty()) return

        val uris = ArrayList(
            files.map { file ->
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }
        )
        val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "text/csv"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export Logs"))
    }
}
