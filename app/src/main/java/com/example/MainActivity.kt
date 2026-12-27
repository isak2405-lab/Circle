package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.ThemePreferencesRepository
import com.example.data.remote.OrbynCloudRepository
import com.example.ui.CircleViewModel
import com.example.ui.Screen
import com.example.ui.components.CircleBottomBar
import com.example.ui.components.WelcomeSetupDialog
import com.example.ui.screens.*
import com.example.ui.theme.CircleTheme
import com.example.ui.theme.OrbynTheme
import com.example.ui.theme.ThemeConfig

sealed interface AuthGateState {
    data object Loading : AuthGateState
    data object SignedOut : AuthGateState
    data class SignedIn(val uid: String) : AuthGateState
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appContext = LocalContext.current.applicationContext
            val themeStore = remember(appContext) { ThemePreferencesRepository(appContext) }
            val cloudRepository = remember(appContext) { OrbynCloudRepository(appContext) }

            val themeConfig by themeStore.themeConfig.collectAsStateWithLifecycle(initialValue = ThemeConfig())
            val isDark = themeConfig.resolveDarkTheme(isSystemInDarkTheme())

            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            val authState by produceState<AuthGateState>(initialValue = AuthGateState.Loading, cloudRepository) {
                cloudRepository.authStateFlow().collect { firebaseUser ->
                    value = if (firebaseUser == null) {
                        AuthGateState.SignedOut
                    } else {
                        AuthGateState.SignedIn(firebaseUser.uid)
                    }
                }
            }

            CircleTheme(themeConfig = themeConfig) {
                when (val state = authState) {
                    AuthGateState.Loading -> {
                        val colors = OrbynTheme.colors
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(colors.canvas),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Entering ORBYN...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.secondaryText
                                )
                            }
                        }
                    }

                    AuthGateState.SignedOut -> {
                        AuthScreen(cloudRepository = cloudRepository)
                    }

                    is AuthGateState.SignedIn -> {
                        key(state.uid) {
                            val viewModel: CircleViewModel = viewModel(
                                key = state.uid,
                                factory = CircleViewModel.provideFactory(
                                    context = appContext,
                                    cloudRepository = cloudRepository,
                                    themeStore = themeStore
                                )
                            )
                            LaunchedEffect(state.uid) {
                                cloudRepository.auth.currentUser?.let { fbUser ->
                                    cloudRepository.ensureUserBootstrap(fbUser)
                                }
                            }
                            CircleApp(
                                viewModel = viewModel,
                                cloudRepository = cloudRepository
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CircleApp(
    viewModel: CircleViewModel = viewModel(
        factory = CircleViewModel.provideFactory(LocalContext.current)
    ),
    cloudRepository: OrbynCloudRepository? = null
) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val unreadMessages = conversations.sumOf { it.unreadCount }
    val snackbarHostState = remember { SnackbarHostState() }

    if (cloudRepository != null) {
        val bootstrapNotice by cloudRepository.lastBootstrapNotice.collectAsStateWithLifecycle()
        val welcomeProfile by cloudRepository.pendingWelcomeProfile.collectAsStateWithLifecycle()
        LaunchedEffect(bootstrapNotice) {
            val msg = bootstrapNotice ?: return@LaunchedEffect
            snackbarHostState.showSnackbar(msg)
            cloudRepository.clearBootstrapNotice()
        }
        welcomeProfile?.let { newProfile ->
            WelcomeSetupDialog(
                profile = newProfile,
                cloudRepository = cloudRepository,
                onDone = { msg ->
                    cloudRepository.dismissWelcomeProfile()
                    snackbarHostState.currentSnackbarData?.dismiss()
                    cloudRepository.showBootstrapNotice(msg)
                },
                onSkip = {
                    cloudRepository.dismissWelcomeProfile()
                }
            )
        }
    }

    val isPrimaryTab = currentScreen is Screen.Feed ||
            currentScreen is Screen.Explore ||
            currentScreen is Screen.Memories ||
            currentScreen is Screen.ChatList ||
            currentScreen is Screen.Profile

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (isPrimaryTab) {
                CircleBottomBar(
                    currentScreen = currentScreen,
                    unreadMessages = unreadMessages,
                    onNavigate = { screen -> viewModel.navigateTo(screen) }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (isPrimaryTab) innerPadding.calculateBottomPadding() else 0.dp)
        ) {
            when (val screen = currentScreen) {
                is Screen.Feed -> {
                    FeedScreen(viewModel = viewModel)
                }
                is Screen.Explore -> {
                    ExploreScreen(
                        viewModel = viewModel,
                        onPostClick = { /* open post */ }
                    )
                }
                is Screen.Memories -> {
                    MemoriesScreen(
                        viewModel = viewModel,
                        onBack = { viewModel.navigateBack() }
                    )
                }
                is Screen.CreatePost -> {
                    CreatePostScreen(
                        viewModel = viewModel,
                        onBack = { viewModel.navigateBack() }
                    )
                }
                is Screen.Notifications -> {
                    NotificationsScreen(viewModel = viewModel)
                }
                is Screen.Profile -> {
                    ProfileScreen(viewModel = viewModel)
                }
                is Screen.StoryViewer -> {
                    StoryViewerScreen(
                        initialIndex = screen.initialUserStoryIndex,
                        viewModel = viewModel,
                        onClose = { viewModel.navigateBack() }
                    )
                }
                is Screen.ChatList -> {
                    ChatListScreen(
                        viewModel = viewModel,
                        onBack = { viewModel.navigateBack() },
                        onOpenChat = { convId -> viewModel.openChatDetail(convId) }
                    )
                }
                is Screen.ChatDetail -> {
                    ChatDetailScreen(
                        conversationId = screen.conversationId,
                        viewModel = viewModel,
                        onBack = {
                            viewModel.setActiveConversation(null)
                            viewModel.navigateBack()
                        }
                    )
                }
                is Screen.SecurityVault -> {
                    SecurityVaultScreen(
                        viewModel = viewModel,
                        onBack = { viewModel.navigateBack() }
                    )
                }
                is Screen.AppearanceThemes -> {
                    AppearanceThemesScreen(
                        viewModel = viewModel,
                        onBack = { viewModel.navigateBack() }
                    )
                }
                is Screen.UserManual -> {
                    UserManualScreen(
                        viewModel = viewModel,
                        onBack = { viewModel.navigateBack() }
                    )
                }
                is Screen.SupportBot -> {
                    SupportFaqScreen(
                        viewModel = viewModel,
                        onBack = { viewModel.navigateBack() }
                    )
                }
                is Screen.Splash -> {
                    WavySplashScreen(
                        onFinish = { viewModel.navigateTo(Screen.Feed) }
                    )
                }
                is Screen.Auth -> {
                    AuthScreen(
                        viewModel = viewModel,
                        cloudRepository = cloudRepository
                    )
                }
            }
        }
    }
}
