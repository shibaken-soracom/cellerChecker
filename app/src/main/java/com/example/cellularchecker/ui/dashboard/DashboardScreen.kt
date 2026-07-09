package com.example.cellularchecker.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.cellularchecker.data.model.CellularDataPoint
import com.example.cellularchecker.data.model.NeighborCellInfo
import com.example.cellularchecker.data.repository.AirNetworkState
import com.example.cellularchecker.data.repository.UnifiedSendStatus
import com.example.cellularchecker.data.settings.SettingsRepository
import com.example.cellularchecker.ui.map.MapScreen
import com.example.cellularchecker.util.EarfcnBandTable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = viewModel()
) {
    val context = LocalContext.current
    val currentData by viewModel.currentDataPoint.collectAsStateWithLifecycle()
    val neighborCells by viewModel.neighborCells.collectAsStateWithLifecycle()
    val isRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()
    val recentLogs by viewModel.recentLogs.collectAsStateWithLifecycle()
    val mapLogs by viewModel.mapLogs.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    // "Send to SORACOM" row is hidden from the UI for now; the unified-endpoint
    // sending itself still runs off the persisted DataStore setting in TrackingService.
    // Uncomment here and the UnifiedEndpointToggleRow call below to restore it.
    // DataStore is the single source of truth for the toggle (survives recreation)
    // val unifiedEnabled by remember { SettingsRepository.unifiedEndpointEnabled(context) }
    //     .collectAsStateWithLifecycle(initialValue = false)
    // val unifiedSendStatus by viewModel.unifiedSendStatus.collectAsStateWithLifecycle()
    // val airState by viewModel.airState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.loadRecentLogs(context)
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Logs") },
            text = { Text("Are you sure you want to delete all recorded logs? This action cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearLogs(context)
                    showClearConfirm = false
                }) {
                    Text("Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("CellularChecker", fontWeight = FontWeight.Bold) },
                actions = {
                    if (selectedTab == 0) {
                        IconButton(
                            onClick = { viewModel.refreshStatus(context) },
                            enabled = !isRefreshing && isRunning
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reload Metrics")
                        }
                    }
                    if (selectedTab == 1) {
                        IconButton(onClick = { showClearConfirm = true }) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear Logs")
                        }
                    }
                    Box {
                        IconButton(onClick = { showExportMenu = true }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Export Logs")
                        }
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false }
                        ) {
                            ExportFormat.entries.forEach { format ->
                                DropdownMenuItem(
                                    text = { Text("Export ${format.label}") },
                                    onClick = {
                                        showExportMenu = false
                                        viewModel.exportLogs(context, format)
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Rounded.Dashboard, null) },
                    label = { Text("Monitor") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        viewModel.loadRecentLogs(context)
                    },
                    icon = { Icon(Icons.Rounded.List, null) },
                    label = { Text("Logs") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = {
                        selectedTab = 2
                        viewModel.loadMapLogs(context)
                    },
                    icon = { Icon(Icons.Rounded.Map, null) },
                    label = { Text("Map") }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ServiceStatusBanner(
                isRunning = isRunning,
                networkStatus = currentData?.status,
                onToggleService = {
                    if (isRunning) viewModel.stopTracking(context)
                    else viewModel.startTracking(context)
                }
            )

            // if (selectedTab == 0) {
            //     UnifiedEndpointToggleRow(
            //         enabled = unifiedEnabled,
            //         airState = airState,
            //         sendStatus = unifiedSendStatus,
            //         onToggle = { viewModel.setUnifiedEndpointEnabled(context, it) }
            //     )
            // }

            when (selectedTab) {
                0 -> RealTimeMonitor(currentData, neighborCells)
                1 -> RecentLogsView(recentLogs)
                else -> MapScreen(mapLogs)
            }
        }
    }
}

@Composable
fun ServiceStatusBanner(isRunning: Boolean, networkStatus: String?, onToggleService: () -> Unit) {
    val backgroundColor = when {
        !isRunning -> Color(0xFFF44336)
        networkStatus == "In Service" -> Color(0xFF4CAF50)
        networkStatus == "Searching..." -> Color(0xFFFF9800)
        else -> Color(0xFF757575) 
    }
    
    val statusText = when {
        !isRunning -> "Tracking Service Stopped"
        networkStatus == "In Service" -> "Tracking Service Active"
        else -> "Tracking Service Active ($networkStatus)"
    }

    Surface(
        color = backgroundColor,
        contentColor = Color.White,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isRunning && networkStatus == "In Service") Icons.Rounded.PlayArrow
                             else if (isRunning) Icons.Rounded.Sync
                             else Icons.Rounded.Stop,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = onToggleService,
                colors = ButtonDefaults.textButtonColors(contentColor = Color.White)
            ) {
                Text(
                    text = if (isRunning) "STOP" else "START",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// Currently not called from the UI (row hidden); kept so the "Send to SORACOM"
// toggle can be restored by re-enabling the commented-out call in DashboardScreen.
@Composable
fun UnifiedEndpointToggleRow(
    enabled: Boolean,
    airState: AirNetworkState,
    sendStatus: UnifiedSendStatus?,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudUpload,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = "Send to SORACOM",
                    style = MaterialTheme.typography.labelLarge
                )
                val statusText = when {
                    airState != AirNetworkState.AIR -> {
                        val reason = when (airState) {
                            AirNetworkState.NO_CELLULAR -> "No cellular network"
                            AirNetworkState.CHECKING -> "Checking SORACOM Air…"
                            else -> "Not on SORACOM Air"
                        }
                        val queued = sendStatus?.queuedCount ?: 0
                        if (enabled && queued > 0) "Paused — $reason · $queued queued" else reason
                    }
                    !enabled -> "Unified Endpoint disabled"
                    sendStatus == null -> "Waiting for first send…"
                    sendStatus.success && sendStatus.queuedCount == 0 ->
                        "Last send OK · ${sendStatus.timestamp}"
                    else ->
                        "Send failed · ${sendStatus.queuedCount} queued"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.weight(1f))
            // Locked (greyed out) unless the line is confirmed SORACOM Air;
            // checked still reflects the persisted setting so it resumes on Air
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                enabled = airState == AirNetworkState.AIR
            )
        }
    }
}

