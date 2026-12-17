package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.device.RealBatteryInfo
import com.example.data.device.RealDeviceInfo
import com.example.data.device.RealPermissionSnapshot
import com.example.data.model.ChildDevice
import com.example.data.model.ConnectionStatus
import com.example.data.model.LocationUpdate
import com.example.data.model.SharedContact
import com.example.data.model.SharedFile
import com.example.data.model.SharedFileCategory
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FamilyGuardTopBar
import com.example.ui.components.GuardCard
import com.example.ui.components.HeroGradientCard
import com.example.ui.components.LoadingStateBox
import com.example.ui.components.ResponsiveScreenColumn
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.formatBytes
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AmberNotice
import com.example.ui.theme.AmberSoft
import com.example.ui.theme.CrimsonAlert

@Composable
fun ChildDashboardScreen(
    childDevice: ChildDevice?,
    deviceInfo: RealDeviceInfo,
    batteryInfo: RealBatteryInfo,
    permissions: RealPermissionSnapshot,
    isSyncing: Boolean,
    feedbackMessage: String?,
    errorMessage: String?,
    onClearFeedback: () -> Unit,
    onSyncNow: (parentId: String) -> Unit,
    onToggleLocationSharing: (parentId: String, enabled: Boolean) -> Unit,
    onDisconnect: (parentId: String) -> Unit,
    onOpenPairScreen: () -> Unit,
    onSendSos: (String) -> Unit,
    onNavigateFiles: () -> Unit,
    onNavigateContacts: () -> Unit,
    onNavigateLocation: () -> Unit,
    onNavigateScreenTime: () -> Unit,
    onNavigatePermissions: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateSettings: () -> Unit
) {
    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "FamilyGuard Child",
                subtitle = childDevice?.childName ?: deviceInfo.deviceName,
                actions = {
                    IconButton(
                        onClick = onNavigateSettings,
                        modifier = Modifier.testTag("child_settings_icon_button")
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
                if (childDevice == null || childDevice.statusEnum() == ConnectionStatus.DISCONNECTED) {
                    EmptyStateCard(
                        icon = Icons.Filled.PhoneAndroid,
                        title = "Not paired to a parent",
                        description = "Enter a parent pairing code to connect this device and choose what you want to share.",
                        actionLabel = "Pair with Parent",
                        onAction = onOpenPairScreen
                    )
                    return@ResponsiveScreenColumn
                }

                if (childDevice.statusEnum() == ConnectionStatus.DISCONNECT_REQUESTED) {
                    Surface(
                        color = AmberSoft,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.WarningAmber, contentDescription = "Disconnect notice", tint = AmberNotice)
                                Text(
                                    "Parent Disconnect Notice",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color(0xFF78350F)
                                )
                            }
                            Text(
                                "Your parent requested to disconnect this device. Confirm below to stop sharing and unlink.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF78350F)
                            )
                            Button(
                                onClick = { onDisconnect(childDevice.parentId) },
                                colors = ButtonDefaults.buttonColors(containerColor = AmberNotice),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("confirm_disconnect_button")
                            ) {
                                Text("Confirm Disconnect")
                            }
                        }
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

                HeroGradientCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Connected Device",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = childDevice.childName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                            Text(
                                text = "${deviceInfo.deviceModel} • ${deviceInfo.androidVersion}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                        StatusPill(label = "Active", tone = StatusTone.SAFE)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                imageVector = if (batteryInfo.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                contentDescription = "Battery",
                                tint = Color.White
                            )
                            Text(
                                "${batteryInfo.batteryPercent}%",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Button(
                            onClick = { onSyncNow(childDevice.parentId) },
                            enabled = !isSyncing,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("sync_device_status_button")
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (isSyncing) "Syncing..." else "Sync Status")
                        }
                    }
                }

                GuardCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Location Sharing", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (childDevice.locationSharingEnabled) "Sharing active — tap to pause" else "Paused — location is not tracked",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = childDevice.locationSharingEnabled,
                            onCheckedChange = { enabled -> onToggleLocationSharing(childDevice.parentId, enabled) },
                            modifier = Modifier.testTag("child_location_switch")
                        )
                    }
                }

                Button(
                    onClick = { onSendSos("🚨 Emergency: Assistance required from child device!") },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("child_sos_button")
                ) {
                    Icon(Icons.Filled.WarningAmber, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("🚨 Send Emergency SOS Check-in", style = MaterialTheme.typography.titleMedium, color = Color.White)
                }

                Text("Share & Manage", style = MaterialTheme.typography.titleLarge)

                ChildActionTile(
                    icon = Icons.Filled.FolderShared,
                    title = "Share Photos, Videos & Documents",
                    subtitle = "Use Android Photo Picker or Document Picker to share selected items.",
                    testTag = "child_tile_files",
                    onClick = onNavigateFiles
                )
                ChildActionTile(
                    icon = Icons.Filled.Contacts,
                    title = "Share Selected Contacts",
                    subtitle = "Pick individual contacts to share with your parent.",
                    testTag = "child_tile_contacts",
                    onClick = onNavigateContacts
                )
                ChildActionTile(
                    icon = Icons.Filled.LocationOn,
                    title = "Location Controls",
                    subtitle = "Share a snapshot or pause location sharing anytime.",
                    testTag = "child_tile_location",
                    onClick = onNavigateLocation
                )
                ChildActionTile(
                    icon = Icons.Filled.Schedule,
                    title = "Screen Time & App Usage",
                    subtitle = if (permissions.usageAccessGranted) "Usage Access active" else "Usage Access needed for stats",
                    testTag = "child_tile_screen_time",
                    onClick = onNavigateScreenTime
                )
                ChildActionTile(
                    icon = Icons.Filled.Security,
                    title = "Permission Management",
                    subtitle = "Review and revoke granted system permissions.",
                    testTag = "child_tile_permissions",
                    onClick = onNavigatePermissions
                )
                ChildActionTile(
                    icon = Icons.Filled.History,
                    title = "Activity History",
                    subtitle = "See every connection, share, and permission event.",
                    testTag = "child_tile_history",
                    onClick = onNavigateHistory
                )

                OutlinedButton(
                    onClick = { onDisconnect(childDevice.parentId) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("child_disconnect_button")
                ) {
                    Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Disconnect from Family")
                }
            }
        }
    }
}

