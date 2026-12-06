package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.GlucoseReading
import com.example.data.GlucoseRepository
import com.example.ui.GlucoseViewModel
import com.example.ui.UiState
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LogReadingSheet
import com.example.ui.screens.OverviewScreen
import com.example.ui.screens.TargetSettingsSheet
import com.example.ui.theme.GlucoTrackTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class GlucoTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    OVERVIEW(R.string.nav_overview, Icons.Rounded.Home, Icons.Outlined.Home),
    ANALYTICS(R.string.nav_analytics, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    HISTORY(R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GlucoTrackTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            GlucoTrackMainScreen(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlucoTrackMainScreen(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: GlucoseViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                GlucoseViewModel(
                    repository = GlucoseRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val metricsState by viewModel.metricsState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val selectedRange by viewModel.selectedRange.collectAsStateWithLifecycle()
    val selectedContextFilter by viewModel.selectedContextFilter.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(GlucoTab.OVERVIEW) }
    var showLogSheet by rememberSaveable { mutableStateOf(false) }
    var editingReading by remember { mutableStateOf<GlucoseReading?>(null) }
    var showSettingsSheet by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedbackMessage) {
        feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedbackMessage()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = stringResource(currentTab.labelRes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.cd_settings)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        GlucoTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("nav_tab_${tab.name}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (useNavigationRail) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            editingReading = null
                            showLogSheet = true
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_add_reading)
                            )
                        },
                        text = { Text(stringResource(R.string.action_log_reading)) },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("fab_log_reading")
                    )
                } else {
                    FloatingActionButton(
                        onClick = {
                            editingReading = null
                            showLogSheet = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.testTag("fab_log_reading")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_add_reading)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        GlucoTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("rail_tab_${tab.name}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                    ) {
                        when (val state = metricsState) {
                            is UiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }

                            is UiState.Error -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Unable to load readings",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
                                    )
                                    Button(onClick = { viewModel.selectRange(selectedRange) }) {
                                        Text(stringResource(R.string.action_retry))
                                    }
                                }
                            }

                            is UiState.Success -> {
                                when (currentTab) {
                                    GlucoTab.OVERVIEW -> OverviewScreen(
                                        metrics = state.data,
                                        settings = settings,
                                        selectedRange = selectedRange,
                                        onSelectRange = viewModel::selectRange,
                                        onLogReadingClick = {
                                            editingReading = null
                                            showLogSheet = true
                                        },
                                        onEditReadingClick = { reading ->
                                            editingReading = reading
                                            showLogSheet = true
                                        },
                                        onSeeAllHistoryClick = { currentTab = GlucoTab.HISTORY }
                                    )

                                    GlucoTab.ANALYTICS -> AnalyticsScreen(
                                        metrics = state.data,
                                        settings = settings,
                                        selectedRange = selectedRange,
                                        selectedContextFilter = selectedContextFilter,
                                        onSelectRange = viewModel::selectRange,
                                        onSelectContextFilter = viewModel::selectContextFilter,
                                        onLogReadingClick = {
                                            editingReading = null
                                            showLogSheet = true
                                        },
                                        onNavigateBack = { currentTab = GlucoTab.OVERVIEW }
                                    )

                                    GlucoTab.HISTORY -> HistoryScreen(
                                        readingsDesc = state.data.allReadingsDesc,
                                        settings = settings,
                                        selectedContextFilter = selectedContextFilter,
                                        onSelectContextFilter = viewModel::selectContextFilter,
                                        onLogReadingClick = {
                                            editingReading = null
                                            showLogSheet = true
                                        },
                                        onEditReadingClick = { reading ->
                                            editingReading = reading
                                            showLogSheet = true
                                        },
                                        onDeleteReadingConfirmed = { readingId ->
                                            viewModel.deleteReading(readingId)
                                        },
                                        onNavigateBack = { currentTab = GlucoTab.OVERVIEW }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLogSheet) {
        val currentEdit = editingReading
        LogReadingSheet(
            existingReading = currentEdit,
            settings = settings,
            isSaving = isSaving,
            onDismiss = {
                showLogSheet = false
                editingReading = null
            },
            onSave = { valueMgDl, mealContext, note, recordedAtMillis ->
                if (currentEdit == null) {
                    viewModel.addReading(
                        valueMgDl = valueMgDl,
                        context = mealContext,
                        note = note,
                        recordedAtMillis = recordedAtMillis,
                        onSuccess = {
                            showLogSheet = false
                            editingReading = null
                        }
                    )
                } else {
                    viewModel.updateReading(
                        readingId = currentEdit.id,
                        valueMgDl = valueMgDl,
                        context = mealContext,
                        note = note,
                        recordedAtMillis = recordedAtMillis,
                        onSuccess = {
                            showLogSheet = false
                            editingReading = null
                        }
                    )
                }
            },
            onDelete = if (currentEdit != null) {
                { readingId ->
                    viewModel.deleteReading(readingId) {
                        showLogSheet = false
                        editingReading = null
                    }
                }
            } else null
        )
    }

    if (showSettingsSheet) {
        TargetSettingsSheet(
            settings = settings,
            userEmail = userEmail,
            isSaving = isSaving,
            onDismiss = { showSettingsSheet = false },
            onSave = { unit, low, high, fasting ->
                viewModel.saveSettings(unit, low, high, fasting) {
                    showSettingsSheet = false
                }
            },
            onSignOut = {
                showSettingsSheet = false
                signOut(credentialManager = credentialManager, scope = scope)
            }
        )
    }
}
