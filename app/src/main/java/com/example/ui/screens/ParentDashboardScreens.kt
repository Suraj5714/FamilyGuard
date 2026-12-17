package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ActivityLog
import com.example.data.model.AppUsageEntry
import com.example.data.model.ChildDevice
import com.example.data.model.ConnectionStatus
import com.example.data.model.DeviceStatus
import com.example.data.model.LocationUpdate
import com.example.data.model.PairingRequest
import com.example.data.model.PairingStatus
import com.example.data.model.PermissionStatusDoc
import com.example.data.model.SharedContact
import com.example.data.model.SharedFile
import com.example.data.model.UiState
import com.example.data.model.UsagePeriodType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FamilyGuardTopBar
import com.example.ui.components.GuardCard
import com.example.ui.components.HeroGradientCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.ResponsiveScreenColumn
import com.example.ui.components.ScreenTimeRing
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.UsageBarChart
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatEpochMs
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CrimsonAlert

@Composable
fun ParentDashboardScreen(
    familyName: String,
    parentName: String,
    childrenState: UiState<List<ChildDevice>>,
    pairingRequestsState: UiState<List<PairingRequest>>,
    deviceStatusesState: UiState<List<DeviceStatus>>,
    permissionsState: UiState<List<PermissionStatusDoc>>,
    sharedFilesState: UiState<List<SharedFile>>,
    sharedContactsState: UiState<List<SharedContact>>,
    locationUpdatesState: UiState<List<LocationUpdate>>,
    appUsageState: UiState<List<AppUsageEntry>>,
    activityLogsState: UiState<List<ActivityLog>>,
    feedbackMessage: String?,
    errorMessage: String?,
    onClearFeedback: () -> Unit,
    onGeneratePairingCode: () -> Unit,
    onCancelPairingCode: (String) -> Unit,
    onSelectChildDetails: (String) -> Unit,
    onNavigateScreenTime: () -> Unit,
    onNavigateAppUsage: () -> Unit,
    onNavigateFiles: () -> Unit,
    onNavigateContacts: () -> Unit,
    onNavigateLocation: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigatePermissions: () -> Unit,
    onNavigateSettings: () -> Unit
) {
    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "FamilyGuard",
                subtitle = familyName.ifBlank { "Parent Dashboard" },
                actions = {
                    IconButton(
                        onClick = onNavigateSettings,
                        modifier = Modifier.testTag("parent_settings_icon_button")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            ResponsiveScreenColumn {
                val children = (childrenState as? UiState.Success)?.data.orEmpty()
                val statuses = (deviceStatusesState as? UiState.Success)?.data.orEmpty()
                val permissions = (permissionsState as? UiState.Success)?.data.orEmpty()
                val files = (sharedFilesState as? UiState.Success)?.data.orEmpty()
                val contacts = (sharedContactsState as? UiState.Success)?.data.orEmpty()
                val locations = (locationUpdatesState as? UiState.Success)?.data.orEmpty()
                val usage = (appUsageState as? UiState.Success)?.data.orEmpty()
                val logs = (activityLogsState as? UiState.Success)?.data.orEmpty()
                val pairings = (pairingRequestsState as? UiState.Success)?.data.orEmpty()

                val dailyUsage = usage.filter { it.periodEnum() == UsagePeriodType.DAILY }
                val totalDailyMs = dailyUsage.sumOf { it.foregroundTimeMs }

                HeroGradientCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Hello, $parentName",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                            Text(
                                text = "${children.count { it.statusEnum() != ConnectionStatus.DISCONNECTED }} connected device(s)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = onGeneratePairingCode,
                                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("generate_pairing_code_button")
                            ) {
                                Icon(Icons.Filled.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Generate Pairing Code")
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        ScreenTimeRing(totalMs = totalDailyMs)
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    ErrorBanner(message = errorMessage, onDismiss = onClearFeedback)
                }
                if (!feedbackMessage.isNullOrBlank()) {
                    GuardCard {
                        Text(feedbackMessage, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                val pendingCodes = pairings.filter { it.statusEnum() == PairingStatus.PENDING }
                if (pendingCodes.isNotEmpty()) {
                    GuardCard {
                        Text("Active Pairing Codes", style = MaterialTheme.typography.titleMedium)
                        pendingCodes.forEach { req ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = req.code,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Share this code on child device",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onCancelPairingCode(req.code) },
                                    modifier = Modifier.testTag("cancel_pairing_${req.code}")
                                ) {
                                    Icon(Icons.Filled.Cancel, contentDescription = "Cancel pairing code")
                                }
                            }
                        }
                    }
                }

                Text("Connected Child Devices", style = MaterialTheme.typography.titleLarge)

                when (childrenState) {
                    is UiState.Loading -> LoadingStateBox()
                    is UiState.Error -> ErrorBanner(message = childrenState.message)
                    is UiState.Success -> {
                        if (children.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Filled.Devices,
                                title = "No child devices connected",
                                description = "Tap 'Generate Pairing Code' above, then enter the code on your child's device to link safely.",
                                actionLabel = "Generate Pairing Code",
                                onAction = onGeneratePairingCode
                            )
                        } else {
                            children.forEach { child ->
                                val status = statuses.firstOrNull { it.childId == child.childId }
                                val perm = permissions.firstOrNull { it.childId == child.childId }
                                val latestLoc = locations.firstOrNull { it.childId == child.childId }
                                ChildSummaryCard(
                                    child = child,
                                    status = status,
                                    permissions = perm,
                                    latestLocation = latestLoc,
                                    onClick = { onSelectChildDetails(child.childId) }
                                )
                            }
                        }
                    }
                }

                Text("Family Modules", style = MaterialTheme.typography.titleLarge)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickModuleCard(
                        icon = Icons.Filled.Schedule,
                        title = "Screen Time",
                        value = formatDurationMs(totalDailyMs),
                        modifier = Modifier.weight(1f),
                        testTag = "module_screen_time",
                        onClick = onNavigateScreenTime
                    )
                    QuickModuleCard(
                        icon = Icons.Filled.Apps,
                        title = "App Usage",
                        value = "${dailyUsage.size} apps",
                        modifier = Modifier.weight(1f),
                        testTag = "module_app_usage",
                        onClick = onNavigateAppUsage
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickModuleCard(
                        icon = Icons.Filled.FolderShared,
                        title = "Shared Files",
                        value = "${files.size} items",
                        modifier = Modifier.weight(1f),
                        testTag = "module_shared_files",
                        onClick = onNavigateFiles
                    )
                    QuickModuleCard(
                        icon = Icons.Filled.Contacts,
                        title = "Contacts",
                        value = "${contacts.size} shared",
                        modifier = Modifier.weight(1f),
                        testTag = "module_shared_contacts",
                        onClick = onNavigateContacts
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    QuickModuleCard(
                        icon = Icons.Filled.LocationOn,
                        title = "Location",
                        value = locations.firstOrNull()?.addressLabel ?: if (locations.isNotEmpty()) "Shared" else "Paused",
                        modifier = Modifier.weight(1f),
                        testTag = "module_location",
                        onClick = onNavigateLocation
                    )
                    QuickModuleCard(
                        icon = Icons.Filled.Security,
                        title = "Permissions",
                        value = "${permissions.size} audited",
                        modifier = Modifier.weight(1f),
                        testTag = "module_permissions",
                        onClick = onNavigatePermissions
                    )
                }

                GuardCard(
                    modifier = Modifier
                        .testTag("module_activity_history")
                        .clickable(onClick = onNavigateHistory)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Recent Activity Logs", style = MaterialTheme.typography.titleMedium)
                        }
                        StatusPill(label = "${logs.size} events", tone = StatusTone.NEUTRAL)
                    }
                    if (logs.isEmpty()) {
                        Text(
                            "No activity events recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        logs.take(3).forEach { log ->
                            Text(
                                text = "• ${log.title} (${formatTimestamp(log.createdAt)})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChildSummaryCard(
    child: ChildDevice,
    status: DeviceStatus?,
    permissions: PermissionStatusDoc?,
    latestLocation: LocationUpdate?,
    onClick: () -> Unit
) {
    val connTone = when (child.statusEnum()) {
        ConnectionStatus.CONNECTED -> if (status?.online == true) StatusTone.SAFE else StatusTone.NEUTRAL
        ConnectionStatus.DISCONNECT_REQUESTED -> StatusTone.WARNING
        ConnectionStatus.DISCONNECTED -> StatusTone.ALERT
    }
    val connLabel = when (child.statusEnum()) {
        ConnectionStatus.CONNECTED -> if (status?.online == true) "Online" else "Connected"
        ConnectionStatus.DISCONNECT_REQUESTED -> "Disconnect Requested"
        ConnectionStatus.DISCONNECTED -> "Disconnected"
    }

    GuardCard(
        modifier = Modifier
            .testTag("child_device_card_${child.childId}")
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.PhoneAndroid, contentDescription = child.deviceName, tint = MaterialTheme.colorScheme.primary)
                }
                Column {
                    Text(child.childName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${child.deviceModel} • ${child.androidVersion}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            StatusPill(label = connLabel, tone = connTone)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val batteryText = status?.let { "${it.batteryPercent}%${if (it.charging) " (Charging)" else ""}" } ?: "Pending sync"
            val syncText = status?.let { formatEpochMs(it.lastSyncEpochMs) } ?: formatTimestamp(child.updatedAt)
            Text("Battery: $batteryText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Sync: $syncText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (permissions != null) {
            val grantedCount = listOf(
                permissions.cameraGranted,
                permissions.microphoneGranted,
                permissions.locationGranted,
                permissions.contactsGranted,
                permissions.notificationsGranted,
                permissions.usageAccessGranted
            ).count { it }
            Text(
                text = "Permissions: $grantedCount/6 granted • Location: ${if (child.locationSharingEnabled) (latestLocation?.addressLabel ?: "Active") else "Paused"}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun QuickModuleCard(
    icon: ImageVector,
    title: String,
    value: String,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    GuardCard(
        modifier = modifier
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun DeviceDetailsScreen(
    child: ChildDevice?,
    status: DeviceStatus?,
    permissions: PermissionStatusDoc?,
    onBack: () -> Unit,
    onRequestDisconnect: (String) -> Unit,
    onOpenScreenTime: () -> Unit,
    onOpenPermissions: () -> Unit
) {
    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Device Details",
                subtitle = child?.childName ?: "Child Device",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            ResponsiveScreenColumn {
                if (child == null) {
                    EmptyStateCard(
                        icon = Icons.Filled.PhoneAndroid,
                        title = "No Device Selected",
                        description = "Connect a child device first to inspect hardware status and permissions."
                    )
                } else {
                    HeroGradientCard {
                        Text(child.childName, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                        Text(
                            "${child.deviceModel} • ${child.androidVersion}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        StatusPill(
                            label = child.connectionStatus.replace('_', ' '),
                            tone = if (child.statusEnum() == ConnectionStatus.CONNECTED) StatusTone.SAFE else StatusTone.WARNING
                        )
                    }

                    GuardCard {
                        Text("Hardware & Synchronization", style = MaterialTheme.typography.titleMedium)
                        DetailRow("Manufacturer", status?.manufacturer ?: "Android")
                        DetailRow("Device Model", status?.deviceModel ?: child.deviceModel)
                        DetailRow("Android Version", status?.androidVersion ?: child.androidVersion)
                        DetailRow(
                            "Battery",
                            status?.let { "${it.batteryPercent}% ${if (it.charging) "(Charging)" else "(On battery)"}" } ?: "Waiting for device sync"
                        )
                        DetailRow("Online Status", if (status?.online == true) "Online" else "Last seen")
                        DetailRow("Last Sync", status?.let { formatEpochMs(it.lastSyncEpochMs) } ?: formatTimestamp(child.updatedAt))
                    }

                    GuardCard {
                        Text("Permission Overview", style = MaterialTheme.typography.titleMedium)
                        if (permissions == null) {
                            Text(
                                "Waiting for child device permission snapshot.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            DetailRow("Usage Access", if (permissions.usageAccessGranted) "Granted" else "Not Granted")
                            DetailRow("Location", if (permissions.locationGranted) "Granted" else "Not Granted")
                            DetailRow("Contacts", if (permissions.contactsGranted) "Granted" else "Not Granted")
                            DetailRow("Notifications", if (permissions.notificationsGranted) "Granted" else "Not Granted")
                            DetailRow("Camera", if (permissions.cameraGranted) "Granted" else "Not Granted")
                            DetailRow("Microphone", if (permissions.microphoneGranted) "Granted" else "Not Granted")
                            DetailRow("Media Sharing", permissions.selectedMediaMode)
                        }
                        OutlinedButton(
                            onClick = onOpenPermissions,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("View Permission Management")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onOpenScreenTime,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Screen Time")
                        }
                        if (child.statusEnum() == ConnectionStatus.CONNECTED) {
                            OutlinedButton(
                                onClick = { onRequestDisconnect(child.childId) },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("request_disconnect_button")
                            ) {
                                Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Disconnect")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ScreenTimeScreen(
    usageState: UiState<List<AppUsageEntry>>,
    selectedPeriod: UsagePeriodType,
    onSelectPeriod: (UsagePeriodType) -> Unit,
    onOpenAppUsage: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Screen Time",
                subtitle = "UsageStatsManager Analytics",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            ResponsiveScreenColumn {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UsagePeriodType.entries.forEach { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = { onSelectPeriod(period) },
                            label = { Text(period.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("period_chip_${period.name.lowercase()}")
                        )
                    }
                }

                when (usageState) {
                    is UiState.Loading -> LoadingStateBox("Loading screen time...")
                    is UiState.Error -> ErrorBanner(message = usageState.message)
                    is UiState.Success -> {
                        val filtered = usageState.data.filter { it.periodEnum() == selectedPeriod }
                        val totalMs = filtered.sumOf { it.foregroundTimeMs }

                        HeroGradientCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${selectedPeriod.name.lowercase().replaceFirstChar { it.uppercase() }} Total",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = formatDurationMs(totalMs),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "${filtered.size} tracked apps",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                                ScreenTimeRing(totalMs = totalMs)
                            }
                        }

                        if (filtered.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Filled.Schedule,
                                title = "No usage data for this period",
                                description = "Enable Usage Access in Android Settings on the child device and tap 'Sync Device Status' to upload real app usage statistics."
                            )
                        } else {
                            GuardCard {
                                Text("Top Apps Chart", style = MaterialTheme.typography.titleMedium)
                                UsageBarChart(entries = filtered)
                                Spacer(Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = onOpenAppUsage,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text("View Full App Breakdown")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppUsageScreen(
    usageState: UiState<List<AppUsageEntry>>,
    selectedPeriod: UsagePeriodType,
    onSelectPeriod: (UsagePeriodType) -> Unit,
    onBack: (() -> Unit)? = null
) {
    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "App Usage",
                subtitle = "Per-App Foreground Time",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            ResponsiveScreenColumn {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UsagePeriodType.entries.forEach { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = { onSelectPeriod(period) },
                            label = { Text(period.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.height(48.dp)
                        )
                    }
                }

                when (usageState) {
                    is UiState.Loading -> LoadingStateBox("Loading app usage...")
                    is UiState.Error -> ErrorBanner(message = usageState.message)
                    is UiState.Success -> {
                        val filtered = usageState.data.filter { it.periodEnum() == selectedPeriod }
                        val totalMs = filtered.sumOf { it.foregroundTimeMs }.coerceAtLeast(1L)
                        if (filtered.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Filled.Apps,
                                title = "No app usage recorded",
                                description = "Grant Usage Access on the child device and sync telemetry to view per-app usage."
                            )
                        } else {
                            filtered.forEach { entry ->
                                val share = (entry.foregroundTimeMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                                GuardCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(entry.appLabel, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                entry.packageName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            formatDurationMs(entry.foregroundTimeMs),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { share },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                            .clip(CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