@Composable
fun RealTimeMonitor(data: CellularDataPoint?, neighbors: List<NeighborCellInfo> = emptyList()) {
    val isNrSa = data?.networkType == CellularDataPoint.NETWORK_TYPE_NR_SA
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // System Info (Carrier moved here)
        MetricCard(
            title = "System Info",
            icon = Icons.Rounded.Info,
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetricSmallItem(label = "Carrier", value = data?.carrierName ?: "—")
                        NetworkTypeBadge(data?.networkType)
                        val statusColor = if (data?.status == "In Service") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        Column {
                            Text("Status", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(data?.status ?: "Unknown", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = statusColor)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricSmallItem(label = "Latitude", value = data?.latitude?.toString() ?: "—")
                        MetricSmallItem(label = "Longitude", value = data?.longitude?.toString() ?: "—")
                    }
                }
            }
        )

        // Identifiers
        MetricCard(
            title = "Identifiers",
            icon = Icons.Rounded.Fingerprint,
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isNrSa) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricSmallItem(label = "NCI", value = data?.nci?.toString() ?: "—")
                            MetricSmallItem(label = "gNB", value = data?.gnb?.toString() ?: "—")
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricSmallItem(label = "CI", value = data?.ci?.toString() ?: "—")
                            MetricSmallItem(label = "eNB", value = data?.enb?.toString() ?: "—")
                            MetricSmallItem(label = "CID", value = data?.cid?.toString() ?: "—")
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricSmallItem(label = "TAC", value = data?.tac?.toString() ?: "—")
                        MetricSmallItem(label = "PCI", value = data?.pci?.toString() ?: "—")
                    }
                }
            }
        )

        // Signal Quality
        MetricCard(
            title = "Signal Quality",
            icon = Icons.Rounded.SignalCellularAlt,
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MetricItem(label = if (isNrSa) "SS-RSRP" else "RSRP", value = data?.rsrp?.let { "$it dBm" } ?: "—", color = getRsrpColor(data?.rsrp ?: -1))
                        MetricItem(label = if (isNrSa) "SS-RSRQ" else "RSRQ", value = data?.rsrq?.let { "$it dB" } ?: "—", color = getRsrqColor(data?.rsrq ?: -1))
                        MetricItem(label = "RSSI", value = data?.rssi?.let { "$it dBm" } ?: "—", color = Color.Gray)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MetricItem(label = if (isNrSa) "SS-SINR" else "SNR", value = data?.snr?.let { "$it dB" } ?: "—", color = Color.Gray)
                        MetricItem(label = "CQI", value = data?.cqi?.toString() ?: "—", color = Color.Gray)
                        MetricItem(label = "TA", value = data?.ta?.toString() ?: "—", color = Color.Gray)
                    }
                }
            }
        )

        // Connectivity (Latency)
        MetricCard(
            title = "Connectivity",
            icon = Icons.Rounded.NetworkCheck,
            content = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    MetricItem(
                        label = "Ping Status", 
                        value = data?.pingStatus ?: "—", 
                        color = if (data?.pingStatus == "Success") Color(0xFF4CAF50) else Color(0xFFF44336)
                    )
                    MetricItem(
                        label = "RTT", 
                        value = data?.pingRtt?.let { "$it ms" } ?: "—", 
                        color = getLatencyColor(data?.pingRtt?.toDoubleOrNull())
                    )
                }
            }
        )

        // Frequency & Bandwidth
        MetricCard(
            title = "Frequency & Bandwidth",
            icon = Icons.Rounded.WifiTethering,
            content = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    // The earfcn field carries the NRARFCN when registered on a 5G SA cell;
                    // the LTE band lookup only applies to EARFCN values
                    MetricSmallItem(
                        label = if (isNrSa) "NRARFCN" else "EARFCN",
                        value = data?.earfcn?.let { if (isNrSa) it.toString() else formatEarfcnWithBand(it) } ?: "—"
                    )
                    MetricSmallItem(label = "BW", value = data?.bw?.let { formatBandwidth(it) } ?: "—")
                }
            }
        )

        // Neighbor Cells
        MetricCard(
            title = "Neighbor Cells",
            icon = Icons.Rounded.CellTower,
            content = {
                if (neighbors.isEmpty()) {
                    Text(
                        "None detected",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text("PCI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text("EARFCN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.5f))
                            Text("RSRP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        }
                        neighbors.forEach { neighbor ->
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    neighbor.pci?.toString() ?: "—",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    neighbor.earfcn?.let { formatEarfcnWithBand(it) } ?: "—",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1.5f)
                                )
                                Text(
                                    neighbor.rsrp?.let { "$it dBm" } ?: "—",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = getRsrpColor(neighbor.rsrp ?: -1),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        )

        Text(
            text = "Last Update: ${data?.timestamp?.substringAfter("T")?.substringBefore(".") ?: "N/A"}",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.End),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun NetworkTypeBadge(networkType: String?) {
    val (label, color) = when (networkType) {
        CellularDataPoint.NETWORK_TYPE_LTE -> "LTE" to Color(0xFF1976D2)
        CellularDataPoint.NETWORK_TYPE_NR_NSA -> "5G NSA" to Color(0xFF7B1FA2)
        CellularDataPoint.NETWORK_TYPE_NR_SA -> "5G SA" to Color(0xFF512DA8)
        else -> "—" to Color.Gray
    }
    Surface(color = color, contentColor = Color.White, shape = MaterialTheme.shapes.small) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun MetricCard(title: String, icon: ImageVector, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
fun MetricItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun MetricSmallItem(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun RecentLogsView(logs: List<CellularDataPoint>) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("Recent Log Entries", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
        }
        if (logs.isEmpty()) {
            item {
                Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No logs recorded yet.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(logs) { log ->
                LogItem(log)
            }
        }
    }
}

@Composable
fun LogItem(log: CellularDataPoint) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(log.timestamp.substringAfter("T").substringBefore("."), style = MaterialTheme.typography.labelSmall)
                    when (log.trigger) {
                        CellularDataPoint.TRIGGER_CELL_CHANGE -> TriggerBadge("HO", Color(0xFFFF9800))
                        CellularDataPoint.TRIGGER_SERVICE_CHANGE -> TriggerBadge("SVC", Color(0xFF2196F3))
                    }
                }
                Text("RSRP: ${log.rsrp ?: "—"}", color = getRsrpColor(log.rsrp ?: -1), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("CI: ${log.ci ?: "—"}", style = MaterialTheme.typography.bodySmall)
                Text(log.status, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun TriggerBadge(text: String, color: Color) {
    Surface(
        color = color,
        contentColor = Color.White,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.padding(start = 6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

// e.g. 1850 -> "1850 (B3)"; unknown EARFCN -> "1850"
fun formatEarfcnWithBand(earfcn: Int): String {
    val band = EarfcnBandTable.earfcnToBand(earfcn)
    return if (band != null) "$earfcn (B$band)" else earfcn.toString()
}

// CellIdentityLte.getBandwidth() reports kHz
fun formatBandwidth(khz: Int): String {
    val mhz = khz / 1000.0
    return if (mhz % 1.0 == 0.0) "${mhz.toInt()} MHz" else "$mhz MHz"
}

fun getRsrpColor(rsrp: Int): Color {
    return when {
        rsrp >= -80 && rsrp != -1 -> Color(0xFF4CAF50) // Excellent
        rsrp >= -90 && rsrp != -1 -> Color(0xFF8BC34A) // Good
        rsrp >= -100 && rsrp != -1 -> Color(0xFFFFC107) // Mid
        rsrp >= -110 && rsrp != -1 -> Color(0xFFFF9800) // Poor
        rsrp < -110 && rsrp != -1 -> Color(0xFFF44336) // Very Poor
        else -> Color.Gray
    }
}

fun getRsrqColor(rsrq: Int): Color {
    return when {
        rsrq >= -10 && rsrq != -1 -> Color(0xFF4CAF50)
        rsrq >= -15 && rsrq != -1 -> Color(0xFFFFC107)
        rsrq < -15 && rsrq != -1 -> Color(0xFFF44336)
        else -> Color.Gray
    }
}

fun getLatencyColor(rtt: Double?): Color {
    return when {
        rtt == null -> Color.Gray
        rtt < 100 -> Color(0xFF4CAF50)
        rtt < 300 -> Color(0xFFFFC107)
        else -> Color(0xFFF44336)
    }
}
