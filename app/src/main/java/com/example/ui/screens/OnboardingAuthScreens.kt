package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PermMedia
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.device.RealDeviceInfo
import com.example.data.device.RealPermissionSnapshot
import com.example.data.model.PairingRequest
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FamilyGuardTopBar
import com.example.ui.components.GoogleSignInButton
import com.example.ui.components.GuardCard
import com.example.ui.components.HeroGradientCard
import com.example.ui.components.ResponsiveScreenColumn
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.CobaltBlue
import com.example.ui.theme.DeepCobalt
import com.example.ui.theme.SkyAzure

@Composable
fun SplashScreen() {
    var appear by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appear = true }
    val scale by animateFloatAsState(
        targetValue = if (appear) 1f else 0.85f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "splashScale"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DeepCobalt, CobaltBlue, SkyAzure))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .scale(scale)
                .padding(32.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = "FamilyGuard Shield",
                    tint = Color.White,
                    modifier = Modifier.size(52.dp)
                )
            }
            Text(
                text = "FamilyGuard",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White
            )
            Text(
                text = "Transparent digital safety for families",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
fun WelcomeScreen(
    onParentRoleSelected: () -> Unit,
    onChildRoleSelected: () -> Unit
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            ResponsiveScreenColumn {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(MaterialTheme.shapes.extraLarge)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_welcome_hero_1797419382861),
                        contentDescription = "FamilyGuard connected family illustration",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(label = "Consent-First Parental Care", tone = StatusTone.NEUTRAL)
                    Text(
                        text = "Welcome to FamilyGuard",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Choose how this device will be used. Parents oversee screen time, shared media, and safety updates; children always see and control what is shared.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                RoleChoiceCard(
                    icon = Icons.Filled.AdminPanelSettings,
                    title = "I'm a Parent",
                    subtitle = "Create or sign in to your family dashboard, generate pairing codes, and view connected child devices.",
                    badge = "Parent Role",
                    testTag = "welcome_parent_card",
                    onClick = onParentRoleSelected
                )

                RoleChoiceCard(
                    icon = Icons.Filled.ChildCare,
                    title = "I'm a Child Device",
                    subtitle = "Join a family with a temporary pairing code, review requested permissions, and share safely.",
                    badge = "Child Role",
                    testTag = "welcome_child_card",
                    onClick = onChildRoleSelected
                )

                GuardCard {
                    Text(
                        text = "Privacy & System Integrity",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "FamilyGuard uses official Android permissions, Photo Picker, and Usage Access. It never hides icons, scans private files silently, or blocks uninstallation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleChoiceCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String,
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
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StatusPill(label = badge, tone = StatusTone.NEUTRAL)
                Text(title, style = MaterialTheme.typography.titleLarge)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ParentLoginScreen(
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    onGoToRegister: () -> Unit,
    onSendPasswordReset: (String) -> Unit,
    statusMessage: String?,
    errorMessage: String?,
    onClearFeedback: () -> Unit
) {
    var localError by remember { mutableStateOf<String?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var resetEmail by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Parent Sign In",
                subtitle = "FamilyGuard Parent Portal",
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
                HeroGradientCard {
                    Text(
                        text = "Sign in to manage your family",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )
                    Text(
                        text = "Authenticate securely with your Google account to access your connected child devices, screen time analytics, and pairing codes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }

                val activeError = localError ?: errorMessage
                if (!activeError.isNullOrBlank()) {
                    ErrorBanner(message = activeError) {
                        localError = null
                        onClearFeedback()
                    }
                }
                if (!statusMessage.isNullOrBlank()) {
                    GuardCard {
                        Text(statusMessage, color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                GuardCard {
                    Text("Secure Parent Authentication", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Uses Google Sign-In via Android Credential Manager linked to Firebase Authentication.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    GoogleSignInButton(
                        text = "Sign in with Google",
                        onAuthSuccess = onSignedIn,
                        onAuthError = { msg -> localError = msg }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = { showResetDialog = true },
                            modifier = Modifier.testTag("forgot_password_button")
                        ) {
                            Icon(Icons.Filled.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Forgot Password?")
                        }
                        TextButton(
                            onClick = onGoToRegister,
                            modifier = Modifier.testTag("go_to_register_button")
                        ) {
                            Text("Create Parent Profile")
                        }
                    }
                }

                GuardCard {
                    Text("Firebase Console Note", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "This environment provisions Google Sign-In automatically. If your deployment also requires Email & Password login, enable the Email/Password provider in Firebase Console -> Authentication -> Sign-in method.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Password via Email") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Enter the parent account email to trigger a Firebase password reset email.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = resetEmail,
                        onValueChange = { resetEmail = it },
                        label = { Text("Parent Email") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendPasswordReset(resetEmail)
                        showResetDialog = false
                    },
                    enabled = resetEmail.contains("@")
                ) {
                    Text("Send Reset Link")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ParentRegistrationScreen(
    isSignedIn: Boolean,
    initialName: String,
    initialEmail: String,
    initialFamilyName: String,
    busyMessage: String?,
    errorMessage: String?,
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    onSaveParentProfile: (displayName: String, email: String, familyName: String) -> Unit
) {
    var displayName by remember(initialName) { mutableStateOf(initialName) }
    var email by remember(initialEmail) { mutableStateOf(initialEmail) }
    var familyName by remember(initialFamilyName) { mutableStateOf(initialFamilyName) }
    var authError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Parent Registration",
                subtitle = "Set up your family workspace",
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
                val activeError = authError ?: errorMessage
                if (!activeError.isNullOrBlank()) {
                    ErrorBanner(message = activeError) { authError = null }
                }

                if (!isSignedIn) {
                    GuardCard {
                        Text("Step 1: Verify Parent Account", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Sign in with Google to create your encrypted Firebase parent identity, then customize your family profile.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        GoogleSignInButton(
                            text = "Sign up with Google",
                            onAuthSuccess = onSignedIn,
                            onAuthError = { authError = it }
                        )
                    }
                } else {
                    GuardCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.FamilyRestroom, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Parent & Family Details", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Parent Full Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("parent_name_input")
                        )
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Parent Email") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("parent_email_input")
                        )
                        OutlinedTextField(
                            value = familyName,
                            onValueChange = { familyName = it },
                            label = { Text("Family Name (e.g., Mercer Family)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("family_name_input")
                        )

                        Button(
                            onClick = { onSaveParentProfile(displayName, email, familyName) },
                            enabled = displayName.isNotBlank() && familyName.isNotBlank() && busyMessage == null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_parent_profile_button")
                        ) {
                            if (busyMessage != null) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Continue to Parent Dashboard")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChildPairingScreen(
    isSignedIn: Boolean,
    deviceInfo: RealDeviceInfo,
    pendingPairing: PairingRequest?,
    busyMessage: String?,
    errorMessage: String?,
    onBack: () -> Unit,
    onSignedIn: () -> Unit,
    onLookupCode: (String) -> Unit,
    onApprovePairing: (PairingRequest, String) -> Unit,
    onClearLookup: () -> Unit
) {
    var pairingCode by remember { mutableStateOf("") }
    var childName by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Child Device Pairing",
                subtitle = "Consent & Device Linking",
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
                val activeError = authError ?: errorMessage
                if (!activeError.isNullOrBlank()) {
                    ErrorBanner(message = activeError) { authError = null }
                }

                GuardCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.PhoneAndroid, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("This Device Information", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${deviceInfo.deviceName} • ${deviceInfo.androidVersion}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        "Only the permissions you approve on the next screen will be active. You can pause location or revoke any permission at any time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!isSignedIn) {
                    GuardCard {
                        Text("Step 1: Sign in on Child Device", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Sign in with a Google account for this child device so your pairing approval is verified securely.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        GoogleSignInButton(
                            text = "Sign in with Google",
                            onAuthSuccess = onSignedIn,
                            onAuthError = { authError = it }
                        )
                    }
                } else if (pendingPairing == null) {
                    GuardCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Enter Parent Pairing Code", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedTextField(
                            value = pairingCode,
                            onValueChange = { pairingCode = it.uppercase().take(16) },
                            label = { Text("8-Character Code (e.g., FG7X2K9P)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pairing_code_input")
                        )
                        Button(
                            onClick = { onLookupCode(pairingCode) },
                            enabled = pairingCode.trim().length >= 6 && busyMessage == null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("verify_pairing_code_button")
                        ) {
                            if (busyMessage != null) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text("Verify Pairing Code")
                            }
                        }
                    }
                } else {
                    GuardCard {
                        StatusPill(label = "Parent Verified", tone = StatusTone.SAFE)
                        Text(
                            text = "Connect to ${pendingPairing.familyName}?",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Parent: ${pendingPairing.parentName}\nCode: ${pendingPairing.code}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Requested capabilities (optional & user-controlled): Screen Time (Usage Access), Location Sharing, Photo/Document Picker, Selected Contacts, Device Battery & Status.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = childName,
                            onValueChange = { childName = it },
                            label = { Text("Child Name (e.g., Maya)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("child_name_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onClearLookup,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = { onApprovePairing(pendingPairing, childName) },
                                enabled = childName.isNotBlank() && busyMessage == null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("approve_pairing_button")
                            ) {
                                Text("Approve & Connect")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionSetupScreen(
    permissions: RealPermissionSnapshot,
    onRefreshPermissions: () -> Unit,
    onPermissionToggled: (label: String, granted: Boolean) -> Unit,
    onContinueToDashboard: () -> Unit
) {
    val context = LocalContext.current

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        onPermissionToggled("Camera", granted)
    }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        onPermissionToggled("Microphone", granted)
    }
    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        onPermissionToggled("Location", granted)
    }
    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        onPermissionToggled("Contacts", granted)
    }
    val notificationsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onRefreshPermissions()
        onPermissionToggled("Notifications", granted)
    }

    LaunchedEffect(Unit) { onRefreshPermissions() }

    Scaffold(
        topBar = {
            FamilyGuardTopBar(
                title = "Permission Setup",
                subtitle = "Grant only what you choose to share"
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
                    Text("System Permission Controls", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Every permission below uses Android's official system prompt. You can review or revoke any access later in Permission Management or Android Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                PermissionSetupRow(
                    icon = Icons.Filled.QueryStats,
                    title = "Usage Access (Screen Time)",
                    description = "Required for Android UsageStatsManager daily/weekly/monthly screen time reports.",
                    granted = permissions.usageAccessGranted,
                    actionLabel = if (permissions.usageAccessGranted) "Enabled" else "Open Usage Settings",
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    }
                )

                PermissionSetupRow(
                    icon = Icons.Filled.LocationOn,
                    title = "Location",
                    description = "Share location snapshots only when location sharing is toggled on.",
                    granted = permissions.locationGranted,
                    actionLabel = if (permissions.locationGranted) "Granted" else "Allow Location",
                    onClick = { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
                )

                PermissionSetupRow(
                    icon = Icons.Filled.Contacts,
                    title = "Contacts",
                    description = "Share only individual contacts you explicitly pick.",
                    granted = permissions.contactsGranted,
                    actionLabel = if (permissions.contactsGranted) "Granted" else "Allow Contacts",
                    onClick = { contactsLauncher.launch(Manifest.permission.READ_CONTACTS) }
                )

                PermissionSetupRow(
                    icon = Icons.Filled.Notifications,
                    title = "Notifications",
                    description = "Receive visible pairing and disconnect notices.",
                    granted = permissions.notificationsGranted,
                    actionLabel = if (permissions.notificationsGranted) "Granted" else "Allow Notifications",
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationsLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )

                PermissionSetupRow(
                    icon = Icons.Filled.CameraAlt,
                    title = "Camera",
                    description = "Optional camera access if capturing photos directly.",
                    granted = permissions.cameraGranted,
                    actionLabel = if (permissions.cameraGranted) "Granted" else "Allow Camera",
                    onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) }
                )

                PermissionSetupRow(
                    icon = Icons.Filled.Mic,
                    title = "Microphone",
                    description = "Optional microphone access status monitored for transparency.",
                    granted = permissions.microphoneGranted,
                    actionLabel = if (permissions.microphoneGranted) "Granted" else "Allow Mic",
                    onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                )

                PermissionSetupRow(
                    icon = Icons.Filled.PermMedia,
                    title = "Selected Media (Photo Picker)",
                    description = "Uses Android's zero-permission Photo Picker so private galleries are never scanned.",
                    granted = true,
                    actionLabel = "Picker Ready",
                    onClick = onRefreshPermissions
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRefreshPermissions,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                    ) {
                        Text("Refresh Status")
                    }
                    Button(
                        onClick = onContinueToDashboard,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("finish_permission_setup_button")
                    ) {
                        Text("Open Dashboard")
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionSetupRow(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onClick: () -> Unit
) {
    GuardCard {
        Row(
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
                Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (granted) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Granted",
                    tint = MaterialTheme.colorScheme.tertiary
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatusPill(
                label = if (granted) "Granted" else "Not Granted",
                tone = if (granted) StatusTone.SAFE else StatusTone.WARNING
            )
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier.height(48.dp)
            ) {
                Text(actionLabel)
            }
        }
    }
}
