package com.example.cellularchecker.data.network

import android.util.Log
import com.example.cellularchecker.data.model.CellularDataPoint
import com.example.cellularchecker.data.repository.AirNetworkState
import com.example.cellularchecker.data.repository.TrackingRepository
import com.example.cellularchecker.data.repository.UnifiedSendStatus
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Posts data points as JSON to the SORACOM Unified Endpoint (http://uni.soracom.io).
 *
 * The endpoint is only reachable over the SORACOM Air cellular network, so requests
 * go through [CellularNetworkMonitor]'s cellular-bound client, and are only attempted
 * while the monitor has confirmed the line is Air.
 *
 * Failed/unsendable payloads are kept in an in-memory FIFO queue (bounded at
 * [MAX_QUEUE_SIZE], oldest dropped first) and flushed in order on the next submit.
 * The queue is intentionally not persisted: the CSV file remains the complete record.
 */
class UnifiedEndpointSender(private val networkMonitor: CellularNetworkMonitor) {

    private val queue = ArrayDeque<String>()
    private val mutex = Mutex()

    /**
     * Enqueues the data point and flushes the queue in order. Sends are serialized
     * by [mutex], so concurrent submits cannot reorder payloads.
     */
    suspend fun submit(dataPoint: CellularDataPoint) {
        mutex.withLock {
            while (queue.size >= MAX_QUEUE_SIZE) queue.removeFirst()
            queue.addLast(dataPoint.toUnifiedJson())
            flushLocked()
        }
    }

    private fun flushLocked() {
        // Only send over a confirmed SORACOM Air network: off-Air (Wi-Fi only,
        // airplane mode, non-SORACOM SIM, still checking) the endpoint is
        // unreachable, so keep payloads queued without paying a connect timeout.
        val http = networkMonitor.httpClient
        if (http == null || TrackingRepository.airState.value != AirNetworkState.AIR) {
            reportStatus(success = false)
            return
        }
        while (queue.isNotEmpty()) {
            val sent = try {
                val request = Request.Builder()
                    .url(ENDPOINT_URL)
                    .post(queue.first().toRequestBody(JSON_MEDIA_TYPE))
                    .build()
                http.newCall(request).execute().use { response ->
                    response.code == 200 || response.code == 204
                }
            } catch (e: Exception) {
                Log.w(TAG, "Unified Endpoint send failed: ${e.message}")
                false
            }
            if (!sent) {
                reportStatus(success = false)
                return
            }
            queue.removeFirst()
        }
        reportStatus(success = true)
    }

    private fun reportStatus(success: Boolean) {
        TrackingRepository.updateUnifiedSendStatus(
            UnifiedSendStatus(
                success = success,
                timestamp = LocalDateTime.now().format(TIME_FORMAT),
                queuedCount = queue.size
            )
        )
    }

    companion object {
        private const val TAG = "UnifiedEndpointSender"
        private const val ENDPOINT_URL = "http://uni.soracom.io/"
        private const val MAX_QUEUE_SIZE = 500
        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
        private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss")
    }
}

// Keys mirror the CSV header in CSVLogger; null fields are omitted entirely.
internal fun CellularDataPoint.toUnifiedJson(): String {
    val json = JSONObject()
    json.put("timestamp", timestamp)
    latitude?.let { json.put("latitude", it) }
    longitude?.let { json.put("longitude", it) }
    carrierName?.let { json.put("carrier", it) }
    ci?.let { json.put("ci", it) }
    enb?.let { json.put("enb", it) }
    cid?.let { json.put("cid", it) }
    tac?.let { json.put("tac", it) }
    pci?.let { json.put("pci", it) }
    bw?.let { json.put("bw", it) }
    earfcn?.let { json.put("earfcn", it) }
    rssi?.let { json.put("rssi", it) }
    rsrp?.let { json.put("rsrp", it) }
    rsrq?.let { json.put("rsrq", it) }
    snr?.let { json.put("snr", it) }
    cqi?.let { json.put("cqi", it) }
    ta?.let { json.put("ta", it) }
    pingStatus?.let { json.put("ping_status", it) }
    pingRtt?.let { json.put("ping_rtt", it) }
    json.put("status", status)
    networkType?.let { json.put("network_type", it) }
    nci?.let { json.put("nci", it) }
    gnb?.let { json.put("gnb", it) }
    trigger?.let { json.put("trigger", it) }
    return json.toString()
}
