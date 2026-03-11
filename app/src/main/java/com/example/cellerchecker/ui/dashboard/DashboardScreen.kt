package com.example.cellerchecker.ui.dashboard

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
import com.example.cellerchecker.data.model.CellularDataPoint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel = viewModel()
) {
    val context = LocalContext.current
    val currentData by viewModel.currentDataPoint.collectAsStateWithLifecycle()
    val isRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()
    val recentLogs by viewModel.recentLogs.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showClearConfirm by remember { mutableStateOf(false) }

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
                title = { Text("CellerChecker", fontWeight = FontWeight.Bold) },
                actions = {
                    if (selectedTab == 0) {
                        IconButton(
                            onClick = { viewModel.refreshStatus(context) },
                            enabled = !isRefreshing
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reload Metrics")
                        }
                    }
                    if (selectedTab == 1) {
                        IconButton(onClick = { showClearConfirm = true }) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear Logs")
                        }
                    }
                    IconButton(onClick = { viewModel.exportLogs(context) }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Export Logs")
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
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ServiceStatusBanner(isRunning, currentData?.status)

            if (selectedTab == 0) {
                RealTimeMonitor(currentData)
            } else {
                RecentLogsView(recentLogs)
            }
        }
    }
}

@Composable
fun ServiceStatusBanner(isRunning: Boolean, networkStatus: String?) {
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
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.Center,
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
        }
    }
}

@Composable
fun RealTimeMonitor(data: CellularDataPoint?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Identifiers
        MetricCard(
            title = "Identifiers",
            icon = Icons.Rounded.Fingerprint,
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        MetricSmallItem(label = "CI", value = data?.ci?.toString() ?: "—")
                        MetricSmallItem(label = "eNB", value = data?.enb?.toString() ?: "—")
                        MetricSmallItem(label = "CID", value = data?.cid?.toString() ?: "—")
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
                        MetricItem(label = "RSRP", value = data?.rsrp?.let { "$it dBm" } ?: "—", color = getRsrpColor(data?.rsrp ?: -1))
                        MetricItem(label = "RSRQ", value = data?.rsrq?.let { "$it dB" } ?: "—", color = getRsrqColor(data?.rsrq ?: -1))
                        MetricItem(label = "RSSI", value = data?.rssi?.let { "$it dBm" } ?: "—", color = Color.Gray)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MetricItem(label = "SNR", value = data?.snr?.let { "$it dB" } ?: "—", color = Color.Gray)
                        MetricItem(label = "CQI", value = data?.cqi?.toString() ?: "—", color = Color.Gray)
                        MetricItem(label = "TA", value = data?.ta?.toString() ?: "—", color = Color.Gray)
                    }
                }
            }
        )

        // Frequency & Bandwidth
        MetricCard(
            title = "Frequency & Bandwidth",
            icon = Icons.Rounded.WifiTethering,
            content = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    MetricSmallItem(label = "EARFCN", value = data?.earfcn?.toString() ?: "—")
                    MetricSmallItem(label = "BW", value = data?.bw?.let { "$it MHz" } ?: "—")
                }
            }
        )

        // Location & Status
        MetricCard(
            title = "System Info",
            icon = Icons.Rounded.Info,
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val statusColor = if (data?.status == "In Service") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    Text(
                        text = "Status: ${data?.status ?: "Unknown"}",
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                    Text("Lat: ${data?.latitude ?: 0.0}", style = MaterialTheme.typography.bodyMedium)
                    Text("Lon: ${data?.longitude ?: 0.0}", style = MaterialTheme.typography.bodyMedium)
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
                Text(log.timestamp.substringAfter("T").substringBefore("."), style = MaterialTheme.typography.labelSmall)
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
