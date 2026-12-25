package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.LocalCryptoHelper
import com.example.core.configureAppCheck
import com.example.data.repository.FamilyRepository
import com.example.data.repository.LocalAppPreferences
import com.example.data.repository.UserPreferencesRepository
import com.example.domain.i18n.LanguageRegistry
import com.example.domain.model.ThemeMode
import com.example.ui.auth.GoogleSignInHelper
import com.example.ui.navigation.RelateYouAppShell
import com.example.ui.screens.AppLockScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.RelateYouTheme
import com.example.ui.viewmodel.RelateYouViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // Initialize Firebase & App Check before rendering UI
        configureAppCheck(this, intent)
        if (!BuildConfig.DEBUG) {
            intent?.replaceExtras(Bundle())
        }

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val prefsRepo = remember { UserPreferencesRepository(applicationContext) }
            val loadedPrefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = null)
            val prefs = loadedPrefs ?: LocalAppPreferences()

            var lockInitialized by rememberSaveable { mutableStateOf(false) }
            var isAppLocked by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(loadedPrefs) {
                val realPrefs = loadedPrefs
                if (realPrefs != null && !lockInitialized) {
                    isAppLocked = realPrefs.isAppLockEnabled
                    lockInitialized = true
                }
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, prefs.isAppLockEnabled) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP && prefs.isAppLockEnabled) {
                        isAppLocked = true
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(prefs.screenPrivacyEnabled) {
                if (prefs.screenPrivacyEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val darkTheme = when (prefs.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            val forceRtl = prefs.rtlPreviewEnabled || LanguageRegistry.isRtlLanguage(prefs.primaryLanguage)

            RelateYouTheme(
                palette = prefs.themePalette,
                darkTheme = darkTheme,
                forceRtl = forceRtl,
                dateFormat = prefs.dateFormat
            ) {
                if (loadedPrefs == null) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(modifier = Modifier.fillMaxSize())
                    }
                    return@RelateYouTheme
                }

                val auth = remember { FirebaseAuth.getInstance() }
                val signInHelper = remember { GoogleSignInHelper(this) }
                val scope = rememberCoroutineScope()

                var currentUser by remember { mutableStateOf<FirebaseUser?>(auth.currentUser) }
                var isSigningIn by remember { mutableStateOf(false) }
                var authError by remember { mutableStateOf<String?>(null) }
                val activeVaultReset = remember { mutableStateOf<(suspend () -> Unit)?>(null) }

                DisposableEffect(auth) {
                    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                        currentUser = firebaseAuth.currentUser
                    }
                    auth.addAuthStateListener(listener)
                    onDispose { auth.removeAuthStateListener(listener) }
                }

                // Attempt silent Credential Manager sign-in on launch only when not in Guest Mode
                LaunchedEffect(Unit) {
                    if (currentUser == null && !prefs.guestModeEnabled && !prefs.isAppLockEnabled) {
                        signInHelper.attemptAutoSignIn().onSuccess { user ->
                            if (user != null) currentUser = user
                        }
                    }
                }

                fun launchGoogleSignIn(onError: (String) -> Unit = { authError = it }) {
                    scope.launch {
                        isSigningIn = true
                        authError = null
                        signInHelper.signInWithGoogle()
                            .onSuccess { user ->
                                prefsRepo.setGuestModeEnabled(false)
                                currentUser = user
                            }
                            .onFailure { err ->
                                onError(err.message ?: "Google Sign-In did not complete.")
                            }
                        isSigningIn = false
                    }
                }

                if (prefs.isAppLockEnabled && isAppLocked) {
                    AppLockScreen(
                        onVerifyPin = { candidate ->
                            LocalCryptoHelper.verifyPin(candidate, prefs.appPinHash)
                        },
                        onUnlocked = {
                            isAppLocked = false
                        },
                        onEmergencyWipeAndReset = {
                            scope.launch {
                                signInHelper.signOut()
                                val vmReset = activeVaultReset.value
                                if (vmReset != null) {
                                    vmReset()
                                } else {
                                    FamilyRepository(applicationContext).wipeAllLocalVaultData()
                                    prefsRepo.updateAppPinHash("")
                                    prefsRepo.setGuestModeEnabled(false)
                                }
                                currentUser = null
                                isAppLocked = false
                            }
                        }
                    )
                    return@RelateYouTheme
                }

                val activeUser = currentUser
                when {
                    activeUser != null -> {
                        // Scope ViewModel strictly per signed-in UID
                        key(activeUser.uid) {
                            val relateYouViewModel: RelateYouViewModel = viewModel(key = activeUser.uid)
                            SideEffect {
                                activeVaultReset.value = { relateYouViewModel.wipeAllLocalVaultForReset() }
                            }
                            LaunchedEffect(activeUser.uid) {
                                if (prefs.guestModeEnabled) {
                                    prefsRepo.setGuestModeEnabled(false)
                                }
                                relateYouViewModel.bootstrapForUser(activeUser)
                            }

                            RelateYouAppShell(
                                viewModel = relateYouViewModel,
                                onSignOut = {
                                    scope.launch {
                                        signInHelper.signOut()
                                        relateYouViewModel.clearCloudSessionOnSignOut()
                                        prefsRepo.setGuestModeEnabled(false)
                                        currentUser = null
                                    }
                                },
                                onLockAppNow = { isAppLocked = true },
                                onRetryBootstrap = {
                                    relateYouViewModel.bootstrapForUser(activeUser)
                                }
                            )
                        }
                    }

                    prefs.guestModeEnabled -> {
                        // Local-only Guest Mode backed by Room (zero Firestore calls)
                        key(FamilyRepository.GUEST_UID) {
                            val guestViewModel: RelateYouViewModel = viewModel(key = FamilyRepository.GUEST_UID)
                            SideEffect {
                                activeVaultReset.value = { guestViewModel.wipeAllLocalVaultForReset() }
                            }
                            LaunchedEffect(Unit) {
                                guestViewModel.bootstrapGuestMode()
                            }

                            RelateYouAppShell(
                                viewModel = guestViewModel,
                                onSignOut = {
                                    scope.launch {
                                        prefsRepo.setGuestModeEnabled(false)
                                    }
                                },
                                onSignInToSync = {
                                    launchGoogleSignIn { msg ->
                                        guestViewModel.showBannerMessage(msg)
                                    }
                                },
                                onLockAppNow = { isAppLocked = true },
                                onRetryBootstrap = {
                                    guestViewModel.bootstrapGuestMode()
                                }
                            )
                        }
                    }

                    else -> {
                        SideEffect {
                            activeVaultReset.value = null
                        }
                        AuthScreen(
                            isSigningIn = isSigningIn,
                            errorMessage = authError,
                            onGoogleSignInClick = { launchGoogleSignIn() },
                            onContinueAsGuestClick = {
                                scope.launch {
                                    authError = null
                                    prefsRepo.setGuestModeEnabled(true)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
