package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.device.RealPermissionSnapshot
import com.example.data.model.ActivityLog
import com.example.data.model.ChildDevice
import com.example.data.model.ParentProfile
import com.example.data.model.PermissionStatusDoc
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FamilyGuardTopBar
import com.example.ui.components.GuardCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.ResponsiveScreenColumn
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.CrimsonAlert

@Composable
fun ActivityHistoryScreen(
    logsState: UiState<List<ActivityLog>>,
    onBack: (() -> Unit)? = null
) {
    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Activity History",
                subtitle = "Audit Timeline",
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
                when (logsState) {
                    is UiState.Loading -> LoadingStateBox("Loading activity timeline...")
                    is UiState.Error -> ErrorBanner(message = logsState.message)
                    is UiState.Success -> {
                        if (logsState.data.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Filled.History,
                                title = "No activity recorded yet",
                                description = "Device pairings, permission updates, shared files, and location updates appear chronologically here."
                            )
                        } else {
                            logsState.data.forEach { log ->
                                val tone = when {
                                    log.eventType.contains("REVOKED") || log.eventType.contains("DISCONNECT") -> StatusTone.WARNING
                                    log.eventType.contains("CONNECTED") || log.eventType.contains("APPROVED") -> StatusTone.SAFE
                                    else -> StatusTone.NEUTRAL
                                }
                                GuardCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        StatusPill(label = log.eventType.replace('_', ' '), tone = tone)
                                        Text(
                                            text = formatTimestamp(log.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(log.title, style = MaterialTheme.typography.titleMedium)
                                    if (log.details.isNotBlank()) {
                                        Text(
                                            log.details,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "Actor: ${log.actorRole}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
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

@Composable
fun PermissionManagementScreen(
    role: UserRole,
    linkedParentId: String?,
    localPermissions: RealPermissionSnapshot,
    remotePermissionsList: List<PermissionStatusDoc>,
    onRefreshPermissions: () -> Unit,
    onPermissionChanged: (parentId: String, label: String, granted: Boolean) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        if (!linkedParentId.isNullOrBlank()) onPermissionChanged(linkedParentId, "Camera", granted)
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        if (!linkedParentId.isNullOrBlank()) onPermissionChanged(linkedParentId, "Microphone", granted)
    }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        if (!linkedParentId.isNullOrBlank()) onPermissionChanged(linkedParentId, "Location", granted)
    }
    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        if (!linkedParentId.isNullOrBlank()) onPermissionChanged(linkedParentId, "Contacts", granted)
    }
    val notificationsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        if (!linkedParentId.isNullOrBlank()) onPermissionChanged(linkedParentId, "Notifications", granted)
    }

    LaunchedEffect(Unit) { onRefreshPermissions() }

    val remote = remotePermissionsList.firstOrNull()
    val cameraGranted = if (role == UserRole.CHILD) localPermissions.cameraGranted else (remote?.cameraGranted ?: false)
    val micGranted = if (role == UserRole.CHILD) localPermissions.microphoneGranted else (remote?.microphoneGranted ?: false)
    val locationGranted = if (role == UserRole.CHILD) localPermissions.locationGranted else (remote?.locationGranted ?: false)
    val contactsGranted = if (role == UserRole.CHILD) localPermissions.contactsGranted else (remote?.contactsGranted ?: false)
    val notificationsGranted = if (role == UserRole.CHILD) localPermissions.notificationsGranted else (remote?.notificationsGranted ?: false)
    val usageGranted = if (role == UserRole.CHILD) localPermissions.usageAccessGranted else (remote?.usageAccessGranted ?: false)

    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Permission Management",
                subtitle = if (role == UserRole.CHILD) "Review & Revoke Access" else "Child Device Permission Audit",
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
                GuardCard {
                    Text(
                        text = if (role == UserRole.CHILD) {
                            "Every permission is controlled through the official Android system interface. Open App Settings anytime to revoke a previously granted permission."
                        } else {
                            "Read-only audit of the permissions currently granted by your child on their device."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (role == UserRole.CHILD) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null)
                                )
                                context.startActivity(intent)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_android_app_settings_button")
                        ) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Open Android App Settings (Revoke)")
                        }
                    }
                }

                PermissionAuditRow(
                    icon = Icons.Filled.CameraAlt,
                    title = "Camera",
                    granted = cameraGranted,
                    canRequest = role == UserRole.CHILD && !cameraGranted,
                    onRequest = { cameraLauncher.launch(Manifest.permission.CAMERA) }
                )
                PermissionAuditRow(
                    icon = Icons.Filled.Mic,
                    title = "Microphone",
                    granted = micGranted,
                    canRequest = role == UserRole.CHILD && !micGranted,
                    onRequest = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )
                PermissionAuditRow(
                    icon = Icons.Filled.LocationOn,
                    title = "Location",
                    granted = locationGranted,
                    canRequest = role == UserRole.CHILD && !locationGranted,
                    onRequest = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
                )
                PermissionAuditRow(
                    icon = Icons.Filled.Contacts,
                    title = "Contacts",
                    granted = contactsGranted,
                    canRequest = role == UserRole.CHILD && !contactsGranted,
                    onRequest = { contactsLauncher.launch(Manifest.permission.READ_CONTACTS) }
                )
                PermissionAuditRow(
                    icon = Icons.Filled.Notifications,
                    title = "Notifications",
                    granted = notificationsGranted,
                    canRequest = role == UserRole.CHILD && !notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                    onRequest = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
                PermissionAuditRow(
                    icon = Icons.Filled.PermMedia,
                    title = "Selected Media (Photo Picker)",
                    granted = true,
                    canRequest = false,
                    statusOverride = "Zero-Permission Picker",
                    onRequest = {}
                )
                PermissionAuditRow(
                    icon = Icons.Filled.QueryStats,
                    title = "Usage Access (Screen Time)",
                    granted = usageGranted,
                    canRequest = role == UserRole.CHILD,
                    buttonTextOverride = if (usageGranted) "Manage in Settings" else "Grant Usage Access",
                    onRequest = {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    }
                )
            }
        }
    }
}

