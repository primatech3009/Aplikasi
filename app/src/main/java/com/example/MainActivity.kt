package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.EventNote
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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
import com.example.data.AttendanceRepository
import com.example.ui.AttendanceViewModel
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LeaveScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.HadirKuTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_HOME = "beranda"
const val ROUTE_HISTORY = "riwayat"
const val ROUTE_LEAVE = "izin"
const val ROUTE_ADMIN = "admin"
const val ROUTE_PROFILE = "profil"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val employeeNavTabs = listOf(
    NavTab(ROUTE_HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_tab_beranda"),
    NavTab(ROUTE_HISTORY, R.string.nav_history, Icons.Filled.History, Icons.Outlined.History, "nav_tab_riwayat"),
    NavTab(ROUTE_LEAVE, R.string.nav_leave, Icons.AutoMirrored.Filled.EventNote, Icons.AutoMirrored.Outlined.EventNote, "nav_tab_izin"),
    NavTab(ROUTE_PROFILE, R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_tab_profil"),
)

private val adminNavTabs = listOf(
    NavTab(ROUTE_HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_tab_beranda"),
    NavTab(ROUTE_HISTORY, R.string.nav_history, Icons.Filled.History, Icons.Outlined.History, "nav_tab_riwayat"),
    NavTab(ROUTE_LEAVE, R.string.nav_leave, Icons.AutoMirrored.Filled.EventNote, Icons.AutoMirrored.Outlined.EventNote, "nav_tab_izin"),
    NavTab(ROUTE_ADMIN, R.string.nav_admin, Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, "nav_tab_admin"),
    NavTab(ROUTE_PROFILE, R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.Person, "nav_tab_profil"),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HadirKuTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedAttendanceApp(
                currentUserId = uid,
                displayName = user.displayName,
                email = user.email,
                isEmailVerified = user.isEmailVerified,
            )
        }
    }
}

@Composable
private fun AuthenticatedAttendanceApp(
    currentUserId: String,
    displayName: String?,
    email: String?,
    isEmailVerified: Boolean,
) {
    val viewModel: AttendanceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AttendanceViewModel(
                    repository = AttendanceRepository(db),
                    currentUserId = currentUserId,
                    userDisplayName = displayName,
                    userEmail = email,
                    isEmailVerified = isEmailVerified,
                )
            }
        },
    )

    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val attendancesState by viewModel.attendancesState.collectAsStateWithLifecycle()
    val leaveRequestsState by viewModel.leaveRequestsState.collectAsStateWithLifecycle()
    val allEmployeesState by viewModel.allEmployeesState.collectAsStateWithLifecycle()
    val allAttendancesState by viewModel.allAttendancesState.collectAsStateWithLifecycle()
    val allLeaveRequestsState by viewModel.allLeaveRequestsState.collectAsStateWithLifecycle()
    val allAdminsState by viewModel.allAdminsState.collectAsStateWithLifecycle()
    val currentTimeMillis by viewModel.currentTimeMillis.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val actionBanner by viewModel.actionBanner.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionBanner) {
        val banner = actionBanner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(banner.message)
        viewModel.dismissBanner()
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val activeTabs = if (isAdmin) adminNavTabs else employeeNavTabs

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        activeTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        activeTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag),
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(ROUTE_HOME) {
                        HomeScreen(
                            viewModel = viewModel,
                            profileState = profileState,
                            attendancesState = attendancesState,
                            leaveRequestsState = leaveRequestsState,
                            currentTimeMillis = currentTimeMillis,
                            isSubmitting = isSubmitting,
                            onNavigateToHistory = { navigateToTab(ROUTE_HISTORY) },
                        )
                    }
                    composable(ROUTE_HISTORY) {
                        HistoryScreen(
                            viewModel = viewModel,
                            attendancesState = attendancesState,
                        )
                    }
                    composable(ROUTE_LEAVE) {
                        LeaveScreen(
                            viewModel = viewModel,
                            profileState = profileState,
                            leaveRequestsState = leaveRequestsState,
                            isSubmitting = isSubmitting,
                        )
                    }
                    composable(ROUTE_ADMIN) {
                        if (isAdmin) {
                            AdminScreen(
                                viewModel = viewModel,
                                allEmployeesState = allEmployeesState,
                                allAttendancesState = allAttendancesState,
                                allLeaveRequestsState = allLeaveRequestsState,
                                allAdminsState = allAdminsState,
                                currentTimeMillis = currentTimeMillis,
                                isSubmitting = isSubmitting,
                            )
                        }
                    }
                    composable(ROUTE_PROFILE) {
                        ProfileScreen(
                            viewModel = viewModel,
                            profileState = profileState,
                            isAdmin = isAdmin,
                            isSubmitting = isSubmitting,
                        )
                    }
                }
            }
        }
    }
}
