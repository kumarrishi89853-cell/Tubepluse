package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ai.AiGrowthService
import com.example.data.model.VideoPlan
import com.example.data.repository.CreatorRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOut
import com.example.ui.screens.AddGrowthTaskDialog
import com.example.ui.screens.AddVideoPlanDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChannelProfileSheet
import com.example.ui.screens.CoachChatScreen
import com.example.ui.screens.IdeaLabScreen
import com.example.ui.screens.PipelineScreen
import com.example.ui.screens.StudioDashboardScreen
import com.example.ui.screens.VideoPlanDetailSheet
import com.example.ui.theme.TubePulseTheme
import com.example.ui.viewmodel.StreamState
import com.example.ui.viewmodel.TubePulseViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private const val ROUTE_STUDIO = "studio_dashboard"
private const val ROUTE_IDEA_LAB = "idea_lab"
private const val ROUTE_PIPELINE = "content_pipeline"
private const val ROUTE_COACH = "ai_coach"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val Destinations = listOf(
    NavDestination(ROUTE_STUDIO, R.string.nav_studio, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    NavDestination(ROUTE_IDEA_LAB, R.string.nav_idea_lab, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavDestination(ROUTE_PIPELINE, R.string.nav_pipeline, Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary),
    NavDestination(ROUTE_COACH, R.string.nav_coach, Icons.Filled.Forum, Icons.Outlined.Forum)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check before Compose UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            TubePulseTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
private fun AppNavigation() {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener drives navigation */ })
    } else {
        key(user.uid) {
            TubePulseShell(currentUserId = user.uid)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TubePulseShell(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TubePulseViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TubePulseViewModel(
                    repository = CreatorRepository(db),
                    aiService = AiGrowthService(),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val profileState by viewModel.channelProfileState.collectAsStateWithLifecycle()
    val plansState by viewModel.videoPlansState.collectAsStateWithLifecycle()
    val tasksState by viewModel.growthTasksState.collectAsStateWithLifecycle()
    val blueprintState by viewModel.blueprintState.collectAsStateWithLifecycle()
    val titlePackState by viewModel.titlePackState.collectAsStateWithLifecycle()
    val seoPackState by viewModel.seoPackState.collectAsStateWithLifecycle()
    val isGeneratingWeeklyPlan by viewModel.isGeneratingWeeklyPlan.collectAsStateWithLifecycle()
    val coachMessages by viewModel.coachMessages.collectAsStateWithLifecycle()
    val isCoachStreaming by viewModel.isCoachStreaming.collectAsStateWithLifecycle()
    val coachError by viewModel.coachError.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_STUDIO

    var labTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showChannelSheet by rememberSaveable { mutableStateOf(false) }
    var showAddTaskDialog by rememberSaveable { mutableStateOf(false) }
    var showAddVideoDialog by rememberSaveable { mutableStateOf(false) }
    var selectedPlanForDetail by remember { mutableStateOf<VideoPlan?>(null) }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeFeedbackMessage()
    }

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
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.secondary
                                            )
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = stringResource(R.string.sign_out),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                    ) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_STUDIO,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_STUDIO) {
                        StudioDashboardScreen(
                            profileState = profileState,
                            plansState = plansState,
                            tasksState = tasksState,
                            isGeneratingWeeklyPlan = isGeneratingWeeklyPlan,
                            onEditChannel = { showChannelSheet = true },
                            onGenerateWeeklyPlan = { viewModel.generateWeeklyGrowthPlan() },
                            onOpenAddTask = { showAddTaskDialog = true },
                            onToggleTask = { viewModel.toggleGrowthTask(it) },
                            onDeleteTask = { viewModel.deleteGrowthTask(it) },
                            onNavigateToLab = { tab ->
                                labTabIndex = tab
                                navigateToTab(ROUTE_IDEA_LAB)
                            },
                            onNavigateToCoach = { navigateToTab(ROUTE_COACH) },
                            onNavigateToPipeline = { navigateToTab(ROUTE_PIPELINE) }
                        )
                    }

                    composable(ROUTE_IDEA_LAB) {
                        IdeaLabScreen(
                            selectedTabIndex = labTabIndex,
                            onSelectTab = { labTabIndex = it },
                            blueprintState = blueprintState,
                            titlePackState = titlePackState,
                            seoPackState = seoPackState,
                            onGenerateBlueprint = { topic, fmt ->
                                viewModel.generateBlueprint(topic, fmt)
                            },
                            onGenerateTitlePack = { draft, fmt ->
                                viewModel.generateTitlePack(draft, fmt)
                            },
                            onGenerateSeoPack = { title, summary ->
                                viewModel.generateSeoPack(title, summary)
                            },
                            onSaveBlueprint = { viewModel.saveBlueprintToPipeline(it) },
                            onSaveTitleVariation = { variation, fmt ->
                                viewModel.saveTitleVariationToPipeline(variation, fmt)
                            },
                            onSaveSeoPack = { title, pack ->
                                viewModel.saveSeoPackToPipeline(title, pack)
                            },
                            onCopiedNotice = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }

                    composable(ROUTE_PIPELINE) {
                        PipelineScreen(
                            plansState = plansState,
                            onOpenPlanDetail = { selectedPlanForDetail = it },
                            onAdvanceStage = { viewModel.advanceVideoStage(it) },
                            onOpenAddManualPlan = { showAddVideoDialog = true },
                            onOpenAiLab = {
                                labTabIndex = 0
                                navigateToTab(ROUTE_IDEA_LAB)
                            }
                        )
                    }

                    composable(ROUTE_COACH) {
                        CoachChatScreen(
                            messages = coachMessages,
                            isStreaming = isCoachStreaming,
                            errorMessage = coachError,
                            channelProfile = (profileState as? StreamState.Success)?.data,
                            onSendMessage = { viewModel.sendCoachMessage(it) },
                            onClearChat = { viewModel.clearCoachChat() },
                            onDismissError = { viewModel.dismissCoachError() }
                        )
                    }
                }
            }
        }
    }

    if (showChannelSheet) {
        ChannelProfileSheet(
            existingProfile = (profileState as? StreamState.Success)?.data,
            onDismiss = { showChannelSheet = false },
            onSave = { name, niche, audience, goal, current, weekly, challenge ->
                viewModel.saveChannelProfile(
                    channelName = name,
                    niche = niche,
                    targetAudience = audience,
                    subscriberGoal = goal,
                    currentSubscribers = current,
                    weeklyUploadTarget = weekly,
                    primaryChallenge = challenge
                )
            }
        )
    }

    selectedPlanForDetail?.let { plan ->
        VideoPlanDetailSheet(
            plan = plan,
            onDismiss = { selectedPlanForDetail = null },
            onUpdate = { viewModel.updateVideoPlan(it) },
            onDelete = { viewModel.deleteVideoPlan(it) },
            onCopiedNotice = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        )
    }

    if (showAddTaskDialog) {
        AddGrowthTaskDialog(
            onDismiss = { showAddTaskDialog = false },
            onConfirm = { title, category, impact ->
                viewModel.addCustomGrowthTask(title, category, impact)
            }
        )
    }

    if (showAddVideoDialog) {
        AddVideoPlanDialog(
            onDismiss = { showAddVideoDialog = false },
            onConfirm = { title, format, hook, thumb ->
                viewModel.addManualVideoPlan(title, format, hook, thumb)
            }
        )
    }
}
