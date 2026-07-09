package com.example.cellularchecker.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import com.example.cellularchecker.data.repository.AirNetworkState
import com.example.cellularchecker.data.repository.TrackingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * Single owner of the cellular Network for the service lifetime.
 *
 * Requests a Network via requestNetwork(TRANSPORT_CELLULAR) and exposes an OkHttpClient
 * bound to it (socketFactory + DNS), so cellular-only endpoints stay reachable while
 * Wi-Fi is connected. Holding the request keeps the mobile data session alive alongside
 * Wi-Fi for as long as the service runs — the price of live Air detection gating the UI.
 *
 * On every new cellular network it probes the SORACOM metadata endpoint
 * (http://metadata.soracom.io, reachable only inside the Air network) and publishes
 * the result to [TrackingRepository.airState].
 */
class CellularNetworkMonitor(context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    /** Cellular-bound client for senders; null while no cellular network is available. */
    @Volatile
    var httpClient: OkHttpClient? = null
        private set

    // Written from ConnectivityManager callbacks (main thread), read from probe/sender coroutines (IO)
    @Volatile
    private var currentNetwork: Network? = null

    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var probeScope: CoroutineScope? = null
    private var probeJob: Job? = null

    /** Requests a cellular network and holds it until [stop]. Idempotent. */
    fun start() {
        synchronized(this) {
            if (networkCallback != null) return
            probeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    synchronized(this@CellularNetworkMonitor) {
                        currentNetwork = network
                        httpClient = buildClient(network, SEND_TIMEOUT_SEC)
                        TrackingRepository.updateAirState(AirNetworkState.CHECKING)
                        probeJob?.cancel()
                        probeJob = probeScope?.launch { probe(network) }
                    }
                }

                override fun onLost(network: Network) {
                    synchronized(this@CellularNetworkMonitor) {
                        if (currentNetwork == network) {
                            currentNetwork = null
                            httpClient = null
                            probeJob?.cancel()
                            TrackingRepository.updateAirState(AirNetworkState.NO_CELLULAR)
                        }
                    }
                }
            }
            try {
                val request = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                connectivityManager.requestNetwork(request, callback)
                networkCallback = callback
            } catch (e: SecurityException) {
                Log.e(TAG, "requestNetwork(TRANSPORT_CELLULAR) failed", e)
            }
        }
    }

    /** Releases the cellular network request and resets the Air state. */
    fun stop() {
        synchronized(this) {
            networkCallback?.let {
                try {
                    connectivityManager.unregisterNetworkCallback(it)
                } catch (e: IllegalArgumentException) {
                    // Already unregistered
                }
            }
            networkCallback = null
            currentNetwork = null
            httpClient = null
            probeScope?.cancel()
            probeScope = null
            probeJob = null
            TrackingRepository.updateAirState(AirNetworkState.NO_CELLULAR)
        }
    }

    private suspend fun probe(network: Network) {
        val client = buildClient(network, PROBE_TIMEOUT_SEC)
        var state = AirNetworkState.NOT_AIR
        for (attempt in 1..PROBE_ATTEMPTS) {
            try {
                val request = Request.Builder().url(METADATA_URL).build()
                client.newCall(request).execute().use { response ->
                    state = classifyProbe(response.code, response.body?.string().orEmpty())
                }
                break // got an HTTP response — classification is final
            } catch (e: Exception) {
                // The data path may not be usable right after onAvailable; retry
                // before concluding the network is not Air.
                Log.w(TAG, "Air probe attempt $attempt failed: ${e.message}")
                if (attempt < PROBE_ATTEMPTS) delay(PROBE_RETRY_DELAY_MS)
            }
        }
        synchronized(this) {
            // Stale guard: only publish for the network we probed
            if (currentNetwork == network) {
                TrackingRepository.updateAirState(state)
            }
        }
    }

    private fun buildClient(network: Network, timeoutSec: Long): OkHttpClient =
        OkHttpClient.Builder()
            .socketFactory(network.socketFactory)
            .dns(object : Dns {
                override fun lookup(hostname: String): List<InetAddress> =
                    network.getAllByName(hostname).toList()
            })
            .connectTimeout(timeoutSec, TimeUnit.SECONDS)
            .readTimeout(timeoutSec, TimeUnit.SECONDS)
            .writeTimeout(timeoutSec, TimeUnit.SECONDS)
            .build()

    companion object {
        private const val TAG = "CellularNetworkMonitor"
        private const val METADATA_URL = "http://metadata.soracom.io/v1/subscriber"
        private const val SEND_TIMEOUT_SEC = 10L
        private const val PROBE_TIMEOUT_SEC = 5L
        private const val PROBE_ATTEMPTS = 3
        private const val PROBE_RETRY_DELAY_MS = 2_000L
    }
}

// AIR only when the body proves SORACOM answered: the subscriber JSON, or the platform
// error returned when the metadata service is disabled for the SIM group. Any other
// response (captive portal, DNS-hijacking middlebox) must classify as NOT_AIR.
internal fun classifyProbe(code: Int, body: String): AirNetworkState = when {
    code == 200 && body.contains("\"imsi\"") -> AirNetworkState.AIR
    body.contains("Subscriber is not configured") -> AirNetworkState.AIR
    else -> AirNetworkState.NOT_AIR
}
