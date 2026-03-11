package com.example.cellerchecker.data.repository

import com.example.cellerchecker.data.model.CellularDataPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object TrackingRepository {
    private val _currentDataPoint = MutableStateFlow<CellularDataPoint?>(null)
    val currentDataPoint: StateFlow<CellularDataPoint?> = _currentDataPoint.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    fun updateDataPoint(dataPoint: CellularDataPoint) {
        _currentDataPoint.value = dataPoint
    }

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
    }
}