@Composable
private fun ChildActionTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    GuardCard(
        modifier = Modifier
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun SharedFilesScreen(
    role: UserRole,
    linkedParentId: String?,
    filesState: UiState<List<SharedFile>>,
    feedbackMessage: String?,
    errorMessage: String?,
    onClearFeedback: () -> Unit,
    onShareMediaOrDoc: (parentId: String, uri: Uri, category: SharedFileCategory?) -> Unit,
    onDeleteFile: (SharedFile) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && !linkedParentId.isNullOrBlank()) {
            onShareMediaOrDoc(linkedParentId, uri, null)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && !linkedParentId.isNullOrBlank()) {
            onShareMediaOrDoc(linkedParentId, uri, SharedFileCategory.DOCUMENT)
        }
    }

    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Shared Files",
                subtitle = "Photo Picker & Document Metadata",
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
                if (!errorMessage.isNullOrBlank()) {
                    ErrorBanner(message = errorMessage, onDismiss = onClearFeedback)
                }
                if (!feedbackMessage.isNullOrBlank()) {
                    GuardCard {
                        Text(feedbackMessage, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                if (role == UserRole.CHILD && !linkedParentId.isNullOrBlank()) {
                    GuardCard {
                        Text("Share Selected Media or Documents", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Uses Android Photo Picker and Document Picker so private files are never scanned automatically. Metadata is synced without storing fake file URLs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pick_photo_video_button")
                            ) {
                                Icon(Icons.Filled.PermMedia, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Photo / Video")
                            }
                            OutlinedButton(
                                onClick = { documentPickerLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("pick_document_button")
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Document")
                            }
                        }
                    }
                }

                when (filesState) {
                    is UiState.Loading -> LoadingStateBox("Loading shared files...")
                    is UiState.Error -> ErrorBanner(message = filesState.message)
                    is UiState.Success -> {
                        if (filesState.data.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Filled.FolderShared,
                                title = "No files shared yet",
                                description = if (role == UserRole.CHILD) {
                                    "Choose a photo, video, or document above to share its metadata with your parent."
                                } else {
                                    "Files explicitly selected by your child via Android Photo Picker or Document Picker appear here."
                                }
                            )
                        } else {
                            filesState.data.forEach { file ->
                                val icon = when (file.categoryEnum()) {
                                    SharedFileCategory.PHOTO -> Icons.Filled.Image
                                    SharedFileCategory.VIDEO -> Icons.Filled.VideoFile
                                    SharedFileCategory.DOCUMENT -> Icons.Filled.Description
                                }
                                GuardCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(MaterialTheme.shapes.small)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(icon, contentDescription = file.category, tint = MaterialTheme.colorScheme.primary)
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(file.fileName, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${file.category} • ${file.mimeType} • ${formatBytes(file.sizeBytes)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                "Shared ${formatTimestamp(file.sharedAt)} • Metadata synced",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteFile(file) },
                                            modifier = Modifier.testTag("delete_file_${file.id}")
                                        ) {
                                            Icon(
                                                Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete shared file",
                                                tint = CrimsonAlert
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
    }
}

@Composable
fun SharedContactsScreen(
    role: UserRole,
    linkedParentId: String?,
    contactsPermissionGranted: Boolean,
    contactsState: UiState<List<SharedContact>>,
    feedbackMessage: String?,
    errorMessage: String?,
    onClearFeedback: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onShareContactUri: (parentId: String, contactUri: Uri) -> Unit,
    onRevokeContact: (SharedContact) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val pickContactLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickContact()
    ) { uri ->
        if (uri != null && !linkedParentId.isNullOrBlank()) {
            onShareContactUri(linkedParentId, uri)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted) {
            pickContactLauncher.launch(null)
        }
    }

    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Shared Contacts",
                subtitle = "Selective Contact Sharing",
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
                if (!errorMessage.isNullOrBlank()) {
                    ErrorBanner(message = errorMessage, onDismiss = onClearFeedback)
                }
                if (!feedbackMessage.isNullOrBlank()) {
                    GuardCard {
                        Text(feedbackMessage, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                if (role == UserRole.CHILD && !linkedParentId.isNullOrBlank()) {
                    GuardCard {
                        Text("Select Individual Contact to Share", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Only contacts you explicitly pick are shared. Your full address book is never uploaded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                if (contactsPermissionGranted) {
                                    pickContactLauncher.launch(null)
                                } else {
                                    permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("pick_contact_button")
                        ) {
                            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (contactsPermissionGranted) "Pick Contact to Share" else "Grant Contacts & Pick")
                        }
                    }
                }

                when (contactsState) {
                    is UiState.Loading -> LoadingStateBox("Loading shared contacts...")
                    is UiState.Error -> ErrorBanner(message = contactsState.message)
                    is UiState.Success -> {
                        if (contactsState.data.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Filled.Contacts,
                                title = "No contacts shared",
                                description = "Selected contacts shared by the child device will appear here and can be revoked anytime."
                            )
                        } else {
                            contactsState.data.forEach { contact ->
                                GuardCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(contact.displayName, style = MaterialTheme.typography.titleMedium)
                                            if (contact.phoneNumber.isNotBlank()) {
                                                Text(contact.phoneNumber, style = MaterialTheme.typography.bodyMedium)
                                            }
                                            if (!contact.email.isNullOrBlank()) {
                                                Text(
                                                    contact.email,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                "Shared ${formatTimestamp(contact.createdAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onRevokeContact(contact) },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("revoke_contact_${contact.id}")
                                        ) {
                                            Text("Revoke")
                                        }
                                    }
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
fun LocationScreen(
    role: UserRole,
    childDevice: ChildDevice?,
    locationPermissionGranted: Boolean,
    locationsState: UiState<List<LocationUpdate>>,
    feedbackMessage: String?,
    errorMessage: String?,
    onClearFeedback: () -> Unit,
    onRefreshPermissions: () -> Unit,
    onToggleSharing: (parentId: String, enabled: Boolean) -> Unit,
    onShareLocationNow: (parentId: String, sharingEnabled: Boolean) -> Unit,
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshPermissions()
        if (granted && childDevice != null) {
            onToggleSharing(childDevice.parentId, true)
        }
    }

    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Location Sharing",
                subtitle = "Transparent Consent-Based Location",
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
                if (!errorMessage.isNullOrBlank()) {
                    ErrorBanner(message = errorMessage, onDismiss = onClearFeedback)
                }
                if (!feedbackMessage.isNullOrBlank()) {
                    GuardCard {
                        Text(feedbackMessage, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                val sharingActive = childDevice?.locationSharingEnabled == true
                HeroGradientCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                imageVector = if (sharingActive) Icons.Filled.LocationOn else Icons.Filled.LocationOff,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = if (sharingActive) "Location Sharing Active" else "Location Sharing Paused",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = if (sharingActive) "Child has enabled location updates" else "No location is tracked while paused",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }

                if (role == UserRole.CHILD && childDevice != null) {
                    GuardCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Allow Parent to View Location", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (locationPermissionGranted) "System location permission granted" else "System location permission required",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = sharingActive && locationPermissionGranted,
                                onCheckedChange = { enable ->
                                    if (enable && !locationPermissionGranted) {
                                        locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                    } else {
                                        onToggleSharing(childDevice.parentId, enable)
                                    }
                                },
                                modifier = Modifier.testTag("location_sharing_toggle")
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!locationPermissionGranted) {
                                OutlinedButton(
                                    onClick = { locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Grant Location")
                                }
                            }
                            Button(
                                onClick = { onShareLocationNow(childDevice.parentId, sharingActive) },
                                enabled = locationPermissionGranted && sharingActive,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("share_location_now_button")
                            ) {
                                Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Share Current Fix")
                            }
                        }
                    }
                }

                when (locationsState) {
                    is UiState.Loading -> LoadingStateBox("Loading shared locations...")
                    is UiState.Error -> ErrorBanner(message = locationsState.message)
                    is UiState.Success -> {
                        val latest = locationsState.data.firstOrNull()
                        if (latest == null) {
                            EmptyStateCard(
                                icon = Icons.Filled.LocationOff,
                                title = "No location snapshots yet",
                                description = "Location coordinates appear here only after the child enables location sharing and shares a snapshot."
                            )
                        } else {
                            GuardCard {
                                StatusPill(label = "Latest Shared Location", tone = StatusTone.SAFE)
                                Text(
                                    text = latest.addressLabel ?: "Coordinates Shared",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Lat: ${"%.5f".format(latest.latitude)}, Lon: ${"%.5f".format(latest.longitude)}\nAccuracy: ±${latest.accuracyMeters.toInt()}m (${latest.providerName})\nUpdated: ${formatTimestamp(latest.recordedAt)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = {
                                        val geoUri = Uri.parse("geo:${latest.latitude},${latest.longitude}?q=${latest.latitude},${latest.longitude}(Child+Device)")
                                        context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open in Maps")
                                }
                            }

                            if (locationsState.data.size > 1) {
                                Text("Location History", style = MaterialTheme.typography.titleMedium)
                                locationsState.data.drop(1).take(10).forEach { item ->
                                    GuardCard {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                item.addressLabel ?: "${"%.4f".format(item.latitude)}, ${"%.4f".format(item.longitude)}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                formatTimestamp(item.recordedAt),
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
            }
        }
    }
}
