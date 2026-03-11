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

    private var currentRsrp: Int = -1
    private var currentRsrq: Int = -1
    private var currentStatus: String = "Unknown"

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
            .setContentText("Recording cellular performance in the background...")
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun setupTelephonyCallback() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            telephonyManager.registerTelephonyCallback(
                ContextCompat.getMainExecutor(this),
                object : TelephonyCallback(), TelephonyCallback.SignalStrengthsListener, TelephonyCallback.ServiceStateListener {
                    override fun onSignalStrengthsChanged(signalStrength: SignalStrength) {
                        updateSignalMetrics(signalStrength)
                    }

                    override fun onServiceStateChanged(serviceState: ServiceState) {
                        currentStatus = when (serviceState.state) {
                            ServiceState.STATE_IN_SERVICE -> "In Service"
                            ServiceState.STATE_OUT_OF_SERVICE -> "Out of Service"
                            ServiceState.STATE_EMERGENCY_ONLY -> "Emergency Only"
                            ServiceState.STATE_POWER_OFF -> "Power Off"
                            else -> "Unknown"
                        }
                    }
                }
            )
        } else {
            telephonyManager.listen(object : PhoneStateListener() {
                override fun onSignalStrengthsChanged(signalStrength: SignalStrength?) {
                    signalStrength?.let { updateSignalMetrics(it) }
                }

                override fun onServiceStateChanged(serviceState: ServiceState?) {
                    currentStatus = serviceState?.let {
                        when (it.state) {
                            ServiceState.STATE_IN_SERVICE -> "In Service"
                            ServiceState.STATE_OUT_OF_SERVICE -> "Out of Service"
                            else -> "Unknown"
                        }
                    } ?: "Unknown"
                }
            }, PhoneStateListener.LISTEN_SIGNAL_STRENGTHS or PhoneStateListener.LISTEN_SERVICE_STATE)
        }
    }

    private fun updateSignalMetrics(signalStrength: SignalStrength) {
        val cellSignalStrengths = signalStrength.cellSignalStrengths
        for (css in cellSignalStrengths) {
            if (css is CellSignalStrengthLte) {
                currentRsrp = css.rsrp
                currentRsrq = css.rsrq
                
                // Update repository immediately for real-time dashboard
                serviceScope.launch {
                    val location = getLastLocation()
                    val dataPoint = CellularDataPoint(
                        timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME),
                        latitude = location?.latitude ?: 0.0,
                        longitude = location?.longitude ?: 0.0,
                        rsrp = currentRsrp,
                        rsrq = currentRsrq,
                        status = currentStatus
                    )
                    TrackingRepository.updateDataPoint(dataPoint)
                }
                break
            }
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
        location?.let {
            val dataPoint = CellularDataPoint(
                timestamp = LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME),
                latitude = it.latitude,
                longitude = it.longitude,
                rsrp = currentRsrp,
                rsrq = currentRsrq,
                status = currentStatus
            )
            logger.logDataPoint(dataPoint)
            TrackingRepository.updateDataPoint(dataPoint)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        TrackingRepository.setServiceRunning(false)
        serviceJob.cancel()
    }
}
