package com.example

import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.firebase.attemptAutoSignIn
import com.example.core.firebase.authStateFlow
import com.example.core.firebase.configureAppCheck
import com.example.core.firebase.onGoogleSignInClicked
import com.example.core.firebase.signOutUser
import com.example.core.i18n.AstraLocalization
import com.example.core.theme.AstraTheme
import com.example.data.remote.NotificationHelper
import com.example.data.repository.SosRepository
import com.example.ui.screens.AdminPortalScreen
import com.example.ui.screens.CitizenPortalScreen
import com.example.ui.screens.LandingScreen
import com.example.ui.screens.RescuePortalScreen
import com.example.ui.viewmodel.AstraSessionViewModel
import com.example.ui.viewmodel.CitizenViewModel
import com.example.ui.viewmodel.RescueOpsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check BEFORE any Firebase.ai or Firestore calls
        configureAppCheck(this, intent)
        lifecycleScope.launch(Dispatchers.IO) {
            NotificationHelper.ensureChannel(applicationContext)
        }
        enableEdgeToEdge()

        setContent {
            AstraTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                ) {
                    AstraAppRoot()
                }
            }
        }
    }
}

@Composable
private fun AstraAppRoot() {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val scope = rememberCoroutineScope()
    val credentialManager by remember(context) {
        lazy(LazyThreadSafetyMode.NONE) { CredentialManager.create(context) }
    }

    val currentUser by produceState<FirebaseUser?>(initialValue = null) {
        // Yield until frame 1 draws so FirebaseAuth disk/IPC init cannot stall SurfaceSyncGroup
        withFrameNanos { }
        val auth = withContext(Dispatchers.IO) { Firebase.auth }
        value = auth.currentUser
        auth.authStateFlow().collect { user ->
            value = user
        }
    }

    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        val existingUser = withContext(Dispatchers.IO) { Firebase.auth.currentUser }
        if (existingUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { authError = null },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val uid = currentUser?.uid

    // Key the entire authenticated subtree on UID so listeners & ViewModels dispose cleanly on sign-out/switch
    key(uid) {
        val sessionVm: AstraSessionViewModel = viewModel(
            key = "session_${uid ?: "guest"}",
            factory = viewModelFactory {
                initializer { AstraSessionViewModel(application, uid) }
            }
        )
        val session by sessionVm.sessionState.collectAsStateWithLifecycle()
        val strings = remember(session.language) { AstraLocalization.get(session.language) }

        val triggerGoogleSignIn: (() -> Unit) -> Unit = { afterSignIn ->
            authError = null
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    authError = null
                    afterSignIn()
                },
                onAuthError = { msg -> authError = msg },
                scope = scope,
                onAuthCancelled = { authError = "Google Sign-In was cancelled." }
            )
        }

        val handleSignOut: () -> Unit = {
            sessionVm.setPortalRole("LANDING")
            signOutUser(credentialManager, scope)
        }

        val activeRole = session.activePortalRole

        LaunchedEffect(session.adminCheckCompleted, session.isAdmin, activeRole) {
            if (activeRole == "ADMIN" && (uid == null || (session.adminCheckCompleted && !session.isAdmin))) {
                sessionVm.setPortalRole("LANDING")
            }
        }

        if (activeRole != "LANDING") {
            BackHandler {
                sessionVm.setPortalRole("LANDING")
            }
        }

        when {
            activeRole == "CITIZEN" -> {
                val citizenVm: CitizenViewModel = viewModel(
                    key = "citizen_${uid ?: "guest"}",
                    factory = viewModelFactory {
                        initializer { CitizenViewModel(application, uid) }
                    }
                )
                CitizenPortalScreen(
                    session = session,
                    strings = strings,
                    viewModel = citizenVm,
                    onLanguageSelected = { sessionVm.setLanguage(it) },
                    onToggleDataSaver = { sessionVm.setDataSaver(it) },
                    onSwitchPortal = { sessionVm.setPortalRole("LANDING") },
                    onSignInClick = { triggerGoogleSignIn {} },
                    onSignOutClick = handleSignOut,
                    onSyncQueueNow = { sessionVm.syncQueuedSosNow() },
                    onDeleteQueuedItem = { sessionVm.deleteQueuedSos(it) },
                    onClearSyncFeedback = { sessionVm.clearFeedback() }
                )
            }

            activeRole == "RESCUE_TEAM" && uid != null -> {
                val rescueVm: RescueOpsViewModel = viewModel(
                    key = "rescue_$uid",
                    factory = viewModelFactory {
                        initializer { RescueOpsViewModel(application, uid, session.isAdmin) }
                    }
                )
                LaunchedEffect(session.isAdmin) {
                    rescueVm.syncAdminStatus(session.isAdmin)
                }
                RescuePortalScreen(
                    session = session,
                    strings = strings,
                    viewModel = rescueVm,
                    onLanguageSelected = { sessionVm.setLanguage(it) },
                    onToggleDataSaver = { sessionVm.setDataSaver(it) },
                    onSwitchPortal = { sessionVm.setPortalRole("LANDING") },
                    onSignOutClick = handleSignOut
                )
            }

            activeRole == "ADMIN" && uid != null && session.isAdmin -> {
                val adminVm: RescueOpsViewModel = viewModel(
                    key = "admin_$uid",
                    factory = viewModelFactory {
                        initializer { RescueOpsViewModel(application, uid, true) }
                    }
                )
                AdminPortalScreen(
                    session = session,
                    strings = strings,
                    viewModel = adminVm,
                    onLanguageSelected = { sessionVm.setLanguage(it) },
                    onToggleDataSaver = { sessionVm.setDataSaver(it) },
                    onSwitchPortal = { sessionVm.setPortalRole("LANDING") },
                    onSignOutClick = handleSignOut
                )
            }

            else -> {
                LandingScreen(
                    session = session,
                    strings = strings,
                    authError = authError,
                    onSignInClick = { triggerGoogleSignIn {} },
                    onSignOutClick = handleSignOut,
                    onLanguageSelected = { sessionVm.setLanguage(it) },
                    onToggleDataSaver = { sessionVm.setDataSaver(it) },
                    onSelectCitizen = { sessionVm.setPortalRole("CITIZEN") },
                    onSelectRescueTeam = {
                        if (uid != null) {
                            sessionVm.setPortalRole("RESCUE_TEAM")
                        } else {
                            triggerGoogleSignIn { sessionVm.setPortalRole("RESCUE_TEAM") }
                        }
                    },
                    onSelectAdmin = {
                        if (uid != null) {
                            scope.launch {
                                if (sessionVm.refreshAndCheckAdmin()) {
                                    authError = null
                                    sessionVm.setPortalRole("ADMIN")
                                } else {
                                    authError = "Admin portal is restricted to verified Admin accounts."
                                }
                            }
                        } else {
                            triggerGoogleSignIn {
                                scope.launch {
                                    val isAdminUser = SosRepository(application).checkIsAdmin()
                                    if (isAdminUser) {
                                        authError = null
                                        com.example.data.local.AstraPreferences(application).setActivePortalRole("ADMIN")
                                    } else {
                                        authError = "Admin portal is restricted to verified Admin accounts."
                                    }
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}
