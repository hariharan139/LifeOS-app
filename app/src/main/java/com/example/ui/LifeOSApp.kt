package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.StickyNote2
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.authStateFlow
import com.example.auth.signOutUser
import com.example.core.NetworkMonitor
import com.example.data.local.LocalAppPreferences
import com.example.data.local.PreferencesManager
import com.example.data.repository.FamilyRepository
import com.example.data.repository.FinanceGoalsRepository
import com.example.data.repository.LifeOSRepository
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.FamilySpaceScreen
import com.example.ui.screens.GoalsHabitsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.LifeVaultScreen
import com.example.ui.screens.MoneyManagerScreen
import com.example.ui.screens.MoreHubScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PersonalNotesScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.UniversalSearchScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.theme.LifeOSTheme
import com.example.ui.theme.TealVibrant
import com.example.viewmodel.FamilyAiViewModel
import com.example.viewmodel.LifeOSViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String
)

private val MAIN_TABS = listOf(
    BottomNavItem("home", "Home", Icons.Filled.Home, "nav_home"),
    BottomNavItem("planner", "Planner", Icons.Filled.CalendarMonth, "nav_planner"),
    BottomNavItem("money", "Money", Icons.Filled.AccountBalanceWallet, "nav_money"),
    BottomNavItem("goals", "Goals", Icons.Filled.Flag, "nav_goals"),
    BottomNavItem("more", "More", Icons.Filled.GridView, "nav_more")
)

private val SUB_ROUTE_TITLES = mapOf(
    "reminders" to "Smart Reminders",
    "vault" to "Life Vault",
    "family" to "Family Space",
    "ai_assistant" to "LifeOS AI",
    "search" to "Universal Search",
    "notes" to "Personal Notes",
    "settings" to "Settings"
)

