package com.example.cellularchecker.service

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.telephony.*
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.cellularchecker.MainActivity
import com.example.cellularchecker.R
import com.example.cellularchecker.data.logging.CSVLogger
import com.example.cellularchecker.data.model.CellularDataPoint
import com.example.cellularchecker.data.model.NeighborCellInfo
import com.example.cellularchecker.data.network.CellularNetworkMonitor
import com.example.cellularchecker.data.network.UnifiedEndpointSender
import com.example.cellularchecker.data.repository.TrackingRepository
import com.example.cellularchecker.data.settings.SettingsRepository
import com.example.cellularchecker.util.EarfcnBandTable
import com.google.android.gms.location.*
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.BufferedReader
import java.io.InputStreamReader
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class TrackingService : Service() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var telephonyManager: TelephonyManager
    private lateinit var logger: CSVLogger
    private lateinit var cellularMonitor: CellularNetworkMonitor
    private lateinit var unifiedSender: UnifiedEndpointSender

    // Synchronous gate for the logging hot path, kept in sync with the DataStore setting
    private val unifiedEndpointEnabled = MutableStateFlow(false)

    // currentMetrics is mutated from both serviceScope (IO) and telephony callbacks (main thread)
    private val metricsLock = Any()
    private var currentMetrics = CellularDataPoint(
        timestamp = "",
        status = "Disconnected"
    )

    // Latest cell info snapshot, written from telephony callbacks (main thread)
    // and read from the collection loop (IO)
    private val cellInfoLock = Any()
    private var latestCellInfoList: List<CellInfo> = emptyList()

    // Event-log debounce state, guarded by metricsLock (detection runs inside the synchronized block)
    private var lastCellChangeLogMs = Long.MIN_VALUE / 2
    private var lastServiceChangeLogMs = Long.MIN_VALUE / 2

    // True while the device is anchored on LTE with an NR secondary cell (5G NSA / EN-DC).
    // Written from telephony callbacks (main thread), read from serviceScope (IO).
    @Volatile
    private var nrNsaConnected = false

    private val NOTIFICATION_ID = 1
    private val CHANNEL_ID = "tracking_channel"

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        logger = CSVLogger(this)
        // The monitor runs for the whole service lifetime (not just while the toggle
        // is on) because its Air detection also gates the toggle in the dashboard.
        cellularMonitor = CellularNetworkMonitor(this)
        cellularMonitor.start()
        unifiedSender = UnifiedEndpointSender(cellularMonitor)
        serviceScope.launch {
            SettingsRepository.unifiedEndpointEnabled(applicationContext).collect { enabled ->
                unifiedEndpointEnabled.value = enabled
            }
        }

        createNotificationChannel()

        val notification = createNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            startForeground(NOTIFICATION_ID, notification, type)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        setupTelephonyCallback()
        startDataCollectionLoop()
        TrackingRepository.setServiceRunning(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_REFRESH) {
            serviceScope.launch {
                collectData(logToCsv = false)
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun updateMetrics(transform: (CellularDataPoint) -> CellularDataPoint): CellularDataPoint {
        var eventTrigger: String? = null
        val updated = synchronized(metricsLock) {
            val previous = currentMetrics
            currentMetrics = transform(previous)
            eventTrigger = detectEventTrigger(previous, currentMetrics)
            currentMetrics
        }
        TrackingRepository.updateDataPoint(updated)
        // CSV I/O must not run on the caller's thread (telephony callbacks fire on main)
        eventTrigger?.let { trigger ->
            val eventRow = updated.copy(
                timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME),
                trigger = trigger
            )
            serviceScope.launch {
                logger.logDataPoint(eventRow)
                maybeSendToUnifiedEndpoint(eventRow)
            }
        }
        return updated
    }

    // Mirrors every logged CSV row to the Unified Endpoint when the toggle is on.
    // Launched separately so a slow send (up to the HTTP timeout per queued row)
    // never delays the collection loop; the sender's mutex keeps queue order.
    private fun maybeSendToUnifiedEndpoint(dataPoint: CellularDataPoint) {
        if (unifiedEndpointEnabled.value) {
            serviceScope.launch { unifiedSender.submit(dataPoint) }
        }
    }

    /**
     * Detects loggable events by comparing the previous and updated metrics.
     * Must be called while holding [metricsLock]. Returns the trigger to log, or null.
     *
     * - status string change -> service_change (covers attach/detach, including ci value -> null)
     * - registered ci change between two non-null values -> cell_change (handover);
     *   null -> value is the initial attach at service start and is intentionally excluded
     *
     * Each trigger type is debounced to at most one event per [EVENT_DEBOUNCE_MS].
     */
    private fun detectEventTrigger(previous: CellularDataPoint, updated: CellularDataPoint): String? {
        val now = SystemClock.elapsedRealtime()
        if (previous.status != updated.status) {
            if (now - lastServiceChangeLogMs >= EVENT_DEBOUNCE_MS) {
                lastServiceChangeLogMs = now
                return CellularDataPoint.TRIGGER_SERVICE_CHANGE
            }
            return null
        }
        if (previous.ci != null && updated.ci != null && previous.ci != updated.ci) {
            if (now - lastCellChangeLogMs >= EVENT_DEBOUNCE_MS) {
                lastCellChangeLogMs = now
                return CellularDataPoint.TRIGGER_CELL_CHANGE
            }
        }
        return null
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Cellular Tracking Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("CellularChecker Active")
            .setContentText("Recording detailed LTE metrics...")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun setupTelephonyCallback() {
        val executor = ContextCompat.getMainExecutor(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            telephonyManager.registerTelephonyCallback(
                executor,
                object : TelephonyCallback(),
                    TelephonyCallback.CellInfoListener,
                    TelephonyCallback.ServiceStateListener,
                    TelephonyCallback.DisplayInfoListener {
                    override fun onCellInfoChanged(cellInfo: MutableList<CellInfo>) {
                        updateDetailedMetrics(cellInfo)
                    }

                    override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                        val nsa = when (telephonyDisplayInfo.overrideNetworkType) {
                            TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA,
                            TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_ADVANCED -> true
                            else -> false
                        }
                        onNrNsaStateChanged(nsa)
                    }

                    override fun onServiceStateChanged(serviceState: ServiceState) {
                        val status = when (serviceState.state) {
                            ServiceState.STATE_IN_SERVICE -> "In Service"
                            ServiceState.STATE_OUT_OF_SERVICE -> "No Service"
                            ServiceState.STATE_EMERGENCY_ONLY -> "Emergency Only"
                            ServiceState.STATE_POWER_OFF -> "Power Off"
                            else -> "Unknown"
                        }

                        if (status != "In Service") {
                            resetCellularMetrics { status }
                        } else {
                            updateMetrics {
                                it.copy(
                                    status = status,
                                    carrierName = telephonyManager.networkOperatorName
                                )
                            }
                        }
                    }
                }
            )
        } else {
            val listener = object : PhoneStateListener() {
                override fun onCellInfoChanged(cellInfo: MutableList<CellInfo>?) {
                    cellInfo?.let { updateDetailedMetrics(it) }
                }

                // API 30 NSA detection (requires READ_PHONE_STATE, which onboarding grants)
                @RequiresApi(Build.VERSION_CODES.R)
                override fun onDisplayInfoChanged(telephonyDisplayInfo: TelephonyDisplayInfo) {
                    @Suppress("DEPRECATION")
                    val nsa = when (telephonyDisplayInfo.overrideNetworkType) {
                        TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA,
                        TelephonyDisplayInfo.OVERRIDE_NETWORK_TYPE_NR_NSA_MMWAVE -> true
                        else -> false
                    }
                    onNrNsaStateChanged(nsa)
                }

                override fun onServiceStateChanged(serviceState: ServiceState?) {
                    // API 29 NSA detection (best effort): nrState is not exposed through any
                    // public API on Q, so parse ServiceState#toString(). If the token is
                    // missing the connection is simply treated as plain LTE.
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R && serviceState != null) {
                        onNrNsaStateChanged(serviceState.toString().contains("nrState=CONNECTED"))
                    }

                    val status = serviceState?.let {
                        when (it.state) {
                            ServiceState.STATE_IN_SERVICE -> "In Service"
                            ServiceState.STATE_OUT_OF_SERVICE -> "No Service"
                            else -> "Unknown"
                        }
                    } ?: "Unknown"

                    if (status != "In Service") {
                        resetCellularMetrics { status }
                    } else {
                        updateMetrics {
                            it.copy(
                                status = status,
                                carrierName = telephonyManager.networkOperatorName
                            )
                        }
                    }
                }
            }
            var events = PhoneStateListener.LISTEN_CELL_INFO or PhoneStateListener.LISTEN_SERVICE_STATE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                events = events or PhoneStateListener.LISTEN_DISPLAY_INFO_CHANGED
            }
            telephonyManager.listen(listener, events)
        }
    }

    private fun onNrNsaStateChanged(nsa: Boolean) {
        if (nrNsaConnected == nsa) return
        nrNsaConnected = nsa
        // Re-derive the network type immediately if we are currently camped on LTE/NSA;
        // an NR-SA registration is unaffected by the display-info override.
        updateMetrics {
            when (it.networkType) {
                CellularDataPoint.NETWORK_TYPE_LTE,
                CellularDataPoint.NETWORK_TYPE_NR_NSA ->
                    it.copy(
                        networkType = if (nsa) CellularDataPoint.NETWORK_TYPE_NR_NSA
                        else CellularDataPoint.NETWORK_TYPE_LTE
                    )
                else -> it
            }
        }
    }

    private fun resetCellularMetrics(newStatus: (currentStatus: String) -> String) {
        updateMetrics {
            it.copy(
                carrierName = null,
                ci = null,
                enb = null,
                cid = null,
                pci = null,
                tac = null,
                earfcn = null,
                bw = null,
                rsrp = null,
                rsrq = null,
                rssi = null,
                snr = null,
                cqi = null,
                ta = null,
                networkType = null,
                nci = null,
                gnb = null,
                status = newStatus(it.status)
            )
        }
    }

    /**
     * Extracts non-registered (neighbor) LTE cells from a cell info snapshot.
     * timestamp/location are taken from the matching main CSV row so the two
     * log files can be joined offline. No CSV I/O here — safe to call from
     * the main-thread telephony callbacks.
     */
    private fun extractNeighborCells(
        cellInfoList: List<CellInfo>,
        timestamp: String,
        latitude: Double?,
        longitude: Double?
    ): List<NeighborCellInfo> {
        return cellInfoList.filterIsInstance<CellInfoLte>()
            .filter { !it.isRegistered }
            .mapNotNull { info ->
                val identity = info.cellIdentity
                val signal = info.cellSignalStrength
                val pci = identity.pci.takeIf { it != Int.MAX_VALUE }
                val earfcn = identity.earfcn.takeIf { it != Int.MAX_VALUE }
                // Skip entries with no identifying information at all
                if (pci == null && earfcn == null) return@mapNotNull null
                NeighborCellInfo(
                    timestamp = timestamp,
                    latitude = latitude,
                    longitude = longitude,
                    pci = pci,
                    earfcn = earfcn,
                    band = earfcn?.let { EarfcnBandTable.earfcnToBand(it) },
                    rsrp = signal.rsrp.takeIf { it != Int.MAX_VALUE },
                    rsrq = signal.rsrq.takeIf { it != Int.MAX_VALUE }
                )
            }
    }

    private fun updateDetailedMetrics(cellInfoList: List<CellInfo>) {
        synchronized(cellInfoLock) {
            latestCellInfoList = cellInfoList.toList()
        }
        // Live UI update only (no timestamp/location yet); CSV rows are built in collectData
        TrackingRepository.updateNeighborCells(
            extractNeighborCells(cellInfoList, timestamp = "", latitude = null, longitude = null)
        )

        // Prefer a registered NR cell (5G SA); otherwise fall back to LTE (incl. 5G NSA anchor).
        val registeredNr = cellInfoList.filterIsInstance<CellInfoNr>().firstOrNull { it.isRegistered }
        if (registeredNr != null) {
            updateNrMetrics(registeredNr)
            return
        }

        val registered = cellInfoList.filterIsInstance<CellInfoLte>().firstOrNull { it.isRegistered }
        if (registered == null) {
            resetCellularMetrics { current -> if (current == "In Service") "Searching..." else current }
            return
        }

        val identity = registered.cellIdentity
        val signal = registered.cellSignalStrength

        val ci = if (identity.ci != Int.MAX_VALUE && identity.ci != 0) identity.ci else null
        val pci = if (identity.pci != Int.MAX_VALUE) identity.pci else null
        val tac = if (identity.tac != Int.MAX_VALUE) identity.tac else null
        val earfcn = if (identity.earfcn != Int.MAX_VALUE) identity.earfcn else null
        val bw = if (identity.bandwidth != Int.MAX_VALUE) identity.bandwidth else null

        val enb = ci?.let { it / 256 }
        val cid = ci?.let { it % 256 }

        val rsrp = if (signal.rsrp != Int.MAX_VALUE) signal.rsrp else null
        val rsrq = if (signal.rsrq != Int.MAX_VALUE) signal.rsrq else null
        val rssi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && signal.rssi != Int.MAX_VALUE) signal.rssi else null
        // getRssnr() returns dB on API 29+ (tenth-dB only before Q, which minSdk excludes)
        val snr = if (signal.rssnr != Int.MAX_VALUE) signal.rssnr.toDouble() else null
        val cqi = if (signal.cqi != Int.MAX_VALUE) signal.cqi else null
        val ta = if (signal.timingAdvance != Int.MAX_VALUE) signal.timingAdvance else null

        updateMetrics {
            it.copy(
                carrierName = telephonyManager.networkOperatorName,
                ci = ci,
                enb = enb,
                cid = cid,
                pci = pci,
                tac = tac,
                earfcn = earfcn,
                bw = bw,
                rsrp = rsrp,
                rsrq = rsrq,
                rssi = rssi,
                snr = snr,
                cqi = cqi,
                ta = ta,
                networkType = if (nrNsaConnected) CellularDataPoint.NETWORK_TYPE_NR_NSA
                else CellularDataPoint.NETWORK_TYPE_LTE,
                nci = null,
                gnb = null,
                status = "In Service"
            )
        }
    }

    private fun updateNrMetrics(registered: CellInfoNr) {
        val identity = registered.cellIdentity as CellIdentityNr
        val signal = registered.cellSignalStrength as CellSignalStrengthNr

        val nci = if (identity.nci != CellInfo.UNAVAILABLE_LONG && identity.nci != 0L) identity.nci else null
        // gNB ID decomposition: per 3GPP TS 38.413 the gNB ID occupies a *variable* 22-32 bits
        // of the 36-bit NCI and its actual length cannot be obtained from the device. We assume
        // the common 24-bit gNB ID / 12-bit cell ID split, so gnb may be wrong on networks
        // using a different split.
        val gnb = nci?.let { it shr 12 }
        val pci = if (identity.pci != CellInfo.UNAVAILABLE) identity.pci else null
        val tac = if (identity.tac != CellInfo.UNAVAILABLE) identity.tac else null
        // NRARFCN is stored in the existing earfcn field/column
        val nrarfcn = if (identity.nrarfcn != CellInfo.UNAVAILABLE) identity.nrarfcn else null

        val ssRsrp = if (signal.ssRsrp != CellInfo.UNAVAILABLE) signal.ssRsrp else null
        val ssRsrq = if (signal.ssRsrq != CellInfo.UNAVAILABLE) signal.ssRsrq else null
        val ssSinr = if (signal.ssSinr != CellInfo.UNAVAILABLE) signal.ssSinr.toDouble() else null

        updateMetrics {
            it.copy(
                carrierName = telephonyManager.networkOperatorName,
                ci = null,
                enb = null,
                cid = null,
                pci = pci,
                tac = tac,
                earfcn = nrarfcn,
                bw = null,   // CellIdentityNr does not expose a bandwidth getter
                rsrp = ssRsrp, // SS-RSRP
                rsrq = ssRsrq, // SS-RSRQ
                rssi = null,
                snr = ssSinr,  // SS-SINR
                cqi = null,
                ta = null,
                // A registered NR cell normally means standalone 5G; some devices also report
                // the NSA secondary cell as registered, so trust the display-info override.
                networkType = if (nrNsaConnected) CellularDataPoint.NETWORK_TYPE_NR_NSA
                else CellularDataPoint.NETWORK_TYPE_NR_SA,
                nci = nci,
                gnb = gnb,
                status = "In Service"
            )
        }
    }

    private fun startDataCollectionLoop() {
        serviceScope.launch {
            while (isActive) {
                collectData(logToCsv = true)
                delay(30000)
            }
        }
    }

    private suspend fun refreshCellInfo() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return
        }
        suspendCancellableCoroutine { continuation ->
            telephonyManager.requestCellInfoUpdate(
                ContextCompat.getMainExecutor(this),
                object : TelephonyManager.CellInfoCallback() {
                    override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
                        updateDetailedMetrics(cellInfo)
                        if (continuation.isActive) continuation.resume(Unit) {}
                    }

                    override fun onError(errorCode: Int, detail: Throwable?) {
                        if (continuation.isActive) continuation.resume(Unit) {}
                    }
                }
            )
        }
    }

    private suspend fun getCurrentLocation(): Location? {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val current = suspendCancellableCoroutine<Location?> { continuation ->
            val cancellationTokenSource = CancellationTokenSource()
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellationTokenSource.token)
                .addOnSuccessListener { loc -> continuation.resume(loc) {} }
                .addOnFailureListener { continuation.resume(null) {} }
            continuation.invokeOnCancellation { cancellationTokenSource.cancel() }
        }
        if (current != null) return current
        // Fresh fix unavailable (e.g. indoors) — fall back to the last known location
        return suspendCancellableCoroutine { continuation ->
            fusedLocationClient.lastLocation
                .addOnSuccessListener { loc -> continuation.resume(loc) {} }
                .addOnFailureListener { continuation.resume(null) {} }
        }
    }

    private suspend fun measureLatency(): Pair<String, String> {
        return withContext(Dispatchers.IO) {
            try {
                val process = Runtime.getRuntime().exec("ping -c 1 -W 2 8.8.8.8")
                val reader = BufferedReader(InputStreamReader(process.inputStream))
                var line: String?
                var rtt = ""
                while (reader.readLine().also { line = it } != null) {
                    if (line!!.contains("time=")) {
                        rtt = line!!.substringAfter("time=").substringBefore(" ms")
                    }
                }
                val exitCode = process.waitFor()
                if (exitCode == 0 && rtt.isNotEmpty()) {
                    "Success" to rtt
                } else {
                    "Failure" to "—"
                }
            } catch (e: Exception) {
                "Error" to "—"
            }
        }
    }

    private suspend fun collectData(logToCsv: Boolean) {
        val location = getCurrentLocation()
        val pingResult = measureLatency()
        withTimeoutOrNull(CELL_INFO_TIMEOUT_MS) { refreshCellInfo() }

        val updated = updateMetrics {
            it.copy(
                timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME),
                latitude = location?.latitude,
                longitude = location?.longitude,
                carrierName = telephonyManager.networkOperatorName,
                pingStatus = pingResult.first,
                pingRtt = pingResult.second
            )
        }
        if (logToCsv) {
            // Tag the CSV row only — currentMetrics keeps trigger == null so that
            // event detection in updateMetrics never compares against a stale trigger
            val periodicRow = updated.copy(trigger = CellularDataPoint.TRIGGER_PERIODIC)
            logger.logDataPoint(periodicRow)
            maybeSendToUnifiedEndpoint(periodicRow)

            // Log neighbor cells observed at this instant, stamped with the same
            // timestamp/location as the main row for offline correlation.
            val cellInfoSnapshot = synchronized(cellInfoLock) { latestCellInfoList }
            val neighbors = extractNeighborCells(
                cellInfoSnapshot,
                timestamp = updated.timestamp,
                latitude = updated.latitude,
                longitude = updated.longitude
            )
            TrackingRepository.updateNeighborCells(neighbors)
            logger.logNeighborCells(neighbors)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        TrackingRepository.setServiceRunning(false)
        cellularMonitor.stop()
        serviceJob.cancel()
    }

    companion object {
        const val ACTION_REFRESH = "com.example.cellularchecker.ACTION_REFRESH"
        private const val CELL_INFO_TIMEOUT_MS = 5_000L
        private const val EVENT_DEBOUNCE_MS = 3_000L
    }
}
