package com.example.cellularchecker.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.cellularchecker.data.model.CellularDataPoint
import com.example.cellularchecker.ui.dashboard.getRsrpColor
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import org.osmdroid.views.overlay.infowindow.InfoWindow
import java.io.File

private val TOKYO_STATION = GeoPoint(35.681236, 139.767125)

@Composable
fun MapScreen(logs: List<CellularDataPoint>) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val mapView = remember {
        Configuration.getInstance().apply {
            userAgentValue = context.packageName
            osmdroidBasePath = File(context.cacheDir, "osmdroid")
            osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
        }
    }
    val iconCache = remember { HashMap<Int, BitmapDrawable>() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    val locatedLogs = remember(logs) {
        logs.mapNotNull { log ->
            val lat = log.latitude
            val lon = log.longitude
            if (lat != null && lon != null) log to GeoPoint(lat, lon) else null
        }
    }

    LaunchedEffect(locatedLogs) {
        InfoWindow.closeAllInfoWindowsOn(mapView)
        mapView.overlays.clear()

        if (locatedLogs.isEmpty()) {
            mapView.controller.setZoom(12.0)
            mapView.controller.setCenter(TOKYO_STATION)
        } else {
            if (locatedLogs.size >= 2) {
                val track = Polyline(mapView).apply {
                    setPoints(locatedLogs.map { it.second })
                    outlinePaint.color = 0xFF3F51B5.toInt()
                    outlinePaint.strokeWidth = 6f
                    infoWindow = null
                }
                mapView.overlays.add(track)
            }
            locatedLogs.forEach { (log, geoPoint) ->
                val colorInt = getRsrpColor(log.rsrp ?: -1).toArgb()
                val marker = Marker(mapView).apply {
                    position = geoPoint
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = iconCache.getOrPut(colorInt) { circleDrawable(context, colorInt) }
                    title = log.timestamp.substringAfter("T").substringBefore(".")
                    snippet = buildString {
                        append("RSRP: ${log.rsrp?.let { "$it dBm" } ?: "—"}<br/>")
                        append("RSRQ: ${log.rsrq?.let { "$it dB" } ?: "—"}<br/>")
                        append("CI: ${log.ci ?: "—"}<br/>")
                        append("Status: ${log.status}")
                    }
                }
                mapView.overlays.add(marker)
            }
            mapView.controller.setZoom(15.0)
            mapView.controller.setCenter(locatedLogs.last().second)
        }
        mapView.invalidate()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize()
        )
        if (locatedLogs.isEmpty()) {
            Surface(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                shape = MaterialTheme.shapes.medium,
                tonalElevation = 4.dp
            ) {
                Text(
                    text = "No data",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp)
                )
            }
        }
    }
}

private fun circleDrawable(context: Context, color: Int): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = (14 * density).toInt().coerceAtLeast(8)
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val radius = size / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.color = color
    paint.style = Paint.Style.FILL
    canvas.drawCircle(radius, radius, radius - density, paint)
    paint.color = android.graphics.Color.WHITE
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = density
    canvas.drawCircle(radius, radius, radius - density, paint)
    return BitmapDrawable(context.resources, bitmap)
}