@Composable
fun LifeOSRoot() {
    val context = LocalContext.current
    val prefsManager = remember(context) { PreferencesManager(context.applicationContext) }
    val localPrefs by prefsManager.preferences.collectAsStateWithLifecycle(initialValue = LocalAppPreferences())

    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(650L)
        showSplash = false
    }

    LifeOSTheme(themeMode = localPrefs.themeMode) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            when {
                showSplash -> SplashScreen()
                currentUser == null -> WelcomeAuthScreen(onAuthSuccess = {})
                else -> {
                    val user = currentUser!!
                    // Key the authenticated subtree by UID so switching users resets all ViewModels & NavHost cleanly.
                    key(user.uid) {
                        AuthenticatedLifeOSShell(
                            userId = user.uid,
                            displayName = user.displayName ?: "",
                            email = user.email ?: "",
                            photoUrl = user.photoUrl?.toString() ?: "",
                            prefsManager = prefsManager
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedLifeOSShell(
    userId: String,
    displayName: String,
    email: String,
    photoUrl: String,
    prefsManager: PreferencesManager
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val lifeOSRepo = remember(appContext) { LifeOSRepository(appContext) }
    val financeRepo = remember(appContext) { FinanceGoalsRepository(appContext) }
    val familyRepo = remember(appContext) { FamilyRepository(appContext) }
    val networkMonitor = remember(appContext) { NetworkMonitor(appContext) }

    val lifeOSViewModel: LifeOSViewModel = viewModel(
        key = "lifeos_$userId",
        factory = viewModelFactory {
            addInitializer(LifeOSViewModel::class) {
                LifeOSViewModel(
                    currentUserId = userId,
                    userDisplayName = displayName,
                    userEmail = email,
                    userPhotoUrl = photoUrl,
                    repo = lifeOSRepo,
                    financeRepo = financeRepo,
                    prefsManager = prefsManager,
                    networkMonitor = networkMonitor
                )
            }
        }
    )

    val familyAiViewModel: FamilyAiViewModel = viewModel(
        key = "family_ai_$userId",
        factory = viewModelFactory {
            addInitializer(FamilyAiViewModel::class) {
                FamilyAiViewModel(
                    currentUserId = userId,
                    lifeOSRepo = lifeOSRepo,
                    financeRepo = financeRepo,
                    familyRepo = familyRepo
                )
            }
        }
    )

    val profileLoaded by lifeOSViewModel.profileLoaded.collectAsStateWithLifecycle()
    val profile by lifeOSViewModel.profile.collectAsStateWithLifecycle()
    val statusMessage by lifeOSViewModel.statusMessage.collectAsStateWithLifecycle()
    val errorBanner by lifeOSViewModel.errorBanner.collectAsStateWithLifecycle()
    val isOnline by lifeOSViewModel.isOnline.collectAsStateWithLifecycle()

    if (!profileLoaded) {
        SplashScreen()
        return
    }

    if (profile != null && profile?.onboardingCompleted == false) {
        OnboardingScreen(
            initialProfile = profile,
            fallbackName = displayName.ifBlank { "Friend" },
            onComplete = { name, lang, curr, tz, theme, interests, modules ->
                lifeOSViewModel.saveOnboarding(name, lang, curr, tz, theme, interests, modules)
            },
            onSkip = { lifeOSViewModel.skipOnboarding() }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"
    val isTopLevel = MAIN_TABS.any { it.route == currentRoute }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            lifeOSViewModel.clearStatusMessage()
        }
    }
    LaunchedEffect(errorBanner) {
        errorBanner?.let {
            snackbarHostState.showSnackbar(it)
            lifeOSViewModel.clearErrorBanner()
        }
    }

    var triggerNewTask by remember { mutableStateOf(false) }
    var triggerNewExpense by remember { mutableStateOf(false) }
    var triggerNewReminder by remember { mutableStateOf(false) }
    var triggerNewNote by remember { mutableStateOf(false) }
    var showQuickAddSheet by remember { mutableStateOf(false) }

    fun navigateTo(route: String) {
        if (MAIN_TABS.any { it.route == route }) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) {
                launchSingleTop = true
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (!isTopLevel) {
                    TopAppBar(
                        title = { Text(SUB_ROUTE_TITLES[currentRoute] ?: "LifeOS") },
                        navigationIcon = {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("subscreen_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                }
            },
            bottomBar = {
                if (!useNavRail && isTopLevel) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        MAIN_TABS.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (isTopLevel) {
                    FloatingActionButton(
                        onClick = { showQuickAddSheet = true },
                        containerColor = MaterialTheme.colorScheme.secondary,
                        contentColor = MaterialTheme.colorScheme.onSecondary,
                        modifier = Modifier.testTag("fab_quick_add")
                    ) {
                        Icon(
                            if (showQuickAddSheet) Icons.Filled.Close else Icons.Filled.Add,
                            contentDescription = "Quick Add"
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
                if (useNavRail && isTopLevel) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(12.dp))
                        MAIN_TABS.forEach { tab ->
                            NavigationRailItem(
                                selected = currentRoute == tab.route,
                                onClick = { navigateTo(tab.route) },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = "home",
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        composable("home") {
                            HomeDashboardScreen(
                                viewModel = lifeOSViewModel,
                                onNavigateToRoute = { navigateTo(it) },
                                onQuickAddTask = {
                                    triggerNewTask = true
                                    navigateTo("planner")
                                },
                                onQuickAddExpense = {
                                    triggerNewExpense = true
                                    navigateTo("money")
                                },
                                onQuickAddReminder = {
                                    triggerNewReminder = true
                                    navigateTo("reminders")
                                }
                            )
                        }
                        composable("planner") {
                            PlannerScreen(
                                viewModel = lifeOSViewModel,
                                openCreateDialogImmediately = triggerNewTask,
                                onConsumedCreateTrigger = { triggerNewTask = false }
                            )
                        }
                        composable("money") {
                            MoneyManagerScreen(
                                viewModel = lifeOSViewModel,
                                openCreateDialogImmediately = triggerNewExpense,
                                onConsumedCreateTrigger = { triggerNewExpense = false }
                            )
                        }
                        composable("goals") {
                            GoalsHabitsScreen(viewModel = lifeOSViewModel)
                        }
                        composable("more") {
                            MoreHubScreen(
                                viewModel = lifeOSViewModel,
                                onNavigateToRoute = { navigateTo(it) }
                            )
                        }
                        composable("reminders") {
                            RemindersScreen(
                                viewModel = lifeOSViewModel,
                                openCreateDialogImmediately = triggerNewReminder,
                                onConsumedCreateTrigger = { triggerNewReminder = false }
                            )
                        }
                        composable("vault") {
                            LifeVaultScreen(viewModel = lifeOSViewModel)
                        }
                        composable("family") {
                            FamilySpaceScreen(
                                familyAiViewModel = familyAiViewModel,
                                currentUserName = profile?.displayName?.ifBlank { displayName } ?: displayName.ifBlank { "Member" },
                                isOnline = isOnline
                            )
                        }
                        composable("ai_assistant") {
                            AiAssistantScreen(
                                lifeOSViewModel = lifeOSViewModel,
                                familyAiViewModel = familyAiViewModel,
                                onActionFeedback = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                        composable("search") {
                            UniversalSearchScreen(
                                viewModel = lifeOSViewModel,
                                onNavigateToRoute = { navigateTo(it) }
                            )
                        }
                        composable("notes") {
                            PersonalNotesScreen(
                                viewModel = lifeOSViewModel,
                                openCreateDialogImmediately = triggerNewNote,
                                onConsumedCreateTrigger = { triggerNewNote = false }
                            )
                        }
                        composable("settings") {
                            SettingsScreen(
                                viewModel = lifeOSViewModel,
                                onSignOut = {
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope
                                    )
                                },
                                onAccountDeleted = {
                                    signOutUser(
                                        credentialManager = credentialManager,
                                        scope = scope
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showQuickAddSheet) {
            ModalBottomSheet(
                onDismissRequest = { showQuickAddSheet = false }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Quick Add to LifeOS", style = MaterialTheme.typography.titleLarge)
                    QuickAddSheetRow(
                        icon = Icons.Filled.AddTask,
                        title = "New Task",
                        subtitle = "Add to Smart Planner with priority & due date",
                        tag = "sheet_quick_task"
                    ) {
                        showQuickAddSheet = false
                        triggerNewTask = true
                        navigateTo("planner")
                    }
                    QuickAddSheetRow(
                        icon = Icons.Filled.AccountBalanceWallet,
                        title = "Log Income or Expense",
                        subtitle = "Track spending in ${profile?.currency ?: "INR"}",
                        tag = "sheet_quick_expense"
                    ) {
                        showQuickAddSheet = false
                        triggerNewExpense = true
                        navigateTo("money")
                    }
                    QuickAddSheetRow(
                        icon = Icons.Filled.NotificationsActive,
                        title = "Schedule Reminder",
                        subtitle = "Trigger a local notification alert",
                        tag = "sheet_quick_reminder"
                    ) {
                        showQuickAddSheet = false
                        triggerNewReminder = true
                        navigateTo("reminders")
                    }
                    QuickAddSheetRow(
                        icon = Icons.Filled.StickyNote2,
                        title = "Personal Note",
                        subtitle = "Save a private memo or checklist",
                        tag = "sheet_quick_note"
                    ) {
                        showQuickAddSheet = false
                        triggerNewNote = true
                        navigateTo("notes")
                    }
                    QuickAddSheetRow(
                        icon = Icons.Filled.AutoAwesome,
                        title = "Ask LifeOS AI",
                        subtitle = "Chat with Gemini using your personal context",
                        tag = "sheet_quick_ai"
                    ) {
                        showQuickAddSheet = false
                        navigateTo("ai_assistant")
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun QuickAddSheetRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = title, tint = TealVibrant)
            Spacer(Modifier.width(14.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
