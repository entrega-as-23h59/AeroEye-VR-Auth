package com.redystum.aeroeye

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.redystum.aeroeye.data.AeroEyeApi
import com.redystum.aeroeye.data.ActionResult
import com.redystum.aeroeye.data.AeroEyeSession
import com.redystum.aeroeye.data.AnomaliesResult
import com.redystum.aeroeye.data.Anomaly
import com.redystum.aeroeye.data.LoginResult
import com.redystum.aeroeye.data.UnitySessionConfig
import com.redystum.aeroeye.ui.AnomalySelectionScreen
import com.redystum.aeroeye.ui.ChangePasswordScreen
import com.redystum.aeroeye.ui.LoginScreen
import com.redystum.aeroeye.ui.OnboardingScreen
import com.redystum.aeroeye.ui.theme.AeroEyeTheme
import com.unity3d.player.UnityPlayerGameActivity

class MainActivity : ComponentActivity() {
    private val api = AeroEyeApi()

    private val preferences by lazy {
        getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Light system bar icons, the app is always dark
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val showOnboardingFirst = !preferences.getBoolean(KEY_ONBOARDING_SEEN, false)
        val storedSession = readStoredSession()
        setContent {
            AeroEyeTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AeroEyeApp(
                        initialSession = storedSession,
                        showOnboardingInitially = showOnboardingFirst,
                        onOnboardingFinished = {
                            preferences.edit().putBoolean(KEY_ONBOARDING_SEEN, true).apply()
                        },
                        onLogin = { email, password -> api.login(email, password) },
                        onLoadAnomalies = { session ->
                            api.fetchAnomalies(session.laravelSessionToken)
                        },
                        onStartAnomaly = { session, anomaly ->
                            api.startAnomaly(session.laravelSessionToken, anomaly.id)
                        },
                        onMarkAnomalyDone = { session, anomaly ->
                            api.resolveAnomaly(session.laravelSessionToken, anomaly.id)
                        },
                        onSendPasswordReset = { session ->
                            api.sendPasswordReset(session.laravelSessionToken, session.userId)
                        },
                        onAnomalySelected = { session, anomaly ->
                            launchUnityWithSession(session, anomaly)
                        },
                        onSessionStored = { session -> storeSession(session) },
                        onSessionCleared = { clearStoredSession() }
                    )
                }
            }
        }
    }

    private fun readStoredSession(): AeroEyeSession? {
        val token = preferences.getString(KEY_SESSION_TOKEN, null)
            ?.takeIf { it.isNotBlank() }
            ?: return null

        return AeroEyeSession(
            laravelSessionToken = token,
            accountName = preferences.getString(KEY_ACCOUNT_NAME, "").orEmpty(),
            accountEmail = preferences.getString(KEY_ACCOUNT_EMAIL, "").orEmpty(),
            userId = preferences.getString(KEY_USER_ID, "").orEmpty()
        )
    }

    private fun storeSession(session: AeroEyeSession) {
        preferences.edit()
            .putString(KEY_SESSION_TOKEN, session.laravelSessionToken)
            .putString(KEY_ACCOUNT_NAME, session.accountName)
            .putString(KEY_ACCOUNT_EMAIL, session.accountEmail)
            .putString(KEY_USER_ID, session.userId)
            .apply()
    }

    private fun clearStoredSession() {
        preferences.edit()
            .remove(KEY_SESSION_TOKEN)
            .remove(KEY_ACCOUNT_NAME)
            .remove(KEY_ACCOUNT_EMAIL)
            .remove(KEY_USER_ID)
            .apply()
    }

    private fun launchUnityWithSession(session: AeroEyeSession, anomaly: Anomaly) {
        val config = UnitySessionConfig.from(session, anomaly)
        if (config.movementSocketUrl.isBlank()) {
            Log.e("AeroEye", "REVERB_APP_KEY is not set in AeroEyeStreams, the drone cannot be moved")
        }
        Log.i("AeroEye", "Launching anomaly ${config.anomalyId} (${config.anomalyType}) with drone ${config.droneId}")
        val intent = Intent(this, UnityPlayerGameActivity::class.java).apply {
            putExtra("MOVEMENT_SOCKET_URL", config.movementSocketUrl)
            putExtra("DRAW_SOCKET_URL", config.drawSocketUrl)
            putExtra("VIDEO_WEBRTC_URL", config.videoWebrtcUrl)
            putExtra("LARAVEL_SESSION_TOKEN", config.laravelSessionToken)
            // Unity saves the annotations with PUT {API_BASE_URL}/api/anomalies/{ANOMALY_ID}
            putExtra("API_BASE_URL", config.apiBaseUrl)
            putExtra("ANOMALY_ID", config.anomalyId)
            putExtra("DRONE_ID", config.droneId)
            putExtra("ANOMALY_TYPE", config.anomalyType)
            putExtra("BUSINESS_NAME", config.businessName)
            putExtra("FACTORY_NAME", config.factoryName)
            putExtra("MACHINE", config.machine)
        }
        // MainActivity is kept alive so the user can pick another anomaly after VR.
        startActivity(intent)
    }

    companion object {
        private const val PREFERENCES_NAME = "aeroeye_preferences"
        private const val KEY_ONBOARDING_SEEN = "onboarding_seen"
        private const val KEY_SESSION_TOKEN = "session_token"
        private const val KEY_ACCOUNT_NAME = "account_name"
        private const val KEY_ACCOUNT_EMAIL = "account_email"
        private const val KEY_USER_ID = "user_id"
    }
}

