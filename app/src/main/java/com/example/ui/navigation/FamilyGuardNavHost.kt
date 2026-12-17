package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.device.DeviceTelemetryManager
import com.example.data.firebase.FamilyGuardRepository
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.sendFirebasePasswordReset
import com.example.data.firebase.signOut
import com.example.data.model.ConnectionStatus
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.ui.components.ErrorBanner
import com.example.ui.components.LoadingStateBox
import com.example.ui.screens.ActivityHistoryScreen
import com.example.ui.screens.AppUsageScreen
import com.example.ui.screens.ChildDashboardScreen
import com.example.ui.screens.ChildPairingScreen
import com.example.ui.screens.DeviceDetailsScreen
import com.example.ui.screens.LocationScreen
import com.example.ui.screens.ParentDashboardScreen
import com.example.ui.screens.ParentLoginScreen
import com.example.ui.screens.ParentRegistrationScreen
import com.example.ui.screens.PermissionManagementScreen
import com.example.ui.screens.PermissionSetupScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ScreenTimeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SharedContactsScreen
import com.example.ui.screens.SharedFilesScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WelcomeScreen
import com.example.viewmodel.DashboardViewModel
import com.example.viewmodel.SessionViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class OnboardingEntry {
    NONE,
    PARENT_LOGIN,
    PARENT_REGISTER,
    CHILD_PAIRING
}

@Composable
fun FamilyGuardRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var splashDone by rememberSaveable { mutableStateOf(false) }
    var pendingEntryName by rememberSaveable { mutableStateOf(OnboardingEntry.NONE.name) }
    val pendingEntry = OnboardingEntry.entries.firstOrNull { it.name == pendingEntryName } ?: OnboardingEntry.NONE

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope
        )
        delay(850L)
        splashDone = true
    }

    if (!splashDone) {
        SplashScreen()
        return
    }

    val user = currentUser
    if (user == null) {
        UnauthenticatedNavHost(
            onEntryChanged = { pendingEntryName = it.name }
        )
    } else {
        key(user.uid) {
            AuthenticatedSessionHost(
                user = user,
                initialEntry = pendingEntry,
                onSignedOut = { pendingEntryName = OnboardingEntry.NONE.name }
            )
        }
    }
}

@Composable
private fun UnauthenticatedNavHost(
    onEntryChanged: (OnboardingEntry) -> Unit
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    var resetStatus by remember { mutableStateOf<String?>(null) }
    var resetError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val telemetry = remember(context) { DeviceTelemetryManager(context.applicationContext) }

    NavHost(navController = navController, startDestination = Routes.WELCOME) {
        composable(Routes.WELCOME) {
            WelcomeScreen(
                onParentRoleSelected = {
                    onEntryChanged(OnboardingEntry.PARENT_LOGIN)
                    navController.navigate(Routes.PARENT_LOGIN)
                },
                onChildRoleSelected = {
                    onEntryChanged(OnboardingEntry.CHILD_PAIRING)
                    navController.navigate(Routes.CHILD_PAIRING)
                }
            )
        }

        composable(Routes.PARENT_LOGIN) {
            ParentLoginScreen(
                onBack = { navController.popBackStack() },
                onSignedIn = { onEntryChanged(OnboardingEntry.PARENT_LOGIN) },
                onGoToRegister = {
                    onEntryChanged(OnboardingEntry.PARENT_REGISTER)
                    navController.navigate(Routes.PARENT_REGISTRATION)
                },
                onSendPasswordReset = { email ->
                    scope.launch {
                        val res = sendFirebasePasswordReset(email)
                        res.onSuccess {
                            resetError = null
                            resetStatus = "Password reset email sent to $email"
                        }.onFailure { err ->
                            resetStatus = null
                            resetError = err.localizedMessage ?: "Failed to send reset email"
                        }
                    }
                },
                statusMessage = resetStatus,
                errorMessage = resetError,
                onClearFeedback = {
                    resetStatus = null
                    resetError = null
                }
            )
        }

        composable(Routes.PARENT_REGISTRATION) {
            ParentRegistrationScreen(
                isSignedIn = false,
                initialName = "",
                initialEmail = "",
                initialFamilyName = "",
                busyMessage = null,
                errorMessage = null,
                onBack = { navController.popBackStack() },
                onSignedIn = { onEntryChanged(OnboardingEntry.PARENT_REGISTER) },
                onSaveParentProfile = { _, _, _ -> }
            )
        }

        composable(Routes.CHILD_PAIRING) {
            ChildPairingScreen(
                isSignedIn = false,
                deviceInfo = telemetry.readDeviceInfo(),
                pendingPairing = null,
                busyMessage = null,
                errorMessage = null,
                onBack = { navController.popBackStack() },
                onSignedIn = { onEntryChanged(OnboardingEntry.CHILD_PAIRING) },
                onLookupCode = {},
                onApprovePairing = { _, _ -> },
                onClearLookup = {}
            )
        }
    }
}

