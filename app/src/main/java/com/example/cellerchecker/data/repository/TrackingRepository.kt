package com.example.cellerchecker.data.repository

import com.example.cellerchecker.data.model.CellularDataPoint
import com.example.cellerchecker.data.model.NeighborCellInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object TrackingRepository {
    private val _currentDataPoint = MutableStateFlow<CellularDataPoint?>(null)
    val currentDataPoint: StateFlow<CellularDataPoint?> = _currentDataPoint.asStateFlow()

    private val _neighborCells = MutableStateFlow<List<NeighborCellInfo>>(emptyList())
    val neighborCells: StateFlow<List<NeighborCellInfo>> = _neighborCells.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    fun updateDataPoint(dataPoint: CellularDataPoint) {
        _currentDataPoint.value = dataPoint
    }

    fun updateNeighborCells(neighbors: List<NeighborCellInfo>) {
        _neighborCells.value = neighbors
    }

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
    }
}
