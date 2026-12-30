package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.data.repository.DenoRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutDeno
import com.example.ui.components.DenoBackdrop
import com.example.ui.components.DenoConfirmationDialog
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ControlCenterScreen
import com.example.ui.screens.ProductivityScreen
import com.example.ui.screens.SystemHubScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.DenoCyan
import com.example.ui.theme.DenoDeepNavy
import com.example.ui.theme.DenoObsidian
import com.example.ui.theme.DenoTextSecondary
import com.example.ui.theme.DenoTheme
import com.example.ui.viewmodel.DenoViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

enum class DenoDestination(val label: String, val icon: ImageVector, val testTag: String) {
    VOICE("Voice", Icons.Rounded.AutoAwesome, "nav_voice"),
    CHAT("Chat", Icons.Rounded.Chat, "nav_chat"),
    CONTROL("Control", Icons.Rounded.Devices, "nav_control"),
    PRODUCTIVITY("Work", Icons.Rounded.Dashboard, "nav_productivity"),
    SYSTEM("System", Icons.Rounded.Tune, "nav_system")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure Firebase App Check with launch intent BEFORE Compose UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            DenoTheme {
                DenoRootApp()
            }
        }
    }
}

@Composable
private fun DenoRootApp() {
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
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            DenoAuthenticatedShell(
                uid = user.uid,
                userEmail = user.email.orEmpty()
            )
        }
    }
}

@Composable
private fun DenoAuthenticatedShell(uid: String, userEmail: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel: DenoViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                DenoViewModel(
                    appContext = context.applicationContext,
                    repository = DenoRepository(context.applicationContext)
                )
            }
        }
    )

    var destination by remember { mutableStateOf(DenoDestination.VOICE) }
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val pendingConfirm by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(banner) {
        val msg = banner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    BackHandler(enabled = destination != DenoDestination.VOICE) {
        destination = DenoDestination.VOICE
    }

    pendingConfirm?.let { conf ->
        DenoConfirmationDialog(
            confirmation = conf,
            onDismiss = { viewModel.dismissConfirmation() }
        )
    }

    DenoBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = androidx.compose.ui.graphics.Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = DenoDeepNavy.copy(alpha = 0.96f),
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            DenoDestination.entries.forEach { dest ->
                                NavigationBarItem(
                                    selected = destination == dest,
                                    onClick = { destination = dest },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = DenoObsidian,
                                        selectedTextColor = DenoCyan,
                                        indicatorColor = DenoCyan,
                                        unselectedIconColor = DenoTextSecondary,
                                        unselectedTextColor = DenoTextSecondary
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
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
                        NavigationRail(containerColor = DenoDeepNavy.copy(alpha = 0.92f)) {
                            DenoDestination.entries.forEach { dest ->
                                NavigationRailItem(
                                    selected = destination == dest,
                                    onClick = { destination = dest },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = DenoObsidian,
                                        selectedTextColor = DenoCyan,
                                        indicatorColor = DenoCyan,
                                        unselectedIconColor = DenoTextSecondary,
                                        unselectedTextColor = DenoTextSecondary
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (destination) {
                            DenoDestination.VOICE -> VoiceAssistantScreen(viewModel)
                            DenoDestination.CHAT -> ChatScreen(viewModel)
                            DenoDestination.CONTROL -> ControlCenterScreen(viewModel)
                            DenoDestination.PRODUCTIVITY -> ProductivityScreen(viewModel)
                            DenoDestination.SYSTEM -> SystemHubScreen(
                                viewModel = viewModel,
                                userEmail = userEmail,
                                onSignOut = {
                                    signOutDeno(
                                        context = context,
                                        scope = scope,
                                        onBeforeSignOut = { viewModel.emergencyStop() }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
