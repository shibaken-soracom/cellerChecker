package com.example.cellerchecker.service

import android.Manifest
import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import android.telephony.*
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.cellerchecker.MainActivity
import com.example.cellerchecker.R
import com.example.cellerchecker.data.logging.CSVLogger
import com.example.cellerchecker.data.model.CellularDataPoint
import com.example.cellerchecker.data.repository.TrackingRepository
import com.google.android.gms.location.*
import kotlinx.coroutines.*
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class TrackingService : Service() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var telephonyManager: TelephonyManager
    private lateinit var logger: CSVLogger

    private var currentMetrics = CellularDataPoint(
        timestamp = "",
        latitude = 0.0,
        longitude = 0.0,
        status = "Disconnected"
    )

    private val NOTIFICATION_ID = 1
    private val CHANNEL_ID = "tracking_channel"

    override fun onCreate() {
        super.onCreate()
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        telephonyManager = getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        logger = CSVLogger(this)
        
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
                refreshData()
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private suspend fun refreshData() {
        val location = getLastLocation()
        // Force manual cell info request
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                telephonyManager.requestCellInfoUpdate(ContextCompat.getMainExecutor(this), object : TelephonyManager.CellInfoCallback() {
                    override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
                        updateDetailedMetrics(cellInfo)
                    }
                })
            } else {
                telephonyManager.allCellInfo?.let { updateDetailedMetrics(it) }
            }
        }
        
        currentMetrics = currentMetrics.copy(
            timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME),
            latitude = location?.latitude ?: 0.0,
            longitude = location?.longitude ?: 0.0
        )
        TrackingRepository.updateDataPoint(currentMetrics)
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
            .setContentTitle("CellerChecker Active")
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
                object : TelephonyCallback(), TelephonyCallback.CellInfoListener, TelephonyCallback.ServiceStateListener {
                    override fun onCellInfoChanged(cellInfo: MutableList<CellInfo>) {
                        updateDetailedMetrics(cellInfo)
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
                            resetCellularMetrics(status)
                        } else {
                            currentMetrics = currentMetrics.copy(status = status)
                        }
                        TrackingRepository.updateDataPoint(currentMetrics)
                    }
                }
            )
        } else {
            telephonyManager.listen(object : PhoneStateListener() {
                override fun onCellInfoChanged(cellInfo: MutableList<CellInfo>?) {
                    cellInfo?.let { updateDetailedMetrics(it) }
                }

                override fun onServiceStateChanged(serviceState: ServiceState?) {
                    val status = serviceState?.let {
                        when (it.state) {
                            ServiceState.STATE_IN_SERVICE -> "In Service"
                            ServiceState.STATE_OUT_OF_SERVICE -> "No Service"
                            else -> "Unknown"
                        }
                    } ?: "Unknown"
                    
                    if (status != "In Service") {
                        resetCellularMetrics(status)
                    } else {
                        currentMetrics = currentMetrics.copy(status = status)
                    }
                    TrackingRepository.updateDataPoint(currentMetrics)
                }
            }, PhoneStateListener.LISTEN_CELL_INFO or PhoneStateListener.LISTEN_SERVICE_STATE)
        }
    }

    private fun resetCellularMetrics(status: String) {
        currentMetrics = currentMetrics.copy(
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
            status = status
        )
    }

    private fun updateDetailedMetrics(cellInfoList: List<CellInfo>) {
        var registeredCellFound = false
        for (info in cellInfoList) {
            if (info is CellInfoLte && info.isRegistered) {
                registeredCellFound = true
                val identity = info.cellIdentity
                val signal = info.cellSignalStrength
                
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
                val snr = if (signal.rssnr != Int.MAX_VALUE) signal.rssnr.toDouble() / 10.0 else null
                val cqi = if (signal.cqi != Int.MAX_VALUE) signal.cqi else null
                val ta = if (signal.timingAdvance != Int.MAX_VALUE) signal.timingAdvance else null

                currentMetrics = currentMetrics.copy(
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
                    status = "In Service"
                )
                
                // Real-time update for UI
                TrackingRepository.updateDataPoint(currentMetrics)
                break
            }
        }
        
        if (!registeredCellFound) {
             val newStatus = if (currentMetrics.status == "In Service") "Searching..." else currentMetrics.status
             resetCellularMetrics(newStatus)
             TrackingRepository.updateDataPoint(currentMetrics)
        }
    }

    private fun startDataCollectionLoop() {
        serviceScope.launch {
            while (isActive) {
                collectAndLogData()
                delay(30000)
            }
        }
    }

    private suspend fun getLastLocation(): android.location.Location? {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        return suspendCancellableCoroutine { continuation ->
            fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                continuation.resume(loc) {}
            }.addOnFailureListener {
                continuation.resume(null) {}
            }
        }
    }

    private suspend fun collectAndLogData() {
        val location = getLastLocation()
        currentMetrics = currentMetrics.copy(
            timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME),
            latitude = location?.latitude ?: 0.0,
            longitude = location?.longitude ?: 0.0
        )
        logger.logDataPoint(currentMetrics)
        TrackingRepository.updateDataPoint(currentMetrics)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        TrackingRepository.setServiceRunning(false)
        serviceJob.cancel()
    }

    companion object {
        const val ACTION_REFRESH = "com.example.cellerchecker.ACTION_REFRESH"
    }
}
