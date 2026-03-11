package com.example.cellerchecker.ui.dashboard

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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

    var selectedTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        viewModel.loadRecentLogs(context)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("CellerChecker", fontWeight = FontWeight.Bold) },
                actions = {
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
            ServiceStatusBanner(isRunning)

            if (selectedTab == 0) {
                RealTimeMonitor(currentData)
            } else {
                RecentLogsView(recentLogs)
            }
        }
    }
}

@Composable
fun ServiceStatusBanner(isRunning: Boolean) {
    val backgroundColor = if (isRunning) Color(0xFF4CAF50) else Color(0xFFF44336)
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
                imageVector = if (isRunning) Icons.Rounded.PlayArrow else Icons.Rounded.Stop,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (isRunning) "Tracking Service Active" else "Tracking Service Stopped",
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Signal Section
        MetricCard(
            title = "LTE Signal Strength",
            icon = Icons.Rounded.CellTower,
            content = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    MetricItem(label = "RSRP", value = "${data?.rsrp ?: -1} dBm", color = getRsrpColor(data?.rsrp ?: -1))
                    MetricItem(label = "RSRQ", value = "${data?.rsrq ?: -1} dB", color = getRsrqColor(data?.rsrq ?: -1))
                }
            }
        )

        // Status Section
        MetricCard(
            title = "Network Status",
            icon = Icons.Rounded.SignalCellularAlt,
            content = {
                Text(
                    text = data?.status ?: "Unknown",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        )

        // Location Section
        MetricCard(
            title = "GPS Coordinates",
            icon = Icons.Rounded.LocationOn,
            content = {
                Column {
                    Text("Lat: ${data?.latitude ?: 0.0}", style = MaterialTheme.typography.bodyLarge)
                    Text("Lon: ${data?.longitude ?: 0.0}", style = MaterialTheme.typography.bodyLarge)
                }
            }
        )
        
        Spacer(modifier = Modifier.weight(1f))
        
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
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
fun MetricItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.headlineSmall, color = color, fontWeight = FontWeight.Bold)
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
        items(logs) { log ->
            LogItem(log)
        }
    }
}

@Composable
fun LogItem(log: CellularDataPoint) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(log.timestamp.substringAfter("T").substringBefore("."), style = MaterialTheme.typography.labelSmall)
                Text("${log.latitude}, ${log.longitude}", style = MaterialTheme.typography.bodySmall)
            }
            Row {
                Text("RSRP: ${log.rsrp}", color = getRsrpColor(log.rsrp), fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(log.status, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

fun getRsrpColor(rsrp: Int): Color {
    return when {
        rsrp >= -80 -> Color(0xFF4CAF50) // Excellent
        rsrp >= -90 -> Color(0xFF8BC34A) // Good
        rsrp >= -100 -> Color(0xFFFFC107) // Mid
        rsrp >= -110 -> Color(0xFFFF9800) // Poor
        rsrp < -110 && rsrp != -1 -> Color(0xFFF44336) // Very Poor
        else -> Color.Gray
    }
}

fun getRsrqColor(rsrq: Int): Color {
    return when {
        rsrq >= -10 -> Color(0xFF4CAF50)
        rsrq >= -15 -> Color(0xFFFFC107)
        rsrq < -15 && rsrq != -1 -> Color(0xFFF44336)
        else -> Color.Gray
    }
}