@Composable
fun AeroEyeApp(
    onLogin: suspend (String, String) -> LoginResult,
    onLoadAnomalies: suspend (AeroEyeSession) -> AnomaliesResult,
    onStartAnomaly: suspend (AeroEyeSession, Anomaly) -> ActionResult,
    onMarkAnomalyDone: suspend (AeroEyeSession, Anomaly) -> ActionResult,
    onSendPasswordReset: suspend (AeroEyeSession) -> ActionResult,
    onAnomalySelected: (AeroEyeSession, Anomaly) -> Unit,
    initialSession: AeroEyeSession? = null,
    showOnboardingInitially: Boolean = false,
    onOnboardingFinished: () -> Unit = {},
    onSessionStored: (AeroEyeSession) -> Unit = {},
    onSessionCleared: () -> Unit = {}
) {
    var showOnboarding by rememberSaveable { mutableStateOf(showOnboardingInitially) }
    var showChangePassword by rememberSaveable { mutableStateOf(false) }
    var session by remember { mutableStateOf(initialSession) }
    var sessionNotice by remember { mutableStateOf<String?>(null) }
    var isLoadingAnomalies by remember { mutableStateOf(false) }
    var anomaliesError by remember { mutableStateOf<String?>(null) }
    var loadAttempt by remember { mutableStateOf(0) }

    fun finishOnboarding() {
        onOnboardingFinished()
        showOnboarding = false
    }

    fun signOut(notice: String? = null) {
        session = null
        sessionNotice = notice
        anomaliesError = null
        isLoadingAnomalies = false
        onSessionCleared()
    }

    val currentSession = session

    LaunchedEffect(currentSession?.laravelSessionToken, loadAttempt) {
        val activeSession = currentSession ?: return@LaunchedEffect
        isLoadingAnomalies = true
        anomaliesError = null

        when (val result = onLoadAnomalies(activeSession)) {
            is AnomaliesResult.Success -> {
                if (session?.laravelSessionToken == activeSession.laravelSessionToken) {
                    session = activeSession.copy(anomalies = result.anomalies)
                }
            }

            is AnomaliesResult.Unauthorized -> {
                if (session?.laravelSessionToken == activeSession.laravelSessionToken) {
                    session = null
                    sessionNotice = "Your session expired. Please sign in again."
                    onSessionCleared()
                }
            }

            is AnomaliesResult.Failure -> {
                if (session?.laravelSessionToken == activeSession.laravelSessionToken) {
                    anomaliesError = result.message
                }
            }
        }

        isLoadingAnomalies = false
    }

    if (showOnboarding) {
        OnboardingScreen(onFinish = { finishOnboarding() })
    } else if (currentSession == null) {
        LoginScreen(
            onLogin = onLogin,
            initialError = sessionNotice,
            onOpenOnboarding = { showOnboarding = true },
            onAuthenticated = { authenticatedSession ->
                sessionNotice = null
                showChangePassword = false
                session = authenticatedSession
                onSessionStored(authenticatedSession)
            }
        )
    } else if (showChangePassword) {
        ChangePasswordScreen(
            email = currentSession.accountEmail,
            onSendEmail = {
                if (currentSession.userId.isBlank()) {
                    ActionResult.Failure("Sign out and sign in again, then retry.")
                } else {
                    onSendPasswordReset(currentSession)
                }
            },
            onBack = { showChangePassword = false }
        )
    } else {
        AnomalySelectionScreen(
            session = currentSession,
            accountLabel = currentSession.accountName.ifBlank { currentSession.accountEmail },
            isLoading = isLoadingAnomalies,
            loadError = anomaliesError,
            onRetry = { loadAttempt++ },
            onSelect = { anomaly ->
                val activeSession = session
                if (activeSession == null) {
                    ActionResult.Failure("Session expired. Please sign in again.")
                } else if (anomaly.droneId == null) {
                    ActionResult.Failure("This anomaly has no drone")
                } else {
                    // The server answers 409 when starting an anomaly already in progress.
                    val result = if (anomaly.inProgress) {
                        ActionResult.Success
                    } else {
                        onStartAnomaly(activeSession, anomaly)
                    }
                    if (result is ActionResult.Success) {
                        session = activeSession.copy(
                            anomalies = activeSession.anomalies.map {
                                if (it.id == anomaly.id) it.copy(inProgress = true) else it
                            }
                        )
                        onAnomalySelected(activeSession, anomaly)
                    }
                    result
                }
            },
            onMarkDone = { anomaly ->
                val activeSession = session
                if (activeSession == null) {
                    ActionResult.Failure("Session expired. Please sign in again.")
                } else {
                    val result = onMarkAnomalyDone(activeSession, anomaly)
                    if (result is ActionResult.Success) {
                        session = activeSession.copy(
                            anomalies = activeSession.anomalies.filterNot { it.id == anomaly.id }
                        )
                    }
                    result
                }
            },
            onChangePassword = { showChangePassword = true },
            onLogout = { signOut() }
        )
    }
}