@Composable
private fun AuthenticatedSessionHost(
    user: FirebaseUser,
    initialEntry: OnboardingEntry,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val sessionViewModel: SessionViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                SessionViewModel(
                    repository = FamilyGuardRepository(db),
                    telemetryManager = DeviceTelemetryManager(app),
                    currentUserId = user.uid,
                    currentEmail = user.email ?: "",
                    currentDisplayName = user.displayName ?: ""
                )
            }
        }
    )

    val userAccountState by sessionViewModel.userAccountState.collectAsStateWithLifecycle()
    val parentProfileState by sessionViewModel.parentProfileState.collectAsStateWithLifecycle()
    val childDeviceState by sessionViewModel.childDeviceState.collectAsStateWithLifecycle()
    val busyMessage by sessionViewModel.busyMessage.collectAsStateWithLifecycle()
    val statusMessage by sessionViewModel.statusMessage.collectAsStateWithLifecycle()
    val errorMessage by sessionViewModel.errorMessage.collectAsStateWithLifecycle()
    val pendingLookup by sessionViewModel.pendingPairingLookup.collectAsStateWithLifecycle()

    var localEntry by rememberSaveable(user.uid) { mutableStateOf(initialEntry.name) }
    val activeEntry = OnboardingEntry.entries.firstOrNull { it.name == localEntry } ?: OnboardingEntry.NONE

    when (val accountState = userAccountState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                LoadingStateBox("Loading your FamilyGuard profile...")
            }
        }
        is UiState.Error -> {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                ErrorBanner(message = accountState.message)
            }
        }
        is UiState.Success -> {
            val account = accountState.data
            if (account == null) {
                when (activeEntry) {
                    OnboardingEntry.PARENT_LOGIN, OnboardingEntry.PARENT_REGISTER -> {
                        ParentRegistrationScreen(
                            isSignedIn = true,
                            initialName = user.displayName ?: "",
                            initialEmail = user.email ?: "",
                            initialFamilyName = "${(user.displayName ?: "My").substringBefore(' ')}'s Family",
                            busyMessage = busyMessage,
                            errorMessage = errorMessage,
                            onBack = { localEntry = OnboardingEntry.NONE.name },
                            onSignedIn = {},
                            onSaveParentProfile = { name, email, family ->
                                sessionViewModel.saveParentProfile(name, email, family)
                            }
                        )
                    }
                    OnboardingEntry.CHILD_PAIRING -> {
                        ChildPairingScreen(
                            isSignedIn = true,
                            deviceInfo = sessionViewModel.localDeviceInfo,
                            pendingPairing = pendingLookup,
                            busyMessage = busyMessage,
                            errorMessage = errorMessage,
                            onBack = { localEntry = OnboardingEntry.NONE.name },
                            onSignedIn = {},
                            onLookupCode = { sessionViewModel.lookupPairingCode(it) },
                            onApprovePairing = { req, name ->
                                sessionViewModel.approvePairing(req, name) {}
                            },
                            onClearLookup = { sessionViewModel.clearPairingLookup() }
                        )
                    }
                    OnboardingEntry.NONE -> {
                        WelcomeScreen(
                            onParentRoleSelected = { localEntry = OnboardingEntry.PARENT_REGISTER.name },
                            onChildRoleSelected = { localEntry = OnboardingEntry.CHILD_PAIRING.name }
                        )
                    }
                }
            } else {
                val role = account.roleEnum()
                val parentProfile = (parentProfileState as? UiState.Success)?.data
                val childDevice = (childDeviceState as? UiState.Success)?.data

                val dashboardViewModel: DashboardViewModel = viewModel(
                    key = "${user.uid}_${role.name}",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                            DashboardViewModel(
                                repository = FamilyGuardRepository(db),
                                telemetryManager = DeviceTelemetryManager(app),
                                currentUserId = user.uid,
                                role = role
                            )
                        }
                    }
                )

                val handleSignOut: () -> Unit = {
                    signOut(credentialManager, scope, onSignOutComplete = onSignedOut)
                }

                AuthenticatedMainNavHost(
                    role = role,
                    email = user.email ?: account.email,
                    parentProfile = parentProfile,
                    childDevice = childDevice,
                    sessionViewModel = sessionViewModel,
                    dashboardViewModel = dashboardViewModel,
                    statusMessage = statusMessage,
                    sessionError = errorMessage,
                    onSignOut = handleSignOut
                )
            }
        }
    }
}

