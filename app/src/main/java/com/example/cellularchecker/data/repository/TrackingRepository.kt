package com.example.cellularchecker.data.repository

import com.example.cellularchecker.data.model.CellularDataPoint
import com.example.cellularchecker.data.model.NeighborCellInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UnifiedSendStatus(
    val success: Boolean,
    val timestamp: String,
    val queuedCount: Int
)

/**
 * Whether the current cellular network is a SORACOM Air line, determined by probing
 * the metadata endpoint (see CellularNetworkMonitor). Gates the Unified Endpoint
 * toggle in the UI and the sender's flush.
 */
enum class AirNetworkState { NO_CELLULAR, CHECKING, AIR, NOT_AIR }

object TrackingRepository {
    private val _currentDataPoint = MutableStateFlow<CellularDataPoint?>(null)
    val currentDataPoint: StateFlow<CellularDataPoint?> = _currentDataPoint.asStateFlow()

    private val _neighborCells = MutableStateFlow<List<NeighborCellInfo>>(emptyList())
    val neighborCells: StateFlow<List<NeighborCellInfo>> = _neighborCells.asStateFlow()

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _unifiedSendStatus = MutableStateFlow<UnifiedSendStatus?>(null)
    val unifiedSendStatus: StateFlow<UnifiedSendStatus?> = _unifiedSendStatus.asStateFlow()

    private val _airState = MutableStateFlow(AirNetworkState.NO_CELLULAR)
    val airState: StateFlow<AirNetworkState> = _airState.asStateFlow()

    fun updateDataPoint(dataPoint: CellularDataPoint) {
        _currentDataPoint.value = dataPoint
    }

    fun updateNeighborCells(neighbors: List<NeighborCellInfo>) {
        _neighborCells.value = neighbors
    }

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
    }

    fun updateUnifiedSendStatus(status: UnifiedSendStatus) {
        _unifiedSendStatus.value = status
    }

    fun updateAirState(state: AirNetworkState) {
        _airState.value = state
    }
}