@Composable
private fun PermissionAuditRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    granted: Boolean,
    canRequest: Boolean,
    statusOverride: String? = null,
    buttonTextOverride: String = "Grant via System",
    onRequest: () -> Unit
) {
    GuardCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
                }
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    StatusPill(
                        label = statusOverride ?: if (granted) "Granted" else "Not Granted",
                        tone = if (granted) StatusTone.SAFE else StatusTone.WARNING
                    )
                }
            }
            if (canRequest) {
                OutlinedButton(
                    onClick = onRequest,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(buttonTextOverride)
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    role: UserRole,
    email: String,
    parentProfile: ParentProfile?,
    childDevice: ChildDevice?,
    onSaveParentProfile: (displayName: String, email: String, familyName: String) -> Unit,
    onSignOut: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    var displayName by remember(parentProfile?.displayName) { mutableStateOf(parentProfile?.displayName ?: "") }
    var familyName by remember(parentProfile?.familyName) { mutableStateOf(parentProfile?.familyName ?: "") }

    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Profile",
                subtitle = if (role == UserRole.PARENT) "Parent Account" else "Child Device Account",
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
                GuardCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (role == UserRole.PARENT) Icons.Filled.AdminPanelSettings else Icons.Filled.ChildCare,
                                contentDescription = "User role",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            StatusPill(
                                label = role.name,
                                tone = StatusTone.NEUTRAL
                            )
                            Text(
                                text = if (role == UserRole.PARENT) (parentProfile?.displayName ?: "Parent") else (childDevice?.childName ?: "Child"),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = email.ifBlank { "Google Account" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (role == UserRole.PARENT) {
                    GuardCard {
                        Text("Edit Parent Profile", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Parent Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = familyName,
                            onValueChange = { familyName = it },
                            label = { Text("Family Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = { onSaveParentProfile(displayName, email, familyName) },
                            enabled = displayName.isNotBlank() && familyName.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Save Profile Changes")
                        }
                    }
                } else if (childDevice != null) {
                    GuardCard {
                        Text("Linked Device Details", style = MaterialTheme.typography.titleMedium)
                        Text("Device: ${childDevice.deviceModel}", style = MaterialTheme.typography.bodyMedium)
                        Text("Android: ${childDevice.androidVersion}", style = MaterialTheme.typography.bodyMedium)
                        Text("Pairing Code: ${childDevice.pairingCode}", style = MaterialTheme.typography.bodyMedium)
                    }
                }

                OutlinedButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("profile_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    role: UserRole,
    onOpenProfile: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenPairing: () -> Unit,
    onSignOut: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Settings",
                subtitle = "Privacy, Permissions & System",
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
                GuardCard {
                    Text("Account & Controls", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(
                        onClick = onOpenProfile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Manage Profile")
                    }
                    OutlinedButton(
                        onClick = onOpenPermissions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Permission Management")
                    }
                    if (role == UserRole.CHILD) {
                        OutlinedButton(
                            onClick = onOpenPairing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Pair / Re-Link Device")
                        }
                    }
                }

                GuardCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Transparency & Uninstall Freedom", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "FamilyGuard never uses device-admin locks, hidden background persistence, or anti-uninstall tricks. You can inspect permissions or uninstall normally via Android Settings at any time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                            context.startActivity(intent)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Android System App Info")
                    }
                }

                GuardCard {
                    Text("Storage Architecture", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "MVP uses Firestore metadata with a modular FileStorageProvider abstraction ready for Firebase Storage. Firestore never stores fake uploaded file URLs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("settings_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Secure Sign Out")
                }
            }
        }
    }
}