private data class BottomTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

@Composable
private fun AuthenticatedMainNavHost(
    role: UserRole,
    email: String,
    parentProfile: com.example.data.model.ParentProfile?,
    childDevice: com.example.data.model.ChildDevice?,
    sessionViewModel: SessionViewModel,
    dashboardViewModel: DashboardViewModel,
    statusMessage: String?,
    sessionError: String?,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val childrenState by dashboardViewModel.childrenState.collectAsStateWithLifecycle()
    val pairingRequestsState by dashboardViewModel.pairingRequestsState.collectAsStateWithLifecycle()
    val deviceStatusesState by dashboardViewModel.deviceStatusesState.collectAsStateWithLifecycle()
    val permissionsState by dashboardViewModel.permissionsState.collectAsStateWithLifecycle()
    val sharedFilesState by dashboardViewModel.sharedFilesState.collectAsStateWithLifecycle()
    val sharedContactsState by dashboardViewModel.sharedContactsState.collectAsStateWithLifecycle()
    val locationUpdatesState by dashboardViewModel.locationUpdatesState.collectAsStateWithLifecycle()
    val appUsageState by dashboardViewModel.appUsageState.collectAsStateWithLifecycle()
    val activityLogsState by dashboardViewModel.activityLogsState.collectAsStateWithLifecycle()
    val selectedChildId by dashboardViewModel.selectedChildId.collectAsStateWithLifecycle()
    val selectedPeriod by dashboardViewModel.selectedUsagePeriod.collectAsStateWithLifecycle()
    val localPermissions by dashboardViewModel.localPermissions.collectAsStateWithLifecycle()
    val localBattery by dashboardViewModel.localBattery.collectAsStateWithLifecycle()
    val isSyncing by dashboardViewModel.isSyncing.collectAsStateWithLifecycle()
    val feedbackMessage by dashboardViewModel.feedbackMessage.collectAsStateWithLifecycle()
    val errorMessage by dashboardViewModel.errorMessage.collectAsStateWithLifecycle()
    val pendingPairingLookup by sessionViewModel.pendingPairingLookup.collectAsStateWithLifecycle()
    val busyMessage by sessionViewModel.busyMessage.collectAsStateWithLifecycle()

    LaunchedEffect(role, childDevice?.parentId, childDevice?.connectionStatus) {
        if (role == UserRole.CHILD && childDevice != null && childDevice.statusEnum() == ConnectionStatus.CONNECTED) {
            dashboardViewModel.syncChildTelemetryAndUsage(childDevice.parentId)
        }
    }

    val startDestination = if (role == UserRole.PARENT) {
        Routes.PARENT_DASHBOARD
    } else if (childDevice == null || childDevice.statusEnum() == ConnectionStatus.DISCONNECTED) {
        Routes.CHILD_PAIRING
    } else {
        Routes.CHILD_DASHBOARD
    }

    val bottomTabs = remember(role) {
        if (role == UserRole.PARENT) {
            listOf(
                BottomTabItem(Routes.PARENT_DASHBOARD, "Dashboard", Icons.Filled.Dashboard, "nav_parent_dashboard"),
                BottomTabItem(Routes.SCREEN_TIME, "Screen Time", Icons.Filled.Schedule, "nav_screen_time"),
                BottomTabItem(Routes.LOCATION, "Location", Icons.Filled.LocationOn, "nav_location"),
                BottomTabItem(Routes.ACTIVITY_HISTORY, "History", Icons.Filled.History, "nav_history"),
                BottomTabItem(Routes.PROFILE, "Profile", Icons.Filled.Person, "nav_profile")
            )
        } else {
            listOf(
                BottomTabItem(Routes.CHILD_DASHBOARD, "Home", Icons.Filled.Dashboard, "nav_child_dashboard"),
                BottomTabItem(Routes.SHARED_FILES, "Files", Icons.Filled.FolderShared, "nav_files"),
                BottomTabItem(Routes.SHARED_CONTACTS, "Contacts", Icons.Filled.Contacts, "nav_contacts"),
                BottomTabItem(Routes.LOCATION, "Location", Icons.Filled.LocationOn, "nav_location"),
                BottomTabItem(Routes.PROFILE, "Profile", Icons.Filled.Person, "nav_profile")
            )
        }
    }

    val showBottomBar = currentRoute in bottomTabs.map { it.route }

    val navigateTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    bottomTabs.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateTab(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }
        }
    ) { outerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(bottom = outerPadding.calculateBottomPadding())
        ) {
            composable(Routes.PARENT_DASHBOARD) {
                ParentDashboardScreen(
                    familyName = parentProfile?.familyName ?: "FamilyGuard",
                    parentName = parentProfile?.displayName ?: "Parent",
                    childrenState = childrenState,
                    pairingRequestsState = pairingRequestsState,
                    deviceStatusesState = deviceStatusesState,
                    permissionsState = permissionsState,
                    sharedFilesState = sharedFilesState,
                    sharedContactsState = sharedContactsState,
                    locationUpdatesState = locationUpdatesState,
                    appUsageState = appUsageState,
                    activityLogsState = activityLogsState,
                    feedbackMessage = feedbackMessage ?: statusMessage,
                    errorMessage = errorMessage ?: sessionError,
                    onClearFeedback = {
                        dashboardViewModel.clearFeedback()
                        sessionViewModel.clearFeedback()
                    },
                    onGeneratePairingCode = {
                        dashboardViewModel.generatePairingCode(
                            parentName = parentProfile?.displayName ?: "Parent",
                            familyName = parentProfile?.familyName ?: "FamilyGuard"
                        )
                    },
                    onCancelPairingCode = { dashboardViewModel.cancelPairingCode(it) },
                    onSelectChildDetails = { cid ->
                        dashboardViewModel.selectChild(cid)
                        navController.navigate(Routes.DEVICE_DETAILS)
                    },
                    onNavigateScreenTime = { navigateTab(Routes.SCREEN_TIME) },
                    onNavigateAppUsage = { navController.navigate(Routes.APP_USAGE) },
                    onNavigateFiles = { navController.navigate(Routes.SHARED_FILES) },
                    onNavigateContacts = { navController.navigate(Routes.SHARED_CONTACTS) },
                    onNavigateLocation = { navigateTab(Routes.LOCATION) },
                    onNavigateHistory = { navigateTab(Routes.ACTIVITY_HISTORY) },
                    onNavigatePermissions = { navController.navigate(Routes.PERMISSION_MANAGEMENT) },
                    onNavigateSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }

            composable(Routes.CHILD_DASHBOARD) {
                ChildDashboardScreen(
                    childDevice = childDevice,
                    deviceInfo = dashboardViewModel.localDeviceInfo,
                    batteryInfo = localBattery,
                    permissions = localPermissions,
                    isSyncing = isSyncing,
                    feedbackMessage = feedbackMessage ?: statusMessage,
                    errorMessage = errorMessage ?: sessionError,
                    onClearFeedback = {
                        dashboardViewModel.clearFeedback()
                        sessionViewModel.clearFeedback()
                    },
                    onSyncNow = { parentId -> dashboardViewModel.syncChildTelemetryAndUsage(parentId) },
                    onToggleLocationSharing = { parentId, enabled ->
                        dashboardViewModel.toggleLocationSharing(parentId, enabled)
                    },
                    onDisconnect = { parentId ->
                        dashboardViewModel.childDisconnect(parentId)
                    },
                    onOpenPairScreen = { navController.navigate(Routes.CHILD_PAIRING) },
                    onSendSos = { msg ->
                        childDevice?.parentId?.let { pid ->
                            dashboardViewModel.sendSosAlert(pid, childDevice.childName, msg)
                        }
                    },
                    onNavigateFiles = { navigateTab(Routes.SHARED_FILES) },
                    onNavigateContacts = { navigateTab(Routes.SHARED_CONTACTS) },
                    onNavigateLocation = { navigateTab(Routes.LOCATION) },
                    onNavigateScreenTime = { navController.navigate(Routes.SCREEN_TIME) },
                    onNavigatePermissions = { navController.navigate(Routes.PERMISSION_MANAGEMENT) },
                    onNavigateHistory = { navController.navigate(Routes.ACTIVITY_HISTORY) },
                    onNavigateSettings = { navController.navigate(Routes.SETTINGS) }
                )
            }

            composable(Routes.CHILD_PAIRING) {
                ChildPairingScreen(
                    isSignedIn = true,
                    deviceInfo = sessionViewModel.localDeviceInfo,
                    pendingPairing = pendingPairingLookup,
                    busyMessage = busyMessage,
                    errorMessage = sessionError,
                    onBack = if (navController.previousBackStackEntry != null) {
                        { navController.popBackStack() }
                    } else {
                        {}
                    },
                    onSignedIn = {},
                    onLookupCode = { sessionViewModel.lookupPairingCode(it) },
                    onApprovePairing = { req, name ->
                        sessionViewModel.approvePairing(req, name) {
                            navController.navigate(Routes.PERMISSION_SETUP) {
                                popUpTo(Routes.CHILD_PAIRING) { inclusive = true }
                            }
                        }
                    },
                    onClearLookup = { sessionViewModel.clearPairingLookup() }
                )
            }

            composable(Routes.PERMISSION_SETUP) {
                PermissionSetupScreen(
                    permissions = localPermissions,
                    onRefreshPermissions = { dashboardViewModel.refreshLocalSnapshots() },
                    onPermissionToggled = { label, granted ->
                        childDevice?.parentId?.let { pid ->
                            dashboardViewModel.recordPermissionUpdate(pid, label, granted)
                        }
                    },
                    onContinueToDashboard = {
                        childDevice?.parentId?.let { pid ->
                            dashboardViewModel.syncChildTelemetryAndUsage(pid)
                        }
                        navController.navigate(Routes.CHILD_DASHBOARD) {
                            popUpTo(Routes.PERMISSION_SETUP) { inclusive = true }
                        }
                    }
                )
            }

            composable(Routes.DEVICE_DETAILS) {
                val childrenList = (childrenState as? UiState.Success)?.data.orEmpty()
                val activeChild = childrenList.firstOrNull { it.childId == selectedChildId } ?: childrenList.firstOrNull()
                val statuses = (deviceStatusesState as? UiState.Success)?.data.orEmpty()
                val perms = (permissionsState as? UiState.Success)?.data.orEmpty()
                DeviceDetailsScreen(
                    child = activeChild,
                    status = statuses.firstOrNull { it.childId == activeChild?.childId },
                    permissions = perms.firstOrNull { it.childId == activeChild?.childId },
                    onBack = { navController.popBackStack() },
                    onRequestDisconnect = { cid -> dashboardViewModel.requestDisconnectChild(cid) },
                    onOpenScreenTime = { navController.navigate(Routes.SCREEN_TIME) },
                    onOpenPermissions = { navController.navigate(Routes.PERMISSION_MANAGEMENT) }
                )
            }

            composable(Routes.SCREEN_TIME) {
                ScreenTimeScreen(
                    usageState = appUsageState,
                    selectedPeriod = selectedPeriod,
                    onSelectPeriod = { dashboardViewModel.selectUsagePeriod(it) },
                    onOpenAppUsage = { navController.navigate(Routes.APP_USAGE) },
                    onBack = if (showBottomBar) null else { { navController.popBackStack() } }
                )
            }

            composable(Routes.APP_USAGE) {
                AppUsageScreen(
                    usageState = appUsageState,
                    selectedPeriod = selectedPeriod,
                    onSelectPeriod = { dashboardViewModel.selectUsagePeriod(it) },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.SHARED_FILES) {
                SharedFilesScreen(
                    role = role,
                    linkedParentId = childDevice?.parentId,
                    filesState = sharedFilesState,
                    feedbackMessage = feedbackMessage,
                    errorMessage = errorMessage,
                    onClearFeedback = { dashboardViewModel.clearFeedback() },
                    onShareMediaOrDoc = { pid, uri, cat ->
                        dashboardViewModel.sharePickedMediaOrDocument(pid, uri, cat)
                    },
                    onDeleteFile = { dashboardViewModel.deleteSharedFile(it) },
                    onBack = if (showBottomBar) null else { { navController.popBackStack() } }
                )
            }

            composable(Routes.SHARED_CONTACTS) {
                SharedContactsScreen(
                    role = role,
                    linkedParentId = childDevice?.parentId,
                    contactsPermissionGranted = localPermissions.contactsGranted,
                    contactsState = sharedContactsState,
                    feedbackMessage = feedbackMessage,
                    errorMessage = errorMessage,
                    onClearFeedback = { dashboardViewModel.clearFeedback() },
                    onRefreshPermissions = { dashboardViewModel.refreshLocalSnapshots() },
                    onShareContactUri = { pid, uri -> dashboardViewModel.sharePickedContact(pid, uri) },
                    onRevokeContact = { dashboardViewModel.revokeSharedContact(it) },
                    onBack = if (showBottomBar) null else { { navController.popBackStack() } }
                )
            }

            composable(Routes.LOCATION) {
                val activeChild = if (role == UserRole.CHILD) {
                    childDevice
                } else {
                    val childrenList = (childrenState as? UiState.Success)?.data.orEmpty()
                    childrenList.firstOrNull { it.childId == selectedChildId } ?: childrenList.firstOrNull()
                }
                LocationScreen(
                    role = role,
                    childDevice = activeChild,
                    locationPermissionGranted = localPermissions.locationGranted,
                    locationsState = locationUpdatesState,
                    feedbackMessage = feedbackMessage,
                    errorMessage = errorMessage,
                    onClearFeedback = { dashboardViewModel.clearFeedback() },
                    onRefreshPermissions = { dashboardViewModel.refreshLocalSnapshots() },
                    onToggleSharing = { pid, enabled -> dashboardViewModel.toggleLocationSharing(pid, enabled) },
                    onShareLocationNow = { pid, enabled -> dashboardViewModel.shareCurrentLocationOnce(pid, enabled) },
                    onBack = if (showBottomBar) null else { { navController.popBackStack() } }
                )
            }

            composable(Routes.ACTIVITY_HISTORY) {
                ActivityHistoryScreen(
                    logsState = activityLogsState,
                    onBack = if (showBottomBar) null else { { navController.popBackStack() } }
                )
            }

            composable(Routes.PERMISSION_MANAGEMENT) {
                val perms = (permissionsState as? UiState.Success)?.data.orEmpty()
                PermissionManagementScreen(
                    role = role,
                    linkedParentId = childDevice?.parentId,
                    localPermissions = localPermissions,
                    remotePermissionsList = perms,
                    onRefreshPermissions = { dashboardViewModel.refreshLocalSnapshots() },
                    onPermissionChanged = { pid, label, granted ->
                        dashboardViewModel.recordPermissionUpdate(pid, label, granted)
                    },
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Routes.PROFILE) {
                ProfileScreen(
                    role = role,
                    email = email,
                    parentProfile = parentProfile,
                    childDevice = childDevice,
                    onSaveParentProfile = { name, mail, family ->
                        sessionViewModel.saveParentProfile(name, mail, family)
                    },
                    onSignOut = onSignOut,
                    onBack = if (showBottomBar) null else { { navController.popBackStack() } }
                )
            }

            composable(Routes.SETTINGS) {
                SettingsScreen(
                    role = role,
                    onOpenProfile = { navigateTab(Routes.PROFILE) },
                    onOpenPermissions = { navController.navigate(Routes.PERMISSION_MANAGEMENT) },
                    onOpenPairing = { navController.navigate(Routes.CHILD_PAIRING) },
                    onSignOut = onSignOut,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}
